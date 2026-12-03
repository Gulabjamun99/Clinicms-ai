const crypto = require("node:crypto");
const express = require("express");
const admin = require("firebase-admin");

const app = express();
app.use(
  express.json({
    verify: (req, _res, buf) => {
      req.rawBody = buf;
    },
  })
);

const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID || "(default)";
// Only a single platform verify token is needed to register this webhook URL on Meta App Dashboard.
// NO clinic phone numbers or tokens need to be hardcoded on the SaaS vendor's server!
const WHATSAPP_VERIFY_TOKEN = process.env.WHATSAPP_WEBHOOK_VERIFY_TOKEN;
const META_APP_SECRET = process.env.META_APP_SECRET;

function verifyMetaSignature(req) {
  if (!META_APP_SECRET) return true; // Optional in local dev; set META_APP_SECRET in production
  const signature = req.get("X-Hub-Signature-256") || "";
  if (!signature.startsWith("sha256=") || !req.rawBody) return false;
  const expected =
    "sha256=" +
    crypto.createHmac("sha256", META_APP_SECRET).update(req.rawBody).digest("hex");
  const sigBuf = Buffer.from(signature, "utf8");
  const expBuf = Buffer.from(expected, "utf8");
  return sigBuf.length === expBuf.length && crypto.timingSafeEqual(sigBuf, expBuf);
}

app.get("/health", (_req, res) => {
  res.status(200).json({ status: "ok", service: "clinicos-whatsapp-webhook" });
});

admin.initializeApp();
const db = admin.firestore(FIRESTORE_DATABASE_ID);

function sanitizePhone(raw) {
  const digits = String(raw || "").replace(/[^0-9]/g, "");
  if (digits.startsWith("91") && digits.length === 12) return digits;
  if (digits.length === 10) return "91" + digits;
  return digits;
}

async function sendClinicWhatsAppReply(phoneNumberId, accessToken, toPhone, textBody) {
  if (!accessToken || !phoneNumberId) {
    console.warn("Clinic WhatsApp credentials missing; logging reply only:", toPhone);
    return { sent: false, reason: "Clinic has not configured Meta Cloud token or Phone Number ID" };
  }
  const url = `https://graph.facebook.com/v20.0/${phoneNumberId}/messages`;
  const resp = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      messaging_product: "whatsapp",
      to: sanitizePhone(toPhone),
      type: "text",
      text: { body: textBody },
    }),
  });
  const json = await resp.json();
  if (!resp.ok) {
    throw new Error(`Meta Graph API Error ${resp.status}: ${JSON.stringify(json)}`);
  }
  return { sent: true, messageId: json.messages?.[0]?.id || null };
}

// 1. Meta Webhook Verification Challenge (GET /webhook)
app.get("/webhook", (req, res) => {
  const mode = req.query["hub.mode"];
  const token = req.query["hub.verify_token"];
  const challenge = req.query["hub.challenge"];
  if (mode === "subscribe" && WHATSAPP_VERIFY_TOKEN && token === WHATSAPP_VERIFY_TOKEN) {
    return res.status(200).send(challenge);
  }
  return res.sendStatus(403);
});

// 2. Multi-Tenant Incoming Patient WhatsApp Self-Service Router (POST /webhook)
// Automatically identifies the target clinic by `entry.metadata.phone_number_id`
app.post("/webhook", async (req, res) => {
  try {
    if (!verifyMetaSignature(req)) {
      console.warn("Rejected webhook request: invalid X-Hub-Signature-256");
      return res.sendStatus(401);
    }
    const entry = req.body?.entry?.[0]?.changes?.[0]?.value;
    const incomingPhoneNumberId = entry?.metadata?.phone_number_id;
    const message = entry?.messages?.[0];
    if (!message || message.type !== "text" || !incomingPhoneNumberId) {
      return res.sendStatus(200);
    }

    // Look up whichever clinic/doctor registered this WhatsApp Phone Number ID inside ClinicOS AI
    const clinicQuery = await db
      .collection("clinics")
      .where("whatsappPhoneNumberId", "==", String(incomingPhoneNumberId))
      .limit(1)
      .get();

    if (clinicQuery.empty) {
      console.warn("No clinic registered for incoming phone_number_id:", incomingPhoneNumberId);
      return res.sendStatus(200);
    }

    const clinicSnap = clinicQuery.docs[0];
    const clinicId = clinicSnap.id;
    const clinicRef = clinicSnap.ref;
    const clinic = clinicSnap.data();
    const memberUids = clinic.memberUids || [clinicId];

    // Fetch THAT specific clinic's private Meta Cloud API token
    const integrationSnap = await clinicRef.collection("integrations").doc("whatsapp").get();
    const clinicAccessToken = integrationSnap.exists ? integrationSnap.data().accessToken : "";

    const fromPhone = sanitizePhone(message.from);
    const incomingText = (message.text?.body || "").trim();
    const upper = incomingText.toUpperCase();
    const contactName = entry?.contacts?.[0]?.profile?.name || "Patient";

    // Indexed lookup for patient by normalized phone variants inside THIS clinic
    const last10 = fromPhone.slice(-10);
    const phoneVariants = Array.from(
      new Set([`+${fromPhone}`, fromPhone, last10, `+91${last10}`, `+91 ${last10}`].filter(Boolean))
    );
    const patSnap = await clinicRef
      .collection("patients")
      .where("phone", "in", phoneVariants)
      .limit(1)
      .get();
    const patientDoc = patSnap.docs[0];
    const patient = patientDoc ? { id: patientDoc.id, ...patientDoc.data() } : null;

    let intentType = "GENERAL";
    let reply = "";

    if (upper.startsWith("BOOK") || upper.includes("APPOINT")) {
      intentType = "BOOK_APPOINTMENT";
      const doctorsSnap = await clinicRef.collection("doctors").where("active", "==", true).get();
      const doctors = doctorsSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      const selectedDoc =
        doctors.find((doc) => {
          const tokens = String(doc.name || "")
            .toLowerCase()
            .replace("dr.", "")
            .split(" ")
            .filter((t) => t.length >= 3);
          return tokens.some((t) => incomingText.toLowerCase().includes(t));
        }) || doctors[0];

      if (!selectedDoc) {
        reply = `Namaste ${contactName} ji, please call ${clinic.phone || "clinic reception"} to schedule your slot.`;
      } else {
        const now = new Date();
        const dd = String(now.getDate()).padStart(2, "0");
        const mm = String(now.getMonth() + 1).padStart(2, "0");
        const yyyy = now.getFullYear();
        const todayStr = `${dd}/${mm}/${yyyy}`;

        const defaultSlots = ["10:00 AM", "10:30 AM", "11:00 AM", "11:30 AM", "12:00 PM", "05:00 PM", "05:30 PM"];
        const candidateSlots = Array.isArray(selectedDoc.opdSlots) && selectedDoc.opdSlots.length > 0
          ? selectedDoc.opdSlots
          : defaultSlots;
        const requestedSlot = candidateSlots.find((s) => upper.includes(s.toUpperCase()));
        const existingAptsSnap = await clinicRef
          .collection("appointments")
          .where("doctorId", "==", selectedDoc.id)
          .where("date", "==", todayStr)
          .get();
        const busySlots = new Set(existingAptsSnap.docs.map((d) => d.data().timeSlot));
        const freeSlot = requestedSlot && !busySlots.has(requestedSlot)
          ? requestedSlot
          : candidateSlots.find((s) => !busySlots.has(s));

        if (!freeSlot) {
          reply = `Namaste ${contactName} ji, all slots for ${selectedDoc.name} today (${todayStr}) are full. Please call ${clinic.phone || "reception"}.`;
        } else {
          let patId = patient?.id;
          let patUhid = patient?.uhid;
          if (!patId) {
            const newPatRef = clinicRef.collection("patients").doc();
            patId = newPatRef.id;
            patUhid = `UHID-${yyyy}-${Math.floor(1000 + Math.random() * 9000)}`;
            await newPatRef.set({
              clinicId,
              ownerUid: clinic.ownerUid,
              memberUids,
              uhid: patUhid,
              name: contactName,
              age: 30,
              gender: "Other",
              phone: `+${fromPhone}`,
              primaryDoctorId: selectedDoc.id,
              primaryDoctorName: selectedDoc.name,
              registeredDate: todayStr,
              createdAt: admin.firestore.FieldValue.serverTimestamp(),
              updatedAt: admin.firestore.FieldValue.serverTimestamp(),
            });
          }

          const tokenNumber = `T-${String(existingAptsSnap.size + 1).padStart(2, "0")}`;
          const aptRef = clinicRef.collection("appointments").doc();
          await aptRef.set({
            clinicId,
            ownerUid: clinic.ownerUid,
            memberUids,
            patientId: patId,
            patientName: patient?.name || contactName,
            patientPhone: `+${fromPhone}`,
            patientUhid: patUhid,
            doctorId: selectedDoc.id,
            doctorName: selectedDoc.name,
            specialty: selectedDoc.specialization || clinic.clinicProfile,
            date: todayStr,
            timeSlot: freeSlot,
            category: "WhatsApp Self-Book",
            status: "CONFIRMED",
            tokenNumber,
            notes: `WhatsApp request: ${incomingText}`,
            bookingSource: "WHATSAPP_BOT",
            createdAt: admin.firestore.FieldValue.serverTimestamp(),
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          });

          reply = `✅ *Appointment Confirmed - ${clinic.name}*\nPatient: ${patient?.name || contactName}\nDoctor: ${selectedDoc.name}\nDate & Time: ${todayStr} at *${freeSlot}*\nToken: *${tokenNumber}*\nNeed help? Call ${clinic.phone || ""}`;
        }
      }
    } else if (upper.includes("REPORT") || upper.includes("RX") || upper.includes("PRESCRIPTION")) {
      intentType = "REPORT";
      if (!patient) {
        reply = `Namaste ${contactName} ji, your WhatsApp number (+${fromPhone}) is not registered yet at ${clinic.name}. Please call clinic desk: ${clinic.phone || ""}.`;
      } else {
        const reportsSnap = await clinicRef
          .collection("reports")
          .where("patientId", "==", patient.id)
          .get();
        const rxSnap = await clinicRef
          .collection("prescriptions")
          .where("patientId", "==", patient.id)
          .get();

        const parts = [`Namaste *${patient.name}* ji (${patient.uhid}),`];
        if (!reportsSnap.empty) {
          const r = reportsSnap.docs[reportsSnap.docs.length - 1].data();
          parts.push(`\n🔬 *Latest Report:* ${r.reportTitle} (${r.reportDate || ""})\nFindings: ${r.summaryFindings}`);
          if (r.reportUrl) parts.push(`Link: ${r.reportUrl}`);
        }
        if (!rxSnap.empty) {
          const rx = rxSnap.docs[rxSnap.docs.length - 1].data();
          parts.push(`\n💊 *Latest Rx (${rx.rxNumber}):* ${rx.diagnosis}\nDoctor: ${rx.doctorName}`);
        }
        if (reportsSnap.empty && rxSnap.empty) {
          parts.push(`\nNo uploaded report or signed Rx found yet. Clinic staff will share your report shortly: ${clinic.phone || ""}`);
        }
        reply = parts.join("\n");
      }
    } else if (upper.includes("BILL") || upper.includes("INVOICE") || upper.includes("DUE") || upper.includes("PAYMENT")) {
      intentType = "BILL";
      if (!patient) {
        reply = `Namaste ${contactName} ji, we could not find a patient profile linked to +${fromPhone}. Contact ${clinic.phone || ""}.`;
      } else {
        const invSnap = await clinicRef
          .collection("invoices")
          .where("patientId", "==", patient.id)
          .get();
        if (invSnap.empty) {
          reply = `Namaste ${patient.name} ji, there are no pending bills on your account at ${clinic.name}.`;
        } else {
          const inv = invSnap.docs[invSnap.docs.length - 1].data();
          const balance = Math.max(0, (inv.netTotal || 0) - (inv.amountPaid || 0));
          reply = `🧾 *${clinic.name} - Bill Summary*\nInvoice: *${inv.invoiceNumber}*\nTotal: ₹${Math.round(inv.netTotal || 0)} | Paid: ₹${Math.round(inv.amountPaid || 0)}\n${balance > 0 ? `*Balance Due: ₹${Math.round(balance)}*\nUPI ID: ${clinic.upiVpa || clinic.phone || ""}` : "*Status: PAID IN FULL ✅*"}`;
        }
      }
    } else {
      reply = `Namaste ${contactName} ji! Welcome to *${clinic.name}*.\nReply with:\n• *BOOK* — Book today's doctor slot\n• *REPORT* — Get your latest Lab Report & Rx\n• *BILL* — Check your latest Invoice & UPI details\nHelpline: ${clinic.phone || ""}`;
    }

    // Log request in THAT clinic's Firestore subcollection
    const reqRef = clinicRef.collection("whatsapp_requests").doc();
    await reqRef.set({
      clinicId,
      ownerUid: clinic.ownerUid,
      memberUids,
      patientPhone: `+${fromPhone}`,
      patientName: patient?.name || contactName,
      patientId: patient?.id || "",
      intentType,
      incomingMessage: incomingText,
      botReplySummary: reply,
      status: clinicAccessToken && clinic.whatsappAutoBotEnabled ? "META_API_SENT" : "BOT_REPLIED",
      receivedAt: new Date().toLocaleString("en-IN"),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    if (clinic.whatsappAutoBotEnabled && clinicAccessToken) {
      await sendClinicWhatsAppReply(incomingPhoneNumberId, clinicAccessToken, fromPhone, reply);
    }
    return res.sendStatus(200);
  } catch (err) {
    console.error("Webhook failure:", err);
    return res.sendStatus(500);
  }
});

// 3. Automated 1-Day Before & Same-Day Appointment Reminders (POST /cron/send-reminders)
app.post("/cron/send-reminders", async (req, res) => {
  const cronSecret = process.env.CRON_SECRET;
  if (cronSecret && req.get("X-Cron-Secret") !== cronSecret) {
    return res.sendStatus(401);
  }
  try {
    const now = new Date();
    const fmt = (d) =>
      `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}/${d.getFullYear()}`;
    const todayStr = fmt(now);
    const tmr = new Date(now);
    tmr.setDate(tmr.getDate() + 1);
    const tomorrowStr = fmt(tmr);

    const clinicsSnap = await db.collection("clinics").where("whatsappAutoBotEnabled", "==", true).get();
    let sentCount = 0;

    for (const clinicSnap of clinicsSnap.docs) {
      const clinic = clinicSnap.data();
      if (!clinic.whatsappPhoneNumberId) continue;
      const intSnap = await clinicSnap.ref.collection("integrations").doc("whatsapp").get();
      const accessToken = intSnap.exists ? intSnap.data().accessToken : "";
      if (!accessToken) continue;

      for (const [label, dateStr] of [["1-DAY", tomorrowStr], ["SAME-DAY", todayStr]]) {
        const aptsSnap = await clinicSnap.ref.collection("appointments").where("date", "==", dateStr).get();
        for (const aptDoc of aptsSnap.docs) {
          const a = aptDoc.data();
          if (!a.patientPhone || a.status === "COMPLETED" || a.status === "CANCELLED") continue;
          const msg =
            label === "1-DAY"
              ? `Namaste ${a.patientName} ji, *${clinic.name}* se reminder: kal (${a.date}) aapka appointment ${a.doctorName} ke saath *${a.timeSlot}* par hai. Token: ${a.tokenNumber || "T-01"}.`
              : `Namaste ${a.patientName} ji, aaj (${a.date}) aapka appointment *${clinic.name}* me ${a.doctorName} ke saath *${a.timeSlot}* par hai. Kripya samay par pahunchein. Token: ${a.tokenNumber || "T-01"}.`;
          await sendClinicWhatsAppReply(clinic.whatsappPhoneNumberId, accessToken, a.patientPhone, msg);
          sentCount += 1;
        }
      }
    }
    return res.status(200).json({ ok: true, sentCount });
  } catch (err) {
    console.error("Reminder cron failed:", err);
    return res.sendStatus(500);
  }
});

const PORT = process.env.PORT || 8080;
app.listen(PORT, () => console.log(`ClinicOS AI Multi-Tenant WhatsApp webhook running on :${PORT}`));

import { useState } from "react";
import { ShieldCheck, UserPlus, Check, X } from "lucide-react";

const FDI_TEETH = [
  18,17,16,15,14,13,12,11, 21,22,23,24,25,26,27,28,
  48,47,46,45,44,43,42,41, 31,32,33,34,35,36,37,38,
];

export function DentalView({ selectedPatient }) {
  const [selectedTooth, setSelectedTooth] = useState(16);
  const [notes, setNotes] = useState({});
  const [draft, setDraft] = useState("");

  return (
    <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-4">
      <div className="flex justify-between items-center">
        <h2 className="text-sm font-bold text-slate-900">
          Dental 32-FDI Odontogram {selectedPatient ? `— ${selectedPatient.name}` : ""}
        </h2>
        <span className="text-xs text-teal-700 font-semibold">Selected Tooth: #{selectedTooth}</span>
      </div>
      <div className="grid grid-cols-8 sm:grid-cols-16 gap-1.5">
        {FDI_TEETH.map((t) => {
          const active = selectedTooth === t;
          const hasNote = Boolean(notes[t]);
          return (
            <button
              key={t}
              onClick={() => { setSelectedTooth(t); setDraft(notes[t] || ""); }}
              className={`py-2 rounded-lg text-xs font-bold border cursor-pointer ${
                active
                  ? "bg-slate-900 text-white border-slate-900"
                  : hasNote
                  ? "bg-amber-50 text-amber-800 border-amber-300"
                  : "bg-slate-50 text-slate-700 border-slate-200"
              }`}
            >
              {t}
            </button>
          );
        })}
      </div>
      <div className="flex gap-2">
        <input
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder={`Procedure / Condition for Tooth #${selectedTooth} (e.g. RCT, Crown, Caries)`}
          className="flex-1 px-3 py-2 rounded-xl border border-slate-200 text-sm"
        />
        <button
          onClick={() => setNotes({ ...notes, [selectedTooth]: draft })}
          className="px-4 py-2 rounded-xl bg-teal-600 text-white text-xs font-bold cursor-pointer"
        >
          Save Tooth Note
        </button>
      </div>
    </div>
  );
}

export function PharmacyView({ inventory, onAddMedicine }) {
  const [name, setName] = useState("");
  const [stock, setStock] = useState("50");
  const [price, setPrice] = useState("25");

  return (
    <div className="space-y-4">
      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (!name.trim()) return;
          onAddMedicine({ name: name.trim(), stock: Number(stock) || 0, price: Number(price) || 0 });
          setName("");
        }}
        className="bg-white rounded-2xl border border-slate-200 p-4 flex flex-wrap gap-3"
      >
        <input required placeholder="Medicine Name & Strength" value={name} onChange={(e) => setName(e.target.value)} className="flex-1 min-w-[200px] px-3 py-2 rounded-xl border border-slate-200 text-sm" />
        <input type="number" placeholder="Stock" value={stock} onChange={(e) => setStock(e.target.value)} className="w-24 px-3 py-2 rounded-xl border border-slate-200 text-sm" />
        <input type="number" placeholder="MRP ₹" value={price} onChange={(e) => setPrice(e.target.value)} className="w-24 px-3 py-2 rounded-xl border border-slate-200 text-sm" />
        <button type="submit" className="px-4 py-2 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">+ Add Stock</button>
      </form>

      <div className="bg-white rounded-2xl border border-slate-200 overflow-hidden">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 text-slate-500 uppercase">
            <tr><th className="p-3">Medicine</th><th className="p-3">Stock</th><th className="p-3">MRP</th></tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {inventory.map((raw) => {
              let m = raw;
              if (!m.name && raw.payloadJson) {
                try { m = { ...raw, ...JSON.parse(raw.payloadJson) }; } catch {}
              }
              return (
                <tr key={raw.id}>
                  <td className="p-3 font-semibold">{m.name || m.medicineName}</td>
                  <td className={`p-3 font-bold ${(m.stock || m.quantityAvailable || 0) < 10 ? "text-rose-600" : "text-slate-800"}`}>{m.stock ?? m.quantityAvailable ?? 0}</td>
                  <td className="p-3">₹{m.price ?? m.mrp ?? 0}</td>
                </tr>
              );
            })}
            {!inventory.length && <tr><td colSpan={3} className="p-6 text-center text-slate-400">No medicines in inventory yet.</td></tr>}
          </tbody>
        </table>
      </div>
    </div>
  );
}

import { buildWhatsAppLink } from "../firebase";

export function WhatsAppView({ tenant, requests, appointments = [] }) {
  const now = new Date();
  const todayStr = now.toLocaleDateString("en-GB");
  const tmr = new Date(now);
  tmr.setDate(tmr.getDate() + 1);
  const tomorrowStr = tmr.toLocaleDateString("en-GB");

  const activeApts = appointments.filter((a) => a.status !== "COMPLETED" && a.status !== "CANCELLED");
  const todayApts = activeApts.filter((a) => a.date === todayStr);
  const tomorrowApts = activeApts.filter((a) => a.date === tomorrowStr);

  return (
    <div className="space-y-5">
      <div className="grid lg:grid-cols-2 gap-4">
        <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
          <div className="flex justify-between items-center">
            <h2 className="text-sm font-bold text-slate-900">1-Day Before Reminders (Kal: {tomorrowStr})</h2>
            <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-amber-50 text-amber-800">{tomorrowApts.length}</span>
          </div>
          {tomorrowApts.map((a) => (
            <div key={a.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200 flex items-center justify-between gap-2 text-xs">
              <div>
                <div className="font-bold text-slate-900">{a.patientName} ({a.timeSlot})</div>
                <div className="text-[11px] text-slate-500">{a.doctorName} • {a.bookingSource || "DESK"}</div>
              </div>
              <a
                href={buildWhatsAppLink(a.patientPhone, `Namaste ${a.patientName} ji, *${tenant?.name || "Clinic"}* se reminder: kal (${a.date}) aapka appointment ${a.doctorName} ke saath *${a.timeSlot}* par hai. Token: ${a.tokenNumber || "T-01"}.`)}
                target="_blank"
                rel="noreferrer"
                className="px-3 py-1.5 rounded-lg bg-emerald-600 text-white font-bold shrink-0"
              >
                Send 1-Day WA (₹0)
              </a>
            </div>
          ))}
          {!tomorrowApts.length && <div className="text-xs text-slate-400 py-3">Kal ke liye koi scheduled appointment nahi hai.</div>}
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
          <div className="flex justify-between items-center">
            <h2 className="text-sm font-bold text-slate-900">Same-Day Reminders (Aaj: {todayStr})</h2>
            <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-teal-50 text-teal-800">{todayApts.length}</span>
          </div>
          {todayApts.map((a) => (
            <div key={a.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200 flex items-center justify-between gap-2 text-xs">
              <div>
                <div className="font-bold text-slate-900">{a.patientName} ({a.timeSlot})</div>
                <div className="text-[11px] text-slate-500">{a.doctorName} • Token: {a.tokenNumber || "T-01"}</div>
              </div>
              <a
                href={buildWhatsAppLink(a.patientPhone, `Namaste ${a.patientName} ji, aaj (${a.date}) aapka appointment *${tenant?.name || "Clinic"}* me ${a.doctorName} ke saath *${a.timeSlot}* par hai. Kripya samay par pahunchein. Token: ${a.tokenNumber || "T-01"}.`)}
                target="_blank"
                rel="noreferrer"
                className="px-3 py-1.5 rounded-lg bg-teal-600 text-white font-bold shrink-0"
              >
                Send Same-Day WA (₹0)
              </a>
            </div>
          ))}
          {!todayApts.length && <div className="text-xs text-slate-400 py-3">Aaj ke liye koi pending appointment nahi hai.</div>}
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
        <h2 className="text-sm font-bold text-slate-900">WhatsApp Self-Service Bot Requests</h2>
        <p className="text-xs text-slate-500">
          Incoming BOOK / REPORT / BILL messages handled automatically when Meta Cloud API Bot is enabled.
        </p>
        <div className="space-y-2">
          {requests.map((r) => (
            <div key={r.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200 text-xs">
              <div className="flex justify-between font-bold text-slate-900">
                <span>{r.patientName} ({r.patientPhone})</span>
                <span className="text-teal-700">{r.intentType} • {r.status}</span>
              </div>
              <div className="text-slate-600 mt-1">Msg: {r.incomingMessage}</div>
            </div>
          ))}
          {!requests.length && <div className="text-xs text-slate-400 py-4 text-center">No WhatsApp bot requests yet.</div>}
        </div>
      </div>
    </div>
  );
}

export function SettingsAndRbacView({
  tenant,
  doctors,
  staffList,
  joinRequests,
  deletedPrescriptions = [],
  deletedInvoices = [],
  onDownloadBackup,
  onRestoreRx,
  onRestoreInvoice,
  onSaveTenant,
  onAddDoctor,
  onCreateStaffSubId,
  onApproveJoin,
  onRejectJoin,
}) {
  const [form, setForm] = useState(tenant);
  const [docForm, setDocForm] = useState({
    name: "",
    qualification: "MBBS, MD",
    specialization: "General Medicine",
    councilRegistrationNo: "",
    opdTimings: "10:00 AM - 02:00 PM, 05:00 PM - 08:00 PM",
    consultationFee: String(tenant.defaultConsultationFee || 500),
    cabinName: `Cabin ${doctors.length + 1}`,
  });

  const [staffName, setStaffName] = useState("");
  const [staffEmail, setStaffEmail] = useState("");
  const [staffPass, setStaffPass] = useState("");
  const [staffRole, setStaffRole] = useState("RECEPTIONIST");
  const [staffMsg, setStaffMsg] = useState("");
  const [creatingStaff, setCreatingStaff] = useState(false);

  const inviteLink = `${window.location.origin}/?join=${tenant.id}`;

  async function handleCreateStaff(e) {
    e.preventDefault();
    if (!staffName.trim() || !staffEmail.trim() || staffPass.length < 6) {
      setStaffMsg("Name, email, and password (min 6 chars) are required.");
      return;
    }
    setCreatingStaff(true);
    setStaffMsg("");
    try {
      await onCreateStaffSubId({
        name: staffName.trim(),
        email: staffEmail.trim(),
        password: staffPass,
        role: staffRole,
      });
      setStaffMsg(`Sub-ID created for ${staffName.trim()} (${staffRole})! Share their email & password to log in.`);
      setStaffName("");
      setStaffEmail("");
      setStaffPass("");
    } catch (err) {
      setStaffMsg(err.message || "Failed to create staff Sub-ID");
    } finally {
      setCreatingStaff(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-4">
        <h2 className="text-sm font-bold text-slate-900">Clinic Letterhead & Custom Module Switches</h2>
        <div className="grid sm:grid-cols-3 gap-3">
          <input value={form.name || ""} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Clinic / Hospital Name" className="px-3 py-2 rounded-xl border border-slate-200 text-sm font-semibold" />
          <input value={form.tagline || ""} onChange={(e) => setForm({ ...form, tagline: e.target.value })} placeholder="Clinic Tagline (e.g. Multi-Specialty Care)" className="px-3 py-2 rounded-xl border border-slate-200 text-sm sm:col-span-2" />
          <input value={form.address || ""} onChange={(e) => setForm({ ...form, address: e.target.value })} placeholder="Full Street Address" className="px-3 py-2 rounded-xl border border-slate-200 text-sm sm:col-span-2" />
          <input value={form.city || ""} onChange={(e) => setForm({ ...form, city: e.target.value })} placeholder="City, State" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
          <input value={form.phone || ""} onChange={(e) => setForm({ ...form, phone: e.target.value })} placeholder="Clinic Phone" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
          <input value={form.upiVpa || ""} onChange={(e) => setForm({ ...form, upiVpa: e.target.value })} placeholder="Clinic UPI ID (e.g. clinic@okicici)" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
          <input value={form.gstin || ""} onChange={(e) => setForm({ ...form, gstin: e.target.value })} placeholder="GSTIN (Optional)" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
        </div>
        <div className="grid sm:grid-cols-3 gap-2">
          {[
            ["queueModuleEnabled", "OPD Queue"],
            ["aiEmrModuleEnabled", "EMR & Rx"],
            ["dentalModuleEnabled", "Dental 32-FDI"],
            ["pharmacyModuleEnabled", "Pharmacy Stock"],
            ["billingModuleEnabled", "Billing & GST"],
            ["whatsappModuleEnabled", "WhatsApp"],
            ["soloPractice", "Solo Doctor Mode"],
          ].map(([k, label]) => (
            <label key={k} className="flex items-center justify-between p-2.5 rounded-xl bg-slate-50 border border-slate-200 text-xs font-semibold cursor-pointer">
              <span>{label}</span>
              <input type="checkbox" checked={Boolean(form[k])} onChange={(e) => setForm({ ...form, [k]: e.target.checked })} className="accent-teal-600" />
            </label>
          ))}
        </div>
        <button onClick={() => onSaveTenant(form)} className="px-5 py-2.5 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">
          Save Clinic Configuration
        </button>
      </div>

      <div className="grid lg:grid-cols-2 gap-5">
        <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2"><UserPlus className="w-4 h-4" /> Doctors & Individual Stamp Pad Headers</h3>
          <p className="text-[11px] text-slate-500">Har doctor apna Qualification, Reg. No., OPD Timing aur Fee set kar sakta hai — Rx aur Bill par unhi ka stamp header aayega.</p>
          <div className="grid sm:grid-cols-2 gap-2 p-3 rounded-xl bg-slate-50 border border-slate-200">
            <input placeholder="Dr. Full Name *" value={docForm.name} onChange={(e) => setDocForm({ ...docForm, name: e.target.value })} className="px-3 py-2 rounded-lg border border-slate-200 bg-white text-xs font-semibold" />
            <input placeholder="Qualification (e.g. MBBS, MD / BDS)" value={docForm.qualification} onChange={(e) => setDocForm({ ...docForm, qualification: e.target.value })} className="px-3 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
            <input placeholder="Specialty (e.g. General Physician)" value={docForm.specialization} onChange={(e) => setDocForm({ ...docForm, specialization: e.target.value })} className="px-3 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
            <input placeholder="Medical Reg. No. (e.g. MCI-45210)" value={docForm.councilRegistrationNo} onChange={(e) => setDocForm({ ...docForm, councilRegistrationNo: e.target.value })} className="px-3 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
            <input placeholder="OPD Timings (e.g. 10 AM - 2 PM, 5 PM - 8 PM)" value={docForm.opdTimings} onChange={(e) => setDocForm({ ...docForm, opdTimings: e.target.value })} className="px-3 py-2 rounded-lg border border-slate-200 bg-white text-xs sm:col-span-2" />
            <input type="number" placeholder="Consult Fee (₹)" value={docForm.consultationFee} onChange={(e) => setDocForm({ ...docForm, consultationFee: e.target.value })} className="px-3 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
            <input placeholder="Cabin (e.g. Cabin 1)" value={docForm.cabinName} onChange={(e) => setDocForm({ ...docForm, cabinName: e.target.value })} className="px-3 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
            <button
              type="button"
              onClick={() => {
                if (!docForm.name.trim()) return;
                onAddDoctor({
                  name: docForm.name.trim(),
                  qualification: docForm.qualification.trim(),
                  specialization: docForm.specialization.trim(),
                  councilRegistrationNo: docForm.councilRegistrationNo.trim() || "REG-PENDING",
                  opdTimings: docForm.opdTimings.trim(),
                  consultationFee: Number(docForm.consultationFee) || 500,
                  cabinName: docForm.cabinName.trim() || "Cabin 1",
                });
                setDocForm({ ...docForm, name: "", councilRegistrationNo: "" });
              }}
              className="sm:col-span-2 py-2 rounded-lg bg-teal-600 text-white text-xs font-bold cursor-pointer"
            >
              + Add Doctor Stamp Pad Profile
            </button>
          </div>
          <div className="space-y-1.5">
            {doctors.map((d) => (
              <div key={d.id} className="p-2.5 rounded-xl bg-slate-50 border border-slate-200 text-xs flex justify-between items-center gap-2">
                <div>
                  <div className="font-bold text-slate-900">{d.name} <span className="font-normal text-slate-500">({d.qualification || "MBBS"})</span></div>
                  <div className="text-[11px] text-slate-500">{d.specialization} • Reg: {d.councilRegistrationNo || "—"} • ₹{d.consultationFee || 500}</div>
                  {d.opdTimings && <div className="text-[10px] text-teal-700">OPD: {d.opdTimings}</div>}
                </div>
                <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-white border border-slate-200">{d.cabinName || "Cabin 1"}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2"><ShieldCheck className="w-4 h-4 text-teal-600" /> Staff Sub-IDs & Permissions</h3>

          <form onSubmit={handleCreateStaff} className="p-3.5 rounded-xl bg-slate-50 border border-slate-200 space-y-2">
            <div className="text-xs font-bold text-slate-800">Create New Staff Sub-ID (Direct Login)</div>
            <div className="grid sm:grid-cols-2 gap-2">
              <input required placeholder="Staff Name (e.g. Priya Desk)" value={staffName} onChange={(e) => setStaffName(e.target.value)} className="px-2.5 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
              <select value={staffRole} onChange={(e) => setStaffRole(e.target.value)} className="px-2.5 py-2 rounded-lg border border-slate-200 bg-white text-xs font-semibold">
                <option value="RECEPTIONIST">Receptionist (Patients, Queue, Billing)</option>
                <option value="DOCTOR">Associate Doctor (Patients, Queue, EMR)</option>
                <option value="ACCOUNTANT">Accountant (Billing, GST, CSV)</option>
                <option value="PHARMACIST">Pharmacist (Pharmacy & Rx)</option>
              </select>
              <input required type="email" placeholder="Staff Email" value={staffEmail} onChange={(e) => setStaffEmail(e.target.value)} className="px-2.5 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
              <input required type="password" placeholder="Password (min 6 chars)" value={staffPass} onChange={(e) => setStaffPass(e.target.value)} className="px-2.5 py-2 rounded-lg border border-slate-200 bg-white text-xs" />
            </div>
            <button type="submit" disabled={creatingStaff} className="w-full py-2 rounded-lg bg-slate-900 text-white text-xs font-bold cursor-pointer disabled:opacity-50">
              {creatingStaff ? "Creating Sub-ID..." : "+ Create Staff Sub-ID"}
            </button>
            {staffMsg && <div className="text-[11px] text-teal-700 font-medium">{staffMsg}</div>}
          </form>

          <div className="text-[11px] bg-slate-100 p-2.5 rounded-xl flex items-center justify-between gap-2">
            <span className="truncate font-mono">Invite Link: {inviteLink}</span>
            <button type="button" onClick={() => navigator.clipboard?.writeText(inviteLink)} className="px-2.5 py-1 rounded-lg bg-white border border-slate-200 font-bold shrink-0 cursor-pointer">
              Copy
            </button>
          </div>
          {joinRequests.map((req) => (
            <div key={req.id} className="p-2.5 rounded-xl border border-amber-200 bg-amber-50 flex items-center justify-between text-xs">
              <div>
                <div className="font-bold">{req.name} ({req.requestedRole})</div>
                <div className="text-[11px] text-slate-500">{req.email}</div>
              </div>
              <div className="flex gap-1.5">
                <button onClick={() => onApproveJoin(req)} className="p-1.5 rounded-lg bg-emerald-600 text-white cursor-pointer"><Check className="w-3.5 h-3.5" /></button>
                <button onClick={() => onRejectJoin(req.id)} className="p-1.5 rounded-lg bg-rose-600 text-white cursor-pointer"><X className="w-3.5 h-3.5" /></button>
              </div>
            </div>
          ))}
          <div className="space-y-1.5">
            {staffList.map((s) => (
              <div key={s.id} className="p-2.5 rounded-xl bg-slate-50 text-xs flex justify-between">
                <span className="font-semibold">{s.name} ({s.email})</span>
                <span className="px-2 py-0.5 rounded-full bg-slate-900 text-white text-[10px] font-bold">{s.role}</span>
              </div>
            ))}
          </div>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-sm font-bold text-slate-900">Data Safety, Local Offline Sync & Recycle Bin (₹0)</h3>
            <p className="text-xs text-slate-500">
              Aapke PC/Browser me offline IndexedDB cache ON hai. Deleted Rx aur Bills kabhi permanently gayab nahi hote — yahan se restore karein ya poora backup download karein.
            </p>
          </div>
          {onDownloadBackup && (
            <button
              type="button"
              onClick={onDownloadBackup}
              className="px-4 py-2 rounded-xl bg-teal-600 text-white text-xs font-bold cursor-pointer"
            >
              Download Full Clinic Backup (.json)
            </button>
          )}
        </div>

        {(deletedPrescriptions.length > 0 || deletedInvoices.length > 0) ? (
          <div className="grid sm:grid-cols-2 gap-3">
            {deletedPrescriptions.map((r) => (
              <div key={r.id} className="p-3 rounded-xl bg-rose-50 border border-rose-200 flex items-center justify-between text-xs">
                <div>
                  <div className="font-bold text-slate-900">Rx: {r.rxNumber} • {r.patientName}</div>
                  <div className="text-[10px] text-slate-500">Deleted by {r.deletedBy || "Staff"}</div>
                </div>
                <button type="button" onClick={() => onRestoreRx?.(r.id)} className="px-3 py-1 rounded-lg bg-slate-900 text-white font-bold cursor-pointer">
                  Restore
                </button>
              </div>
            ))}
            {deletedInvoices.map((inv) => (
              <div key={inv.id} className="p-3 rounded-xl bg-rose-50 border border-rose-200 flex items-center justify-between text-xs">
                <div>
                  <div className="font-bold text-slate-900">Bill: {inv.invoiceNumber} • {inv.patientName} (₹{Math.round(inv.netTotal || 0)})</div>
                  <div className="text-[10px] text-slate-500">Deleted by {inv.deletedBy || "Staff"}</div>
                </div>
                <button type="button" onClick={() => onRestoreInvoice?.(inv.id)} className="px-3 py-1 rounded-lg bg-slate-900 text-white font-bold cursor-pointer">
                  Restore
                </button>
              </div>
            ))}
          </div>
        ) : (
          <div className="text-xs text-slate-400">Recycle Bin khali hai — koi deleted Rx ya Bill nahi hai.</div>
        )}
      </div>
    </div>
  );
}

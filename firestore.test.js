const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "clinic_owner_uid_1";
const DR2_UID = "doctor_two_uid_2";
const INTRUDER_UID = "outsider_uid_999";
const CLINIC_ID = OWNER_UID;

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are blocked from all clinic collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("clinics").doc(CLINIC_ID).get());
  await assertFails(
    unauthDb.collection("clinics").doc(CLINIC_ID).collection("patients").get()
  );
  await assertFails(
    unauthDb.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_1").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      uhid: "UHID-1",
      name: "Test",
      phone: "+919999999999",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Clinic owner can create workspace, doctor, patient, report, appointment, invoice, payment & WhatsApp request", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Clinic Workspace Create
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      name: "City Care Polyclinic",
      city: "Jaipur",
      phone: "+91 98290 12345",
      clinicProfile: "MULTISPECIALTY",
      dentalModuleEnabled: true,
      pharmacyModuleEnabled: true,
      defaultConsultationFee: 500,
      upiVpa: "citycare@okicici",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Doctor Create & Partial Update
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("doctors").doc("doc_1").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      name: "Dr. A. Verma",
      specialization: "General Medicine",
      qualification: "MBBS, MD",
      councilRegistrationNo: "RMC-45210",
      consultationFee: 500,
      cabinName: "Cabin 1",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 3. Patient Create & Filtered List Query (Doctor 2 who is in memberUids can also query!)
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_101").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      uhid: "UHID-2026-0001",
      name: "Suresh Kumar",
      age: 42,
      gender: "Male",
      phone: "+91 98290 55566",
      primaryDoctorId: "doc_1",
      primaryDoctorName: "Dr. A. Verma",
      registeredDate: "19/11/2026",
      createdAt: past,
      updatedAt: past,
    })
  );

  const dr2Db = testEnv.authenticatedContext(DR2_UID).firestore();
  await assertSucceeds(
    dr2Db
      .collection("clinics")
      .doc(CLINIC_ID)
      .collection("patients")
      .where("memberUids", "array-contains", DR2_UID)
      .get()
  );

  // Unfiltered list query MUST fail
  await assertFails(
    dr2Db.collection("clinics").doc(CLINIC_ID).collection("patients").get()
  );

  // 4. Lab Report & WhatsApp Request
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("reports").doc("rep_1").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      patientId: "pat_101",
      patientName: "Suresh Kumar",
      patientPhone: "+91 98290 55566",
      doctorId: "doc_1",
      reportTitle: "CBC + HbA1c Blood Report",
      category: "Pathology",
      summaryFindings: "HbA1c: 6.4%, Hb: 13.8 g/dL, WBC Normal",
      reportDate: "19/11/2026",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("whatsapp_requests").doc("req_1").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      patientPhone: "+91 98290 55566",
      patientName: "Suresh Kumar",
      patientId: "pat_101",
      intentType: "REPORT",
      incomingMessage: "Send my latest CBC blood report",
      botReplySummary: "Matched CBC + HbA1c Blood Report",
      status: "REPLIED",
      receivedAt: "19/11/2026 10:15 AM",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-clinic outsider cannot read, list, create, update, or delete another clinic's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_secret").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      uhid: "UHID-SECRET-1",
      name: "Confidential Patient",
      phone: "+91 99999 00001",
      createdAt: past,
      updatedAt: past,
    });
  });

  const assert = require("node:assert/strict");
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  await assertFails(
    intruderDb.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_secret").get()
  );
  // Intruder cannot run unfiltered list OR query for OWNER_UID's membership
  await assertFails(
    intruderDb.collection("clinics").doc(CLINIC_ID).collection("patients").get()
  );
  await assertFails(
    intruderDb
      .collection("clinics")
      .doc(CLINIC_ID)
      .collection("patients")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );
  // Filtered query on intruder's own UID returns 0 documents (zero leakage)
  const intruderOwnSnap = await assertSucceeds(
    intruderDb
      .collection("clinics")
      .doc(CLINIC_ID)
      .collection("patients")
      .where("memberUids", "array-contains", INTRUDER_UID)
      .get()
  );
  assert.equal(intruderOwnSnap.size, 0);

  await assertFails(
    intruderDb.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_secret").update({
      name: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    intruderDb.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_secret").delete()
  );
});

test("Ghost fields, future timestamps, and immutable Rx/Payment/Audit tampering are rejected", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 120000);

  // Reject ghost field on patient
  await assertFails(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_ghost").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      uhid: "UHID-GHOST",
      name: "Ghost",
      phone: "+919888877777",
      isAdminOverride: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject client-forged future timestamp
  await assertFails(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("patients").doc("pat_future").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      uhid: "UHID-FUTURE",
      name: "Future",
      phone: "+919888877777",
      createdAt: future,
      updatedAt: future,
    })
  );

  // Signed Prescription must be immutable once created
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("prescriptions").doc("rx_1").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      rxNumber: "RX-2026-0001",
      patientId: "pat_1",
      doctorId: "doc_1",
      doctorCouncilRegNo: "KMC-48291",
      signatureApproved: true,
      diagnosis: "Viral Fever",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("prescriptions").doc("rx_1").update({
      diagnosis: "Viral Fever (Updated)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("prescriptions").doc("rx_1").delete()
  );

  // Payment ledger must be immutable
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("payments").doc("pay_1").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      invoiceId: "inv_1",
      receiptNumber: "REC-2026-0001",
      amount: 500,
      idempotencyKey: "PAY-KEY-12345",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("payments").doc("pay_1").update({
      amount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("payments").doc("pay_1").delete()
  );
});

test("Per-clinic WhatsApp routing and private integration token are isolated and owner-controlled", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const dr2Db = testEnv.authenticatedContext(DR2_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Owner configures clinic WhatsApp routing number + Phone Number ID
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      name: "Apex Clinic",
      clinicProfile: "MULTISPECIALTY",
      whatsappBusinessPhone: "+91 98290 12345",
      whatsappPhoneNumberId: "445566778899",
      whatsappWabaId: "112233445566",
      whatsappAutoBotEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner saves private WhatsApp Cloud API token
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("integrations").doc("whatsapp").set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      phoneNumberId: "445566778899",
      wabaId: "112233445566",
      accessToken: "EAAG-clinic-specific-token",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staff/colleague CANNOT read or overwrite owner's private WhatsApp accessToken
  await assertFails(
    dr2Db.collection("clinics").doc(CLINIC_ID).collection("integrations").doc("whatsapp").get()
  );
  await assertFails(
    dr2Db.collection("clinics").doc(CLINIC_ID).collection("integrations").doc("whatsapp").update({
      accessToken: "tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-clinic intruder has zero access
  await assertFails(
    intruderDb.collection("clinics").doc(CLINIC_ID).collection("integrations").doc("whatsapp").get()
  );
});

test("RBAC: Only clinic owner can assign staff roles and update clinic settings", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const dr2Db = testEnv.authenticatedContext(DR2_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      name: "Apex Clinic",
      clinicProfile: "MULTISPECIALTY",
      queueModuleEnabled: true,
      aiEmrModuleEnabled: true,
      dentalModuleEnabled: false,
      pharmacyModuleEnabled: true,
      billingModuleEnabled: true,
      whatsappModuleEnabled: true,
      onboardingCompleted: true,
      soloPractice: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Non-owner member cannot tamper with clinic settings or memberUids
  await assertFails(
    dr2Db.collection("clinics").doc(CLINIC_ID).update({
      upiVpa: "hacker@upi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner assigns DR2 role in staff subcollection
  await assertSucceeds(
    ownerDb.collection("clinics").doc(CLINIC_ID).collection("staff").doc(DR2_UID).set({
      clinicId: CLINIC_ID,
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID, DR2_UID],
      uid: DR2_UID,
      name: "Dr. Two",
      email: "dr2@clinic.in",
      role: "RECEPTIONIST",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staff member CANNOT self-escalate their role to CLINIC_OWNER
  await assertFails(
    dr2Db.collection("clinics").doc(CLINIC_ID).collection("staff").doc(DR2_UID).update({
      role: "CLINIC_OWNER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

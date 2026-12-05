import { useEffect, useState } from "react";
import { onAuthStateChanged } from "firebase/auth";
import {
  collection,
  doc,
  getDoc,
  onSnapshot,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  deleteDoc,
  where,
  arrayUnion,
} from "firebase/firestore";
import {
  LayoutDashboard,
  Users,
  CalendarClock,
  Stethoscope,
  ReceiptIndianRupee,
  Smile,
  Pill,
  MessageCircle,
  Settings,
  LogOut,
} from "lucide-react";
import { auth, db, logoutUser, createStaffSubAccount, downloadJsonBackup } from "./firebase";
import AuthView from "./components/AuthView";
import OnboardingWizard from "./components/OnboardingWizard";
import { DashboardView, PatientsView, QueueView, EmrAndRxView, BillingView } from "./components/ClinicViews";
import { DentalView, PharmacyView, WhatsAppView, SettingsAndRbacView } from "./components/SpecialtyAndSettingsViews";

const ROLE_ACCESS = {
  CLINIC_OWNER: ["dashboard", "patients", "queue", "emr", "billing", "dental", "pharmacy", "whatsapp", "settings"],
  DOCTOR: ["dashboard", "patients", "queue", "emr", "dental", "pharmacy", "whatsapp"],
  RECEPTIONIST: ["dashboard", "patients", "queue", "billing", "whatsapp"],
  ACCOUNTANT: ["dashboard", "patients", "billing"],
  PHARMACIST: ["dashboard", "emr", "pharmacy"],
};

export default function App() {
  const [user, setUser] = useState(undefined);
  const [tenant, setTenant] = useState(null);
  const [role, setRole] = useState("CLINIC_OWNER");
  const [activeTab, setActiveTab] = useState("dashboard");
  const [selectedPatient, setSelectedPatient] = useState(null);

  const [doctors, setDoctors] = useState([]);
  const [patients, setPatients] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [prescriptions, setPrescriptions] = useState([]);
  const [invoices, setInvoices] = useState([]);
  const [inventory, setInventory] = useState([]);
  const [whatsappRequests, setWhatsappRequests] = useState([]);
  const [staffList, setStaffList] = useState([]);
  const [joinRequests, setJoinRequests] = useState([]);

  const [joinCode, setJoinCode] = useState(() => new URLSearchParams(window.location.search).get("join") || "");
  const [joinRole, setJoinRole] = useState("RECEPTIONIST");
  const [joinStatus, setJoinStatus] = useState("");
  const [noClinicFound, setNoClinicFound] = useState(false);
  const [onboardingSkipped, setOnboardingSkipped] = useState(false);

  useEffect(() => {
    return onAuthStateChanged(auth, (u) => {
      setUser(u || null);
      if (!u) {
        setTenant(null);
      }
    });
  }, []);

  useEffect(() => {
    if (!user) return;
    const q = query(collection(db, "clinics"), where("memberUids", "array-contains", user.uid));
    const unsub = onSnapshot(q, async (snap) => {
      if (!snap.empty) {
        setNoClinicFound(false);
        const d = snap.docs[0];
        const data = { id: d.id, ...d.data() };
        setTenant(data);
        if (data.ownerUid === user.uid) {
          setRole("CLINIC_OWNER");
        } else {
          const staffSnap = await getDoc(doc(db, "clinics", d.id, "staff", user.uid));
          setRole(staffSnap.exists() ? staffSnap.data().role : "RECEPTIONIST");
        }
      } else {
        setTenant(null);
        setNoClinicFound(true);
      }
    });
    const activePrescriptions = prescriptions.filter((r) => !r.deleted);
  const activeInvoices = invoices.filter((i) => !i.deleted);
  const deletedPrescriptions = prescriptions.filter((r) => r.deleted);
  const deletedInvoices = invoices.filter((i) => i.deleted);

  return () => unsub();
  }, [user]);

  useEffect(() => {
    if (!user || !tenant) return;
    const clinicId = tenant.id;
    const sub = (subName, setter) =>
      onSnapshot(
        query(collection(db, "clinics", clinicId, subName), where("memberUids", "array-contains", user.uid)),
        (snap) => setter(snap.docs.map((d) => ({ id: d.id, ...d.data() })))
      );

    const unsubs = [
      sub("doctors", setDoctors),
      sub("patients", setPatients),
      sub("appointments", setAppointments),
      sub("prescriptions", setPrescriptions),
      sub("invoices", setInvoices),
      sub("inventory", setInventory),
      sub("whatsapp_requests", setWhatsappRequests),
      sub("staff", setStaffList),
    ];

    if (tenant.ownerUid === user.uid) {
      unsubs.push(
        onSnapshot(collection(db, "clinics", clinicId, "join_requests"), (snap) =>
          setJoinRequests(snap.docs.map((d) => ({ id: d.id, ...d.data() })))
        )
      );
    }
    const activePrescriptions = prescriptions.filter((r) => !r.deleted);
  const activeInvoices = invoices.filter((i) => !i.deleted);
  const deletedPrescriptions = prescriptions.filter((r) => r.deleted);
  const deletedInvoices = invoices.filter((i) => i.deleted);

  return () => unsubs.forEach((u) => u());
  }, [user, tenant?.id, tenant?.ownerUid]);

  if (user === undefined) {
    return <div className="min-h-screen flex items-center justify-center text-sm text-slate-500">Loading ClinicOS AI...</div>;
  }
  if (!user) return <AuthView />;

  async function createNewOwnerClinic() {
    const ref = doc(db, "clinics", user.uid);
    await setDoc(ref, {
      ownerUid: user.uid,
      memberUids: [user.uid],
      name: "My Clinic",
      city: "",
      phone: "",
      clinicProfile: "MULTISPECIALTY",
      queueModuleEnabled: true,
      aiEmrModuleEnabled: true,
      dentalModuleEnabled: true,
      pharmacyModuleEnabled: true,
      billingModuleEnabled: true,
      whatsappModuleEnabled: true,
      onboardingCompleted: false,
      soloPractice: false,
      defaultConsultationFee: 500,
      upiVpa: "",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  }

  async function requestJoinClinic(e) {
    e.preventDefault();
    if (!joinCode.trim()) return;
    await setDoc(doc(db, "clinics", joinCode.trim(), "join_requests", user.uid), {
      clinicId: joinCode.trim(),
      uid: user.uid,
      name: user.displayName || user.email || "Staff",
      email: user.email || "",
      requestedRole: joinRole,
      status: "PENDING",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    setJoinStatus("Join request sent! Ask your Head Doctor / Owner to click Approve in Setup & RBAC.");
    setJoinCode("");
  }

  if (noClinicFound) {
    const activePrescriptions = prescriptions.filter((r) => !r.deleted);
  const activeInvoices = invoices.filter((i) => !i.deleted);
  const deletedPrescriptions = prescriptions.filter((r) => r.deleted);
  const deletedInvoices = invoices.filter((i) => i.deleted);

  return (
      <div className="min-h-screen bg-slate-900 flex items-center justify-center p-4">
        <div className="max-w-2xl w-full bg-white rounded-3xl p-7 shadow-2xl space-y-5">
          <div className="flex justify-between items-center">
            <div>
              <h1 className="text-xl font-extrabold text-slate-900">Welcome, {user.email}</h1>
              <p className="text-xs text-slate-500">Choose how you want to use ClinicOS AI:</p>
            </div>
            <button onClick={logoutUser} className="text-xs font-semibold text-rose-600 cursor-pointer">Sign Out</button>
          </div>

          <div className="grid sm:grid-cols-2 gap-4">
            <div className="p-5 rounded-2xl border-2 border-slate-900 bg-slate-50 flex flex-col justify-between space-y-4">
              <div>
                <div className="text-sm font-extrabold text-slate-900">I am Head Doctor / Clinic Owner</div>
                <p className="text-xs text-slate-600 mt-1">
                  Create your own clinic workspace, customize modules, and issue Sub-IDs to Reception & Staff.
                </p>
              </div>
              <button onClick={createNewOwnerClinic} className="w-full py-2.5 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">
                Start New Clinic Setup →
              </button>
            </div>

            <form onSubmit={requestJoinClinic} className="p-5 rounded-2xl border border-slate-200 space-y-3">
              <div className="text-sm font-extrabold text-slate-900">I am Clinic Staff (Joining a Clinic)</div>
              <p className="text-xs text-slate-500">Ask your Head Doctor for the Clinic Invite ID or Link.</p>
              <input required value={joinCode} onChange={(e) => setJoinCode(e.target.value)} placeholder="Paste Clinic ID" className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs" />
              <select value={joinRole} onChange={(e) => setJoinRole(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs">
                <option value="RECEPTIONIST">Receptionist</option>
                <option value="DOCTOR">Associate Doctor</option>
                <option value="ACCOUNTANT">Accountant</option>
                <option value="PHARMACIST">Pharmacist</option>
              </select>
              <button type="submit" className="w-full py-2.5 rounded-xl bg-teal-600 text-white text-xs font-bold cursor-pointer">
                Request Access
              </button>
              {joinStatus && <div className="text-[11px] text-teal-700 font-semibold">{joinStatus}</div>}
            </form>
          </div>
        </div>
      </div>
    );
  }

  if (!tenant) {
    return <div className="min-h-screen flex items-center justify-center text-sm text-slate-500">Connecting Clinic Workspace...</div>;
  }

  const isOwner = tenant.ownerUid === user.uid;
  if (isOwner && !tenant.onboardingCompleted && !onboardingSkipped) {
    const activePrescriptions = prescriptions.filter((r) => !r.deleted);
  const activeInvoices = invoices.filter((i) => !i.deleted);
  const deletedPrescriptions = prescriptions.filter((r) => r.deleted);
  const deletedInvoices = invoices.filter((i) => i.deleted);

  return (
      <OnboardingWizard
        initialTenant={tenant}
        onSkip={() => setOnboardingSkipped(true)}
        onComplete={async (cfg) => {
          await updateDoc(doc(db, "clinics", tenant.id), { ...cfg, updatedAt: serverTimestamp() });
        }}
      />
    );
  }

  const allowedTabs = ROLE_ACCESS[role] || ROLE_ACCESS.RECEPTIONIST;
  const navItems = [
    { id: "dashboard", label: "Dashboard", icon: LayoutDashboard, enabled: true },
    { id: "patients", label: "Patients", icon: Users, enabled: true },
    { id: "queue", label: "OPD Queue", icon: CalendarClock, enabled: tenant.queueModuleEnabled !== false },
    { id: "emr", label: "EMR & Rx", icon: Stethoscope, enabled: tenant.aiEmrModuleEnabled !== false },
    { id: "billing", label: "Billing & GST", icon: ReceiptIndianRupee, enabled: tenant.billingModuleEnabled !== false },
    { id: "dental", label: "Dental Chart", icon: Smile, enabled: Boolean(tenant.dentalModuleEnabled) },
    { id: "pharmacy", label: "Pharmacy", icon: Pill, enabled: Boolean(tenant.pharmacyModuleEnabled) },
    { id: "whatsapp", label: "WhatsApp", icon: MessageCircle, enabled: tenant.whatsappModuleEnabled !== false },
    { id: "settings", label: "Setup & RBAC", icon: Settings, enabled: isOwner },
  ].filter((item) => item.enabled && allowedTabs.includes(item.id));

  const members = tenant.memberUids || [user.uid];

  async function requestJoinClinic(e) {
    e.preventDefault();
    if (!joinCode.trim()) return;
    await setDoc(doc(db, "clinics", joinCode.trim(), "join_requests", user.uid), {
      clinicId: joinCode.trim(),
      uid: user.uid,
      name: user.displayName || user.email || "Staff",
      email: user.email || "",
      requestedRole: joinRole,
      status: "PENDING",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    setJoinStatus("Join request sent! Ask Clinic Owner to approve in Setup & RBAC.");
    setJoinCode("");
  }

  const activePrescriptions = prescriptions.filter((r) => !r.deleted);
  const activeInvoices = invoices.filter((i) => !i.deleted);
  const deletedPrescriptions = prescriptions.filter((r) => r.deleted);
  const deletedInvoices = invoices.filter((i) => i.deleted);

  return (
    <div className="min-h-screen flex bg-slate-50">
      <aside className="w-64 bg-slate-900 text-white flex flex-col justify-between p-4 shrink-0 no-print">
        <div>
          <div className="px-2 py-3 border-b border-slate-800">
            <div className="text-lg font-extrabold tracking-tight">ClinicOS AI</div>
            <div className="text-xs text-teal-400 font-semibold truncate">{tenant.name}</div>
            <div className="text-[11px] text-slate-400 truncate mt-0.5">{user.email} • {role}</div>
          </div>
          <nav className="mt-4 space-y-1">
            {navItems.map((item) => {
              const Icon = item.icon;
              const active = activeTab === item.id;
              const activePrescriptions = prescriptions.filter((r) => !r.deleted);
  const activeInvoices = invoices.filter((i) => !i.deleted);
  const deletedPrescriptions = prescriptions.filter((r) => r.deleted);
  const deletedInvoices = invoices.filter((i) => i.deleted);

  return (
                <button
                  key={item.id}
                  onClick={() => setActiveTab(item.id)}
                  className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-xl text-xs font-semibold transition cursor-pointer ${
                    active ? "bg-teal-600 text-white" : "text-slate-300 hover:bg-slate-800"
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </nav>

          {!isOwner || tenant.name === "My Clinic" ? (
            <form onSubmit={requestJoinClinic} className="mt-6 p-3 rounded-xl bg-slate-800/80 space-y-2">
              <div className="text-[11px] font-bold text-slate-300">Join Another Clinic (Staff)</div>
              <input value={joinCode} onChange={(e) => setJoinCode(e.target.value)} placeholder="Clinic Invite ID" className="w-full px-2.5 py-1.5 rounded-lg bg-slate-900 text-xs border border-slate-700" />
              <select value={joinRole} onChange={(e) => setJoinRole(e.target.value)} className="w-full px-2.5 py-1.5 rounded-lg bg-slate-900 text-xs border border-slate-700">
                <option value="RECEPTIONIST">Receptionist</option>
                <option value="DOCTOR">Doctor</option>
                <option value="ACCOUNTANT">Accountant</option>
                <option value="PHARMACIST">Pharmacist</option>
              </select>
              <button type="submit" className="w-full py-1.5 rounded-lg bg-teal-600 text-[11px] font-bold cursor-pointer">Send Join Request</button>
              {joinStatus && <div className="text-[10px] text-teal-300">{joinStatus}</div>}
            </form>
          ) : null}
        </div>

        <button onClick={logoutUser} className="flex items-center gap-2 px-3 py-2.5 rounded-xl text-xs font-semibold text-rose-300 hover:bg-slate-800 cursor-pointer">
          <LogOut className="w-4 h-4" /> Sign Out
        </button>
      </aside>

      <main className="flex-1 p-6 max-w-6xl mx-auto w-full">
        {activeTab === "dashboard" && (
          <DashboardView
            tenant={tenant}
            role={role}
            patients={patients}
            appointments={appointments}
            invoices={activeInvoices}
            onNavigate={setActiveTab}
          />
        )}

        {activeTab === "patients" && (
          <PatientsView
            patients={patients}
            doctors={doctors}
            onSelectPatient={(p) => { setSelectedPatient(p); setActiveTab(tenant.aiEmrModuleEnabled ? "emr" : "dashboard"); }}
            onAddPatient={async (p) => {
              const ref = doc(collection(db, "clinics", tenant.id, "patients"));
              const uhid = `UHID-${new Date().getFullYear()}-${Math.floor(1000 + Math.random() * 9000)}`;
              await setDoc(ref, {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: members,
                uhid,
                ...p,
                registeredDate: new Date().toLocaleDateString("en-GB"),
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
            }}
          />
        )}

        {activeTab === "queue" && (
          <QueueView
            appointments={appointments}
            patients={patients}
            doctors={doctors}
            onConsultPatient={
              allowedTabs.includes("emr") && tenant.aiEmrModuleEnabled !== false
                ? (apt) => {
                    const pat = patients.find((p) => p.id === apt.patientId) || {
                      id: apt.patientId,
                      name: apt.patientName,
                      uhid: apt.patientUhid,
                      phone: apt.patientPhone,
                    };
                    setSelectedPatient(pat);
                    setActiveTab("emr");
                  }
                : null
            }
            onQuickBill={
              allowedTabs.includes("billing") && tenant.billingModuleEnabled !== false
                ? (apt) => {
                    const pat = patients.find((p) => p.id === apt.patientId) || {
                      id: apt.patientId,
                      name: apt.patientName,
                      uhid: apt.patientUhid,
                      phone: apt.patientPhone,
                    };
                    setSelectedPatient(pat);
                    setActiveTab("billing");
                  }
                : null
            }
            onCreateAppointment={async (pat, docObj, slot, dateStr, source) => {
              const ref = doc(collection(db, "clinics", tenant.id, "appointments"));
              const tokenNumber = `T-${String(appointments.length + 1).padStart(2, "0")}`;
              await setDoc(ref, {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: members,
                patientId: pat.id,
                patientName: pat.name,
                patientPhone: pat.phone,
                patientUhid: pat.uhid,
                doctorId: docObj?.id || "doc_1",
                doctorName: docObj?.name || "Clinic Doctor",
                specialty: docObj?.specialization || tenant.clinicProfile,
                date: dateStr || new Date().toLocaleDateString("en-GB"),
                timeSlot: slot,
                status: "CONFIRMED",
                tokenNumber,
                bookingSource: source || "WEB_DESK",
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
            }}
            onUpdateStatus={async (id, status) => {
              await updateDoc(doc(db, "clinics", tenant.id, "appointments", id), {
                status,
                updatedAt: serverTimestamp(),
              });
            }}
          />
        )}

        {activeTab === "emr" && (
          <EmrAndRxView
            tenant={tenant}
            selectedPatient={selectedPatient}
            doctors={doctors}
            prescriptions={activePrescriptions}
            onCreateRx={async ({ patient, doctor, diagnosis, complaints, medsText, advice, vitals, medsList, followUpDate, followUpSlot }) => {
              const ref = doc(collection(db, "clinics", tenant.id, "prescriptions"));
              const rxNumber = `RX-${Date.now().toString().slice(-6)}`;
              await setDoc(ref, {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: members,
                rxNumber,
                patientId: patient.id,
                patientName: patient.name,
                patientUhid: patient.uhid,
                doctorId: doctor.id,
                doctorName: doctor.name,
                doctorCouncilRegNo: doctor.councilRegistrationNo || "REG-001",
                diagnosis,
                signatureApproved: true,
                payloadJson: JSON.stringify({ complaints, medsText, advice, vitals, medsList, followUpDate, followUpSlot }),
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
              if (followUpDate) {
                const [yyyy, mm, dd] = followUpDate.split("-");
                const formattedFollowUp = dd && mm && yyyy ? `${dd}/${mm}/${yyyy}` : followUpDate;
                const aptRef = doc(collection(db, "clinics", tenant.id, "appointments"));
                await setDoc(aptRef, {
                  clinicId: tenant.id,
                  ownerUid: tenant.ownerUid,
                  memberUids: members,
                  patientId: patient.id,
                  patientName: patient.name,
                  patientPhone: patient.phone || "",
                  patientUhid: patient.uhid,
                  doctorId: doctor.id,
                  doctorName: doctor.name,
                  specialty: doctor.specialization || tenant.clinicProfile,
                  date: formattedFollowUp,
                  timeSlot: followUpSlot || "10:30 AM",
                  category: "Follow-up",
                  status: "SCHEDULED",
                  tokenNumber: `FU-${String(appointments.length + 1).padStart(2, "0")}`,
                  bookingSource: "FOLLOW_UP",
                  createdAt: serverTimestamp(),
                  updatedAt: serverTimestamp(),
                });
              }
            }}
            onUpdateRx={async (rxId, { diagnosis, complaints, medsText, advice, vitals, medsList }) => {
              await updateDoc(doc(db, "clinics", tenant.id, "prescriptions", rxId), {
                diagnosis,
                payloadJson: JSON.stringify({ complaints, medsText, advice, vitals, medsList }),
                updatedAt: serverTimestamp(),
              });
            }}
            onDeleteRx={async (rxId) => {
              await updateDoc(doc(db, "clinics", tenant.id, "prescriptions", rxId), {
                deleted: true,
                deletedAt: new Date().toISOString(),
                deletedBy: user.email || user.uid,
                updatedAt: serverTimestamp(),
              });
            }}
          />
        )}

        {activeTab === "billing" && (
          <BillingView
            tenant={tenant}
            patients={patients}
            doctors={doctors}
            invoices={activeInvoices}
            selectedPatient={selectedPatient}
            onCreateInvoice={async ({ patient, doctor, items, subTotal, discountAmount, gstPercent, gstAmount, netTotal, paymentMode, paidNow }) => {
              const ref = doc(collection(db, "clinics", tenant.id, "invoices"));
              const billedAt = new Date().toLocaleString("en-IN", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: true });
              await setDoc(ref, {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: members,
                invoiceNumber: `INV-${Date.now().toString().slice(-6)}`,
                patientId: patient.id,
                patientName: patient.name,
                patientUhid: patient.uhid,
                doctorId: doctor?.id || "doc_1",
                netTotal,
                amountPaid: paidNow ? netTotal : 0,
                paid: paidNow,
                payloadJson: JSON.stringify({
                  items,
                  subTotal,
                  discountAmount,
                  gstPercent,
                  gstAmount,
                  paymentMode,
                  doctorName: doctor?.name || "Clinic Doctor",
                  billedAt,
                }),
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
            }}
            onUpdateInvoice={async (invId, { doctor, items, subTotal, discountAmount, gstPercent, gstAmount, netTotal, paymentMode, paidNow }) => {
              const billedAt = new Date().toLocaleString("en-IN", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: true });
              await updateDoc(doc(db, "clinics", tenant.id, "invoices", invId), {
                netTotal,
                amountPaid: paidNow ? netTotal : 0,
                paid: paidNow,
                payloadJson: JSON.stringify({
                  items,
                  subTotal,
                  discountAmount,
                  gstPercent,
                  gstAmount,
                  paymentMode,
                  doctorName: doctor?.name || "Clinic Doctor",
                  billedAt,
                }),
                updatedAt: serverTimestamp(),
              });
            }}
            onDeleteInvoice={async (invId) => {
              await updateDoc(doc(db, "clinics", tenant.id, "invoices", invId), {
                deleted: true,
                deletedAt: new Date().toISOString(),
                deletedBy: user.email || user.uid,
                updatedAt: serverTimestamp(),
              });
            }}
            onMarkPaid={async (inv) => {
              await updateDoc(doc(db, "clinics", tenant.id, "invoices", inv.id), {
                amountPaid: inv.netTotal,
                paid: true,
                updatedAt: serverTimestamp(),
              });
            }}
          />
        )}

        {activeTab === "dental" && <DentalView selectedPatient={selectedPatient} />}
        {activeTab === "pharmacy" && (
          <PharmacyView
            inventory={inventory}
            onAddMedicine={async (med) => {
              const ref = doc(collection(db, "clinics", tenant.id, "inventory"));
              await setDoc(ref, {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: members,
                payloadJson: JSON.stringify(med),
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
            }}
          />
        )}
        {activeTab === "whatsapp" && <WhatsAppView tenant={tenant} requests={whatsappRequests} appointments={appointments} />}
        {activeTab === "settings" && isOwner && (
          <SettingsAndRbacView
            tenant={tenant}
            doctors={doctors}
            staffList={staffList}
            joinRequests={joinRequests}
            deletedPrescriptions={deletedPrescriptions}
            deletedInvoices={deletedInvoices}
            onDownloadBackup={() => {
              const dateTag = new Date().toISOString().slice(0, 10);
              downloadJsonBackup(`${tenant.name.replace(/\s+/g, "_")}_Full_Backup_${dateTag}.json`, {
                exportedAt: new Date().toISOString(),
                clinic: tenant,
                doctors,
                staff: staffList,
                patients,
                appointments,
                prescriptions,
                invoices,
                inventory,
              });
            }}
            onRestoreRx={async (rxId) => {
              await updateDoc(doc(db, "clinics", tenant.id, "prescriptions", rxId), {
                deleted: false,
                deletedAt: "",
                deletedBy: "",
                updatedAt: serverTimestamp(),
              });
            }}
            onRestoreInvoice={async (invId) => {
              await updateDoc(doc(db, "clinics", tenant.id, "invoices", invId), {
                deleted: false,
                deletedAt: "",
                deletedBy: "",
                updatedAt: serverTimestamp(),
              });
            }}
            onSaveTenant={async (updated) => {
              const { id, ownerUid, createdAt, ...rest } = updated;
              await updateDoc(doc(db, "clinics", tenant.id), { ...rest, updatedAt: serverTimestamp() });
            }}
            onAddDoctor={async (docDetails) => {
              const ref = doc(collection(db, "clinics", tenant.id, "doctors"));
              await setDoc(ref, {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: members,
                name: docDetails.name,
                specialization: docDetails.specialization,
                qualification: docDetails.qualification || "MBBS",
                councilRegistrationNo: docDetails.councilRegistrationNo || "REG-PENDING",
                opdTimings: docDetails.opdTimings || "",
                consultationFee: docDetails.consultationFee || 500,
                cabinName: docDetails.cabinName || "Cabin 1",
                active: true,
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
            }}
            onCreateStaffSubId={async ({ name, email, password, role: staffRole }) => {
              const newUid = await createStaffSubAccount(email, password);
              await updateDoc(doc(db, "clinics", tenant.id), {
                memberUids: arrayUnion(newUid),
                updatedAt: serverTimestamp(),
              });
              await setDoc(doc(db, "clinics", tenant.id, "staff", newUid), {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: [...members, newUid],
                uid: newUid,
                name,
                email,
                role: staffRole,
                active: true,
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
            }}
            onApproveJoin={async (req) => {
              await updateDoc(doc(db, "clinics", tenant.id), {
                memberUids: arrayUnion(req.uid),
                updatedAt: serverTimestamp(),
              });
              await setDoc(doc(db, "clinics", tenant.id, "staff", req.uid), {
                clinicId: tenant.id,
                ownerUid: tenant.ownerUid,
                memberUids: [...members, req.uid],
                uid: req.uid,
                name: req.name,
                email: req.email || "",
                role: req.requestedRole,
                active: true,
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp(),
              });
              await deleteDoc(doc(db, "clinics", tenant.id, "join_requests", req.id));
            }}
            onRejectJoin={async (reqId) => {
              await deleteDoc(doc(db, "clinics", tenant.id, "join_requests", reqId));
            }}
          />
        )}
      </main>
    </div>
  );
}

import { useState } from "react";
import {
  Users,
  CalendarClock,
  IndianRupee,
  Download,
  Plus,
  Search,
  Printer,
  MessageCircle,
  CheckCircle2,
  Play,
} from "lucide-react";
import { buildWhatsAppLink, exportCsv } from "../firebase";

export function DashboardView({ tenant, role, patients, appointments, invoices, onNavigate }) {
  const waiting = appointments.filter((a) => a.status === "CHECKED_IN").length;
  const inCabin = appointments.filter((a) => a.status === "IN_CONSULTATION").length;
  const collected = invoices.reduce((s, i) => s + (Number(i.amountPaid) || 0), 0);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-extrabold text-slate-900">{tenant.name}</h1>
          <p className="text-xs text-slate-500">
            {tenant.city || "India"} • Role: <span className="font-semibold text-teal-700">{role}</span>
          </p>
        </div>
        {tenant.billingModuleEnabled && (
          <button
            onClick={() =>
              exportCsv(
                `${tenant.name.replace(/\s+/g, "_")}_invoices.csv`,
                invoices.map((i) => ({
                  Invoice: i.invoiceNumber,
                  Patient: i.patientName,
                  UHID: i.patientUhid,
                  NetTotal: i.netTotal,
                  Paid: i.amountPaid,
                  Status: i.paid ? "PAID" : "DUE",
                }))
              )
            }
            className="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer"
          >
            <Download className="w-4 h-4" /> Export Billing CSV
          </button>
        )}
      </div>

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard icon={Users} label="Total Patients" value={patients.length} tone="sky" />
        <StatCard icon={CalendarClock} label="Appointments" value={appointments.length} tone="teal" />
        <StatCard icon={Play} label="Waiting / In-Cabin" value={`${waiting} / ${inCabin}`} tone="amber" />
        <StatCard icon={IndianRupee} label="Collected (₹)" value={`₹${Math.round(collected)}`} tone="emerald" />
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-5">
        <h2 className="text-sm font-bold text-slate-900 mb-3">Quick OPD Actions</h2>
        <div className="flex flex-wrap gap-2.5">
          <button onClick={() => onNavigate("patients")} className="px-4 py-2 rounded-xl bg-slate-900 text-white text-xs font-semibold cursor-pointer">
            + Register Patient
          </button>
          {tenant.queueModuleEnabled && (
            <button onClick={() => onNavigate("queue")} className="px-4 py-2 rounded-xl bg-teal-600 text-white text-xs font-semibold cursor-pointer">
              Open Token Queue
            </button>
          )}
          {tenant.aiEmrModuleEnabled && (
            <button onClick={() => onNavigate("emr")} className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 cursor-pointer">
              Write Rx & Print
            </button>
          )}
          {tenant.billingModuleEnabled && (
            <button onClick={() => onNavigate("billing")} className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 cursor-pointer">
              Create Bill / Receipt
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

function StatCard({ icon: Icon, label, value, tone }) {
  const tones = {
    sky: "bg-sky-50 text-sky-700",
    teal: "bg-teal-50 text-teal-700",
    amber: "bg-amber-50 text-amber-700",
    emerald: "bg-emerald-50 text-emerald-700",
  };
  return (
    <div className="bg-white rounded-2xl border border-slate-200 p-4 flex items-center gap-3.5">
      <div className={`w-10 h-10 rounded-xl flex items-center justify-center ${tones[tone]}`}>
        <Icon className="w-5 h-5" />
      </div>
      <div>
        <div className="text-xs text-slate-500">{label}</div>
        <div className="text-xl font-extrabold text-slate-900">{value}</div>
      </div>
    </div>
  );
}

export function PatientsView({ patients, doctors, onAddPatient, onSelectPatient }) {
  const [query, setQuery] = useState("");
  const [showAdd, setShowAdd] = useState(false);
  const [form, setForm] = useState({ name: "", age: "30", gender: "Male", phone: "", allergies: "", primaryDoctorId: "" });

  const filtered = patients.filter(
    (p) =>
      p.name?.toLowerCase().includes(query.toLowerCase()) ||
      p.phone?.includes(query) ||
      p.uhid?.toLowerCase().includes(query.toLowerCase())
  );

  async function handleSave(e) {
    e.preventDefault();
    if (!form.name.trim() || !form.phone.trim()) return;
    const doc = doctors.find((d) => d.id === form.primaryDoctorId) || doctors[0];
    await onAddPatient({
      name: form.name.trim(),
      age: Number(form.age) || 30,
      gender: form.gender,
      phone: form.phone.trim(),
      allergies: form.allergies.split(",").map((s) => s.trim()).filter(Boolean),
      primaryDoctorId: doc?.id || "",
      primaryDoctorName: doc?.name || "",
    });
    setForm({ name: "", age: "30", gender: "Male", phone: "", allergies: "", primaryDoctorId: "" });
    setShowAdd(false);
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-3" />
          <input
            type="text"
            placeholder="Search by Name, UHID, or Phone..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            className="w-full pl-9 pr-3 py-2 rounded-xl border border-slate-200 bg-white text-sm"
          />
        </div>
        <button
          onClick={() => setShowAdd(!showAdd)}
          className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer"
        >
          <Plus className="w-4 h-4" /> New Patient
        </button>
      </div>

      {showAdd && (
        <form onSubmit={handleSave} className="bg-white rounded-2xl border border-slate-200 p-4 grid sm:grid-cols-3 gap-3">
          <input required placeholder="Full Name *" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
          <input required placeholder="Phone (+91...) *" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
          <div className="flex gap-2">
            <input type="number" placeholder="Age" value={form.age} onChange={(e) => setForm({ ...form, age: e.target.value })} className="w-20 px-3 py-2 rounded-xl border border-slate-200 text-sm" />
            <select value={form.gender} onChange={(e) => setForm({ ...form, gender: e.target.value })} className="flex-1 px-3 py-2 rounded-xl border border-slate-200 text-sm">
              <option>Male</option><option>Female</option><option>Other</option>
            </select>
          </div>
          <input placeholder="Allergies (comma separated)" value={form.allergies} onChange={(e) => setForm({ ...form, allergies: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm sm:col-span-2" />
          <button type="submit" className="px-4 py-2 rounded-xl bg-teal-600 text-white text-xs font-bold cursor-pointer">Save Patient</button>
        </form>
      )}

      <div className="bg-white rounded-2xl border border-slate-200 overflow-hidden">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 text-slate-500 uppercase">
            <tr>
              <th className="p-3">UHID</th><th className="p-3">Patient</th><th className="p-3">Phone</th><th className="p-3">Allergies</th><th className="p-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {filtered.map((p) => (
              <tr key={p.id} className="hover:bg-slate-50">
                <td className="p-3 font-mono text-teal-700 font-semibold">{p.uhid}</td>
                <td className="p-3 font-semibold text-slate-900">{p.name} <span className="text-slate-400 font-normal">({p.age}/{p.gender?.[0]})</span></td>
                <td className="p-3 text-slate-600">{p.phone}</td>
                <td className="p-3 text-rose-600">{Array.isArray(p.allergies) && p.allergies.length ? p.allergies.join(", ") : "—"}</td>
                <td className="p-3 text-right space-x-2">
                  <button onClick={() => onSelectPatient(p)} className="px-2.5 py-1 rounded-lg bg-slate-900 text-white font-semibold cursor-pointer">Select</button>
                  <a href={buildWhatsAppLink(p.phone, `Namaste ${p.name} ji`)} target="_blank" rel="noreferrer" className="inline-flex items-center px-2.5 py-1 rounded-lg bg-emerald-50 text-emerald-700 font-semibold">WA</a>
                </td>
              </tr>
            ))}
            {!filtered.length && <tr><td colSpan={5} className="p-6 text-center text-slate-400">No patients found.</td></tr>}
          </tbody>
        </table>
      </div>
    </div>
  );
}

const OPD_SLOTS = [
  "09:00 AM", "09:30 AM", "10:00 AM", "10:30 AM", "11:00 AM", "11:30 AM",
  "12:00 PM", "12:30 PM", "01:00 PM", "01:30 PM", "04:00 PM", "04:30 PM",
  "05:00 PM", "05:30 PM", "06:00 PM", "06:30 PM", "07:00 PM", "07:30 PM",
  "08:00 PM", "08:30 PM", "Walk-In Now",
];

export function QueueView({ appointments, patients, doctors, onCreateAppointment, onUpdateStatus, onConsultPatient, onQuickBill }) {
  const [patientId, setPatientId] = useState("");
  const [doctorId, setDoctorId] = useState("");
  const [dateInput, setDateInput] = useState(() => new Date().toISOString().slice(0, 10));
  const [timeSlot, setTimeSlot] = useState("10:30 AM");
  const [customTime, setCustomTime] = useState("");
  const [bookingSource, setBookingSource] = useState("PHONE_CALL");

  async function handleBook(e) {
    e.preventDefault();
    const pat = patients.find((p) => p.id === patientId) || patients[0];
    if (!pat) return;
    const doc = doctors.find((d) => d.id === doctorId) || doctors[0];
    const [yyyy, mm, dd] = dateInput.split("-");
    const formattedDate = dd && mm && yyyy ? `${dd}/${mm}/${yyyy}` : new Date().toLocaleDateString("en-GB");
    const chosenSlot = customTime.trim() || (timeSlot === "Walk-In Now"
      ? new Date().toLocaleTimeString("en-IN", { hour: "2-digit", minute: "2-digit", hour12: true }).toUpperCase()
      : timeSlot);
    await onCreateAppointment(pat, doc, chosenSlot, formattedDate, bookingSource);
    setCustomTime("");
  }

  return (
    <div className="space-y-4">
      <form onSubmit={handleBook} className="bg-white rounded-2xl border border-slate-200 p-4 grid sm:grid-cols-2 lg:grid-cols-6 gap-3 items-center">
        <select value={patientId} onChange={(e) => setPatientId(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-sm">
          <option value="">Select Patient...</option>
          {patients.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.uhid})</option>)}
        </select>
        <select value={doctorId} onChange={(e) => setDoctorId(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-sm">
          <option value="">Primary / First Doctor</option>
          {doctors.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
        </select>
        <input type="date" value={dateInput} onChange={(e) => setDateInput(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
        <div className="flex gap-1.5">
          <select value={timeSlot} onChange={(e) => setTimeSlot(e.target.value)} className="flex-1 px-2.5 py-2 rounded-xl border border-slate-200 text-xs">
            {OPD_SLOTS.map((s) => <option key={s}>{s}</option>)}
          </select>
          <input placeholder="Custom" value={customTime} onChange={(e) => setCustomTime(e.target.value)} className="w-20 px-2 py-2 rounded-xl border border-slate-200 text-xs" />
        </div>
        <select value={bookingSource} onChange={(e) => setBookingSource(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold">
          <option value="PHONE_CALL">📞 Phone Call</option>
          <option value="WHATSAPP_MANUAL">💬 WhatsApp</option>
          <option value="WALK_IN">🚶 Walk-In</option>
          <option value="WEB_DESK">💻 Reception Desk</option>
        </select>
        <button type="submit" className="px-4 py-2.5 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">
          + Issue Token
        </button>
      </form>

      <div className="grid gap-3">
        {appointments.map((a) => (
          <div key={a.id} className="bg-white rounded-2xl border border-slate-200 p-4 flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="w-11 h-11 rounded-xl bg-slate-900 text-white font-extrabold text-sm flex items-center justify-center">
                {a.tokenNumber || "T-01"}
              </div>
              <div>
                <div className="font-bold text-sm text-slate-900">
                  {a.patientName} <span className="text-xs font-normal text-slate-400">({a.patientUhid})</span>
                  <span className="ml-2 px-2 py-0.5 rounded-full bg-slate-100 text-slate-700 text-[10px] font-semibold">
                    {a.bookingSource || "DESK"}
                  </span>
                </div>
                <div className="text-xs text-slate-500">{a.doctorName} • {a.date} at {a.timeSlot} • <span className="font-semibold text-teal-700">{a.status}</span></div>
              </div>
            </div>
            <div className="flex flex-wrap gap-2">
              {a.patientPhone && a.status !== "COMPLETED" && (
                <>
                  <a
                    href={buildWhatsAppLink(a.patientPhone, `Namaste ${a.patientName} ji, yeh reminder hai: kal (${a.date}) aapka appointment ${a.doctorName} ke saath ${a.timeSlot} par hai. Token: ${a.tokenNumber || "T-01"}.`)}
                    target="_blank"
                    rel="noreferrer"
                    className="px-2.5 py-1.5 rounded-lg bg-emerald-50 text-emerald-700 border border-emerald-200 text-[11px] font-bold"
                  >
                    1-Day WA
                  </a>
                  <a
                    href={buildWhatsAppLink(a.patientPhone, `Namaste ${a.patientName} ji, aaj (${a.date}) aapka appointment ${a.doctorName} ke saath ${a.timeSlot} par hai. Kripya samay par pahunchein. Token: ${a.tokenNumber || "T-01"}.`)}
                    target="_blank"
                    rel="noreferrer"
                    className="px-2.5 py-1.5 rounded-lg bg-teal-50 text-teal-800 border border-teal-200 text-[11px] font-bold"
                  >
                    Same-Day WA
                  </a>
                </>
              )}
              {onQuickBill && (
                <button
                  onClick={() => onQuickBill(a)}
                  className="px-3 py-1.5 rounded-lg bg-slate-100 text-slate-800 border border-slate-200 text-xs font-bold cursor-pointer"
                >
                  Bill / Fee
                </button>
              )}
              {onConsultPatient && (
                <button
                  onClick={() => onConsultPatient(a)}
                  className="px-3 py-1.5 rounded-lg bg-slate-900 text-white text-xs font-bold cursor-pointer"
                >
                  Consult / Rx
                </button>
              )}
              {a.status !== "CHECKED_IN" && a.status !== "COMPLETED" && (
                <button onClick={() => onUpdateStatus(a.id, "CHECKED_IN")} className="px-3 py-1.5 rounded-lg bg-amber-50 text-amber-800 text-xs font-bold cursor-pointer">Check-In</button>
              )}
              {a.status !== "IN_CONSULTATION" && a.status !== "COMPLETED" && (
                <button onClick={() => onUpdateStatus(a.id, "IN_CONSULTATION")} className="px-3 py-1.5 rounded-lg bg-sky-50 text-sky-800 text-xs font-bold cursor-pointer">In Cabin</button>
              )}
              {a.status !== "COMPLETED" && (
                <button onClick={() => onUpdateStatus(a.id, "COMPLETED")} className="px-3 py-1.5 rounded-lg bg-emerald-600 text-white text-xs font-bold inline-flex items-center gap-1 cursor-pointer">
                  <CheckCircle2 className="w-3.5 h-3.5" /> Complete
                </button>
              )}
            </div>
          </div>
        ))}
        {!appointments.length && <div className="bg-white rounded-2xl border border-slate-200 p-8 text-center text-xs text-slate-400">No appointments in queue yet.</div>}
      </div>
    </div>
  );
}

export function EmrAndRxView({ tenant, selectedPatient, doctors, prescriptions, onCreateRx, onUpdateRx, onDeleteRx }) {
  const [selectedDoctorId, setSelectedDoctorId] = useState("");
  const activeDoc =
    doctors.find((d) => d.id === selectedDoctorId) ||
    doctors[0] || {
      id: "doc_1",
      name: "Dr. Clinic Physician",
      qualification: "MBBS, MD",
      specialization: tenant.clinicProfile || "General Medicine",
      councilRegistrationNo: "REG-PENDING",
      opdTimings: "",
    };

  const [vitals, setVitals] = useState({ bp: "120/80", pulse: "76", temp: "98.6", weight: "" });
  const [complaints, setComplaints] = useState("");
  const [diagnosis, setDiagnosis] = useState("");
  const [meds, setMeds] = useState([
    { name: "Tab. Paracetamol 650mg", freq: "1-0-1 (Twice Daily)", timing: "After Food", duration: "3 Days" },
  ]);
  const [advice, setAdvice] = useState("Drink plenty of warm fluids and rest.");
  const [followUpDate, setFollowUpDate] = useState("");
  const [followUpSlot, setFollowUpSlot] = useState("10:30 AM");
  const [previewRxId, setPreviewRxId] = useState(null);
  const [editingRxId, setEditingRxId] = useState(null);

  function addMedRow() {
    setMeds([...meds, { name: "", freq: "1-0-1 (Twice Daily)", timing: "After Food", duration: "5 Days" }]);
  }

  function updateMedRow(idx, field, val) {
    setMeds(meds.map((m, i) => (i === idx ? { ...m, [field]: val } : m)));
  }

  function removeMedRow(idx) {
    setMeds(meds.filter((_, i) => i !== idx));
  }

  function startEditRx(rx) {
    if (!rx) return;
    let p = {};
    try { p = JSON.parse(rx.payloadJson || "{}"); } catch {}
    setEditingRxId(rx.id);
    setComplaints(p.complaints || "");
    setDiagnosis(rx.diagnosis || "");
    setAdvice(p.advice || "");
    setVitals(p.vitals || { bp: "120/80", pulse: "76", temp: "98.6", weight: "" });
    if (Array.isArray(p.medsList) && p.medsList.length) {
      setMeds(p.medsList);
    } else if (p.medsText) {
      setMeds(
        String(p.medsText).split("\n").filter(Boolean).map((line) => {
          const [name = "", freq = "1-0-1 (Twice Daily)", timing = "After Food", duration = "3 Days"] = line.split("|").map((s) => s.trim());
          return { name, freq, timing, duration };
        })
      );
    }
  }

  function cancelEditRx() {
    setEditingRxId(null);
    setDiagnosis("");
    setComplaints("");
  }

  async function handleSaveRx(e) {
    e.preventDefault();
    if (!diagnosis.trim()) return;
    const validMeds = meds.filter((m) => m.name.trim());
    const medsText = validMeds.map((m) => `${m.name} | ${m.freq} | ${m.timing} | ${m.duration}`).join("\n");
    if (editingRxId && onUpdateRx) {
      await onUpdateRx(editingRxId, {
        diagnosis: diagnosis.trim(),
        complaints: complaints.trim(),
        medsText,
        advice: advice.trim(),
        vitals,
        medsList: validMeds,
      });
      setEditingRxId(null);
    } else {
      if (!selectedPatient) return;
      await onCreateRx({
        patient: selectedPatient,
        doctor: activeDoc,
        diagnosis: diagnosis.trim(),
        complaints: complaints.trim(),
        medsText,
        advice: advice.trim(),
        vitals,
        medsList: validMeds,
        followUpDate,
        followUpSlot,
      });
    }
    setDiagnosis("");
    setComplaints("");
    setFollowUpDate("");
    setPreviewRxId(null);
  }

  const savedPreview = previewRxId ? prescriptions.find((r) => r.id === previewRxId) : prescriptions[0];
  let parsedPayload = {};
  if (savedPreview?.payloadJson) {
    try { parsedPayload = JSON.parse(savedPreview.payloadJson); } catch {}
  }

  // Live preview falls back to current draft if doctor is typing, or shows selected saved Rx
  const showDraft = Boolean(diagnosis.trim() || complaints.trim());
  const displayRxNumber = showDraft ? "DRAFT PREVIEW" : savedPreview?.rxNumber || "RX-NEW";
  const displayPatientName = showDraft ? selectedPatient?.name || "Select Patient" : savedPreview?.patientName || selectedPatient?.name || "Patient";
  const displayPatientUhid = showDraft ? selectedPatient?.uhid || "—" : savedPreview?.patientUhid || selectedPatient?.uhid || "—";
  const displayComplaints = showDraft ? complaints : parsedPayload.complaints || "";
  const displayDiagnosis = showDraft ? diagnosis : savedPreview?.diagnosis || "";
  const displayAdvice = showDraft ? advice : parsedPayload.advice || advice;
  const displayVitals = showDraft ? vitals : parsedPayload.vitals || vitals;
  const displayMeds = showDraft
    ? meds.filter((m) => m.name.trim())
    : Array.isArray(parsedPayload.medsList) && parsedPayload.medsList.length
    ? parsedPayload.medsList
    : String(parsedPayload.medsText || "")
        .split("\n")
        .filter(Boolean)
        .map((line) => {
          const [name = "", freq = "", timing = "", duration = ""] = line.split("|").map((s) => s.trim());
          return { name, freq, timing, duration };
        });

  return (
    <div className="grid xl:grid-cols-12 gap-5 items-start">
      <form onSubmit={handleSaveRx} className="xl:col-span-5 bg-white rounded-2xl border border-slate-200 p-5 space-y-4 no-print">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-extrabold text-slate-900">
            Doctor Consultation Form
          </h2>
          <span className="text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-teal-50 text-teal-800">
            {selectedPatient ? `${selectedPatient.name} (${selectedPatient.uhid})` : "Select a patient first"}
          </span>
        </div>

        <div>
          <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Consulting Doctor (Stamp Pad Header)</label>
          <select
            value={selectedDoctorId || activeDoc.id}
            onChange={(e) => setSelectedDoctorId(e.target.value)}
            className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50 text-xs font-bold text-slate-900"
          >
            {doctors.length ? (
              doctors.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.name} ({d.qualification || "MBBS"} • {d.councilRegistrationNo || "REG"})
                </option>
              ))
            ) : (
              <option value="doc_1">{activeDoc.name} (Add doctors in Setup & RBAC)</option>
            )}
          </select>
        </div>

        <div>
          <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">1. Patient Vitals</label>
          <div className="grid grid-cols-4 gap-2">
            <input placeholder="BP (120/80)" value={vitals.bp} onChange={(e) => setVitals({ ...vitals, bp: e.target.value })} className="px-2.5 py-2 rounded-xl border border-slate-200 text-xs" />
            <input placeholder="Pulse (/min)" value={vitals.pulse} onChange={(e) => setVitals({ ...vitals, pulse: e.target.value })} className="px-2.5 py-2 rounded-xl border border-slate-200 text-xs" />
            <input placeholder="Temp (°F)" value={vitals.temp} onChange={(e) => setVitals({ ...vitals, temp: e.target.value })} className="px-2.5 py-2 rounded-xl border border-slate-200 text-xs" />
            <input placeholder="Wt (kg)" value={vitals.weight} onChange={(e) => setVitals({ ...vitals, weight: e.target.value })} className="px-2.5 py-2 rounded-xl border border-slate-200 text-xs" />
          </div>
        </div>

        <div>
          <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">2. Chief Complaints & Findings</label>
          <textarea placeholder="e.g. Fever & sore throat since 2 days..." value={complaints} onChange={(e) => setComplaints(e.target.value)} rows={2} className="w-full p-2.5 rounded-xl border border-slate-200 text-xs" />
        </div>

        <div>
          <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">3. Working Diagnosis *</label>
          <input required placeholder="e.g. Acute Pharyngitis (J02.9)" value={diagnosis} onChange={(e) => setDiagnosis(e.target.value)} className="w-full p-2.5 rounded-xl border border-slate-200 text-xs font-semibold" />
        </div>

        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <label className="text-[11px] font-bold text-slate-500 uppercase">4. Medicines (℞)</label>
            <button type="button" onClick={addMedRow} className="text-xs font-bold text-teal-700 hover:underline cursor-pointer">+ Add Medicine</button>
          </div>
          {meds.map((m, idx) => (
            <div key={idx} className="p-2.5 rounded-xl bg-slate-50 border border-slate-200 space-y-2">
              <div className="flex gap-2">
                <input
                  placeholder="Medicine Name + Strength (e.g. Tab. Augmentin 625)"
                  value={m.name}
                  onChange={(e) => updateMedRow(idx, "name", e.target.value)}
                  className="flex-1 px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold"
                />
                {meds.length > 1 && (
                  <button type="button" onClick={() => removeMedRow(idx)} className="px-2 text-rose-600 font-bold text-xs cursor-pointer">×</button>
                )}
              </div>
              <div className="grid grid-cols-3 gap-1.5">
                <select value={m.freq} onChange={(e) => updateMedRow(idx, "freq", e.target.value)} className="px-2 py-1.5 rounded-lg border border-slate-200 bg-white text-[11px]">
                  <option>1-0-1 (Twice Daily)</option>
                  <option>1-1-1 (Thrice Daily)</option>
                  <option>1-0-0 (Morning)</option>
                  <option>0-0-1 (Night)</option>
                  <option>SOS (When Needed)</option>
                </select>
                <select value={m.timing} onChange={(e) => updateMedRow(idx, "timing", e.target.value)} className="px-2 py-1.5 rounded-lg border border-slate-200 bg-white text-[11px]">
                  <option>After Food</option>
                  <option>Before Food</option>
                  <option>Empty Stomach</option>
                  <option>At Bedtime</option>
                </select>
                <select value={m.duration} onChange={(e) => updateMedRow(idx, "duration", e.target.value)} className="px-2 py-1.5 rounded-lg border border-slate-200 bg-white text-[11px]">
                  <option>3 Days</option>
                  <option>5 Days</option>
                  <option>7 Days</option>
                  <option>10 Days</option>
                  <option>15 Days</option>
                  <option>1 Month</option>
                </select>
              </div>
            </div>
          ))}
        </div>

        <div className="grid sm:grid-cols-2 gap-2">
          <div>
            <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">5. Next Follow-up Date (Auto Queue)</label>
            <input type="date" value={followUpDate} onChange={(e) => setFollowUpDate(e.target.value)} className="w-full p-2.5 rounded-xl border border-slate-200 text-xs" />
          </div>
          <div>
            <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Follow-up Time</label>
            <select value={followUpSlot} onChange={(e) => setFollowUpSlot(e.target.value)} className="w-full p-2.5 rounded-xl border border-slate-200 text-xs">
              {OPD_SLOTS.slice(0, -1).map((s) => <option key={s}>{s}</option>)}
            </select>
          </div>
        </div>

        <div>
          <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">6. Advice & Instructions</label>
          <input placeholder="Follow-up instructions" value={advice} onChange={(e) => setAdvice(e.target.value)} className="w-full p-2.5 rounded-xl border border-slate-200 text-xs" />
        </div>

        <div className="flex gap-2">
          {editingRxId && (
            <button type="button" onClick={cancelEditRx} className="px-4 py-2.5 rounded-xl border border-slate-200 text-xs font-bold text-slate-700 cursor-pointer">
              Cancel Edit
            </button>
          )}
          <button type="submit" disabled={!editingRxId && !selectedPatient} className="flex-1 py-2.5 rounded-xl bg-slate-900 text-white text-xs font-bold disabled:opacity-40 cursor-pointer">
            {editingRxId ? "Update Prescription" : "Sign & Save Prescription"}
          </button>
        </div>
      </form>

      <div className="xl:col-span-7 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2 no-print">
          <div className="flex items-center gap-2">
            <span className="text-xs font-bold text-slate-700">Saved Rx:</span>
            <select
              value={previewRxId || savedPreview?.id || ""}
              onChange={(e) => setPreviewRxId(e.target.value)}
              className="px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs"
            >
              {prescriptions.map((r) => (
                <option key={r.id} value={r.id}>{r.rxNumber} — {r.patientName}</option>
              ))}
              {!prescriptions.length && <option value="">Live Draft</option>}
            </select>
            {savedPreview && (
              <>
                <button type="button" onClick={() => startEditRx(savedPreview)} className="px-2.5 py-1.5 rounded-lg bg-amber-50 text-amber-800 border border-amber-200 text-xs font-bold cursor-pointer">
                  Edit
                </button>
                <button
                  type="button"
                  onClick={() => {
                    if (window.confirm(`Delete prescription ${savedPreview.rxNumber}?`)) {
                      onDeleteRx?.(savedPreview.id);
                      setPreviewRxId(null);
                    }
                  }}
                  className="px-2.5 py-1.5 rounded-lg bg-rose-50 text-rose-700 border border-rose-200 text-xs font-bold cursor-pointer"
                >
                  Delete
                </button>
              </>
            )}
          </div>
          <div className="flex gap-2">
            <button onClick={() => window.print()} className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">
              <Printer className="w-3.5 h-3.5" /> Print A4 Letterhead
            </button>
            <a
              href={buildWhatsAppLink(
                selectedPatient?.phone || "",
                `*${tenant.name}* (${displayRxNumber})\nPatient: ${displayPatientName}\nDiagnosis: ${displayDiagnosis}\n\n*Rx:*\n${displayMeds.map((m, i) => `${i + 1}. ${m.name} — ${m.freq}, ${m.timing} (${m.duration})`).join("\n")}\n\nAdvice: ${displayAdvice}`
              )}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-emerald-600 text-white text-xs font-bold"
            >
              <MessageCircle className="w-3.5 h-3.5" /> WhatsApp (₹0)
            </a>
          </div>
        </div>

        {/* Authentic Indian Doctor Stamp Pad / A4 Letterhead Prescription Sheet */}
        <div className="bg-white rounded-2xl border-2 border-slate-800 overflow-hidden shadow-sm">
          {/* Letterhead Header */}
          <div className="bg-slate-900 text-white px-6 py-5 flex flex-wrap justify-between items-start gap-4 border-b-4 border-teal-500">
            <div>
              <div className="text-xl font-extrabold tracking-tight uppercase">{tenant.name}</div>
              <div className="text-xs text-slate-300 mt-0.5">{tenant.tagline || "Compassionate, Modern & Patient-First Healthcare"}</div>
              <div className="text-[11px] text-slate-400 mt-1">
                {[tenant.city, tenant.phone].filter(Boolean).join(" • ")}
              </div>
            </div>
            <div className="text-right">
              <div className="text-sm font-extrabold text-teal-300">{savedPreview?.doctorName || activeDoc.name}</div>
              <div className="text-[11px] text-slate-200">{activeDoc.qualification || "MBBS, MD"} • {activeDoc.specialization || "Physician"}</div>
              {activeDoc.opdTimings && <div className="text-[10px] text-slate-300 mt-0.5">OPD: {activeDoc.opdTimings}</div>}
              <div className="inline-block mt-1 px-2 py-0.5 rounded bg-white/10 text-[10px] font-mono text-slate-200">
                Reg. No: {savedPreview?.doctorCouncilRegNo || activeDoc.councilRegistrationNo || "REG-001"}
              </div>
            </div>
          </div>

          <div className="p-6 space-y-5">
            {/* Patient & Vitals Strip */}
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 p-3 rounded-xl bg-slate-50 border border-slate-200 text-xs">
              <div><span className="text-slate-400 block text-[10px] uppercase">Patient</span><span className="font-bold text-slate-900">{displayPatientName}</span></div>
              <div><span className="text-slate-400 block text-[10px] uppercase">UHID</span><span className="font-mono font-bold text-teal-700">{displayPatientUhid}</span></div>
              <div><span className="text-slate-400 block text-[10px] uppercase">Rx No. / Date & Time</span><span className="font-semibold text-slate-800">{displayRxNumber} • {new Date().toLocaleString("en-IN", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: true })}</span></div>
              <div>
                <span className="text-slate-400 block text-[10px] uppercase">Vitals</span>
                <span className="font-semibold text-slate-800">
                  {[displayVitals?.bp && `BP ${displayVitals.bp}`, displayVitals?.pulse && `P ${displayVitals.pulse}`, displayVitals?.temp && `T ${displayVitals.temp}°F`].filter(Boolean).join(" | ") || "—"}
                </span>
              </div>
            </div>

            {/* Clinical Findings & Diagnosis */}
            <div className="grid sm:grid-cols-2 gap-4 text-xs border-b border-slate-200 pb-4">
              <div>
                <div className="text-[10px] font-bold uppercase text-slate-400">Chief Complaints / Findings</div>
                <div className="text-slate-800 mt-1">{displayComplaints || "—"}</div>
              </div>
              <div>
                <div className="text-[10px] font-bold uppercase text-slate-400">Diagnosis</div>
                <div className="font-bold text-slate-900 mt-1">{displayDiagnosis || "—"}</div>
              </div>
            </div>

            {/* Structured Rx Table */}
            <div>
              <div className="text-base font-extrabold text-slate-900 mb-2">℞ Prescribed Medications</div>
              <table className="w-full text-left text-xs border border-slate-200 rounded-lg overflow-hidden">
                <thead className="bg-slate-100 text-slate-600 uppercase text-[10px]">
                  <tr>
                    <th className="p-2.5 w-8">#</th>
                    <th className="p-2.5">Medicine</th>
                    <th className="p-2.5">Dosage / Frequency</th>
                    <th className="p-2.5">Meal Timing</th>
                    <th className="p-2.5">Duration</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  {displayMeds.map((m, i) => (
                    <tr key={i}>
                      <td className="p-2.5 font-bold text-slate-500">{i + 1}</td>
                      <td className="p-2.5 font-bold text-slate-900">{m.name}</td>
                      <td className="p-2.5 text-slate-800">{m.freq}</td>
                      <td className="p-2.5 text-slate-700">{m.timing}</td>
                      <td className="p-2.5 font-semibold text-slate-900">{m.duration}</td>
                    </tr>
                  ))}
                  {!displayMeds.length && (
                    <tr><td colSpan={5} className="p-4 text-center text-slate-400">Add medicines on the left form to preview ℞ table.</td></tr>
                  )}
                </tbody>
              </table>
            </div>

            {/* Advice & Doctor Stamp Box */}
            <div className="pt-4 border-t border-slate-200 flex flex-wrap justify-between items-end gap-4">
              <div className="text-xs max-w-md">
                <div className="text-[10px] font-bold uppercase text-slate-400">Advice & Follow-up</div>
                <div className="text-slate-800 mt-1">{displayAdvice || "—"}</div>
              </div>
              <div className="border-2 border-dashed border-slate-300 rounded-xl px-5 py-3 text-center min-w-[190px]">
                <div className="text-xs font-extrabold text-slate-900">{savedPreview?.doctorName || activeDoc.name}</div>
                <div className="text-[10px] text-slate-500">Reg: {savedPreview?.doctorCouncilRegNo || activeDoc.councilRegistrationNo || "REG-001"}</div>
                <div className="text-[9px] font-bold uppercase tracking-wider text-teal-700 mt-1">Digitally Signed • Clinic Stamp</div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export function BillingView({ tenant, patients, doctors = [], invoices, selectedPatient, onCreateInvoice, onUpdateInvoice, onDeleteInvoice, onMarkPaid }) {
  const [patientId, setPatientId] = useState(selectedPatient?.id || "");
  const [doctorId, setDoctorId] = useState("");
  const [items, setItems] = useState([
    { description: "OPD Consultation Fee", qty: 1, rate: Number(tenant.defaultConsultationFee || 500) },
  ]);
  const [discount, setDiscount] = useState("0");
  const [gstPercent, setGstPercent] = useState("0");
  const [paymentMode, setPaymentMode] = useState("UPI");
  const [markPaidNow, setMarkPaidNow] = useState(true);
  const [previewInvId, setPreviewInvId] = useState(null);
  const [editingInvId, setEditingInvId] = useState(null);

  const subTotal = items.reduce((s, it) => s + (Number(it.qty) || 1) * (Number(it.rate) || 0), 0);
  const discountNum = Math.max(0, Number(discount) || 0);
  const taxable = Math.max(0, subTotal - discountNum);
  const gstAmount = (taxable * (Number(gstPercent) || 0)) / 100;
  const netTotal = Math.round(taxable + gstAmount);

  function startEditInvoice(inv) {
    let p = {};
    try { p = JSON.parse(inv.payloadJson || "{}"); } catch {}
    setEditingInvId(inv.id);
    setPreviewInvId(inv.id);
    setPatientId(inv.patientId || "");
    if (Array.isArray(p.items) && p.items.length) setItems(p.items);
    setDiscount(String(p.discountAmount ?? 0));
    setGstPercent(String(p.gstPercent ?? 0));
    setPaymentMode(p.paymentMode || "UPI");
    setMarkPaidNow(Boolean(inv.paid));
  }

  function cancelEditInvoice() {
    setEditingInvId(null);
    setItems([{ description: "OPD Consultation Fee", qty: 1, rate: Number(tenant.defaultConsultationFee || 500) }]);
    setDiscount("0");
    setGstPercent("0");
  }

  async function handleCreate(e) {
    e.preventDefault();
    const docObj = doctors.find((d) => d.id === doctorId) || doctors[0];
    if (editingInvId && onUpdateInvoice) {
      await onUpdateInvoice(editingInvId, {
        doctor: docObj,
        items: items.filter((i) => i.description.trim()),
        subTotal,
        discountAmount: discountNum,
        gstPercent: Number(gstPercent) || 0,
        gstAmount,
        netTotal,
        paymentMode,
        paidNow: markPaidNow,
      });
      setEditingInvId(null);
    } else {
      const pat = patients.find((p) => p.id === patientId) || patients[0];
      if (!pat) return;
      await onCreateInvoice({
        patient: pat,
        doctor: docObj,
        items: items.filter((i) => i.description.trim()),
        subTotal,
        discountAmount: discountNum,
        gstPercent: Number(gstPercent) || 0,
        gstAmount,
        netTotal,
        paymentMode,
        paidNow: markPaidNow,
      });
      setPreviewInvId(null);
    }
  }

  const savedInv = previewInvId ? invoices.find((i) => i.id === previewInvId) : invoices[0];
  let savedPayload = {};
  if (savedInv?.payloadJson) {
    try { savedPayload = JSON.parse(savedInv.payloadJson); } catch {}
  }

  const displayInv = savedInv || {
    invoiceNumber: "INV-PREVIEW",
    patientName: patients.find((p) => p.id === patientId)?.name || "Patient",
    patientUhid: patients.find((p) => p.id === patientId)?.uhid || "—",
    netTotal,
    amountPaid: markPaidNow ? netTotal : 0,
    paid: markPaidNow,
  };
  const displayItems = Array.isArray(savedPayload.items) && savedPayload.items.length ? savedPayload.items : items;
  const displayDateTime = savedPayload.billedAt || new Date().toLocaleString("en-IN", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", hour12: true });
  const balanceDue = Math.max(0, (displayInv.netTotal || 0) - (displayInv.amountPaid || 0));

  return (
    <div className="grid xl:grid-cols-12 gap-5 items-start">
      <div className="xl:col-span-6 space-y-4 no-print">
        <form onSubmit={handleCreate} className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
          <h2 className="text-sm font-extrabold text-slate-900">Create Itemized Clinic Bill / Receipt</h2>
          <div className="grid sm:grid-cols-2 gap-2.5">
            <select value={patientId} onChange={(e) => setPatientId(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-xs">
              <option value="">Select Patient...</option>
              {patients.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.uhid})</option>)}
            </select>
            <select value={doctorId} onChange={(e) => setDoctorId(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-xs">
              <option value="">Primary / Consulting Doctor</option>
              {doctors.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
            </select>
          </div>

          <div className="space-y-2">
            <div className="flex justify-between items-center">
              <span className="text-[11px] font-bold uppercase text-slate-500">Bill Charges</span>
              <button
                type="button"
                onClick={() => setItems([...items, { description: "", qty: 1, rate: 0 }])}
                className="text-xs font-bold text-teal-700 hover:underline cursor-pointer"
              >
                + Add Item
              </button>
            </div>
            {items.map((it, idx) => (
              <div key={idx} className="flex gap-2 items-center">
                <input
                  placeholder="Service / Procedure / Medicine"
                  value={it.description}
                  onChange={(e) => setItems(items.map((x, i) => (i === idx ? { ...x, description: e.target.value } : x)))}
                  className="flex-1 px-2.5 py-2 rounded-lg border border-slate-200 text-xs"
                />
                <input
                  type="number"
                  min="1"
                  value={it.qty}
                  onChange={(e) => setItems(items.map((x, i) => (i === idx ? { ...x, qty: e.target.value } : x)))}
                  className="w-14 px-2 py-2 rounded-lg border border-slate-200 text-xs text-center"
                  placeholder="Qty"
                />
                <input
                  type="number"
                  value={it.rate}
                  onChange={(e) => setItems(items.map((x, i) => (i === idx ? { ...x, rate: e.target.value } : x)))}
                  className="w-24 px-2 py-2 rounded-lg border border-slate-200 text-xs"
                  placeholder="Rate ₹"
                />
                {items.length > 1 && (
                  <button type="button" onClick={() => setItems(items.filter((_, i) => i !== idx))} className="text-rose-600 font-bold text-xs px-1 cursor-pointer">×</button>
                )}
              </div>
            ))}
          </div>

          <div className="grid grid-cols-3 gap-2">
            <div>
              <label className="text-[10px] font-bold text-slate-500 uppercase">Discount (₹)</label>
              <input type="number" value={discount} onChange={(e) => setDiscount(e.target.value)} className="w-full px-2.5 py-2 rounded-xl border border-slate-200 text-xs" />
            </div>
            <div>
              <label className="text-[10px] font-bold text-slate-500 uppercase">GST %</label>
              <select value={gstPercent} onChange={(e) => setGstPercent(e.target.value)} className="w-full px-2 py-2 rounded-xl border border-slate-200 text-xs">
                <option value="0">0% (Medical Exempt)</option>
                <option value="5">5% GST</option>
                <option value="12">12% GST</option>
                <option value="18">18% GST</option>
              </select>
            </div>
            <div>
              <label className="text-[10px] font-bold text-slate-500 uppercase">Payment Mode</label>
              <select value={paymentMode} onChange={(e) => setPaymentMode(e.target.value)} className="w-full px-2 py-2 rounded-xl border border-slate-200 text-xs">
                <option value="UPI">UPI / QR</option>
                <option value="CASH">Cash</option>
                <option value="CARD">Card</option>
              </select>
            </div>
          </div>

          <label className="flex items-center gap-2 text-xs font-semibold text-slate-700 cursor-pointer">
            <input type="checkbox" checked={markPaidNow} onChange={(e) => setMarkPaidNow(e.target.checked)} className="accent-teal-600" />
            Payment Received Now (Mark Paid — ₹{netTotal})
          </label>

          <div className="flex gap-2">
            {editingInvId && (
              <button type="button" onClick={cancelEditInvoice} className="px-4 py-2.5 rounded-xl border border-slate-200 text-xs font-bold text-slate-700 cursor-pointer">
                Cancel Edit
              </button>
            )}
            <button type="submit" className="flex-1 py-2.5 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">
              {editingInvId ? `Update Invoice (₹${netTotal})` : `Generate Invoice & Receipt (₹${netTotal})`}
            </button>
          </div>
        </form>

        <div className="bg-white rounded-2xl border border-slate-200 overflow-hidden">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-slate-500 uppercase">
              <tr><th className="p-3">Invoice</th><th className="p-3">Patient</th><th className="p-3">Total</th><th className="p-3 text-right">Actions</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {invoices.map((inv) => (
                <tr key={inv.id} onClick={() => setPreviewInvId(inv.id)} className="hover:bg-slate-50 cursor-pointer">
                  <td className="p-3 font-mono font-semibold text-teal-700">{inv.invoiceNumber}</td>
                  <td className="p-3">{inv.patientName}</td>
                  <td className="p-3 font-bold">₹{Math.round(inv.netTotal || 0)}</td>
                  <td className="p-3 text-right space-x-1.5">
                    {inv.paid ? (
                      <span className="px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 font-bold text-[10px]">PAID</span>
                    ) : (
                      <button type="button" onClick={(e) => { e.stopPropagation(); onMarkPaid(inv); }} className="px-2 py-1 rounded-lg bg-teal-600 text-white font-bold text-[10px] cursor-pointer">Pay</button>
                    )}
                    <button type="button" onClick={(e) => { e.stopPropagation(); startEditInvoice(inv); }} className="px-2 py-1 rounded-lg bg-amber-50 text-amber-800 border border-amber-200 font-bold text-[10px] cursor-pointer">Edit</button>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        if (window.confirm(`Delete invoice ${inv.invoiceNumber}?`)) {
                          onDeleteInvoice?.(inv.id);
                          if (previewInvId === inv.id) setPreviewInvId(null);
                        }
                      }}
                      className="px-2 py-1 rounded-lg bg-rose-50 text-rose-700 border border-rose-200 font-bold text-[10px] cursor-pointer"
                    >
                      Del
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Printable Clinic Tax Invoice / Cash Receipt */}
      <div className="xl:col-span-6 space-y-3">
        <div className="flex justify-end gap-2 no-print">
          <button onClick={() => window.print()} className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">
            <Printer className="w-3.5 h-3.5" /> Print Bill / Receipt
          </button>
          <a
            href={buildWhatsAppLink(
              patients.find((p) => p.id === (savedInv?.patientId || patientId))?.phone || "",
              `*${tenant.name} — Bill Receipt*\nInvoice: ${displayInv.invoiceNumber}\nPatient: ${displayInv.patientName}\nDate: ${displayDateTime}\nTotal: ₹${Math.round(displayInv.netTotal || 0)} | Paid: ₹${Math.round(displayInv.amountPaid || 0)}\n${balanceDue > 0 ? `Balance Due: ₹${Math.round(balanceDue)}\nUPI: ${tenant.upiVpa || tenant.phone || ""}` : "Status: PAID IN FULL ✅"}`
            )}
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-emerald-600 text-white text-xs font-bold"
          >
            <MessageCircle className="w-3.5 h-3.5" /> Send Bill on WhatsApp (₹0)
          </a>
        </div>

        <div className="bg-white rounded-2xl border-2 border-slate-800 overflow-hidden">
          <div className="bg-slate-900 text-white px-6 py-4 flex justify-between items-start border-b-4 border-teal-500">
            <div>
              <div className="text-lg font-extrabold uppercase">{tenant.name}</div>
              <div className="text-[11px] text-slate-300">{[tenant.address, tenant.city, tenant.phone].filter(Boolean).join(" • ")}</div>
              {tenant.gstin && <div className="text-[10px] text-teal-300 font-mono mt-0.5">GSTIN: {tenant.gstin}</div>}
            </div>
            <div className="text-right">
              <div className="text-xs font-extrabold uppercase tracking-wider text-teal-300">TAX INVOICE / RECEIPT</div>
              <div className="text-xs font-mono mt-0.5">{displayInv.invoiceNumber}</div>
              <div className="text-[10px] text-slate-300">{displayDateTime}</div>
            </div>
          </div>

          <div className="p-6 space-y-4 text-xs">
            <div className="grid grid-cols-3 gap-3 p-3 rounded-xl bg-slate-50 border border-slate-200">
              <div><span className="text-[10px] uppercase text-slate-400 block">Billed To</span><span className="font-bold text-slate-900">{displayInv.patientName}</span></div>
              <div><span className="text-[10px] uppercase text-slate-400 block">UHID</span><span className="font-mono font-bold text-teal-700">{displayInv.patientUhid}</span></div>
              <div><span className="text-[10px] uppercase text-slate-400 block">Doctor / Mode</span><span className="font-semibold text-slate-800">{savedPayload.doctorName || doctors[0]?.name || "Clinic"} • {savedPayload.paymentMode || paymentMode}</span></div>
            </div>

            <table className="w-full text-left border border-slate-200">
              <thead className="bg-slate-100 text-slate-600 uppercase text-[10px]">
                <tr>
                  <th className="p-2">#</th>
                  <th className="p-2">Description</th>
                  <th className="p-2 text-center">Qty</th>
                  <th className="p-2 text-right">Rate</th>
                  <th className="p-2 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {displayItems.map((it, idx) => {
                  const amt = (Number(it.qty) || 1) * (Number(it.rate) || 0);
                  return (
                    <tr key={idx}>
                      <td className="p-2 text-slate-500">{idx + 1}</td>
                      <td className="p-2 font-semibold text-slate-900">{it.description}</td>
                      <td className="p-2 text-center">{it.qty}</td>
                      <td className="p-2 text-right">₹{Number(it.rate) || 0}</td>
                      <td className="p-2 text-right font-bold">₹{Math.round(amt)}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>

            <div className="flex justify-between items-end pt-3 border-t border-slate-200">
              <div className="text-[11px] text-slate-600 space-y-1">
                {tenant.upiVpa && <div>UPI Pay ID: <span className="font-mono font-bold text-slate-900">{tenant.upiVpa}</span></div>}
                <div>Status: <span className={`font-bold ${balanceDue > 0 ? "text-amber-700" : "text-emerald-700"}`}>{balanceDue > 0 ? `BALANCE DUE ₹${Math.round(balanceDue)}` : "PAID IN FULL ✅"}</span></div>
              </div>
              <div className="text-right space-y-1">
                {Number(savedPayload.discountAmount) > 0 && <div className="text-[11px] text-slate-500">Discount: -₹{savedPayload.discountAmount}</div>}
                {Number(savedPayload.gstAmount) > 0 && <div className="text-[11px] text-slate-500">GST ({savedPayload.gstPercent}%): ₹{Math.round(savedPayload.gstAmount)}</div>}
                <div className="text-base font-extrabold text-slate-900">Net Total: ₹{Math.round(displayInv.netTotal || 0)}</div>
                <div className="text-[10px] text-slate-400 pt-2">Authorized Clinic Signatory</div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

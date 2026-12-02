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

export function QueueView({ appointments, patients, doctors, onCreateAppointment, onUpdateStatus }) {
  const [patientId, setPatientId] = useState("");
  const [doctorId, setDoctorId] = useState("");
  const [timeSlot, setTimeSlot] = useState("10:30 AM");

  async function handleBook(e) {
    e.preventDefault();
    const pat = patients.find((p) => p.id === patientId) || patients[0];
    if (!pat) return;
    const doc = doctors.find((d) => d.id === doctorId) || doctors[0];
    await onCreateAppointment(pat, doc, timeSlot);
  }

  return (
    <div className="space-y-4">
      <form onSubmit={handleBook} className="bg-white rounded-2xl border border-slate-200 p-4 flex flex-wrap gap-3 items-center">
        <select value={patientId} onChange={(e) => setPatientId(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-sm flex-1 min-w-[180px]">
          <option value="">Select Patient...</option>
          {patients.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.uhid})</option>)}
        </select>
        <select value={doctorId} onChange={(e) => setDoctorId(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-sm min-w-[160px]">
          <option value="">Primary / First Doctor</option>
          {doctors.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
        </select>
        <select value={timeSlot} onChange={(e) => setTimeSlot(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-sm">
          {["10:00 AM", "10:30 AM", "11:00 AM", "11:30 AM", "12:00 PM", "05:00 PM", "05:30 PM"].map((s) => (
            <option key={s}>{s}</option>
          ))}
        </select>
        <button type="submit" className="px-4 py-2 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">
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
                <div className="font-bold text-sm text-slate-900">{a.patientName} <span className="text-xs font-normal text-slate-400">({a.patientUhid})</span></div>
                <div className="text-xs text-slate-500">{a.doctorName} • {a.date} at {a.timeSlot} • <span className="font-semibold text-teal-700">{a.status}</span></div>
              </div>
            </div>
            <div className="flex gap-2">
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

export function EmrAndRxView({ tenant, selectedPatient, doctors, prescriptions, onCreateRx }) {
  const [diagnosis, setDiagnosis] = useState("");
  const [complaints, setComplaints] = useState("");
  const [medsText, setMedsText] = useState("Tab. Paracetamol 650mg | 1-0-1 | After Food | 3 Days");
  const [advice, setAdvice] = useState("Drink plenty of warm fluids and rest.");

  async function handleSaveRx(e) {
    e.preventDefault();
    if (!selectedPatient || !diagnosis.trim()) return;
    const doc = doctors[0] || { id: "doc_1", name: "Clinic Doctor", councilRegistrationNo: "REG-001" };
    await onCreateRx({
      patient: selectedPatient,
      doctor: doc,
      diagnosis: diagnosis.trim(),
      complaints: complaints.trim(),
      medsText: medsText.trim(),
      advice: advice.trim(),
    });
    setDiagnosis("");
    setComplaints("");
  }

  return (
    <div className="grid lg:grid-cols-2 gap-5">
      <form onSubmit={handleSaveRx} className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3 no-print">
        <h2 className="text-sm font-bold text-slate-900">
          Consultation EMR {selectedPatient ? `— ${selectedPatient.name} (${selectedPatient.uhid})` : "(Select a patient first)"}
        </h2>
        <textarea placeholder="Chief Complaints & Clinical Findings" value={complaints} onChange={(e) => setComplaints(e.target.value)} rows={2} className="w-full p-3 rounded-xl border border-slate-200 text-sm" />
        <input required placeholder="Working Diagnosis & ICD-10 *" value={diagnosis} onChange={(e) => setDiagnosis(e.target.value)} className="w-full p-3 rounded-xl border border-slate-200 text-sm" />
        <textarea placeholder="Medications (one per line: Name | Freq | Timing | Days)" value={medsText} onChange={(e) => setMedsText(e.target.value)} rows={3} className="w-full p-3 rounded-xl border border-slate-200 text-xs font-mono" />
        <input placeholder="Follow-up Advice" value={advice} onChange={(e) => setAdvice(e.target.value)} className="w-full p-3 rounded-xl border border-slate-200 text-sm" />
        <button type="submit" disabled={!selectedPatient} className="w-full py-2.5 rounded-xl bg-slate-900 text-white text-xs font-bold disabled:opacity-40 cursor-pointer">
          Sign & Save Prescription (Immutable)
        </button>
      </form>

      <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
        <div className="flex items-center justify-between no-print">
          <h2 className="text-sm font-bold text-slate-900">Recent Prescriptions</h2>
          <button onClick={() => window.print()} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-semibold cursor-pointer">
            <Printer className="w-3.5 h-3.5" /> Print A4
          </button>
        </div>
        <div className="space-y-2.5">
          {prescriptions.slice(0, 6).map((rx) => (
            <div key={rx.id} className="p-3.5 rounded-xl border border-slate-200 bg-slate-50 space-y-1">
              <div className="flex justify-between text-xs font-bold text-slate-900">
                <span>{rx.rxNumber} • {rx.patientName}</span>
                <span className="text-teal-700">{rx.doctorName}</span>
              </div>
              <div className="text-xs text-slate-700">Dx: {rx.diagnosis}</div>
              <div className="pt-1 flex gap-2 no-print">
                <a
                  href={buildWhatsAppLink(selectedPatient?.phone || "", `*${tenant.name}* Rx (${rx.rxNumber})\nPatient: ${rx.patientName}\nDiagnosis: ${rx.diagnosis}`)}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-emerald-600 text-white text-[11px] font-semibold"
                >
                  <MessageCircle className="w-3 h-3" /> Send via WhatsApp (₹0)
                </a>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

export function BillingView({ tenant, patients, invoices, onCreateInvoice, onMarkPaid }) {
  const [patientId, setPatientId] = useState("");
  const [amount, setAmount] = useState(String(tenant.defaultConsultationFee || 500));

  async function handleCreate(e) {
    e.preventDefault();
    const pat = patients.find((p) => p.id === patientId) || patients[0];
    if (!pat) return;
    await onCreateInvoice(pat, Number(amount) || 500);
  }

  return (
    <div className="space-y-4">
      <form onSubmit={handleCreate} className="bg-white rounded-2xl border border-slate-200 p-4 flex flex-wrap gap-3 items-center">
        <select value={patientId} onChange={(e) => setPatientId(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 text-sm flex-1 min-w-[180px]">
          <option value="">Select Patient...</option>
          {patients.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.uhid})</option>)}
        </select>
        <input type="number" value={amount} onChange={(e) => setAmount(e.target.value)} className="w-32 px-3 py-2 rounded-xl border border-slate-200 text-sm" placeholder="Amount ₹" />
        <button type="submit" className="px-4 py-2 rounded-xl bg-slate-900 text-white text-xs font-bold cursor-pointer">+ Generate Bill</button>
      </form>

      <div className="bg-white rounded-2xl border border-slate-200 overflow-hidden">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 text-slate-500 uppercase">
            <tr><th className="p-3">Invoice</th><th className="p-3">Patient</th><th className="p-3">Total</th><th className="p-3">Paid</th><th className="p-3 text-right">Action</th></tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {invoices.map((inv) => (
              <tr key={inv.id}>
                <td className="p-3 font-mono font-semibold">{inv.invoiceNumber}</td>
                <td className="p-3">{inv.patientName}</td>
                <td className="p-3 font-bold">₹{Math.round(inv.netTotal || 0)}</td>
                <td className="p-3">₹{Math.round(inv.amountPaid || 0)}</td>
                <td className="p-3 text-right">
                  {inv.paid ? (
                    <span className="px-2.5 py-1 rounded-full bg-emerald-50 text-emerald-700 font-bold">PAID</span>
                  ) : (
                    <button onClick={() => onMarkPaid(inv)} className="px-3 py-1 rounded-lg bg-teal-600 text-white font-bold cursor-pointer">Mark Paid</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

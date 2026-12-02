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

export function WhatsAppView({ requests }) {
  return (
    <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
      <h2 className="text-sm font-bold text-slate-900">WhatsApp Self-Service Requests</h2>
      <p className="text-xs text-slate-500">
        Incoming BOOK / REPORT / BILL messages handled by your clinic&apos;s multi-tenant WhatsApp webhook.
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
  );
}

export function SettingsAndRbacView({
  tenant,
  doctors,
  staffList,
  joinRequests,
  onSaveTenant,
  onAddDoctor,
  onApproveJoin,
  onRejectJoin,
}) {
  const [form, setForm] = useState(tenant);
  const [docName, setDocName] = useState("");
  const [docSpec, setDocSpec] = useState("General Medicine");

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-4">
        <h2 className="text-sm font-bold text-slate-900">Clinic Profile & Custom Module Switches</h2>
        <div className="grid sm:grid-cols-3 gap-3">
          <input value={form.name || ""} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Clinic Name" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
          <input value={form.city || ""} onChange={(e) => setForm({ ...form, city: e.target.value })} placeholder="City" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
          <input value={form.upiVpa || ""} onChange={(e) => setForm({ ...form, upiVpa: e.target.value })} placeholder="UPI VPA" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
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
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2"><UserPlus className="w-4 h-4" /> Doctors Directory</h3>
          <div className="flex gap-2">
            <input placeholder="Dr. Name" value={docName} onChange={(e) => setDocName(e.target.value)} className="flex-1 px-3 py-2 rounded-xl border border-slate-200 text-xs" />
            <input placeholder="Specialty" value={docSpec} onChange={(e) => setDocSpec(e.target.value)} className="w-36 px-3 py-2 rounded-xl border border-slate-200 text-xs" />
            <button onClick={() => { if (docName.trim()) { onAddDoctor(docName.trim(), docSpec.trim()); setDocName(""); } }} className="px-3 py-2 rounded-xl bg-teal-600 text-white text-xs font-bold cursor-pointer">Add</button>
          </div>
          <div className="space-y-1.5">
            {doctors.map((d) => (
              <div key={d.id} className="p-2.5 rounded-xl bg-slate-50 text-xs flex justify-between">
                <span className="font-bold">{d.name}</span>
                <span className="text-slate-500">{d.specialization}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 space-y-3">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2"><ShieldCheck className="w-4 h-4 text-teal-600" /> Staff RBAC & Join Requests</h3>
          <div className="text-[11px] bg-slate-100 p-2.5 rounded-xl font-mono">
            Clinic Invite Code (Clinic ID): <span className="font-bold select-all">{tenant.id}</span>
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
    </div>
  );
}

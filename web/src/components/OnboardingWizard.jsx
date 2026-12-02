import { useState } from "react";
import { Sparkles, CheckCircle2 } from "lucide-react";

const SPECIALTIES = [
  { id: "GENERAL", label: "General / Family Physician", dental: false, pharmacy: true },
  { id: "DENTAL", label: "Dental & Implant Clinic", dental: true, pharmacy: false },
  { id: "MULTISPECIALTY", label: "Multi-Specialty Polyclinic", dental: true, pharmacy: true },
  { id: "PEDIATRICS", label: "Pediatrics & Child Care", dental: false, pharmacy: true },
  { id: "GYNAE", label: "OB-GYN & Maternity", dental: false, pharmacy: true },
  { id: "DERMA", label: "Dermatology & Skin", dental: false, pharmacy: true },
  { id: "ORTHO", label: "Orthopedics & Joint Care", dental: false, pharmacy: true },
];

export default function OnboardingWizard({ initialTenant, onComplete, onSkip }) {
  const [step, setStep] = useState(1);
  const [name, setName] = useState(initialTenant?.name === "My Clinic" ? "" : initialTenant?.name || "");
  const [city, setCity] = useState(initialTenant?.city || "");
  const [phone, setPhone] = useState(initialTenant?.phone || "");
  const [clinicProfile, setClinicProfile] = useState(initialTenant?.clinicProfile || "GENERAL");

  const [modules, setModules] = useState({
    queueModuleEnabled: initialTenant?.queueModuleEnabled ?? true,
    aiEmrModuleEnabled: initialTenant?.aiEmrModuleEnabled ?? true,
    dentalModuleEnabled: initialTenant?.dentalModuleEnabled ?? false,
    pharmacyModuleEnabled: initialTenant?.pharmacyModuleEnabled ?? true,
    billingModuleEnabled: initialTenant?.billingModuleEnabled ?? true,
    whatsappModuleEnabled: initialTenant?.whatsappModuleEnabled ?? true,
  });

  const [soloPractice, setSoloPractice] = useState(initialTenant?.soloPractice ?? false);
  const [defaultConsultationFee, setDefaultConsultationFee] = useState(
    String(initialTenant?.defaultConsultationFee ?? 500)
  );
  const [upiVpa, setUpiVpa] = useState(initialTenant?.upiVpa || "");

  function selectSpecialty(spec) {
    setClinicProfile(spec.id);
    setModules((prev) => ({
      ...prev,
      dentalModuleEnabled: spec.dental,
      pharmacyModuleEnabled: spec.pharmacy,
    }));
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-900 via-sky-950 to-slate-900 flex items-center justify-center p-4">
      <div className="max-w-xl w-full bg-white rounded-3xl shadow-2xl p-7 space-y-5">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-full bg-teal-100 text-teal-800 flex items-center justify-center">
              <Sparkles className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-lg font-extrabold text-slate-900">60-Second Clinic Setup</h1>
              <p className="text-xs text-slate-500">Step {step} of 3 • Customise only what you need</p>
            </div>
          </div>
          <button onClick={onSkip} className="text-xs text-slate-400 hover:text-slate-700 cursor-pointer">
            Skip
          </button>
        </div>

        <div className="w-full bg-slate-100 h-2 rounded-full overflow-hidden">
          <div className="bg-teal-600 h-full transition-all" style={{ width: `${(step / 3) * 100}%` }} />
        </div>

        {step === 1 && (
          <div className="space-y-3">
            <h2 className="text-sm font-bold text-slate-800">1. Clinic Identity & Specialty</h2>
            <input
              type="text"
              placeholder="Clinic / Hospital Name *"
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            />
            <div className="grid grid-cols-2 gap-3">
              <input
                type="text"
                placeholder="City"
                value={city}
                onChange={(e) => setCity(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
              <input
                type="text"
                placeholder="Clinic Phone"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 pt-1">
              {SPECIALTIES.map((spec) => {
                const active = clinicProfile === spec.id;
                return (
                  <button
                    key={spec.id}
                    type="button"
                    onClick={() => selectSpecialty(spec)}
                    className={`flex items-center justify-between px-3 py-2.5 rounded-xl border text-left text-xs font-semibold transition cursor-pointer ${
                      active
                        ? "border-slate-900 bg-slate-900 text-white"
                        : "border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100"
                    }`}
                  >
                    <span>{spec.label}</span>
                    {active && <CheckCircle2 className="w-4 h-4 text-teal-400 shrink-0" />}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {step === 2 && (
          <div className="space-y-2.5">
            <h2 className="text-sm font-bold text-slate-800">2. Pick Only What You Need</h2>
            <p className="text-xs text-slate-500">
              Disabled modules stay completely hidden so your team sees a clean, clutter-free workspace.
            </p>
            {[
              ["queueModuleEnabled", "OPD Queue & Tokens", "Walk-in tokens, waiting board & slot booking"],
              ["aiEmrModuleEnabled", "Doctor EMR & Rx Print", "Clinical notes, diagnosis, A4 Rx print & wa.me"],
              ["dentalModuleEnabled", "Dental 32-FDI Odontogram", "Interactive tooth chart & dental procedures"],
              ["pharmacyModuleEnabled", "In-House Pharmacy & Stock", "Medicine stock, batch & expiry alerts"],
              ["billingModuleEnabled", "Billing, GST & UPI", "Cash/UPI invoices, payment ledger & CSV export"],
              ["whatsappModuleEnabled", "WhatsApp Self-Service & Recalls", "Direct wa.me links & Meta Cloud Bot"],
            ].map(([key, title, desc]) => (
              <label
                key={key}
                className="flex items-center justify-between p-3 rounded-xl bg-slate-50 border border-slate-200 cursor-pointer"
              >
                <div>
                  <div className="text-xs font-bold text-slate-800">{title}</div>
                  <div className="text-[11px] text-slate-500">{desc}</div>
                </div>
                <input
                  type="checkbox"
                  checked={modules[key]}
                  onChange={(e) => setModules({ ...modules, [key]: e.target.checked })}
                  className="w-4 h-4 accent-teal-600"
                />
              </label>
            ))}
          </div>
        )}

        {step === 3 && (
          <div className="space-y-3">
            <h2 className="text-sm font-bold text-slate-800">3. Team Mode & Consultation Fee</h2>
            <div className="grid grid-cols-2 gap-3">
              <button
                type="button"
                onClick={() => setSoloPractice(true)}
                className={`p-3.5 rounded-xl border text-left cursor-pointer ${
                  soloPractice ? "border-slate-900 bg-slate-900 text-white" : "border-slate-200 bg-slate-50"
                }`}
              >
                <div className="text-xs font-bold">Solo Doctor</div>
                <div className={`text-[11px] mt-1 ${soloPractice ? "text-slate-300" : "text-slate-500"}`}>
                  Minimal UI without staff role complexity
                </div>
              </button>
              <button
                type="button"
                onClick={() => setSoloPractice(false)}
                className={`p-3.5 rounded-xl border text-left cursor-pointer ${
                  !soloPractice ? "border-slate-900 bg-slate-900 text-white" : "border-slate-200 bg-slate-50"
                }`}
              >
                <div className="text-xs font-bold">Clinic Team</div>
                <div className={`text-[11px] mt-1 ${!soloPractice ? "text-slate-300" : "text-slate-500"}`}>
                  Multi-doctor, reception, billing & pharmacy roles
                </div>
              </button>
            </div>
            <input
              type="number"
              placeholder="Default Consultation Fee (₹)"
              value={defaultConsultationFee}
              onChange={(e) => setDefaultConsultationFee(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            />
            <input
              type="text"
              placeholder="Clinic UPI ID (Optional, e.g. myclinic@okicici)"
              value={upiVpa}
              onChange={(e) => setUpiVpa(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            />
          </div>
        )}

        <div className="flex gap-3 pt-2">
          {step > 1 && (
            <button
              type="button"
              onClick={() => setStep(step - 1)}
              className="px-4 py-2.5 rounded-xl border border-slate-200 text-sm font-semibold text-slate-700 cursor-pointer"
            >
              Back
            </button>
          )}
          <button
            type="button"
            onClick={() => {
              if (step < 3) setStep(step + 1);
              else
                onComplete({
                  name: name.trim() || "My Clinic",
                  city: city.trim(),
                  phone: phone.trim(),
                  clinicProfile,
                  ...modules,
                  soloPractice,
                  defaultConsultationFee: Number(defaultConsultationFee) || 500,
                  upiVpa: upiVpa.trim(),
                  onboardingCompleted: true,
                });
            }}
            className="flex-1 py-2.5 px-4 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-sm font-bold cursor-pointer"
          >
            {step < 3 ? "Continue" : "Launch My Clinic"}
          </button>
        </div>
      </div>
    </div>
  );
}

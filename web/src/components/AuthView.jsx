import { useState } from "react";
import { ShieldCheck, Stethoscope, Sparkles, MessageCircle, Lock } from "lucide-react";
import { loginWithGoogle, loginWithEmail, signupWithEmail } from "../firebase";

export default function AuthView() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [isSignUp, setIsSignUp] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  async function handleGoogle() {
    setLoading(true);
    setError("");
    try {
      await loginWithGoogle();
    } catch (e) {
      setError(e.message || "Google Sign-In failed");
    } finally {
      setLoading(false);
    }
  }

  async function handleEmailSubmit(e) {
    e.preventDefault();
    if (!email.trim() || password.length < 6) {
      setError("Enter a valid email and password (min 6 characters).");
      return;
    }
    setLoading(true);
    setError("");
    try {
      if (isSignUp) {
        await signupWithEmail(email.trim(), password);
      } else {
        await loginWithEmail(email.trim(), password);
      }
    } catch (e2) {
      setError(e2.message || "Authentication failed");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-900 via-sky-950 to-teal-900 flex items-center justify-center p-4">
      <div className="max-w-4xl w-full bg-white rounded-3xl shadow-2xl overflow-hidden grid md:grid-cols-2">
        <div className="bg-slate-900 text-white p-8 flex flex-col justify-between">
          <div>
            <div className="inline-flex items-center gap-2 bg-teal-500/20 text-teal-300 px-3 py-1 rounded-full text-xs font-semibold mb-4">
              <Sparkles className="w-3.5 h-3.5" /> ₹0 Cloud SaaS • App + Web Synced
            </div>
            <h1 className="text-3xl font-extrabold tracking-tight">ClinicOS AI</h1>
            <p className="text-slate-300 text-sm mt-2">
              Modular Clinic Management for Solo Doctors, Dental Clinics, Polyclinics & Front Desk Teams.
            </p>
          </div>
          <div className="space-y-4 my-8 text-sm text-slate-200">
            <div className="flex items-start gap-3">
              <Stethoscope className="w-5 h-5 text-teal-400 shrink-0 mt-0.5" />
              <span>Customise modules: enable only Queue, EMR, Dental, Pharmacy, Billing or WhatsApp you need.</span>
            </div>
            <div className="flex items-start gap-3">
              <Lock className="w-5 h-5 text-teal-400 shrink-0 mt-0.5" />
              <span>Real Role-Based Access: Owner, Doctor, Receptionist, Accountant & Pharmacist views.</span>
            </div>
            <div className="flex items-start gap-3">
              <MessageCircle className="w-5 h-5 text-teal-400 shrink-0 mt-0.5" />
              <span>Zero-cost WhatsApp Rx/Bill sharing via wa.me + optional Meta Cloud API bot.</span>
            </div>
          </div>
          <p className="text-xs text-slate-400 flex items-center gap-1.5">
            <ShieldCheck className="w-4 h-4 text-emerald-400" /> Synced live with ClinicOS AI Android App
          </p>
        </div>

        <div className="p-8 flex flex-col justify-center">
          <h2 className="text-xl font-bold text-slate-900">Sign in to your Clinic</h2>
          <p className="text-xs text-slate-500 mt-1 mb-5">
            Use Google or your Staff Email/Password
          </p>

          {error && (
            <div className="mb-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs p-3">
              {error}
            </div>
          )}

          <button
            type="button"
            disabled={loading}
            onClick={handleGoogle}
            className="w-full py-3 px-4 rounded-xl bg-slate-900 hover:bg-slate-800 text-white font-semibold text-sm transition cursor-pointer disabled:opacity-60"
          >
            {loading ? "Connecting..." : "Continue with Google"}
          </button>

          <div className="flex items-center gap-3 my-5">
            <div className="h-px bg-slate-200 flex-1" />
            <span className="text-[11px] font-semibold text-slate-400 uppercase">or staff email</span>
            <div className="h-px bg-slate-200 flex-1" />
          </div>

          <form onSubmit={handleEmailSubmit} className="space-y-3">
            <input
              type="email"
              placeholder="Staff / Clinic Email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500"
            />
            <input
              type="password"
              placeholder="Password (min 6 chars)"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500"
            />
            <button
              type="submit"
              disabled={loading}
              className="w-full py-2.5 px-4 rounded-xl border border-slate-300 hover:bg-slate-50 text-slate-800 font-semibold text-sm transition cursor-pointer"
            >
              {isSignUp ? "Create Staff Account" : "Sign in with Email"}
            </button>
          </form>

          <button
            type="button"
            onClick={() => setIsSignUp(!isSignUp)}
            className="mt-3 text-xs text-teal-700 hover:underline font-medium text-center cursor-pointer"
          >
            {isSignUp ? "Already have an account? Sign in" : "New staff member? Create email login"}
          </button>
        </div>
      </div>
    </div>
  );
}

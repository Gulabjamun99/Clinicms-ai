import { initializeApp } from "firebase/app";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithEmailAndPassword,
  createUserWithEmailAndPassword,
  signOut,
} from "firebase/auth";
import { getFirestore } from "firebase/firestore";

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || "AIzaSyDgfpEnYy39YKx0vz5W72TJJHeeMKENYbk",
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || "gen-lang-client-0455464044.firebaseapp.com",
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || "gen-lang-client-0455464044",
  storageBucket: "gen-lang-client-0455464044.firebasestorage.app",
  messagingSenderId: "192412722556",
  appId: "1:192412722556:android:17a162f5c9cdb628d630f9",
};

const databaseId =
  import.meta.env.VITE_FIRESTORE_DATABASE_ID ||
  "ai-studio-android-clinicos-5578eb1e-a25a-472d-89e4-1832e770eca3";

export const app = initializeApp(firebaseConfig);
export const auth = getAuth(app);
export const db = getFirestore(app, databaseId);
export const googleProvider = new GoogleAuthProvider();

export const loginWithGoogle = () => signInWithPopup(auth, googleProvider);
export const loginWithEmail = (email, password) =>
  signInWithEmailAndPassword(auth, email, password);
export const signupWithEmail = (email, password) =>
  createUserWithEmailAndPassword(auth, email, password);
export const logoutUser = () => signOut(auth);

export function buildWhatsAppLink(phone, message) {
  const digits = String(phone || "").replace(/[^0-9]/g, "");
  const normalized = digits.length === 10 ? `91${digits}` : digits;
  return `https://wa.me/${normalized}?text=${encodeURIComponent(message)}`;
}

export function exportCsv(filename, rows) {
  if (!rows.length) return;
  const headers = Object.keys(rows[0]);
  const csv = [
    headers.join(","),
    ...rows.map((r) =>
      headers
        .map((h) => `"${String(r[h] ?? "").replace(/"/g, '""')}"`)
        .join(",")
    ),
  ].join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

import { initializeApp } from "firebase/app";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithEmailAndPassword,
  createUserWithEmailAndPassword,
  signOut,
} from "firebase/auth";
import {
  initializeFirestore,
  persistentLocalCache,
  persistentMultipleTabManager,
} from "firebase/firestore";

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || "AIzaSyBtKCiimBOBEdFP8PggIjsU_2zKDgwQS4E",
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || "clinicms-ai.firebaseapp.com",
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || "clinicms-ai",
  storageBucket: "clinicms-ai.firebasestorage.app",
  messagingSenderId: "1030845476234",
  appId: "1:1030845476234:web:363c5beca355532c41ac73",
};

const databaseId =
  import.meta.env.VITE_FIRESTORE_DATABASE_ID || "(default)";

export const app = initializeApp(firebaseConfig);
export const auth = getAuth(app);
export const db = initializeFirestore(
  app,
  {
    localCache: persistentLocalCache({
      tabManager: persistentMultipleTabManager(),
    }),
  },
  databaseId
);
export const googleProvider = new GoogleAuthProvider();

// Secondary Firebase app instance so Clinic Owner can create Staff Sub-IDs without getting signed out
const staffCreatorApp = initializeApp(firebaseConfig, "StaffCreator");
const staffCreatorAuth = getAuth(staffCreatorApp);

export async function createStaffSubAccount(email, password) {
  const cred = await createUserWithEmailAndPassword(staffCreatorAuth, email, password);
  const newUid = cred.user.uid;
  await signOut(staffCreatorAuth);
  return newUid;
}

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

export function downloadJsonBackup(filename, payload) {
  const blob = new Blob([JSON.stringify(payload, null, 2)], {
    type: "application/json;charset=utf-8;",
  });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

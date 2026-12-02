# ClinicOS AI — Web Portal (React + Vite + Tailwind + Firebase)

Desktop & mobile-responsive Web App synced in real time with the ClinicOS AI Android App via Cloud Firestore (`ai-studio-android-clinicos-5578eb1e-a25a-472d-89e4-1832e770eca3`).

## Run Locally (₹0)

```bash
cd web
npm install
npm run dev
```

## Deploy to GitHub + Vercel (₹0 Free Hosting)

1. Push this repository (including `web/`) to GitHub.
2. In [Vercel](https://vercel.com) (Free Hobby tier), click **Add New Project** → select your GitHub repo.
3. Set **Root Directory** to `web` (Build Command: `npm run build`, Output Directory: `dist`).
4. Add your deployed Vercel domain to **Firebase Console → Authentication → Settings → Authorized Domains** so Google Sign-In works on your live URL.

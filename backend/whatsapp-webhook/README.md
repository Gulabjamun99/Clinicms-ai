# ClinicOS AI Multi-Tenant WhatsApp Self-Service Webhook (SaaS)

Patients do **not** log into the mobile app — each clinic/doctor connects **their own** WhatsApp Business number inside the app (`WhatsApp -> Clinic WA Setup`).

This single Node.js webhook serves **all clinics / doctors** automatically:
1. When a patient messages a doctor's WhatsApp number (`BOOK`, `REPORT`, `BILL`), Meta sends `entry.metadata.phone_number_id` to this webhook.
2. The webhook looks up whichever clinic owns `whatsappPhoneNumberId` in Firestore (`clinics` collection).
3. It checks **that clinic's** doctors, slots, patients, lab reports, prescriptions, and bills, and sends the reply using **that clinic's own** Meta Cloud API token stored in `clinics/{clinicId}/integrations/whatsapp`.

**As the software vendor/seller, you do NOT need your own WhatsApp Business number or token in `.env`.**

## Required Platform Environment Variables (Deploy Webhook Once)

- `FIRESTORE_DATABASE_ID`: `ai-studio-android-clinicos-5578eb1e-a25a-472d-89e4-1832e770eca3`
- `WHATSAPP_WEBHOOK_VERIFY_TOKEN`: Any random string you set in your Meta App Webhook verification settings.

## Deploy to Cloud Run

```bash
gcloud run deploy clinicos-whatsapp-webhook \
  --source . \
  --region asia-southeast1 \
  --set-env-vars FIRESTORE_DATABASE_ID=ai-studio-android-clinicos-5578eb1e-a25a-472d-89e4-1832e770eca3,WHATSAPP_WEBHOOK_VERIFY_TOKEN=YOUR_PLATFORM_VERIFY_TOKEN
```

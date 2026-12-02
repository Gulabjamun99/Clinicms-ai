# ClinicOS AI — Architecture & Setup Guide

## 1. Overview

**ClinicOS AI** is a multi-specialty, multi-tenant Clinic Management SaaS platform consisting of:
1. **Android Application (`app/`)**: A Kotlin & Jetpack Compose mobile app for doctors, dentists, and clinic staff supporting patient management, OPD queue & appointments, SOAP consultation EMR with AI clinical assistance, prescriptions, dental odontograms, pharmacy inventory, billing/invoices, and clinic WhatsApp setup.
2. **WhatsApp Self-Service Webhook (`backend/whatsapp-webhook/`)**: A multi-tenant Node.js/Express backend service for Meta WhatsApp Cloud API that routes incoming patient messages (`BOOK`, `REPORT`, `BILL`) to the corresponding clinic in Cloud Firestore.
3. **Firebase Infrastructure**: Cloud Firestore (database ID: `ai-studio-android-clinicos-5578eb1e-a25a-472d-89e4-1832e770eca3`), Firebase Auth, Firebase App Check, Firebase AI Logic, and Firestore security rules with emulator tests.

---

## 2. Folder Structure

```text
Clinic Management System/
├── .env.example                      # Configuration notes (Firebase App Check & multi-tenant WhatsApp)
├── .gitignore
├── build.gradle.kts                  # Root Gradle plugin declarations
├── settings.gradle.kts               # Gradle repositories & module includes (:app)
├── gradle.properties                 # JVM, parallel build, KSP/Kotlin & google-services settings
├── firebase.json                     # Firestore rules & emulator config (127.0.0.1:8085)
├── firebase-blueprint.json           # Firestore data model / blueprint definition
├── firestore.rules                   # Multi-tenant Firestore security rules
├── firestore.test.js                 # Node.js Firestore rules unit tests
├── metadata.json                     # AI Studio app metadata
├── README.md                         # Quickstart instructions for Android Studio
│
├── gradle/
│   ├── libs.versions.toml            # Version catalog (AGP, Kotlin, Compose BOM, Room, Firebase BOM, etc.)
│   └── wrapper/
│       └── gradle-wrapper.properties # Gradle 9.3.1 wrapper configuration
│
├── app/                              # Android Application Module
│   ├── build.gradle.kts              # Android SDK, signingConfigs, Secrets plugin, dependencies
│   ├── google-services.json          # Firebase project config for Android
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # Permissions (INTERNET, ACCESS_NETWORK_STATE, RECORD_AUDIO), FileProvider
│       │   ├── res/                  # Drawables, mipmaps, XML configs (file_paths, backup_rules), values
│       │   └── java/com/example/
│       │       ├── MainActivity.kt               # Entry point, AppCheck init, Firebase Auth gate, ClinicApp shell
│       │       ├── ai/
│       │       │   └── ClinicalAIEngine.kt       # Structured clinical SOAP/ICD-10/Rx suggestions via Firebase AI
│       │       ├── data/
│       │       │   ├── local/
│       │       │   │   ├── ClinicDatabase.kt     # Room database (v5, 16 entities)
│       │       │   │   ├── Converters.kt         # Room type converters
│       │       │   │   ├── dao/ClinicDaos.kt     # Room DAOs
│       │       │   │   └── entities/ClinicEntities.kt # Room entity definitions
│       │       │   ├── models/
│       │       │   │   ├── ClinicModels.kt       # Domain models & enums
│       │       │   │   └── SpecialtyTemplates.kt # Specialty-specific clinical templates
│       │       │   ├── remote/
│       │       │   │   └── FirestoreClinicSync.kt # Cloud Firestore real-time & multi-tenant sync
│       │       │   └── repository/
│       │       │       └── ClinicRepository.kt   # Unified data access layer (Room + Firestore)
│       │       ├── ui/
│       │       │   ├── components/CommonComponents.kt # Shared Compose UI components (TopBar, Stepper, etc.)
│       │       │   ├── screens/                  # Feature screens (Auth, Dashboard, Queue, EMR, Dental, Rx, Billing, Pharmacy, DiseaseLibrary, WhatsApp, Settings, Patients)
│       │       │   ├── theme/                    # Material 3 Color, Theme, Typography
│       │       │   └── viewmodel/ClinicViewModel.kt # App state, session lifecycle, navigation state
│       │       └── util/
│       │           ├── AppCheckInit.kt           # Firebase App Check (Debug / reCAPTCHA)
│       │           ├── ClinicPrintService.kt     # PDF / print output helper
│       │           ├── DocSecurityService.kt     # Document security utilities
│       │           ├── FirestoreErrorHandler.kt  # Firestore error mapping
│       │           └── WhatsAppAdapter.kt        # In-app WhatsApp integration helpers
│       ├── test/java/com/example/                # Local JVM & Robolectric unit tests
│       └── androidTest/java/com/example/         # Instrumented Android tests
│
├── backend/
│   └── whatsapp-webhook/
│       ├── index.js                  # Express webhook (GET /webhook verification, POST /webhook router)
│       ├── package.json              # Node dependencies (express, firebase-admin)
│       └── README.md                 # Multi-tenant webhook & Cloud Run deployment guide
│
└── .aistudio/                        # AI Studio generated artifacts (e.g., user manual HTML/PDF)
```

---

## 3. Tech Stack

### Android App (`:app`)
- **Language & Build**: Kotlin `2.2.10`, Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, Java `11` target, KSP `2.3.5`
- **SDK Levels**: `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`
- **UI Framework**: Jetpack Compose (Compose BOM `2024.09.00`), Material 3, Material Icons Extended
- **Architecture & State**: MVVM (`ClinicViewModel`), Kotlin Coroutines, Lifecycle Runtime/ViewModel Compose (`2.8.7`)
- **Local Persistence**: AndroidX Room (`2.7.0`) with 16 entities (`ClinicDatabase` v5)
- **Networking & Serialization**: Retrofit (`2.12.0`), OkHttp (`4.10.0`) + Logging Interceptor, Moshi (`1.15.2` with KSP codegen)
- **Firebase & Auth**:
  - Firebase BOM `34.17.0` (`firebase-auth`, `firebase-firestore`, `firebase-ai`, `firebase-appcheck-recaptcha`, `firebase-appcheck-debug`)
  - AndroidX Credentials (`1.5.0`) + Google ID (`1.1.1`) for Sign-In
- **Configuration**: Google Maps Secrets Gradle Plugin (`2.0.1`) reading `.env` / `.env.example`, Google Services plugin (`4.5.0`)
- **Testing**: JUnit 4 (`4.13.2`), Robolectric (`4.16.1`), Kotlinx Coroutines Test (`1.10.2`), Compose UI Test (`junit4`), Espresso (`3.7.0`)

### Backend (`backend/whatsapp-webhook`)
- **Runtime**: Node.js
- **Framework**: Express (`^4.19.2`)
- **Database SDK**: Firebase Admin SDK (`^13.0.0`) connecting to Cloud Firestore
- **External API**: Meta WhatsApp Cloud API (`graph.facebook.com/v20.0`)

### Security & Rules Testing
- **Firestore Rules**: `firestore.rules`
- **Test Runner**: Node built-in `node:test` + `@firebase/rules-unit-testing` against Firebase Firestore Emulator (`127.0.0.1:8085`)

---

## 4. High-Level Architecture

- **Authentication & Multi-Tenancy**: `MainActivity` initializes Firebase App Check and observes `FirebaseAuth` state. Unauthenticated users see `AuthScreen`; authenticated users attach their UID/session to `ClinicViewModel` (`ClinicApp`).
- **Offline-First + Cloud Sync**: `ClinicRepository` coordinates local Room entities/DAOs (`ClinicDatabase`) with `FirestoreClinicSync` so clinic data (patients, appointments, prescriptions, invoices, lab reports, inventory, dental records, audit logs) stays persisted locally and synced per clinic tenant.
- **AI Assistance**: `ClinicalAIEngine` uses `firebase-ai` with a structured JSON `Schema` to generate SOAP notes, ICD-10 codes, recommended investigations, draft prescriptions, and follow-up advice.
- **WhatsApp Self-Service**: Each clinic configures its own WhatsApp Business Phone Number ID and Meta Cloud API token inside the app. The shared `backend/whatsapp-webhook/index.js` service identifies the clinic by `entry.metadata.phone_number_id`, queries that clinic's Firestore data, logs the request, and replies via Meta Graph API.

---

## 5. How to Run the App

### A. Android App (Android Studio / Local Machine)

1. **Prerequisites**:
   - Install [Android Studio](https://developer.android.com/studio) with Android SDK 36 and JDK 11+.
   - Ensure `app/google-services.json` is configured for your Firebase project (already present in `app/`).
2. **Open Project**:
   - Open Android Studio → **Open** → select `Clinic Management System` root folder and let Gradle sync.
3. **Environment & Signing**:
   - Copy `.env.example` to `.env` in the project root if needed (note: Firebase AI Logic uses App Check attestation; no `GEMINI_API_KEY` is required per `.env.example`, though `README.md` notes `.env` is read by the Secrets Gradle Plugin).
   - **Important (`debugConfig` keystore)**: `app/build.gradle.kts` configures `debug` builds with `signingConfig = signingConfigs.getByName("debugConfig")` pointing to `${rootDir}/debug.keystore`. If `debug.keystore` is not present in the project root, either remove that `signingConfig` line in `app/build.gradle.kts` (as noted in `README.md`) or provide a `debug.keystore` at the root before running locally.
4. **Build & Run**:
   - Select an Android Emulator or physical device (API 24+) and click **Run** in Android Studio, or run via Gradle:
     - Build debug APK: `gradle assembleDebug` (or `./gradlew assembleDebug` if wrapper script is present)
     - Run local unit tests: `gradle testDebugUnitTest`

### B. WhatsApp Webhook Backend (`backend/whatsapp-webhook`)

1. Navigate to the webhook directory and install dependencies:
   ```bash
   cd backend/whatsapp-webhook
   npm install
   ```
2. Set required environment variables:
   - `FIRESTORE_DATABASE_ID=ai-studio-android-clinicos-5578eb1e-a25a-472d-89e4-1832e770eca3`
   - `WHATSAPP_WEBHOOK_VERIFY_TOKEN=<your-meta-verify-token>`
   - `PORT=8080` (optional, defaults to `8080`)
   - Ensure Google Application Default Credentials (`GOOGLE_APPLICATION_CREDENTIALS`) are available for `firebase-admin`.
3. Start locally:
   ```bash
   npm start
   ```
   Or deploy to Google Cloud Run (from `backend/whatsapp-webhook/`):
   ```bash
   gcloud run deploy clinicos-whatsapp-webhook \
     --source . \
     --region asia-southeast1 \
     --set-env-vars FIRESTORE_DATABASE_ID=ai-studio-android-clinicos-5578eb1e-a25a-472d-89e4-1832e770eca3,WHATSAPP_WEBHOOK_VERIFY_TOKEN=YOUR_PLATFORM_VERIFY_TOKEN
   ```

### C. Firestore Security Rules Tests (Optional)

1. Start the Firebase Firestore emulator (configured in `firebase.json` on `127.0.0.1:8085`):
   ```bash
   firebase emulators:start --only firestore
   ```
2. Run `firestore.test.js` with `@firebase/rules-unit-testing` installed:
   ```bash
   node --test firestore.test.js
   ```

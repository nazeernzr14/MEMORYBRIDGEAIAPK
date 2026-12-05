# MemoryBridge AI

**Every Memory Matters. Every Moment Connected.**

MemoryBridge AI is a native Android healthcare companion designed for dementia and memory-care patients alongside their approved family caregivers. Built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Firebase**, it combines memory preservation, medication adherence, structured daily routines, cognitive brain exercises, voice assistance, emergency SOS safety, and privacy-first caregiver collaboration in an elderly-friendly interface.

---

## Key Features

### Authentication & Role-Based Care Spaces
- **Google Sign-In via Jetpack Credential Manager** integrated with Firebase Authentication.
- **Role-locked accounts** (`PATIENT` or `CAREGIVER`) stored in Cloud Firestore with automatic role-based routing.
- **Consent-first Caregiver Connections**: Patients invite caregivers or approve Care Code requests, control 12 granular permissions per caregiver, and can revoke access immediately.

### Memory Book & Important People
- Create, edit, delete, search, and filter chronological **Memories** across 9 life categories with compressed photo uploads to Firebase Storage.
- Maintain an **Important People** directory (relationships, portraits, notes, and sanitized one-tap dialer shortcuts).
- Real-time synchronization with approved caregivers respecting `canViewMemories`, `canAddMemories`, and `canEditMemories`.

### Medicine Management & Smart Reminders
- Full medicine profiles (name, dosage, instructions, photo, frequency, start/end dates, reminder times, and notes) organized into Morning, Afternoon, Evening, and Night schedules.
- Real Android `AlarmManager` scheduling (with `BOOT_COMPLETED` / time-change rescheduling), interactive notifications (**Taken**, **Snooze**, **Not Taken**), grace-period missed-dose tracking, medicine history logs, and optional caregiver alerts.

### Private Diary, Daily Routines, Mood Tracker & Calendar Events
- **Private Personal Diary** with strict `PRIVATE` vs `SHARED_WITH_CAREGIVER` privacy enforced in Cloud Firestore and Firebase Storage rules.
- **Daily Routines** with recurring Android reminders and completion logs.
- **Mood Tracker** with trend summaries and independent sharing controls.
- **Calendar & Events** for appointments, birthdays, and reminders.

### Cognitive Games & Brain Activities
- **10 playable brain games**: Memory Card Matching, Picture Recognition, Number Sequence, Word Association, Face & Name Matching, Daily Routine Ordering, Simple Math, Color & Shape Matching, Story Recall, and Quick Recall Quiz.
- Adjustable difficulty levels (`EASY`, `MEDIUM`, `CHALLENGING`), daily challenges, favourites, offline session queueing, and optional caregiver progress sharing.

### Voice Assistant, Emergency SOS & Caregiver Chat
- **MemoryBridge Assistant** using Android `SpeechRecognizer` (STT), `TextToSpeech` (TTS), typed fallback, local command routing, and optional **Firebase AI Logic (Gemini)** conversational support behind explicit patient consent.
- **Emergency SOS** with confirmation dialog, duplicate-alert cooldown, optional consent-based foreground GPS sharing, **Emergency Contacts**, **Safe Places**, and real-time **Patient-Caregiver Messaging**.

### Profile, Accessibility, Multi-Language & Data Control
- Role-aware profile editing with zero-permission Android Photo Picker uploads.
- **Live Accessibility Controls**: Small / Normal / Large / Extra Large text scaling, High Contrast Light & Dark color schemes, Reduced Motion, Simplified Interface, and Spoken Reminders.
- **Instant Multi-Language Support**: English (`en`), Kannada (`kn`), and Hindi (`hi`) without restarting the app.
- **Privacy Dashboard & Data Management**: 12 granular caregiver permissions, owner-only JSON data export via Android's document picker (`CreateDocument`), selective data deletion, and permanent account deletion gated by fresh Google Sign-In re-authentication.

---

## Technology Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI Framework | Jetpack Compose, Material Design 3, Adaptive Navigation (`NavigationBar` / `NavigationRail`) |
| Architecture | MVVM with `ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`, Repository pattern |
| Authentication | Firebase Authentication + Jetpack `CredentialManager` (`GoogleIdOption`) |
| Cloud Database | Cloud Firestore (named database, real-time `SnapshotListener` flows with query bounds & offline persistence) |
| Cloud Storage | Firebase Storage (client-side JPEG resizing/compression, strict Storage rules) |
| Generative AI | Firebase AI Logic (`Firebase.ai`, Gemini via App Check — no hardcoded API keys) |
| System & Hardware | `AlarmManager`, `BroadcastReceiver`, `SpeechRecognizer`, `TextToSpeech`, `FusedLocationProviderClient`, Android Photo Picker (`PickVisualMedia`), SAF (`CreateDocument`) |
| Image Loading | Coil Compose |
| Testing | JUnit 4, Robolectric, Firebase Firestore Emulator + Node.js rules test suite |

---

## Project Structure

```text
.
├── app/
│   ├── build.gradle.kts                  # App config (applicationId: com.memorybridge.ai, v1.0.0)
│   ├── google-services.json.example      # Safe template (copy to app/google-services.json locally)
│   ├── proguard-rules.pro                # Release ProGuard/R8 keep rules
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml       # Least-privilege permissions, allowBackup=false, receivers
│       │   ├── java/com/example/
│       │   │   ├── auth/                 # Google Sign-In, re-auth, account deletion helpers
│       │   │   ├── data/model/           # Firestore & domain models (Stages 1–8)
│       │   │   ├── data/repository/      # Firestore, Storage & offline queue repositories
│       │   │   ├── firebase/             # App Check initialization & Firestore error diagnostics
│       │   │   ├── navigation/           # Role-protected routes & guards
│       │   │   ├── notifications/        # Medicine, routine & event AlarmManager schedulers/receivers
│       │   │   ├── ui/                   # Compose screens, theme, adaptive scaffold & components
│       │   │   ├── utils/                # LocaleHelper, ValidationUtils, ForegroundLocationHelper
│       │   │   ├── viewmodel/            # Feature ViewModels
│       │   │   └── voice/                # SpeechRecognizer/TTS controller, command router, Gemini service
│       │   └── res/
│       │       ├── values/               # English strings & launcher/theme resources
│       │       ├── values-kn/            # Kannada localization
│       │       ├── values-hi/            # Hindi localization
│       │       └── xml/                  # Hardened backup & data extraction exclusion rules
│       └── test/java/com/example/        # Robolectric unit & security audit test suites (Stages 3–9)
├── docs/
│   ├── ARCHITECTURE_AND_SECURITY.md      # Full system architecture, schema & security model
│   └── TESTING_AND_RELEASE_REPORT.md     # Verified Stage 9 testing, audit & build readiness report
├── firebase-blueprint.json               # Firestore entities & collections blueprint
├── firestore.rules                       # Zero-trust Firestore security rules
├── firestore.test.js                     # Automated Firestore Emulator security test suite (21 tests)
└── storage.rules                         # Zero-trust Firebase Storage security rules
```

---

## Setup & Firebase Configuration

### Prerequisites
- Android Studio Ladybug or newer (JDK 17+ / Gradle 9.x)
- Android SDK Platform 36 (`minSdk = 24`, `targetSdk = 36`)
- A Firebase project with **Authentication (Google Sign-In)**, **Cloud Firestore**, **Firebase Storage**, **App Check**, and **Firebase AI Logic** enabled.

### 1. Configure Firebase Locally
1. Copy `app/google-services.json.example` to `app/google-services.json` and replace it with the real `google-services.json` downloaded from your Firebase Console for package `com.memorybridge.ai`.
2. Ensure `app/src/main/res/values/firebase_applet_config.xml` defines:
   - `default_web_client_id` (your Firebase Web OAuth Client ID for Credential Manager)
   - `firestore_database_id` (your Firestore database ID, or `(default)`)
   - `recaptcha_site_key` (for release App Check)
3. Register your debug and release **SHA-1 / SHA-256** fingerprints in Firebase Project Settings so Google Sign-In succeeds.
4. Deploy the security rules to your Firebase project:
   ```bash
   firebase deploy --only firestore:rules,storage
   ```
   *(If you use the `(default)` Firestore database instead of a named database, update the `/databases/<db-id>/documents/...` path inside `storage.rules` to match your database ID before deploying.)*

### 2. Build & Install (Debug)
```bash
gradle :app:assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

### 3. Build Signed Release APK & Play Store AAB
Release signing reads credentials strictly from environment variables (never committed to Git):
```bash
export KEYSTORE_PATH="/absolute/path/to/my-upload-key.jks"
export STORE_PASSWORD="your-keystore-password"
export KEY_PASSWORD="your-key-password"

# Build signed Release APK
gradle :app:assembleRelease

# Build signed Google Play App Bundle (AAB)
gradle :app:bundleRelease
```
Outputs:
- Release APK: `app/build/outputs/apk/release/app-release.apk`
- Release AAB: `app/build/outputs/bundle/release/app-release.aab`

### 4. Run Automated Tests
```bash
# Run Android JVM & Robolectric unit test suites (Stages 3–9)
gradle :app:testDebugUnitTest

# Run Firestore security rules tests against the local emulator
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

---

## Screenshots

Add device/emulator screenshots here prior to publishing on GitHub or Google Play:

| Screen | Description |
|---|---|
| `docs/screenshots/patient_home.png` | Patient Dashboard with quick access to SOS, Voice Assistant, Medicines, Daily Life & Memories |
| `docs/screenshots/memory_book.png` | Chronological Memory Book cards and Important People directory |
| `docs/screenshots/medicines.png` | Morning/Afternoon/Evening/Night Medicine Schedule & Adherence Tracking |
| `docs/screenshots/brain_games.png` | Brain Activities hub with 10 elderly-friendly cognitive games |
| `docs/screenshots/privacy_settings.png` | Privacy Dashboard, 12 granular caregiver permissions & English/Kannada/Hindi switcher |

---

## Documentation
- [Architecture, Database Schema & Security Model](docs/ARCHITECTURE_AND_SECURITY.md)
- [Stage 9 Final Testing & Release Readiness Report](docs/TESTING_AND_RELEASE_REPORT.md)

# MemoryBridge AI — Architecture, Database Schema & Security Documentation

## 1. Project Overview
MemoryBridge AI (`com.memorybridge.ai`) is a native Android memory-care application built in Kotlin and Jetpack Compose (Material Design 3). It serves two strictly separated account roles—**Patient** and **Caregiver**—synchronized in real time via Firebase Authentication, Cloud Firestore, Firebase Storage, and optional Firebase AI Logic (Gemini).

---

## 2. System Architecture

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    Jetpack Compose UI (Material 3)                      │
│  • AdaptiveDashboardScaffold (Compact NavigationBar / Expanded Rail)    │
│  • Live Theme (Light / Dark / High Contrast) & Density Font Scaling     │
│  • Live Runtime Localization (English / Kannada / Hindi via LocaleHelper)│
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ StateFlow / Events
┌───────────────────────────────▼─────────────────────────────────────────┐
│                      ViewModel Layer (MVVM)                             │
│  MemoryBridgeViewModel • MemoryBookViewModel • MedicineViewModel        │
│  DailyLifeViewModel • GamesViewModel • SafetySosViewModel               │
│  MessagingViewModel • VoiceAssistantViewModel • SettingsPrivacyViewModel│
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ Coroutines / Flow
┌───────────────────────────────▼─────────────────────────────────────────┐
│                  Repository & Platform Layer                            │
│  • Firestore Repositories (named DB, bounded queries, offline cache)    │
│  • FirebasePhotoStorageRepository (1600px JPEG compression, safe paths) │
│  • AlarmManager Schedulers & BroadcastReceivers (Medicines/Routines/Cal)│
│  • VoiceSpeechController (SpeechRecognizer + TTS) & Gemini Companion    │
│  • GoogleSignInHelper (CredentialManager Sign-In & Re-authentication)   │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ Zero-Trust Rules + App Check
┌───────────────────────────────▼─────────────────────────────────────────┐
│                         Firebase Backend                                │
│  Firebase Auth • Cloud Firestore (Named DB) • Storage • AI Logic (Gemini)│
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Main Application Modules

| Module | Key Files | Responsibility |
|---|---|---|
| **Authentication & Session** | `auth/GoogleSignInHelper.kt`, `navigation/MemoryBridgeRoutes.kt`, `ui/screens/AuthScreens.kt` | Google Sign-In via Credential Manager, email verification check, role onboarding, re-authentication for deletion, role-guarded routing |
| **Memory Book & Family** | `data/repository/MemoryBookRepository.kt`, `ui/screens/MemoryBookScreens.kt`, `ui/screens/ImportantPeopleScreens.kt` | Chronological life memories, multi-photo uploads, Important People directory, sanitized dialer |
| **Medicine Management** | `data/repository/MedicineRepository.kt`, `notifications/MedicineAlarmScheduler.kt`, `notifications/MedicineReceivers.kt`, `ui/screens/Medicine*Screens.kt` | Medicine schedules, exact/inexact Android alarms, Taken/Not Taken/Snooze notifications, missed-dose checks, caregiver alerts |
| **Daily Life & Diary** | `data/repository/DailyLifeRepository.kt`, `notifications/DailyLife*.kt`, `ui/screens/DiaryScreens.kt`, `ui/screens/RoutineMoodEventScreens.kt` | Private/Shared diary entries, daily routines & alarms, mood tracker, calendar events |
| **Cognitive Games** | `data/model/CognitiveGameModels.kt`, `data/repository/GamesRepository.kt`, `ui/screens/CognitiveGames*.kt` | 10 playable brain games, daily challenge, favourites, offline queue, optional caregiver sharing |
| **Voice, SOS & Chat** | `voice/VoiceSpeechController.kt`, `voice/VoiceCommandRouter.kt`, `voice/GeminiAssistantService.kt`, `data/repository/SafetyRepository.kt`, `data/repository/MessagingRepository.kt` | STT/TTS voice assistant, optional Gemini companion, confirmed SOS alerts, Emergency Contacts, Safe Places, real-time caregiver chat |
| **Profile, Settings & Privacy** | `data/repository/SettingsPrivacyRepository.kt`, `viewmodel/SettingsPrivacyViewModel.kt`, `ui/screens/ProfileSettingsScreens.kt`, `ui/screens/PrivacyPermissionsScreens.kt`, `ui/screens/DataManagementDeletionScreens.kt` | Profile editing, live theme/a11y/language controls, 12 granular caregiver permissions, owner-only JSON export, selective & full account deletion |

---

## 4. Cloud Firestore Database Structure

All collections are documented in `firebase-blueprint.json` and protected by `firestore.rules`:

- `users/{uid}` — Account profile (`uid`, `fullName`, `email`, `role` [immutable], `careCode`, optional contact/personal fields).
- `careSpaces/{patientUid}` — Patient Care Space metadata and owner reference.
- `careCodes/{code}` — Lookup table mapping a patient's Care Code to `patientUid` for caregiver connection requests.
- `caregiverInvitations/{invitationId}` — Patient-sent invitations to caregivers.
- `caregiverConnections/{patientUid_caregiverUid}` — Consent state (`PENDING`, `ACCEPTED`, `REJECTED`, `REVOKED`), `patientConsent`, and 12 granular permission booleans (`canViewMemories`, `canAddMemories`, `canEditMemories`, `canViewSharedDiary`, `canViewMedicineSchedules`, `canManageMedicineSchedules`, `canViewMedicineHistory`, `canViewRoutines`, `canViewMoodRecords`, `canViewGameProgress`, `canReceiveEmergencyAlerts`, `canViewSosLocation`).
- `memories/{memoryId}` & `familyMembers/{personId}` — Memory Book entries and Important People.
- `medicines/{medicineId}`, `medicineLogs/{logId}`, `reminderSettings/{patientUid}`, `notifications/{notificationId}` — Medicine schedules, adherence logs, and caregiver alerts.
- `diaryEntries/{entryId}`, `routines/{routineId}`, `routineLogs/{logId}`, `moodRecords/{moodId}`, `events/{eventId}` — Stage 5 daily life records with per-entry privacy (`PRIVATE` vs `SHARED_WITH_CAREGIVER`).
- `gameSessions/{sessionId}`, `gamePreferences/{patientUid}` — Cognitive game scores and sharing preferences.
- `emergencyContacts/{contactId}`, `safePlaces/{placeId}`, `safetyPreferences/{patientUid}`, `sosEvents/{sosId}` — Stage 7 safety data.
- `conversations/{patientUid_caregiverUid}`, `messages/{messageId}` — Real-time patient-caregiver messaging.
- `userSettings/{uid}`, `privacySettings/{patientUid}`, `dataExportRequests/{requestId}`, `dataDeletionRequests/{requestId}` — Stage 8 preferences, global privacy switches, and owner-only audit logs.

---

## 5. Authentication & Patient-Caregiver Consent Workflow

1. **Authentication**: Users authenticate via Google Sign-In (`CredentialManager`) backed by Firebase Auth. Anonymous sign-in is disabled and prohibited.
2. **Role Setup**: First-time users confirm their name and choose `PATIENT` or `CAREGIVER`. Once saved, `role` is immutable in both the UI and `firestore.rules`.
3. **Caregiver Connection**:
   - **Patient-initiated**: Patient sends an invitation; caregiver accepts, creating an `ACCEPTED` connection with `patientConsent = true`.
   - **Caregiver-initiated**: Caregiver enters the Patient's Care Code, creating a `PENDING` connection (`patientConsent = false`). No patient data is readable until the patient explicitly approves.
4. **Least-Privilege & Revocation**: Approvals default to least-privilege read access (sensitive edit, shared diary, mood, game progress, and SOS location permissions start disabled). Patients can toggle any of the 12 permissions or revoke the connection at any time—Firestore and Storage rules immediately deny further access.

---

## 6. Privacy & Security Safeguards
- **Zero-Trust Database & Storage**: Both `firestore.rules` and `storage.rules` default-deny all paths (`allow read, write: if false`).
- **Private Diary Isolation**: Caregivers can never read `PRIVATE` diary entries or their Storage photos, and cannot alter entry privacy.
- **No Hardcoded Secrets**: Gemini features use Firebase AI Logic with App Check (zero API keys in source code).
- **Backup Protection**: `android:allowBackup="false"` and explicit XML exclusion rules prevent local caches from leaking into unencrypted backups.
- **Safe Media & Export**: Uses Android Photo Picker (`PickVisualMedia`) and Storage Access Framework (`CreateDocument`) with zero broad storage permissions.
- **Owner-Only Export & Verified Deletion**: JSON exports filter strictly by authenticated `ownerUid`. Full account deletion requires fresh Google Sign-In re-authentication and exact `"DELETE"` confirmation, and reports failure if any required cleanup step fails.

---

## 7. Known Limitations
- **Email/Password & Forgot Password**: This cloud Firebase backend provisions Google Sign-In via Credential Manager rather than Email/Password login. Supporting password-based registration/reset requires enabling the Email/Password provider in the Firebase Console and adding an email/password auth flow if desired.
- **Firebase Storage Bucket Activation**: Uploading photos requires Firebase Storage to be activated on the target Firebase project and `storage.rules` deployed via `firebase deploy --only storage`.
- **Signed Release Artifacts**: Generating a Play-ready signed Release APK/AAB requires supplying a private upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) outside Git.
- **Background Push Notifications**: Medicine, routine, and event reminders run locally via `AlarmManager`; cross-device caregiver SOS/chat alerts currently sync in real time via Firestore listeners when the app is active (adding Firebase Cloud Messaging server triggers would enable background push notifications when the caregiver app is closed).

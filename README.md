# Med Z — Personal Healthcare & Vitals Companion (Android)

Med Z is a native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase Auth (Google Sign-In)**, **Cloud Firestore**, and **Firebase AI Logic (Gemini)**.

---

## Architecture & Single Source of Truth

All five primary tabs (**Home**, **Ask Med Z**, **Health**, **Records**, **Profile**) and sub-flows (**Pulse Timer**, **Scan Rx**, **Medications**, **Discovery**) read from one per-user reactive `HealthStore`, eliminating cross-screen drift and ensuring every vital, timestamp, and clinical status badge matches identically across screens.

```
┌──────────────────────────────────────────────────────────────────────┐
│                        Cloud Firestore (UID-scoped)                  │
│   users/{uid} • healthMetrics • prescriptions • appointments •       │
│   records • chatMessages                                             │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ (1) One-time SampleDataMigration purge
                                │ (2) Real-time Snapshot Listeners
                                ▼
┌──────────────────────────────────────────────────────────────────────┐
│                  HealthStore (Single Source of Truth)                │
│  SharedHealthState: latestHeartRateMetric, latestBpMetric,           │
│  latestGlucoseMetric, latestSleepMetric, latestStepsMetric,          │
│  latestWeightMetric, latestWaterMetric, metricsInRange(7/30),        │
│  toExportJson()                                                      │
└───────┬─────────────┬─────────────┬─────────────┬────────────┬───────┘
        │             │             │             │            │
        ▼             ▼             ▼             ▼            ▼
   HomeScreen    HealthScreen  RecordsScreen  Ask Med Z   ProfileScreen
   (Hero stage,  (7D/30D HR,   (Unified HR/   (Opt-in     (Units, PIN,
   alerts, Rx)   HRV>=3, units) R-R, search,   context,    FLAG_SECURE,
                 VitalsValidator undo delete,  emergency   JSON export,
                 & streak)      cal sync)      red flags)  delete acct)
```

---

## Key Production Safeguards

1. **Zero Prefilled / Fake Data + Automatic Purge Migration**
   - `SampleDataMigration.purgeLegacySampleDataOnce` automatically removes any previously seeded sample Firestore records (`(Sample Record)`, `St. Jude Diagnostic Laboratories`, `Dr. Robert Vance`, etc.) on existing accounts while preserving all real user records.
   - HRV and comparative trend insights strictly require **at least 3 real heart-rate readings** (`ClinicalReferenceConfig.MIN_HR_READINGS_FOR_INSIGHTS = 3`).
   - Empty tiles always display `—` and `No data` / `No data yet`—never `Logged` or `Normal`.
   - `ClinicalAndHardeningUnitTest.sourceCodeGuard_containsNoBannedDemoOrSampleStrings` fails the test suite if demo/placeholder strings reappear in app source.

2. **Centralized Clinical Logic & Plausibility Validation**
   - `ClinicalReferenceConfig` defines AHA/ADA/WHO reference ranges for Heart Rate (age-adjusted), Blood Pressure, Fasting/Post-Meal Glucose, SpO2, Body Temperature, and BMI.
   - `VitalsValidator` rejects impossible or incomplete entries (e.g., systolic ≤ diastolic, out-of-bounds HR/glucose/weight) across both metric (`kg`, `mg/dL`, `°C`) and imperial (`lb`, `mmol/L`, `°F`) unit systems.
   - `EcgRecordingScreen` clearly discloses **"Manual tap counter • Not a medical diagnosis or real ECG"** and renders a flat baseline until real pulse taps are captured.

3. **Safety, Privacy & Play Policy Compliance**
   - **Ask Med Z**: `EmergencyDetector` scans every message for red-flag emergency symptoms and displays an immediate 1-tap `911` dialer banner (`Intent.ACTION_DIAL`). Real vitals/allergies are **never** sent to AI unless the user explicitly opts in.
   - **Scan Rx & Medication Management**: AI-parsed prescriptions open in an **editable human-verification form** before saving and run `AllergyConflictChecker` against the user's recorded allergies. Active prescriptions support daily **Taken / Skipped** tracking with computed adherence %.
   - **Security & Account Control**: Optional 4-digit salted SHA-256 PIN lock (`AppLockOverlay`), screenshot protection (`FLAG_SECURE`), portable JSON health export, and double-confirmed **Delete Account & All Data**.
   - **Zero Dangerous Permissions**: Uses Android Photo Picker (`PickVisualMedia`), `Intent.ACTION_DIAL`, `CalendarContract.Events.CONTENT_URI`, and `Intent.ACTION_SEND`.

---

## Pre-Release Checklist

- [ ] Register Firebase App Check **Play Integrity** provider for release builds (and keep debug token registered for debug testing).
- [ ] Verify `firestore.rules` is deployed to the production named Firestore database and enforces `request.auth.uid == userId`.
- [ ] Review Google Play Data Safety & Health Apps declaration (Health & Fitness / Medical disclaimer, in-app account deletion enabled).
- [ ] Run unit tests: `gradle :app:testDebugUnitTest`
- [ ] Build signed release AAB via CI/CD keystore secrets.

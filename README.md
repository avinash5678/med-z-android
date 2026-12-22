# Med Z — Personal Healthcare & Vitals Companion (Android)

Med Z is a native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase Auth (Google Sign-In and Resend email codes)**, **Cloud Firestore**, and **Firebase AI Logic (Gemini)**.

---

## Architecture & Single Source of Truth

The five tabs and four secondary pages share a reactive `HealthStore` scoped to the signed-in account and active family member. Self uses Firestore. Dependent profiles use isolated on-device stores.

| Tab | Route | Contents |
| --- | --- | --- |
| Home | `/` | Latest readings, Up Next and six shortcuts |
| Health | `/health` | Vitals, HRV, measured R-R intervals, pulse timer and journal |
| Meds | `/medicines` | Daily schedule, prescriptions, pharmacy links and drug guide |
| Watch | `/watch` | Three.js watch, Bluetooth LE and Health Connect sync |
| Ask AI | `/ask` | Chat, optional context and emergency alerts |

| Secondary page | Route | Contents |
| --- | --- | --- |
| Scan Rx | `/scan-rx` | Camera, upload, editable review and post-save actions |
| Labs & Doctors | `/labs` | Nearby care, booking, report review and biomarker trends |
| Medical Vault | `/vault` | Documents, appointments and Doctor Visit Brief |
| Profile & Emergency ID | `/profile` | Family members, offline ID, theme and security |

Android deep links use `medz://app` followed by a route, for example `medz://app/labs`. Sign-in, PIN and onboarding gates still apply. Lab names travel in the destination’s saved state. Provider selections prefill the Vault scheduler for review.

---

## Key Production Safeguards

1. **Measured data**
   - New profiles start empty. Existing records are preserved without inferring their origin from patient values.
   - SDNN requires at least three saved BLE logs containing measured R-R intervals. Phone Health Connect records belong to Self.
   - Empty tiles always display `—` and `No data` / `No data yet`—never `Logged` or `Normal`.
   - `ClinicalAndHardeningUnitTest.sourceCodeGuard_containsNoBannedDemoOrSampleStrings` fails the test suite if demo/placeholder strings reappear in app source.

2. **Centralized Clinical Logic & Plausibility Validation**
   - `ClinicalReferenceConfig` defines AHA/ADA/WHO reference ranges for Heart Rate (age-adjusted), Blood Pressure, Fasting/Post-Meal Glucose, SpO2, Body Temperature, and BMI.
   - `VitalsValidator` rejects impossible or incomplete entries (e.g., systolic ≤ diastolic, out-of-bounds HR/glucose/weight) across both metric (`kg`, `mg/dL`, `°C`) and imperial (`lb`, `mmol/L`, `°F`) unit systems.
   - `EcgRecordingScreen` clearly discloses **"Manual tap counter • Not a medical diagnosis or real ECG"** and plots only captured tap intervals.

3. **Safety, Privacy & Play Policy Compliance**
   - **Ask Med Z**: `EmergencyDetector` scans every message for red-flag emergency symptoms and displays an immediate 1-tap `112` dialer banner (`Intent.ACTION_DIAL`). Real vitals/allergies are **never** sent to AI unless the user explicitly opts in.
   - **Scan Rx & Medication Management**: AI-parsed prescriptions open in an **editable human-verification form** before saving and run `AllergyConflictChecker` against the user's recorded allergies. Scheduled doses support daily **Taken / Missed** tracking with computed adherence %.
   - **Security & Account Control**: Optional 4-digit salted SHA-256 PIN lock (`AppLockOverlay`), screenshot protection (`FLAG_SECURE`), portable JSON health export, and double-confirmed **Delete Account & All Data**.
   - **System intents and pickers**: Uses Android Photo Picker (`PickVisualMedia`), `Intent.ACTION_DIAL`, `CalendarContract.Events.CONTENT_URI`, and `Intent.ACTION_SEND`.

---

## Email sign-in with Resend

Android calls the Cloudflare Worker at `https://auth.med-z.store` using the Firebase callable protocol. The Worker checks the Med Z Android App Check token, sends a six-digit code via Resend from `login@med-z.store`, and verifies it in a SQLite-backed Durable Object. The app exchanges the resulting sign-in link directly with Firebase Auth. The link is never emailed. Google sign-in remains available.

### Worker maintenance

- The Worker uses Cloudflare Workers Free with a custom domain. Keep the domain and Resend sender verified. The Worker caps requests at 95 sends per rolling day. Other senders using the same Resend account also count toward its limits.
- Keep Google and [email link sign-in](https://firebase.google.com/docs/auth/android/email-link-auth) enabled with one account per email. The Firebase project is shared. The Worker accepts only this Android app ID. Configure Play Integrity for the Play signing certificate and use registered App Check debug tokens only on test devices.
- Store `RESEND_API_KEY`, `EMAIL_OTP_SECRET` and `FIREBASE_SERVICE_ACCOUNT` as encrypted Worker secrets. Use a domain-restricted sending key, an independent random 32-byte OTP secret and a dedicated service account JSON with only `firebaseauth.users.sendEmail`. Never commit these values. Rotating the OTP secret invalidates pending codes.
- From `functions/`, run `npm ci`, `npm test`, `npx wrangler login` and `npm run deploy` to redeploy. To rotate a secret use `npx wrangler secret put RESEND_API_KEY` or the corresponding name. Verify the names with `npx wrangler secret list`. This setup uses no Firebase Cloud Functions or Firebase Secret Manager.

A code expires after five minutes or five failed checks. A resend replaces the earlier code. The server permits one send per minute and five per hour per address, plus 30 per hour per IP. The Worker stores keyed digests of addresses, IPs and codes, along with challenge IDs, timestamps and attempt counts. It prunes the history after 24 hours. Resend processes the email address and code for delivery. Include both providers in privacy disclosures.

Before release, test delivery, invalid and expired codes, resend, repeat sign-in, Google login with the same address, UID continuity and account deletion. If a previous build enrolled phone-only accounts, migrate them before switching builds. A medical profile's contact email does not prove account ownership.

## Android release

Use the manual **Signed Android bundle** GitHub Actions workflow on the reviewed revision. The existing debug APK workflow is for development. Configure the GitHub production environment with the following secrets.

| Secret | Value |
| --- | --- |
| GOOGLE_SERVICES_JSON | Firebase Android configuration for com.aistudio.medz.health, with Google and email link sign-in enabled |
| UPLOAD_KEYSTORE_BASE64 | Base64 of the private upload keystore with alias upload |
| STORE_PASSWORD | Keystore password |
| KEY_PASSWORD | Upload key password |

Keep the upload key backed up outside the repository. Increment versionCode for each Play update. The workflow runs unit tests and release lint, verifies the signed AAB and saves it as an artifact. Upload it to Play internal testing first.

### Release verification

- Confirm the Firebase project and named database in firebase.json and firebase_applet_config.xml. Verify the deployed rules against firestore.rules. With two test accounts confirm each can read and write its own records and cannot access the other account's data.
- Register the Play signing certificate for Google sign-in and [Play Integrity App Check](https://firebase.google.com/docs/app-check/android/play-integrity-provider). Verify valid requests from a Play install before enabling enforcement.
- With synthetic data test prescription review, reminder delivery after reboot, offline edits and resync, denied permissions, AI consent and family switching. Test Health Connect and BLE on physical hardware.
- Under Self, cancel account reauthentication and confirm data remains. For email-only accounts, verify that the deletion code goes to the Firebase account email. Retry with the correct account and check Firebase Auth, the user document and all five subcollections, local family data and emergency IDs. Check a second device for residual data. Deletion spans services and can partially complete if interrupted.
- Publish the privacy policy and [external account deletion request page](https://support.google.com/googleplay/android-developer/answer/13327111). Verify Data Safety, Health Apps and Health Connect declarations against the release and actual service retention practices.

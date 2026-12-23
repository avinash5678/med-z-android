# Med Z — Personal Healthcare & Vitals Companion (Android)

Med Z is a native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Firebase Auth (email/password, Google Sign-In and Resend email codes)**, **Cloud Firestore**, and **Firebase AI Logic (Gemini)**.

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

The GitHub APK uses a Cloudflare Turnstile check in Android System WebView before each send, resend and code submission, including email reauthentication for account deletion. It needs no Play developer account or device registration. The Worker sends a six-digit code through Resend and exchanges a valid code for a Firebase sign-in link. Only the app receives that link. Firebase Auth handles new and existing users, passwords, reset emails and Google sign-in.

### Configure Turnstile before distributing the APK

1. In Cloudflare Turnstile create a production Managed widget restricted to `auth.med-z.store`. Leave pre-clearance off. Use standard production keys. Never use dummy test keys in production.
2. From `functions/` with Node 22.15+ run `npm ci`, `npm test` and `npx wrangler login`. For the existing `medz-email-otp` Worker set `npx wrangler secret put TURNSTILE_SITE_KEY` (public site key) and `npx wrangler secret put TURNSTILE_SECRET_KEY` (private Siteverify key) at the prompts. Keep all existing Worker secrets. No Turnstile values belong in Android, GitHub build variables, or logs.
3. Check that rate-limit namespace ID `814207` is unused by other bindings in this Cloudflare account or assign a unique numeric ID in `wrangler.jsonc`. The `OTP_REQUESTS` binding throttles requests by connecting IP before proof validation (20 per minute per Cloudflare location, approximate). The Durable Object enforces additional global quotas and code attempts. Run `npm run deploy` only when ready to update the live Worker, before releasing the APK.
4. Verify HTTPS serves `https://auth.med-z.store/challenge?action=otp_send` and the same page with `action=otp_verify` without redirects or an extra interstitial. The page carries no email or code. The Android WebView allows only the exact main page and Cloudflare challenge frames. Each [Siteverify](https://developers.cloudflare.com/turnstile/get-started/server-side-validation/) response must match the hostname and operation and be under five minutes old. Cloudflare enforces single use. The server rejects invalid proofs and verification outages. Older requests without a Turnstile field must still supply a valid signed Med Z App Check token. A failed widget never falls back to App Check.
5. Review privacy disclosures for Cloudflare processing device/browser signals and IP addresses. Do not log request bodies, OTPs, verification tokens, Firebase links or authorization headers. Test with an updated Android System WebView, including cancellation, intermittent connectivity and retry.

### Firebase enforcement preflight

The signed GitHub workflow passes `-PdirectApk=true`. This skips Play Integrity initialization in that release only. Debug builds retain their debug provider. Turnstile protects the OTP Worker against automation and does not attest that the caller is an authentic APK. It cannot issue Firebase App Check tokens.

Inspect Firebase → App Check for Authentication, Firestore, AI Logic and any other services used by the project. [Enforced products](https://firebase.google.com/docs/app-check/enable-enforcement) reject clients without valid App Check tokens. Authentication enforcement can prevent final sign-in even after successful OTP delivery. Firestore and AI enforcement can separately block data access or AI features. If enforced, hold distribution until a compatible [custom App Check provider](https://firebase.google.com/docs/app-check/android/custom-provider) is available for those services. Do not disable enforcement globally or ship a debug token. Keep Firebase Auth, database rules and account ownership checks in place.

### Worker maintenance

- The Worker uses Cloudflare Workers Free with a custom domain. Keep the domain and Resend sender verified. The Worker caps requests at 95 sends per rolling day. Other senders using the same Resend account also count toward its limits.
- In Firebase Authentication → Sign-in method, enable Email/Password and keep Google and [email link sign-in](https://firebase.google.com/docs/auth/android/email-link-auth) enabled with one account per email. The Firebase project is shared. Keep App Check debug tokens restricted to trusted test devices.
- Firebase sends password resets and verification links using its Password reset and Email address verification templates. Keep the hosted action handlers active. New passwords require at least eight characters in the app and must satisfy the Firebase project policy. Verify that an unverified session stays outside onboarding after restart, then open the link and return to confirm verification. Test reset, sign-out, and repeat login against the same UID in a test project.
- Store `RESEND_API_KEY`, `EMAIL_OTP_SECRET` and `FIREBASE_SERVICE_ACCOUNT` as encrypted Worker secrets. Use a domain-restricted sending key, an independent random 32-byte OTP secret and a dedicated service account JSON with only `firebaseauth.users.sendEmail`. Never commit these values. Rotating the OTP secret invalidates pending codes.
- From `functions/`, run `npm ci`, `npm test`, `npx wrangler login` and `npm run deploy` to redeploy. To rotate a secret use `npx wrangler secret put RESEND_API_KEY` or the corresponding name. Verify the names with `npx wrangler secret list`. This setup uses no Firebase Cloud Functions or Firebase Secret Manager.

A code expires after five minutes or five failed checks. A resend replaces the earlier code. The server permits one send per minute and five per hour per address, plus 30 per hour per IP. The Worker stores keyed digests of addresses, IPs and codes, along with challenge IDs, timestamps and attempt counts. It prunes the history after 24 hours. Resend processes the email address and code for delivery. Include both providers in privacy disclosures.

Before release, test delivery, invalid and expired codes, resend, repeat sign-in, Google login with the same address, UID continuity and account deletion. If a previous build enrolled phone-only accounts, migrate them before switching builds. A medical profile's contact email does not prove account ownership.

## Android release

### Direct APK distribution through GitHub

Use **Signed Android APK** (`.github/workflows/release-apk.yml`) for direct installs. It runs only on manual dispatch, has read-only repository access and saves a verified APK as an Actions artifact. **Build Debug APK** continues to build development artifacts on pushes to main and manual runs. It no longer creates public releases. Existing public debug downloads remain online until the repository owner retires them.

1. Use a permanent, privately backed-up signing keystore with alias `upload`. For direct distribution this is the actual app signing key. Reuse the original signer for updates. Never substitute a debug key or assume that a Play upload key matches a Play-installed app. Check the certificate locally with `keytool -list -v -keystore path/to/release.jks -alias upload` and enter its password at the prompt.
2. In GitHub Settings → Environments → production, restrict deployments to reviewed branches and configure the four secrets listed below. Add the **environment variable** `APK_CERT_SHA256` with the certificate SHA-256 fingerprint (hex with or without colons). The workflow checks this against the signed APK. Use the APK certificate, not the APK file hash.
3. In Firebase project `gen-lang-client-0332921346` → Project settings → Android app `com.aistudio.medz.health`, add that certificate's SHA-256 and SHA-1 (for Google login). Download the updated Android config and store its raw JSON in `GOOGLE_SERVICES_JSON`. Keep Google, Email/Password and Email Link enabled.
4. Complete the Turnstile setup and Firebase enforcement preflight above. No Google Play registration is needed.
5. Increment `versionCode` in `app/build.gradle.kts` for each update. After the workflow is on the default branch, open Actions → Signed Android APK → Run workflow on the reviewed revision. Download and extract `med-z-signed-apk`. Verify the file SHA-256 against the run log. Test `app-release.apk` on two eligible physical devices with no registered debug tokens. Check new and returning OTP sign-in, Google, password recovery, and same-signer upgrades before manually attaching the APK to a GitHub Release. Replace any old debug download links.

Android blocks in-place updates when signatures differ, including most debug-to-release migrations. Confirm sync and back up local-only data before uninstalling an old build. Uninstalling clears app-local data. No debug tokens or signing secrets belong in the APK or release notes.

### GitHub production signing secrets

Use the manual **Signed Android APK** workflow on the reviewed revision. The existing debug APK workflow is for development. Configure the GitHub production environment with the following secrets.

| Secret | Value |
| --- | --- |
| GOOGLE_SERVICES_JSON | Complete raw google-services.json for com.aistudio.medz.health |
| UPLOAD_KEYSTORE_BASE64 | Base64 of the private upload keystore with alias upload |
| STORE_PASSWORD | Keystore password |
| KEY_PASSWORD | Upload key password |

Back up the direct signing key outside the repository. The separate Signed Android bundle workflow produces an AAB and is not used for GitHub APK distribution.

### Release verification

- Confirm the Firebase project and named database in firebase.json and firebase_applet_config.xml. Verify the deployed rules against firestore.rules. With two test accounts confirm each can read and write its own records and cannot access the other account's data.
- Confirm the signed APK completes both Turnstile actions without a debug token and verify the resulting Firebase session can read its own data.
- With synthetic data test prescription review, reminder delivery after reboot, offline edits and resync, denied permissions, AI consent and family switching. Test Health Connect and BLE on physical hardware.
- Under Self, cancel account reauthentication and confirm data remains. For email-only accounts, verify that the deletion code goes to the Firebase account email. Retry with the correct account and check Firebase Auth, the user document and all five subcollections, local family data and emergency IDs. Check a second device for residual data. Deletion spans services and can partially complete if interrupted.
- Publish the privacy policy and [external account deletion request page](https://support.google.com/googleplay/android-developer/answer/13327111). Verify Data Safety, Health Apps and Health Connect declarations against the release and actual service retention practices.

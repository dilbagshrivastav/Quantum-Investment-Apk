# Quantum Investment — Next Session Handover

Canonical customer baseline: **Quantum Investment – Customer Release Baseline – 26 Dec 2026**

## Never switch baselines
- Continue only from branch: `release/2.6-production-workspace`.
- Keep `main` unchanged unless the owner explicitly approves a merge.
- Android application ID: `com.aistudio.quantuminvestment.app`.
- Current manifest version: `2.6`, versionCode `7`.
- Google Sheet remains the business-data source of truth. Do not introduce local-only business data or Google Drive.

## Main source files
- Android Health screen: `app/src/main/java/com/example/ui/screens/HealthLifestyleScreen.kt`
- Android app navigation: `app/src/main/java/com/example/MainActivity.kt`
- Apps Script backend source: `Code.gs`
- Apps Script text copy: `apps_script_code.txt`
- Android-bundled Apps Script copy: `app/src/main/assets/apps_script_code.txt`
- Release build workflow: `.github/workflows/android-build.yml`
- Release manifest: `release-workspace/RELEASE-MANIFEST.md`
- Signing notes: `release-workspace/SIGNING-AND-SECRETS.md`

## Latest requested Health change
The Health summary must show a separate colorful icon/card for every activity the member actually records, not only a fixed set of three metrics. The current edit in `HealthLifestyleScreen.kt`:
- replaces the fixed three top metrics with cards generated from today's recorded activities;
- replaces the fixed Yoga/Walk/Exercise report metrics with activity cards generated from records in the selected Day/Week/Month period;
- keeps the date-wise report and existing Google Sheet save/delete flow.

**Verification status:** source edit committed, but Android compile/unit tests and live Google Sheet end-to-end checks have not yet been run. Do not call this change tested or customer-ready until those checks pass.

## Customer APK release blocker
The inspected workspace did not contain a verified production keystore. The uploaded APK previously recorded in the handover context was a debug/test build, not a customer production APK. Production workflow requires protected GitHub Actions secrets:
- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

Never put the keystore or passwords in Git, this document, chat messages, or ordinary text files. Recover the existing production signing key if available; if it is lost, coordinate a new signing-key decision before releasing because future updates must use the same key.

## Apps Script permissions
Members/customers use the deployed Apps Script Web App URL through the app API. They do not need or receive Apps Script Editor access. Keep editor access restricted to the owner/trusted administrators. Administrative API actions must continue to require the server-issued admin session as implemented in the backend.

## Next actions
1. Run Android debug build and unit tests on this exact branch; fix any compile/test failures.
2. Review Health activity icon mapping and verify daily, weekly, and monthly summaries include every recorded activity and correct units.
3. Deploy the matching `Code.gs` to the owner's connected spreadsheet only when backend changes are needed; test member save/read/delete and admin reports against live sheet data.
4. Resolve production signing key/secrets securely, then build and verify signed release APK.
5. Install the signed APK on a clean Android device and complete fresh-install/login/feature checks before customer distribution.

## Resume instruction
When continuing, say: **Continue Quantum Investment from Customer Release Baseline – 26 Dec 2026, branch release/2.6-production-workspace. Read this handover first.**

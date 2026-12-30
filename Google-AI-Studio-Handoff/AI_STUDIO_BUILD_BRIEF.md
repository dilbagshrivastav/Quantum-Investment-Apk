# Quantum Investment — Google AI Studio Handoff

This directory is a source snapshot copied from commit `e96da70813eeb6c5c9ad1ec4317aa9d980573df8` on `release/2.6-production-workspace` (30 Dec 2026 handoff). It contains the Android/Kotlin project, Google Apps Script backend source, Gradle configuration, resources, tests, and release notes.

## Important status — do not treat as a verified customer release

- GitHub Actions successfully built the debug/test APK and passed the configured unit-test step for this source snapshot.
- The production APK build did not complete. The release-signing validation failed when checking the configured keystore credentials against alias `upload`.
- Therefore, do not label any debug APK or older APK in the repository as the final customer APK.
- This source snapshot has not been fully end-to-end validated against a live customer Google Sheet on multiple devices. Review and test all workflows before production distribution.

## Project entry points

- Android app: `app/`
- Main Compose activity: `app/src/main/java/com/example/MainActivity.kt`
- Screens: `app/src/main/java/com/example/ui/screens/`
- Data/repository and Sheets sync: `app/src/main/java/com/example/data/`
- Apps Script backend: `Code.gs`
- Bundled Apps Script copy: `app/src/main/assets/apps_script_code.txt`
- Build configuration: `build.gradle.kts`, `settings.gradle.kts`, `app/build.gradle.kts`

## Build and review requirements

1. Preserve the current Google Sheets-backed data model and Apps Script integration. Google Sheets is the system of record; do not introduce local-only persistence as the source of truth.
2. Keep ₹500-plan commission and trading income separate in screens, calculations, reports, and storage. The ₹500 plan's fixed referral commissions are L1 ₹50, L2 ₹30, L3 ₹20. Trading uses the separate 80% client / 20% management split and its own referral calculations.
3. Verify login against the sheet-backed member credentials. Support Member ID, mobile number, or member name with PIN; do not add demo/default login credentials.
4. Verify admin/member access boundaries, member profile updates, announcements, winners, payments, plan history, referrals/downline, trading entries/statements, calculators, and Health Trainer daily/weekly reporting.
5. Confirm edits and deletions are reflected from the Google Sheet across devices; verify refresh/sync and error handling.
6. Do not combine or cross-display ₹500-plan commission records with trading records. A home-page total may show separate subtotals and a combined headline only.
7. Keep secrets out of source control. Never request or commit a keystore, passwords, PINs, session tokens, private Google credentials, or live member data. Configure release signing only through secure local/CI secret storage.
8. Keep application identity and update compatibility intact unless the owner explicitly authorizes a migration. Do not replace the original upload key with a new key for updates.
9. Run compile, unit, UI/instrumentation, and end-to-end tests. Test on a real Android device with a non-production test sheet before calling the app production-ready.
10. Return a concise audit of each module as PASS / NEEDS FIX / NOT TESTED, fix issues in this copied project, and only then produce a signed release APK.

## Known release metadata

- Version name: 2.6
- Version code: 7
- Application ID: `com.aistudio.quantuminvestment.app`
- Source branch: `release/2.6-production-workspace`
- Source commit: `e96da70813eeb6c5c9ad1ec4317aa9d980573df8`

This is a handoff copy for further development, not a statement that all features are complete or production-verified.

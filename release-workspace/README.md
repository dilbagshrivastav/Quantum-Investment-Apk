# Quantum Investment — Release Workspace

This folder is the release-control area for the Android app. The complete application source remains in the repository root (Android project, Kotlin/Compose screens, Gradle configuration, and Google Apps Script backend). This folder records the canonical release identity, build prerequisites, and handover checklist so future updates continue from the same source.

## Canonical project
- Repository: https://github.com/dilbagshrivastav/Quantum-Investment-Apk
- Source branch snapshot: `codex/quantum-fix-round2` at commit `f2aa171b6cffd00ce3f959b0e5f3ab775a155627`
- Release workspace branch: `release/2.6-production-workspace`
- Android application ID: `com.aistudio.quantuminvestment.app`
- Version: `2.6` (versionCode 7)
- Test/debug application ID has suffix `.test`; never distribute the debug APK.
- Backend source: `Code.gs` and `app/src/main/assets/apps_script_code.txt`

## Build
Use JDK 17 and Gradle 9.3.1. Run:
```bash
gradle testDebugUnitTest --tests com.example.ExampleUnitTest
gradle assembleDebug
gradle assembleRelease
```
The release task requires the signing key and environment variables described in `SIGNING-AND-SECRETS.md`. Never commit a keystore, passwords, API tokens, member PINs, or admin credentials.

## Source-of-truth rules
- Continue development from this branch/release workspace, not an older APK or unrelated repository.
- Keep `main` unchanged until the owner explicitly approves a merge.
- Keep the Google Sheet as the business-data source of truth.
- The Apps Script source must be deployed to the connected Google Sheet before a production end-to-end test.
- Do not call a build production-ready until release signing, backend login/read/write, and physical-device checks pass.

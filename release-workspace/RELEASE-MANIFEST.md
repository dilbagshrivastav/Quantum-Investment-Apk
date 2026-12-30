# Release manifest

| Item | Canonical value |
|---|---|
| App | Quantum Investment |
| Android application ID | `com.aistudio.quantuminvestment.app` |
| Version name | `2.6` |
| Version code | `7` |
| Source baseline | `f2aa171b6cffd00ce3f959b0e5f3ab775a155627` |
| Source branch | `codex/quantum-fix-round2` |
| Working branch | `release/2.6-production-workspace` |
| Backend source | `Code.gs` |
| In-app backend copy | `app/src/main/assets/apps_script_code.txt` |
| Release signing alias | `upload` |
| Keystore file | Not yet present / not verified |

## Before customer release
- [ ] Confirm/recover or create the private release keystore.
- [ ] Build signed `assembleRelease` APK (not `assembleDebug`).
- [ ] Verify APK package ID, version, signer certificate, and install on a clean Android device.
- [ ] Deploy the matching Apps Script code to the actual spreadsheet.
- [ ] Test member login, admin login/logout/session expiry, data read/write, commissions, and health/trading screens against live backend data.
- [ ] Verify no demo data or test package is in the customer APK.
- [ ] Archive the exact signed APK and record its SHA-256 hash.
- [ ] Only after successful checks, prepare Google Play listing and policy declarations.

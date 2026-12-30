# Signing key and secrets — private handling

## Current verified state
The Android Gradle release configuration expects:
- Keystore path: `KEYSTORE_PATH` (defaults to repository-root `my-upload-key.jks`)
- Keystore password: environment variable `STORE_PASSWORD`
- Key alias: `upload`
- Key password: environment variable `KEY_PASSWORD`

The expected production keystore file was **not found** in the inspected repository branches. The uploaded APK was a debug/test variant (`com.aistudio.quantuminvestment.app.test`, `2.6-test`, debuggable). No production signing key or passwords have been recovered or saved here.

## Required secure setup
1. Recover the original production keystore from the owner's private backup if one exists. If unavailable, create a new upload keystore for this fresh-install release and keep at least two secure private backups.
2. Store the keystore outside the Git repository. Never upload it to a public branch, commit, release asset, or ordinary build log.
3. Supply `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` only through a protected local environment or encrypted CI secrets.
4. Record the alias as `upload`. Keep passwords in a password manager, not in this file.
5. The same signing key must be used for every future APK update. Losing it means customers may need to uninstall/reinstall again.

## Google / backend credentials
Google Apps Script admin credentials are configured from the spreadsheet's Apps Script editor using the menu item **Quantum Investment → Set / Change Admin Login**. The script stores a salted hash in Script Properties; do not place the admin password in this repository. Google Sheet data and Apps Script deployment permissions remain in the owner's Google account.

No private login password, member PIN, session token, Google credential, or signing secret is stored in this workspace.

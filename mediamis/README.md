# MediaMIS Messenger build branch

## Configure before building

Download `mediamis-build-config.example.json` from the repository root and upload the filled file to this branch as:

`mediamis/mediamis-config.json`

That exact path starts the Android APK and Windows EXE workflows automatically. The configuration is validated before either build begins.

The config contains only public client settings:
- HTTPS URL of the existing MediaMIS website.
- Stable Android application ID and version code.
- Desktop application ID, product name and window settings.

## Database and existing accounts

The Android WebView and Windows Electron client both open the same website URL. They do **not** connect to MySQL directly and do not have their own user database. Users sign in with the existing MediaMIS accounts on the website. Messages, profiles and chats continue to use the current PHP API and the MySQL database already configured on REG.RU Host-A.

Do not enter or commit the MySQL database name, DB user, DB password, APP_KEY, bot API tokens, TURN credentials, Firebase service-account keys or signing private keys. This repository is public. Database credentials must remain in the private server configuration on REG.RU. The config validator rejects sensitive field names.

## Network and calls

- HTTPS loads the shared web application in both clients.
- PHP/API remains the source of truth for accounts, messages and call signaling.
- SSE/polling delivers message updates while the page is open.
- WebRTC carries call media directly when possible; a separately configured TURN server is needed for restrictive NAT/firewall networks.
- Browser/Android push providers require separate setup; public configuration values do not replace server-side credentials.

## Stable app identity and signing

Do not change `android.application_id` or `desktop.app_id` after distributing builds. Changing either identifier makes the next build a different application.

The workflow currently produces a debug-signed APK. A permanent Android release signature requires a keystore that is stored outside Git and supplied using GitHub Actions Secrets. Never put keystore files or passwords in the JSON file. Windows Authenticode signing similarly requires a signing certificate and private key outside this repository.

## Build outputs

After committing `mediamis/mediamis-config.json` to branch `mediamis-build`, open the Actions run. It produces:
- `MediaMIS-Android-APK`
- `MediaMIS-Windows-EXE` (NSIS installer and portable EXE)

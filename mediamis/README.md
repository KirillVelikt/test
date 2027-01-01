# MediaMIS Messenger build branch

This folder contains the Windows Electron client and Android WebView client for https://mediamis.ru/app.php.

The GitHub Actions workflow at .github/workflows/build-mediamis.yml builds:
- Windows x64 NSIS installer and portable EXE.
- Android debug APK (signed with the GitHub runner's debug key).

Pushes to the mediamis-build branch run the workflow automatically. The main branch is not modified.

The Android app's native full-screen call activity requires FCM credentials configured by the service owner before real background call notifications can be received. The desktop client uses native OS notifications when MediaMIS is open or running in the tray.

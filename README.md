# Eye Downloader

A minimal Android download manager using Android's built-in `DownloadManager` service.

## Features in this starter release
- Add HTTP/HTTPS download URLs
- System-managed download queue and background transfers
- Progress and status display
- Android download notifications
- Open completed files and remove entries
- Custom app branding using the supplied eye photo

## Requirements
- Android Studio with Android SDK 35
- JDK 17
- Gradle 8.9 (Android Gradle Plugin 8.7.3)

## Build
1. Open this repository in Android Studio.
2. Allow Gradle sync to complete.
3. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

Or, with Gradle 8.9 installed:
```bash
gradle assembleDebug
```
The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub
Create an empty GitHub repository, then run:
```bash
git init
git add .
git commit -m "Initial Eye Downloader Android app"
git branch -M main
git remote add origin https://github.com/USERNAME/REPOSITORY.git
git push -u origin main
```

## Important technical notes
- This release delegates transfers to Android `DownloadManager`; it does not implement segmented/multi-connection downloading.
- Actual speed depends on the remote server, network, device, and Android system.
- Android's `DownloadManager` does not expose a general pause/resume API to third-party apps. Pending, running, paused-by-system, successful, and failed states are displayed.
- Test with permitted direct-download URLs. Some websites require browser cookies, authentication, or special headers and will not work from a plain URL.
- No app can honestly guarantee zero defects. Test on target Android versions and devices before publishing.

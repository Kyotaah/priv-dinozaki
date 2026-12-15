# Dinozaki — private development notes

This repository contains a private personal-use derivative based on the Dynamic Island source project.

## Current changes

- Expanded camera-side content uses the active landscape rotation across expansion styles, rather than only the Soft expansion style.
- Collapse swipe handling follows the active landscape rotation.
- The camera-side upright-card layout is enabled in landscape across expansion styles.
- Android application ID changed to `com.dinozaki.island`, so Dinozaki can be installed separately from the original app.
- App, accessibility, and Quick Settings labels changed to Dinozaki.
- Version set to `1.7.4-dinozaki.1` (versionCode 54).

## Build a test APK on GitHub

1. Open the repository's **Actions** tab.
2. Select **Build Dinozaki debug APK**.
3. Choose **Run workflow**.
4. When it finishes, open the run and download the **Dinozaki-debug-apk** artifact.
5. Extract the artifact ZIP and install the APK on the Android device.
6. Grant the app's required permissions and enable its accessibility service as needed.
7. In the app, set **Features → Behavior → In landscape → At the camera**.

The workflow builds the current repository source with Gradle and stores a debug APK artifact for 7 days. The APK is signed with the temporary GitHub Actions debug key; it is for testing, not a stable release/update channel.

## Scope and testing status

This is an initial landscape orientation/identity pass, not a complete horizontal redesign. In particular, the expanded media player still uses its existing content layout; a dedicated horizontal media-player composition has not been implemented yet.

The source changes have been committed, but the GitHub Actions build and device behavior have not yet been verified. Keep this repository private and do not redistribute the derivative or its APK. Preserve the upstream project's author credits and third-party notices.

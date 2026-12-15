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

## Dinozaki XOS Edition — next feature phase (1.7.4-dinozaki.3)

Product direction selected: **Hybrid visual style**, **complete feature development priority**, **portrait + landscape**.

### Implemented in this phase
- Adaptive wide media-player presentation for cards at 420 dp and wider.
- Wide layout keeps artwork and track identity in a left column, with playback state, synchronized timeline/lyrics and transport controls in a right column.
- Existing compact portrait layout remains in place below the wide breakpoint.
- Battery status remains optional and follows the existing Show player battery preference.
- Uses the existing MediaSession controls and artwork pipeline; no extra notification or media permissions were added.
- Build version: 1.7.4-dinozaki.3 (versionCode 56).

### Validation still required on device
- Verify the player in portrait and landscape, with and without the side-camera layout.
- Test long track titles, missing artwork, paused/buffering tracks, lyrics, and battery display.
- Confirm the wide breakpoint feels correct on the X6885; adjust only from observed screenshots/behavior.
- Check battery saver / Reduce effects behavior and test at least one third-party media app.

### Next planned slices
1. Finish landscape card geometry and gesture validation on the X6885.
2. Add a user-controlled volume activity using supported Android audio APIs, with a clear fallback when the OS does not expose reliable volume-change events.
3. Refine XOS 16 background/restart guidance and notification-listener diagnostics.
4. Continue Liquid Glass polish with performance-aware quality levels and a reduced-effects fallback.
5. Run the private debug build and device regression checklist before considering a release build.

Keep this repository private. Do not publish or redistribute the upstream-derived app or APK.
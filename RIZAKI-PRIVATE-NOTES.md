

## Repository maintenance — 2026-12-17

- The active redesign branch is `claude/dinozaki-visual-redesign`; the face-unlock development branch remains separate.
- App version: `1.7.4-dinozaki.6`, versionCode `59`.
- CI is consolidated into `.github/workflows/rizaki-build.yml`: unit tests, lint and a debug artifact run on normal CI events; version tags also build and sign a release APK.
- Release publication requires owner-managed GitHub Actions secrets described in `docs/release-signing.md`. No signing key or token is committed to source.
- The updater now checks repository access through the GitHub repository endpoint, not a README file. Temporary Keystore/provider failures no longer delete the saved token.
- App labels in translated resource folders fall back to the Dynamic Rizaki defaults.
- The wide-player 420 dp rule is a pure function with unit tests.
- Existing dependency versions were moved into `gradle/libs.versions.toml`; Dependabot checks Gradle and GitHub Actions weekly. Version upgrades remain a separate tested change.
- Attribution and bundled third-party license references are documented in `NOTICE`.

Before a one-time reinstall signed with the new stable release key, export a Dynamic Rizaki settings backup from the app and verify that the backup file is accessible. Do not uninstall the existing build until a matching signed APK is ready.
# Dynamic Rizaki — private development notes

This repository contains a private personal-use derivative based on the Dynamic Island source project.

## Current changes

- Expanded camera-side content uses the active landscape rotation across expansion styles, rather than only the Soft expansion style.
- Collapse swipe handling follows the active landscape rotation.
- The camera-side upright-card layout is enabled in landscape across expansion styles.
- Android application ID changed to `com.kyotaah.drizaki`, so Dynamic Rizaki can be installed separately from the original app.
- App, accessibility, and Quick Settings labels changed to Dynamic Rizaki.
- Current app version is `1.7.4-dinozaki.6` (versionCode 59).

## Build a test APK on GitHub

1. Open the repository's **Actions** tab.
2. Select **Build Dynamic Rizaki debug APK**.
3. Choose **Run workflow**.
4. When it finishes, open the run and download the **Rizaki-debug-apk** artifact.
5. Extract the artifact ZIP and install the APK on the Android device.
6. Grant the app's required permissions and enable its accessibility service as needed.
7. In the app, set **Features → Behavior → In landscape → At the camera**.

The workflow builds the current repository source with Gradle and stores a debug APK artifact for 7 days. The APK is signed with the temporary GitHub Actions debug key; it is for testing, not a stable release/update channel.

## Scope and testing status

- The wide media-player composition is now adaptive at 420 dp and wider; portrait keeps the existing compact composition.
- The landscape media-player layout still needs real-device validation on the X6885.
- Keep this repository private and do not redistribute the derivative or its APK. Preserve upstream author credits and third-party notices.

## Dynamic Rizaki XOS Edition — next feature phase (1.7.4-dinozaki.3)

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

## Private Dynamic Rizaki update checker — version 1.7.4-dinozaki.6

### Existing update flow
- The original About screen's update checker now targets `Kyotaah/priv-dinozaki`.
- It checks the latest private GitHub Release and shows its version and release notes.
- No background update polling or downloading runs. Use **Check now** to look for a release.
- The APK downloads only after the user taps **Update**. Android still asks for final installation confirmation.
- Before opening Android's installer, Dynamic Rizaki verifies the APK package ID, version name and signing certificate against the installed app.
- The GitHub access token is encrypted locally with an Android Keystore AES-GCM key. It is restricted in the setup instructions to this repository with Contents: Read-only.
- GitHub API credentials are stripped when a download redirects to a different CDN host.

### Connect the existing updater
1. Open **About → Private Dynamic Rizaki updates → Connect GitHub**.
2. Create a fine-grained token restricted to **Only select repositories → priv-dinozaki**.
3. Grant **Contents: Read-only**, create the token, and paste it directly into Dynamic Rizaki. Never share the token in chats or screenshots.
4. After connecting, use **About → Check now**. The latest private release is shown in the existing update card.

### Publish a release for the checker
- The checker reads **GitHub Releases**, not Actions artifacts. Publish a release in this private repository and attach the APK as `Rizaki.apk`.
- The release tag must match the APK's `versionName`, with a leading `v` (for example `v1.7.4-dinozaki.6`).
- The APK must use the same signing certificate as the currently installed Dynamic Rizaki build. A mismatched signature is rejected before installation.
- The unified Dynamic Rizaki workflow runs tests and lint on pushes and pull requests. A `v*` tag builds a release, signs it with the repository's stable signing secrets, and publishes the exact `Rizaki.apk` asset expected by the updater.

### Signing / existing test installation
GitHub Actions debug APKs are suitable for testing but may not have a persistent signing key across separate runners. To use the in-app updater, the release APK must be signed with the same stable certificate as the installed app. Switching from a differently signed test APK requires a one-time uninstall/reinstall, which removes local settings. Do not uninstall until a matching signed build is ready.

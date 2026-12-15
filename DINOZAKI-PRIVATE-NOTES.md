# Dinozaki — private development notes

This repository contains a private personal-use derivative based on the Dynamic Island source project.

## Current changes

- Expanded camera-side content uses the active landscape rotation across expansion styles, rather than only the Soft expansion style.
- Collapse swipe handling follows the active landscape rotation.
- The camera-side upright-card layout is enabled in landscape across expansion styles.
- Android application ID changed to `com.dinozaki.island`, so Dinozaki can be installed separately from the original app.
- App, accessibility, and Quick Settings labels changed to Dinozaki.
- Version set to `1.7.4-dinozaki.4` (versionCode 57).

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

- The wide media-player composition is now adaptive at 420 dp and wider; portrait keeps the existing compact composition.
- The landscape media-player layout still needs real-device validation on the X6885.
- Keep this repository private and do not redistribute the derivative or its APK. Preserve upstream author credits and third-party notices.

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

## Private Dinozaki auto-updates — version 1.7.4-dinozaki.4

### App behavior
- The update checker now targets `Kyotaah/priv-dinozaki`, not the original upstream repository.
- The app uses a fine-grained GitHub token restricted to this repository with **Contents: Read-only** permission.
- The token is encrypted with an Android Keystore AES-GCM key and stored locally. It is never printed to logs.
- Background checks remain enabled by default and are rate-limited to once every 3 hours. When a new release is found, Dinozaki can download and verify the APK in the background.
- The app verifies the downloaded APK's package ID, version name, and signing identity before it invokes Android's package installer.
- Android still asks the user to confirm installation. Silent installation is not part of this feature.
- The Authorization header is removed when the GitHub API redirects to a different CDN host.

### Configure private repository access in the app
1. Open **About → Private Dinozaki updates → Connect GitHub**.
2. Create a fine-grained token for **Only select repositories → priv-dinozaki**.
3. Set repository permissions to **Contents: Read-only**, then create and paste the token into the app. Do not share the token in chats or screenshots.
4. Dinozaki encrypts the token locally. Removing the token in Dinozaki does not revoke it at GitHub; revoke it separately in GitHub settings when it is no longer needed.

### Configure stable APK signing in GitHub
Private releases must be signed with one stable key so Android accepts them as updates to the installed package. Add these repository settings:
- Actions secret `KEYSTORE_BASE64`: base64 encoding of a PKCS12 keystore containing alias `island`.
- Actions secret `KEYSTORE_PASSWORD`: the keystore and private-key password.
- Repository variable `SIGNING_CERT_SHA256`: the certificate SHA-256 fingerprint in lowercase hexadecimal without colons.

The workflow verifies the fingerprint before publishing. Keep the keystore and password private; do not commit either into this repository. A release is published only when a pushed tag exactly matches the app version (for example `v1.7.4-dinozaki.4`) or when the owner manually runs the `Сборка APK` workflow with `publish_release=true`. Manual publishing creates the same version tag at the selected workflow commit.

### One-time install migration warning
The current GitHub Actions debug APK uses a temporary runner debug-signing key. A release signed with the stable Dinozaki key cannot update that debug install in place. Switching to the stable release channel requires uninstalling the debug build and installing the first signed release, which removes the app's local settings. After that one-time migration, future releases signed with the same key can update the app in place.

Until the signing secrets and repository variable are configured, tag-based release publishing intentionally stops rather than creating an unsigned or mismatched APK.

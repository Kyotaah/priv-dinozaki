# Dinozaki

Dinozaki is a personal Android customization project built around a Dynamic-Island-style overlay. It adds media controls, notifications, timers, calls, system events, configurable appearance, and XOS-oriented behavior.

## Current development build

- Version: **1.7.4-dinozaki.6** (versionCode 59)
- Application ID: `com.dinozaki.island`
- Android minimum: 8.0 (API 26)
- Main development branch: `claude/dinozaki-visual-redesign`

This repository is private. Debug APKs are temporary test builds, not stable updater releases.

## Build and test

Requires JDK 17 and Android SDK 36.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

A version tag (`v*`) triggers the signed release workflow. It publishes the exact `Dinozaki.apk` asset consumed by the in-app updater. Release signing must be configured first; see [release signing](docs/release-signing.md).

## Settings backup

Export a settings backup from Dinozaki before changing signing keys or reinstalling. A one-time reinstall may be needed when moving from an APK signed with a different certificate.

## Attribution and licenses

This project retains upstream-derived code and third-party components. See [NOTICE](NOTICE) and the license texts in `docs/licenses/` and `app/src/main/assets/third-party/`.

Keep this repository private and do not redistribute builds without confirming the rights and license obligations for all included material.

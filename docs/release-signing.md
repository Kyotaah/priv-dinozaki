# Private release signing

The updater verifies the downloaded APK's package name, version, and signing certificate against the installed Dynamic Rizaki app. A release must therefore keep the same stable signing key from one release to the next.

## Required GitHub Actions secrets

Configure these repository secrets before pushing a `v*` tag:

- `KEYSTORE_BASE64` — base64-encoded PKCS#12 keystore file.
- `KEYSTORE_PASSWORD` — keystore password.
- `KEYSTORE_ALIAS` — alias of the signing key inside the keystore.
- `SIGNING_CERT_SHA256` — SHA-256 certificate fingerprint, with or without colons.
- `KEY_PASSWORD` — optional key password when it differs from the keystore password.

Never put keystore files, passwords, fingerprints intended to be private, GitHub tokens, or their encoded contents into source files, commits, issues, or chat messages. Store them only in the repository's GitHub Actions secrets.

The workflow verifies the certificate fingerprint before signing. It will stop rather than publish an unsigned APK or one signed by a different certificate.

## Release flow

1. Export a Dynamic Rizaki settings backup in the app before making a signing-key transition.
2. Confirm that the stable signing key is the one intended for all future Dynamic Rizaki releases.
3. Configure the required repository secrets.
4. Set `versionName` and `versionCode` in `app/build.gradle.kts`.
5. Push a tag whose name is `v` followed by the exact `versionName`, for example `v1.7.4-dinozaki.7`.
6. The workflow runs tests and lint, builds the release APK, signs it, verifies the APK signature, and creates a private GitHub Release with the asset named `DynamicRizaki.apk`.

The in-app updater checks GitHub Releases, not Actions artifacts. Debug artifacts are for temporary testing only and are not compatible with the stable update channel.

## One-time reinstall warning

An APK signed by a different key cannot update the installed app in place. Android will reject it. Export and verify a settings backup before uninstalling; uninstalling removes app-local data. Do not uninstall until a signed build using the intended stable certificate is ready.

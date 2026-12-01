<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/readme-banner-dark.png">
  <img alt="PixelGuise: One disguise. One app. 只在相簿APP。換個身分。" src="docs/assets/readme-banner-light.png">
</picture>

# PixelGuise

English · [繁體中文](README.zh-TW.md)

PixelGuise is an Xposed module that makes Google Photos see your phone as a Pixel XL or a Pixel 5. It runs only inside Google Photos. Other apps and the system keep your real device identity.

> This is an independent open-source project, not affiliated with or endorsed by Google LLC. It does not forge hardware key attestation, bypass Play Integrity, hide root or evade anything on the server side.

## Before you install

Spoofing a device identity may break the terms of the service you use it with. Google decides backup benefits on its servers and can change or end them at any time, so the risk to your account is yours. Try it with a secondary account first, and keep another copy of photos you care about.

## Requirements

- Android 10 to Android 17 (tested on Android 17)
- A rooted device with an Xposed framework that supports libxposed API 101 or newer (tested with LSPosed 2.2.1)
- Google Photos

## Install

1. Download the APK from [Releases](https://github.com/kizaki-R/PixelGuise/releases/latest) and install it.
2. Enable PixelGuise in your framework manager. The only scope it needs is Google Photos.
3. Open PixelGuise. The framework column should show a connection, and Google Photos should show as authorized.
4. Pick a profile and turn on device spoofing.
5. Force stop Google Photos, then open it again.

## Profiles

| Profile | Backup benefit |
|---|---|
| Pixel XL (default) | Unlimited upload in original quality |
| Pixel 5 | Unlimited upload in Storage saver quality |

Both have been reported working on Android 17 with Google Photos 8.2.1.1030128190. Other versions are untested; see the [compatibility matrix](docs/COMPAT.md) (Traditional Chinese).

You can also import your own profile as JSON. The app validates it before saving.

## In the app

The Google Photos card has buttons for the system app settings, force stop and open. Force stop needs root access for PixelGuise; without it, the button takes you to your root manager.

If something goes wrong, tap the bug icon. There you can record which feature flags and system properties Google Photos asks for, then copy a report with identifying details removed and paste it into an issue.

The interface is available in English, Traditional Chinese and Simplified Chinese. PixelGuise requests no network permission; tap the version badge at the bottom to open the Releases page.

## Build

You need JDK 21 and the Android SDK (including Android 17 / API 37.1).

```bash
./gradlew :core:test :hook:testDebugUnitTest :app:verifyXposedApkDebug :app:lintDebug
```

Release builds are signed when `PIXELGUISE_KEYSTORE_PATH`, `PIXELGUISE_KEYSTORE_PASSWORD`, `PIXELGUISE_KEY_ALIAS` and `PIXELGUISE_KEY_PASSWORD` are set. Without them the release APK is unsigned.

## More

- [Regression checklist for Google Photos updates](docs/REGRESSION.md) (Traditional Chinese)
- [Profile format and sources](docs/PROFILES.md) (Traditional Chinese)

## License

Licensed under the [Apache License 2.0](LICENSE).
Derivative works and forks must retain the attribution statement in [NOTICE](NOTICE) in accordance with Section 4(d) of the license.

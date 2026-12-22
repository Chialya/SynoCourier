<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/titel-dunkel.png">
    <img src="docs/titel.png" width="242" alt="SynoCourier">
  </picture>
</h1>

**🇩🇪 [Deutsche Version](README.md)**

Back up call log and messengers to your Synology NAS automatically.

SynoCourier automatically backs up your call log and messages to your own Synology NAS and restores them when needed. The app is meant for private use: no cloud, no account, no ads and no tracking. Your data only goes to your NAS.

> The app interface is currently available in German only. German labels are quoted below.

## Features

- **Automatic backup:** daily at a chosen time, battery-saving (WorkManager) or exact (AlarmManager), optionally only while charging.
- **Modules:** SMS, call log, Signal and WhatsApp, each can be switched on or off. If one module fails, the others are still backed up.
- **SMS and call log:** back up and restore by year.
- **Comparison:** automatic backups only add new entries, “Jetzt sichern” (back up now) does a full comparison. Signal backups are compared quickly by file count and size.
- **Safe transfer:** new data is first uploaded to a temporary location and verified before it replaces the existing backup. If something goes wrong, the old backup is kept.
- **Restore:** a wizard guides you through the steps. For SMS and call log only missing entries are added. For Signal and WhatsApp you choose between “Nur fehlende Einträge” (only missing entries) and “Vollständiger Ersatz” (full replacement).
- **Overview and log:** permissions, NAS connection and last backup at a glance, all operations in a log (can be saved as a text file).

## 📲 Get it via F-Droid

**Recommended:** add the Chialya F-Droid repository once and updates arrive automatically. Tap on your phone:

<p align="center">
  <a href="https://fdroid.link/#https://chialya.github.io/FDroid-Repository/fdroid/repo?fingerprint=94208AD4C8653C05A89AE233F1CE9675042BC4F81C7D17859355E0921C9487E4"><img src="https://img.shields.io/badge/F--Droid-Add_repository-1976d2?style=for-the-badge&logo=fdroid&logoColor=white" height="48" alt="Add the F-Droid repository"></a>
</p>

Alternatively, download the APK from [GitHub Releases](https://github.com/Chialya/SynoCourier/releases).

## Screenshots

<p align="center">
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01.png" width=180>
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02.png" width=180>
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03.png" width=180>
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04.png" width=180>
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05.png" width=180>
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/06.png" width=180>
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/07.png" width=180>
    <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/08.png" width=180>
</p>

## Privacy and security

- Credentials are stored encrypted on the device (AES-256-GCM, Android Keystore, StrongBox if available).
- Self-signed NAS certificates can optionally be accepted and pinned by fingerprint.
- No ads, no trackers, no external content; the app only connects to your own NAS.
- Only open-source libraries are used.

## Setup

1. On the NAS, create a DSM user with access to a shared folder (File Station).
2. In SynoCourier, open “Verbindungen” (Connections), enter NAS address, port, user name and password, and test the connection.
3. Grant the required permissions under “App-Berechtigungen” (App permissions). Some have to be enabled manually in the app settings because of Android security restrictions. The app takes you there.
4. Under “Backup”, choose the target folder on the NAS and set the schedule and modules.

## Requirements

- Android 16 or newer
- Synology NAS with DSM and File Station, reachable via HTTPS

## Disclaimer

SynoCourier is a privately developed project and is provided without warranty. Check regularly that your backups were created successfully, and keep additional copies.

## License

SynoCourier is **FOSS**: free and open-source software.

Copyright © 2026 Chialya

Licensed under the EUPL: [European Union Public Licence 1.2](LICENSE) (`EUPL-1.2`).

SynoCourier is a private project. Redistribution is not wanted, so please do not pass the app on. This request is non-binding and does not limit your rights under the license.

## Development

Technical documentation for development is in the `AGENTS*.md` files (German). Builds run through the [Android CI](https://github.com/Chialya/SynoCourier/actions/workflows/android-build.yml) workflow and are started manually only.

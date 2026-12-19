# CI & Veröffentlichung

## Signatur
- Dauerhafter Schlüssel (Alias `synocourier`, auch für Shade/Calculator-inator) für Debug **und** Release, damit APKs übereinander installierbar sind. Lokale Debug-Builds ohne Schlüssel: Android-Debug-Keystore.
- Original-JKS auf dem NAS: `/volume1/Software/SynoCourier/keys/synocourier-signing.jks`; offline verschlüsselt sichern. Verlust = keine Updates mehr möglich.
- Secrets: `DSK_SIGNING` (Base64-JKS), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_PASSWORD`, `FDROID_REPO_TOKEN`. Nie auslesen/ausgeben/committen.
- Workflow prüft Zertifikat-SHA-256 `76bc7f61…808a` per `apksigner`.

## Workflow `.github/workflows/android-build.yml` („Android CI“)
- Nur `workflow_dispatch` mit Auswahl `debug`/`release`. Debug-Lauf führt vorher die Unit-Tests aus (`gradle testDebugUnitTest assembleDebug`). Dateiname nicht ändern: `run_number` = versionCode/Build-Nummer gehört zur Datei.
- Push auf main → `commit-check.yml` (eigene Laufnummer, baut nichts). Bei exakter eigener Zeile (grep `^\s*Build-Mode:\s*debug\s*$`) startet er `android-build.yml` mit `mode=debug`. Release nie per Commit.
- Debug: `assembleDebug` → Artifact `SynoCourier-debug-APK` (14 Tage). Release: `assembleRelease` (R8 + Shrink) → `SynoCourier-APK` (30 Tage) → Job `publish-release`.
- Icon-Schritt erzeugt Launcher-Icons aus `res/drawable-nodpi/ic_synocourier_logo.png` und pusht Änderungen auf main (`[skip ci]`).
- Kein Gradle-Wrapper; `setup-gradle` mit fester Gradle-Version. Cache über `setup-gradle` + `org.gradle.caching/parallel=true`. Kein `clean`. SDK: vorinstalliertes SDK, nur `platforms;android-37.0`, `build-tools;37.0.0` nachladen.
- Bei Fehlschlag: letzte 200 Zeilen `build.log` in der Job-Zusammenfassung.
- Claude Code kann per `gh api` Debug-Läufe starten (`POST actions/workflows/android-build.yml/dispatches`, `inputs[mode]=debug`) – nur auf ausdrücklichen Wunsch des Nutzers.

## Veröffentlichung
- `publish-release`: GitHub-Release (Tag `synocourier-build-N`, Titel „SynoCourier – Build N“) hier und in `Chialya/FDroid-Repository`, dann `repository_dispatch` `synocourier-apk-ready`.
- Metadaten: `FDroid-Repository/fdroid/metadata/de.dasuku.synocourier.yml`.
- Releases nur aus `main`.

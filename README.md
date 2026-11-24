# SynoCourier / NASBackupTest

Privates Android-Projekt zum täglichen Backup von SMS und Anrufliste auf eine Synology-NAS.

## Aktueller Stand

Der ursprüngliche lokale Android-Quellcode konnte in den geprüften GitHub-Repositories nicht gefunden werden. Das Android-Projekt wird deshalb anhand der erhaltenen Projektnotizen rekonstruiert. Der Code in diesem Repository ist ein neuer Wiederaufbau und nicht als identischer Stand des verlorenen Projekts zu verstehen.

## Backup-Verhalten

- Mindestversion: Android 16 / API 36.
- Zielplattform derzeit: Android 17 / API 37.
- SMS und Calls werden täglich als vollständiger Snapshot des aktuellen Kalenderjahres gelesen.
- Pro Backup-Lauf entstehen eine SMS-JSON-Datei und eine Calls-JSON-Datei mit Tagesdatum im Namen.
- Es gibt keine Einzeldatei pro SMS und keine inkrementelle Call-ID-Archivierung mehr.
- Ältere NAS-Snapshots werden vorerst nicht automatisch gelöscht.
- Upload zur Synology FileStation über HTTPS; die Session-ID _sid wird als URL-Query-Parameter übergeben.
- Zugangsdaten werden mit AES-256-GCM und Android Keystore verschlüsselt; StrongBox wird versucht, TEE ist Fallback.

Details: docs/SNAPSHOT_STRATEGY.md

## GitHub Actions – APK bauen

Die Workflow-Datei liegt unter .github/workflows/android-build.yml.

Bei jedem Push auf main und auf manuellen Start baut GitHub Actions die Debug-APK und stellt sie als Build-Artefakt für 14 Tage bereit. Android Studio ist für diesen Build nicht erforderlich.

Workflow: https://github.com/Chialya/SynoCourier/actions/workflows/android-build.yml

Nach einem erfolgreichen Lauf:
1. Workflow öffnen.
2. Den neuesten erfolgreichen Lauf auswählen.
3. Unter Artifacts NASBackupTest-debug-APK herunterladen.
4. Die APK-Datei darin ist app-debug.apk.

## Verzeichnis

- app/src/main: Android-Anwendung (Kotlin / Jetpack Compose).
- docs/NASBACKUPTEST_RECOVERY.md: Rekonstruktion der früheren Anforderungen.
- docs/IMPLEMENTATION_NOTES.md: erhaltene Codeausschnitte und Fehlerkorrektur.
- docs/PRIVATE_APK_DISTRIBUTION.md: private APK-Verteilung / Play Protect.
- docs/SNAPSHOT_STRATEGY.md: aktuelle Snapshot-Vorgabe.
- docs/RECOVERY_CHECKLIST.md: Wiederherstellungscheckliste.

## Sicherheit

Dieses Repository ist privat. Keystore-Dateien, Signaturpasswörter, NAS-Zugangsdaten und Tokens gehören trotzdem nicht in Git. Die Release-Signatur muss separat und verschlüsselt gesichert werden.

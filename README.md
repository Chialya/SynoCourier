# SynoCourier

Privates Android-Projekt zum täglichen Backup von SMS und Anrufliste auf eine Synology-NAS.

## Aktueller Stand

Der ursprüngliche lokale Android-Quellcode konnte in den geprüften GitHub-Repositories nicht gefunden werden. Das Android-Projekt wird anhand der gesicherten Projektnotizen rekonstruiert. Der Code in diesem Repository ist ein neuer Wiederaufbau und nicht als identischer Stand des verlorenen Projekts zu verstehen.

## Backup-Verhalten

- Mindestversion: Android 16 / API 36.
- Zielplattform derzeit: Android 17 / API 37.
- SMS und Calls werden täglich als vollständiger Snapshot des aktuellen Kalenderjahres gelesen.
- Pro Backup-Lauf entstehen eine SMS-JSON-Datei und eine Calls-JSON-Datei mit Tagesdatum im Namen.
- Ältere NAS-Snapshots werden vorerst nicht automatisch gelöscht.
- Upload zur Synology FileStation über HTTPS.
- Zugangsdaten werden mit AES-256-GCM und Android Keystore verschlüsselt; StrongBox wird versucht, TEE ist Fallback.

## Paketkennung und Updates

Die Android-Paketkennung lautet `de.dasuku.synocourier`. Dadurch kann SynoCourier parallel zur alten App `de.dasuku.nasbackuptest` installiert werden. Beide Apps sind voneinander unabhängig. Die erste rekonstruierte SynoCourier-Version ist `1.3.0`.

## APK-Build über GitHub Actions

Workflow: https://github.com/Chialya/SynoCourier/actions/workflows/android-build.yml

Builds starten nur manuell („Run workflow“, Auswahl `debug` oder `release`) oder als Debug-Build über eine eigene Commit-Zeile (siehe `AGENTS_CI.md`). Ein Release veröffentlicht die signierte APK hier und im F-Droid-Repository. Die Build-Nummer (`versionCode`) steigt nur bei echten Builds.

Keystore und Passwörter niemals committen oder in Chatnachrichten senden. Details zu Signatur und Secrets: `AGENTS_CI.md`.

# SynoCourier – Projektstatus

Stand: 05.12.2026

## Projektidentität
- GitHub: `Chialya/SynoCourier`
- Arbeitsbranch: `main`
- Android-Paket: `de.dasuku.synocourier`
- Kotlin-Hauptdatei: `app/src/main/java/de/dasuku/nasbackuptest/MainActivity.kt`
- Backup-Manager: `app/src/main/java/de/dasuku/nasbackuptest/backup/BackupManager.kt`
- FileStation-Client: `app/src/main/java/de/dasuku/synocourier/network/SynologyFileStationClient.kt`
- Signal-Synchronisierung: `app/src/main/java/de/dasuku/synocourier/backup/SignalBackupSynchronizer.kt`
- Build-Anzeige exakt: `Version 3 (Build N)`; keine zusätzlichen Unterversionen.

## Letzter live verifizierter GitHub-Stand
- Branch `main`, Commit: `a39b4d10d3ebeecf37734a571f2c6e753fd6e89b`.
- Commit-Nachricht: `Fix FlowRow closing syntax`.
- GitHub-Actions-Build 276, Run-ID `47518995188`: erfolgreich abgeschlossen.
- Run: https://github.com/Chialya/SynoCourier/actions/runs/47518995188
- APK-Artefakt `SynoCourier-APK` vorhanden, Artefakt-ID `15932253162`, nicht abgelaufen; Ablaufdatum 04.01.2027.
- Build-Erfolg und Artefakt wurden am 05.12.2026 live über GitHub geprüft.
- Der Build-Erfolg bestätigt den technischen Workflow, nicht automatisch die manuelle Funktionsprüfung auf dem Android-Gerät.

## Funktionaler Bestand
- DSM-/Synology-FileStation-Anmeldung über Session-Cookie funktioniert; keine wiederholten Trusted-Client-/Login-Einträge.
- SMS- und Anruflisten-Backup funktionieren grundsätzlich.
- Signal-Synchronisierung bleibt ein Fehler-/Optimierungsschwerpunkt.
- Module Anrufliste, SMS und Signal sind standardmäßig deaktiviert; WhatsApp ist sichtbar, aber deaktiviert.
- Signal-Ordnerauswahl ist nur gültig, wenn der ausgewählte letzte Ordner `SignalBackups` heißt.
- Backup-Zeitplan läuft über WorkManager.

## Zuletzt dokumentierte UI-/Backup-Anforderungen
- Wiederherstellungs-Modulkarten: ausgewählter Hintergrund `#E4EAD9`, nicht ausgewählt `#ECE1CE`; grüner Rahmen `#35A853` (2 dp ausgewählt), sonst `#D2C5B1` (1 dp); Schatten 2 dp. Die vier Icons bleiben unverändert.
- Backup-Liste: Datum und Uhrzeit als einzige Textzeile pro Eintrag; nicht-textliche Gestaltung bleibt erhalten.
- SMS- und Anruflisten-Dateinamen enthalten Datum und Uhrzeit. Alte Dateinamen bleiben wiederherstellbar.
- Retentionslogik für SMS/Anrufliste und Signal muss gegen die verbindlichen Regeln in `ENTSCHEIDUNGEN.md` geprüft werden.
- Der Bearbeiten-Button ist gestalterisch freigegeben; genaue Spezifikation steht in `ENTSCHEIDUNGEN.md`.

## Wichtige Infrastruktur
- Synology DS920+, DSM 7.4.1-90080 Update 1, NAS `192.168.0.31`.
- Signaturdatei liegt auf dem NAS unter `/volume1/Software/SynoCourier/keys/synocourier-signing.jks`, Alias `synocourier`.
- GitHub Secret: `DSK_SIGNING`.
- APK soll als GitHub-Actions-Artefakt im üblichen Build-Downloadbereich verfügbar sein.

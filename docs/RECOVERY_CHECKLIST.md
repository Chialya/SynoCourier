# NASBackupTest – Wiederherstellungscheckliste

Diese Liste soll nach einem möglichen Fund des Quellcodes abgearbeitet werden.

## A. Quellcode suchen

- [ ] Windows-Projektordner prüfen: `C:\Users\Daniel\AndroidStudioProjects\NASBackupTest`
- [ ] Papierkorb und Dateiversionsverlauf prüfen.
- [ ] Android-Studio-Projektverlauf, lokale History und Backups prüfen.
- [ ] Lokale Git-Repositories und deren Branches/Stashes prüfen.
- [ ] Alte ZIP-/TGZ-Archive und NAS-Backups prüfen.
- [ ] Vor jeder Reparatur eine unveränderte Kopie in Git sichern.

## B. Mindestbestand an Android-Dateien

- [ ] settings.gradle.kts
- [ ] Root build.gradle.kts
- [ ] gradle/libs.versions.toml (falls verwendet)
- [ ] gradle/wrapper/*
- [ ] app/build.gradle.kts
- [ ] app/src/main/AndroidManifest.xml
- [ ] app/src/main/java/de/dasuku/nasbackuptest/*
- [ ] app/src/main/res/*
- [ ] Tests
- [ ] Proguard-/R8-Regeln
- [ ] Signaturkonfiguration ohne Keystore-Datei und Passwörter

## C. Funktionale Anforderungen

- [ ] DSM-Verbindung über HTTPS / Port 5001
- [ ] FileStation-Session korrekt verwalten
- [ ] `_sid` im URL-Query-Parameter übergeben
- [ ] Upload in `/volume1/Software/NASBackupTest`
- [ ] SMS einzeln als JSON unter `SMS` speichern
- [ ] SMS-Dateinamensschema `YYMMDDHHMM_RN` erhalten
- [ ] Bei Namenskollisionen `_1`, `_2` usw. verwenden
- [ ] Anrufliste in `calls_<Jahr>.json` speichern
- [ ] Anrufe anhand ID inkrementell ergänzen
- [ ] Vorhandenes Archiv bei Parse-/I/O-Fehler nicht still überschreiben
- [ ] Doppelte oder parallele Backup-Läufe absichern
- [ ] Täglicher WorkManager-Backup mit einstellbarer Uhrzeit
- [ ] Optionale Ladebedingung
- [ ] Zugangsdatenspeicherung AES-256-GCM / Android Keystore
- [ ] StrongBox bevorzugen, TEE-Fallback zulassen
- [ ] Sicherheitsniveau zur Laufzeit prüfen und anzeigen

## D. Plattform und Geräte

- [ ] minSdk 36 (Android 16)
- [ ] compileSdk / targetSdk anhand des tatsächlichen Projektstands prüfen
- [ ] Pixel 7 testen
- [ ] Pixel 6a testen
- [ ] Kein StrongBox darf kein Ausschlusskriterium sein

## E. Private APK-Verteilung

- [ ] Eigene dauerhafte Release-Signatur erstellen
- [ ] Keystore sicher extern sichern
- [ ] Release-APK erzeugen und Signatur prüfen
- [ ] Installation über Synology-/Browser-Download testen
- [ ] Play-Protect-Meldung exakt dokumentieren
- [ ] Ursache anhand Manifest, Permissions, APK-Hash, Signatur und Installationsquelle eingrenzen
- [ ] Keine Google-Play-Veröffentlichung als zwingenden Lösungsweg voraussetzen

## F. Vorhandene bekannte Fehler-/Hinweisstelle

- [ ] `BackupManager.kt:119`: Selbstreferenz von `knownIds` im `apply`-Block vermeiden. Korrektur in IMPLEMENTATION_NOTES.md.
- [ ] Danach vollständigen Gradle-Build und Tests ausführen; der Erfolg ist aus dem alten Gespräch nicht bestätigt.

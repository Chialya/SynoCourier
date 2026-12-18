# SynoCourier

Anrufliste und Messenger-Backup automatisch auf ein Synology NAS sichern.

SynoCourier sichert deine Anrufliste und deine Nachrichten (z. B. SMS, Signal, WhatsApp) regelmäßig auf dein eigenes Synology NAS und stellt sie bei Bedarf wieder her. Deine Daten bleiben bei dir: Die Übertragung geht per HTTPS direkt an dein NAS, ohne Server Dritter.

## Funktionen

- **Automatisches Backup:** täglich zu einer festen Uhrzeit, wahlweise energiesparend (WorkManager) oder zeitgenau (AlarmManager), optional nur während des Ladens.
- **Module:** Anrufliste, SMS und Signal-Backups lassen sich einzeln ein- und ausschalten. Weitere Messenger wie WhatsApp sind als Modul vorgesehen.
- **Fortlaufendes Backup:** Auf Wunsch werden nur neue Einträge ergänzt, statt jedes Mal alles neu zu sichern.
- **Sichere Übertragung:** Neue Daten werden zuerst temporär hochgeladen und geprüft. Erst dann ersetzen sie die vorhandene Sicherung. Bei einem Fehler bleibt das alte Backup erhalten.
- **Wiederherstellung:** Ein Assistent führt Schritt für Schritt durch die Wiederherstellung. Du wählst zwischen „Nur fehlende Einträge“ und „Vollständiger Ersatz“. Ein Fortschritt zeigt den Stand, am Ende steht das Ergebnis.
- **Übersicht:** Die Startseite zeigt Berechtigungen, Verbindungsstatus zum NAS, aktivierte Module und das Ergebnis des letzten Backups.
- **Protokoll:** Alle Vorgänge werden protokolliert und lassen sich als Textdatei speichern.

## Screenshots

|Übersicht|Berechtigungen|Verbindung|Backup|
|---|---|---|---|
|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04.png" width="180">|

|Zeitplan und Module|Wiederherstellung: Modul|Methode|Fortschritt|
|---|---|---|---|
|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/06.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/07.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/08.png" width="180">|

|Ergebnis|Protokoll|Über|
|---|---|---|
|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/09.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/10.png" width="180">|<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/11.png" width="180">|

## Datenschutz und Sicherheit

- Zugangsdaten werden verschlüsselt auf dem Gerät gespeichert (AES-256-GCM, Android Keystore, StrongBox wenn verfügbar).
- Selbstsignierte Zertifikate des NAS können optional akzeptiert und per Fingerprint abgesichert werden.
- Es gibt keine Werbung und kein Tracking.

## Einrichtung

1. Auf dem NAS einen DSM-Benutzer mit Zugriff auf einen Freigabeordner (File Station) einrichten.
2. In SynoCourier unter „Verbindungen“ NAS-Adresse, Port, Benutzername und Passwort eintragen und die Verbindung testen.
3. Unter „App-Berechtigungen“ die benötigten Rechte erteilen. Einige müssen wegen der Android-Sicherheitsbeschränkungen manuell in den App-Einstellungen freigegeben werden. Die App führt dich dorthin.
4. Unter „Backup“ Zielordner, Zeitplan und Module wählen.

## Voraussetzungen

- Android 16 oder neuer
- Synology NAS mit DSM und File Station, erreichbar per HTTPS

## Hinweis

SynoCourier ist ein privat entwickeltes Projekt und wird ohne Gewähr bereitgestellt. Prüfe regelmäßig, ob Sicherungen erfolgreich erstellt wurden, und bewahre zusätzliche Sicherungskopien auf.

## Entwicklung

Technische Doku für die Entwicklung steht in den `AGENTS*.md`-Dateien. Builds laufen über den Workflow [Android CI](https://github.com/Chialya/SynoCourier/actions/workflows/android-build.yml) und starten nur manuell.

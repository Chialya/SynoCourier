<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/titel-dunkel.png">
    <img src="docs/titel.png" width="242" alt="SynoCourier">
  </picture>
</h1>

**🇬🇧 [English version](README.en.md)**

Anrufliste und Messenger-Backup automatisch auf ein Synology NAS sichern.

SynoCourier sichert Anrufliste und Nachrichten automatisch auf dein eigenes Synology NAS und stellt sie bei Bedarf wieder her. Die App ist privat gedacht: keine Cloud, kein Konto, keine Werbung und kein Tracking. Deine Daten gehen nur an dein NAS.

## Funktionen

- **Automatisches Backup:** täglich zur gewählten Uhrzeit, energiesparend (WorkManager) oder zeitgenau (AlarmManager), optional nur während des Ladens.
- **Module:** SMS, Anrufliste, Signal und WhatsApp, einzeln ein- und ausschaltbar. Scheitert ein Modul, werden die übrigen trotzdem gesichert.
- **SMS und Anrufliste:** nach Jahren sichern und wiederherstellen.
- **Abgleich:** Automatische Backups ergänzen nur neue Einträge, „Jetzt sichern“ gleicht vollständig ab. Signal-Backups werden schnell über Anzahl und Größe verglichen.
- **Sichere Übertragung:** Neue Daten werden zuerst temporär hochgeladen und geprüft, erst dann ersetzen sie die vorhandene Sicherung. Bei Fehlern bleibt das alte Backup erhalten.
- **Wiederherstellung:** Ein Assistent führt durch die Schritte. Bei SMS und Anrufliste werden nur fehlende Einträge ergänzt. Bei Signal und WhatsApp wählst du zwischen „Nur fehlende Einträge“ und „Vollständiger Ersatz“.
- **Übersicht und Protokoll:** Berechtigungen, NAS-Verbindung und letztes Backup auf einen Blick, alle Vorgänge als Protokoll (als Textdatei speicherbar).

## 📲 Download über F-Droid

**Empfohlen:** die F-Droid-Quelle von Chialya einmal hinzufügen, dann kommen Updates automatisch. Dafür auf dem Handy antippen:

<p align="center">
  <a href="https://fdroid.link/#https://chialya.github.io/FDroid-Repository/fdroid/repo?fingerprint=94208AD4C8653C05A89AE233F1CE9675042BC4F81C7D17859355E0921C9487E4"><img src="https://img.shields.io/badge/F--Droid-Quelle_hinzuf%C3%BCgen-1976d2?style=for-the-badge&logo=fdroid&logoColor=white" height="48" alt="F-Droid-Quelle hinzufügen"></a>
</p>

Alternativ als APK von den [GitHub Releases](https://github.com/Chialya/SynoCourier/releases).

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

## Datenschutz und Sicherheit

- Zugangsdaten werden verschlüsselt auf dem Gerät gespeichert (AES-256-GCM, Android Keystore, StrongBox wenn verfügbar).
- Selbstsignierte Zertifikate des NAS können optional akzeptiert und per Fingerprint abgesichert werden.
- Keine Werbung, keine Tracker, keine externen Inhalte; die App verbindet sich nur mit dem eigenen NAS.
- Es werden ausschließlich Open-Source-Bibliotheken verwendet.

## Einrichtung

1. Auf dem NAS einen DSM-Benutzer mit Zugriff auf einen Freigabeordner (File Station) einrichten.
2. In SynoCourier unter „Verbindungen“ NAS-Adresse, Port, Benutzername und Passwort eintragen und die Verbindung testen.
3. Unter „App-Berechtigungen“ die benötigten Rechte erteilen. Einige müssen wegen der Android-Sicherheitsbeschränkungen manuell in den App-Einstellungen freigegeben werden. Die App führt dich dorthin.
4. Unter „Backup“ den Zielordner auf dem NAS auswählen, Zeitplan und Module festlegen.

## Voraussetzungen

- Android 16 oder neuer
- Synology NAS mit DSM und File Station, erreichbar per HTTPS

## Hinweis

SynoCourier ist ein privat entwickeltes Projekt und wird ohne Gewähr bereitgestellt. Prüfe regelmäßig, ob Sicherungen erfolgreich erstellt wurden, und bewahre zusätzliche Sicherungskopien auf.

## Lizenz

SynoCourier ist **FOSS**: freie, quelloffene Software.

Copyright © 2026 Chialya

Licensed under the EUPL: [European Union Public Licence 1.2](LICENSE) (`EUPL-1.2`).

SynoCourier ist ein privates Projekt. Eine Weiterverbreitung ist unerwünscht, bitte gib die App nicht weiter. Diese Bitte ist unverbindlich und schränkt die Rechte aus der Lizenz nicht ein.

## Entwicklung

Technische Doku für die Entwicklung steht in den `AGENTS*.md`-Dateien. Builds laufen über den Workflow [Android CI](https://github.com/Chialya/SynoCourier/actions/workflows/android-build.yml) und starten nur manuell.

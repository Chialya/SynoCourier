# Status

## Ziel
- Stabile Backup-/Wiederherstellungs-App für SMS, Anrufliste, Signal, WhatsApp.

## Stand
- Baseline 1: `Version 3 (Build 291)`, Commit `431e4ea`, Branch `milestone/v3-build-291` (Rückkehrpunkt, nicht verschieben).
- Aktueller offizieller Release: Build 323 (Tag `synocourier-build-323`), gebaut und auf GitHub veröffentlicht.
- Branch `umbau/modular`: Schritte 1–15 umgesetzt, dazu UI-/Logik-Überarbeitung (Signal-Abgleich, Abbrechen, Ordnerauswahl NAS, Wischen, Menü-Icons). Wartet auf Geräteprüfung durch D vor Merge nach `main`.
- Signal: Abgleich über Anzahl/Größe (kein Hash), Ablauf in `AGENTS_SPEZ.md` › Signal-Backup.
- CI: Build nur manuell (debug/release), Release veröffentlicht automatisch ins F-Droid-Repo.

## Offen
- Modularisierung nach `AGENTS_ARCHITEKTUR.md` läuft (hat Vorrang, siehe `AGENTS.md`).
- Nächste Features (D):
  1. FOSS-Konformität: Lizenz wählen (LICENSE + F-Droid-Metadaten „License“), Quellcode öffentlich machen, dann Über-Seite um „FOSS“ ergänzen. Werbung/Tracker/externe Inhalte: keine; Bibliotheken nur Apache 2.0.
- Retention alter datierter SMS-Dateien (`SMS-Backup-YYYY-MM-DD…`) laut Spez ist nicht umgesetzt.
- WhatsApp: Kopie der Signal-Logik; mit echtem WhatsApp-Backup noch zu prüfen.
- Signal-Sync: Fehler „Software caused connection abort“ (zuletzt beim Auflisten `/home/phonebackup/signalbackups/files/98`) erneut prüfen; Verbindungen wiederverwenden; Performance messen.
- Geräteprüfungen:
  - `SignalBackups/files`: Anlage bei fehlendem Ordner, Bestand bleibt, verständlicher Fehler.
  - Signal neu: Schnellprüfung, gezielte Unterordner, „Signal schreibt“ → Nachlauf nach 5 min; Backup abbrechen.
  - Backup je Modul: SMS-Recht entziehen + „Jetzt sichern“ → übrige Module gesichert, „unvollständig“; Signal schreibt → Nachlauf sichert nur Signal, SMS/Anrufe-Zeilen bleiben.
  - Berechtigungen: Pflicht/optional je aktivem Modul; `WRITE_CALL_LOG` erteilen/entziehen, SMS-Rolle, SAF-Ordner Signal; Statusblock-Buttons nur bei rotem Status aktiv.
  - Wiederherstellung: SMS (Standard-SMS-App, rote Hinweise + Benachrichtigung zum Zurückstellen, nach App-Info wieder Seite 7 mit aktivem „Abschließen“, währenddessen empfangene SMS ist danach in der alten App, mehrere Jahre, zweiter Lauf ergänzt 0; danach „Jetzt sichern“ ohne doppelte SMS), Anrufliste mit mehreren Jahren, WhatsApp; SMS Seite 4 → Zurück → Neustart bzw. Wiederherstellung öffnen führt wieder auf Seite 4, nach Zurückstellen der SMS-App oder ohne begonnene Wiederherstellung nicht; Erinnerung bei jedem Öffnen. Signal/Anrufliste vor dieser Änderung von D geprüft: ok.

# Status

## Ziel
- Stabile Backup-/Wiederherstellungs-App für SMS, Anrufliste, Signal, WhatsApp.

## Stand
- Offizieller Release: Build 323 (Tag `synocourier-build-323`), `main`.
- Entwicklung: Branch `umbau/modular`, letzter Debug-Build 381. Umbau bis auf die Hauptseite fertig (`AGENTS_ARCHITEKTUR.md`), dazu überarbeitete Backup-, Zeitplan- und Wiederherstellungslogik. Merge nach `main` erst nach Geräteprüfung durch D.
- Rückkehrpunkt: Build 291, Commit `431e4ea`, Branch `milestone/v3-build-291` (nicht verschieben).

## Offen
1. Hauptseite (`BackupScreen`) in Seiten + ViewModel zerlegen, danach Merge nach `main`.
2. WhatsApp: Kopie der Signal-Logik; mit echtem WhatsApp-Backup prüfen und anpassen.
3. FOSS-Konformität (Wunsch D): Lizenz wählen (LICENSE + F-Droid-Metadaten „License“), Quellcode öffentlich machen, dann Über-Seite um „FOSS“ ergänzen. Erfüllt: keine Werbung/Tracker/externen Inhalte, Bibliotheken nur Apache 2.0.
4. Alte datierte SMS-Dateien (`SMS-Backup-YYYY-MM-DD…`) aufräumen: Retention laut Spez ist nicht umgesetzt.
5. Signal-Abgleich: Fehler „Software caused connection abort“ (beim Auflisten von `files/98`) erneut prüfen; Verbindungen wiederverwenden; Performance messen.

## Geräteprüfung
- Bestätigt durch D: Zeitplan und NAS-Meldungen (Build 378), Assistent für Signal und Anrufliste (vor der Jahresauswahl), Sperre auf Seite 7 bei SMS (Build 380).
- Offen:
  - Erinnerung Standard-SMS-App: kommt nach Wegwischen und Geräteneustart wieder, verschwindet nach dem Zurückstellen.
  - SMS-Wiederherstellung: mehrere Jahre, zweiter Lauf ergänzt 0, währenddessen empfangene SMS später in der alten App, danach „Jetzt sichern“ ohne doppelte SMS. Seite 4 wird nach App-Neustart nicht gemerkt.
  - Anrufliste mit mehreren Jahren; WhatsApp-Wiederherstellung.
  - Signal: Schnellprüfung, gezielte Unterordner, fehlender Ordner `files`, Backup abbrechen; Signal schreibt → Nachlauf sichert nur Signal, Zeilen für SMS/Anrufe bleiben.
  - Berechtigungen: Pflicht/optional je Modul; `WRITE_CALL_LOG`, SMS-Rolle und Signal-Ordner erteilen/entziehen.

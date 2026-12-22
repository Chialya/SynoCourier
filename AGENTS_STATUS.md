# Status

## Ziel
- Stabile Backup-/Wiederherstellungs-App für SMS, Anrufliste, Signal, WhatsApp.

## Stand
- Offizieller Release: Build 323 (Tag `synocourier-build-323`), `main`.
- Entwicklung: Branch `umbau/modular`, letzter Debug-Build 381. Umbau bis auf die Hauptseite fertig (`AGENTS_ARCHITEKTUR.md`), dazu überarbeitete Backup-, Zeitplan- und Wiederherstellungslogik. Merge nach `main` erst nach Geräteprüfung durch D.
- Rückkehrpunkt: Build 291, Commit `431e4ea`, Branch `milestone/v3-build-291` (nicht verschieben).

## Offen
1. Reihenfolge (D): Hauptseiten-Umbau (Branch `umbau/hauptseite`) testen → alle Branches auf `main` → D veröffentlicht das Repository (vorher Historie auf Geheimnisse prüfen) → Release → restliche Intensivtests → Einreichung bei F-Droid.
2. FOSS-Konformität (Wunsch D): Lizenz EUPL-1.2 eingetragen (LICENSE, README). F-Droid-Metadaten ebenfalls. Noch: Quellcode öffentlich machen, dann Über-Seite um „FOSS“ ergänzen. Erfüllt: keine Werbung/Tracker/externen Inhalte, Bibliotheken nur Apache 2.0.
3. Signal-Abgleich: Fehler „Software caused connection abort“ (beim Auflisten von `files/98`) erneut prüfen; Verbindungen wiederverwenden; Performance messen.
4. Assistent Seite 2 überdenken (D): mehrere Backups/Jahre gleichzeitig wählbar, gedacht war eines pro Vorgang. Vorerst so lassen.
5. WhatsApp (zuletzt, Entscheidung D): Kopie der Signal-Logik; mit echtem WhatsApp-Backup prüfen und anpassen.

## Geräteprüfung
- Bestätigt durch D: Zeitplan und NAS-Meldungen (Build 378), Assistent für Signal und Anrufliste (vor der Jahresauswahl), Sperre auf Seite 7 bei SMS (Build 380), SMS-Erinnerung (auch nach „Beenden erzwingen“), Seite 4 nicht gemerkt, keine doppelten SMS, Zurücksetzen des aktuellen Jahres (Build 381).
- Offen:
  - SMS-Wiederherstellung: mehrere Jahre; SMS, die bei Courier als Standard-SMS-App eingeht, später in der alten App.
  - Anrufliste mit mehreren Jahren; WhatsApp-Wiederherstellung.
  - Signal: Schnellprüfung, gezielte Unterordner, fehlender Ordner `files`, Backup abbrechen; Signal schreibt → Nachlauf sichert nur Signal, Zeilen für SMS/Anrufe bleiben.
  - Berechtigungen: Pflicht/optional je Modul; `WRITE_CALL_LOG`, SMS-Rolle und Signal-Ordner erteilen/entziehen.

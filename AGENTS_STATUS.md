# Status

## Ziel
- Stabile Backup-/Wiederherstellungs-App für SMS, Anrufliste, Signal, WhatsApp.

## Stand
- Offizieller Release: Build 323 (Tag `synocourier-build-323`), `main`.
- Entwicklung: `main`. Umbau abgeschlossen und zusammengeführt (Stand Debug-Build 382, Hauptseite von D flüchtig geprüft).
- Rückkehrpunkt: Build 291, Commit `431e4ea`, Branch `milestone/v3-build-291` (nicht verschieben).

## Offen
1. Reihenfolge (D): Repository ist öffentlich (Historie geprüft, keine Produktiv-Geheimnisse) → Release → restliche Intensivtests → Einreichung bei F-Droid.
2. FOSS-Konformität (Wunsch D): Lizenz EUPL-1.2 (LICENSE, README, F-Droid-Metadaten), Quellcode öffentlich. Über-Seite und F-Droid-Beschreibung nennen FOSS (noch in keinem Build).
3. Signal-Abgleich: Fehler „Software caused connection abort“ (beim Auflisten von `files/98`) erneut prüfen; Verbindungen wiederverwenden; Performance messen.
4. Assistent Seite 2 überdenken (D): mehrere Backups/Jahre gleichzeitig wählbar, gedacht war eines pro Vorgang. Vorerst so lassen.
5. WhatsApp: Sicherung des kompletten Ordners umgesetzt; Geräteprüfung offen. Ob WhatsApp den zurückgespielten Stand annimmt, ist nicht bewiesen.

6. Sprachen (D): README und F-Droid-Texte gibt es auf Deutsch und Englisch. App für Sprachdateien vorbereitet (Debug-Build 385 erfolgreich, Geräteprüfung offen): alle Anzeigetexte in `res/values/strings.xml`, vorerst Deutsch. Offen: englische Übersetzung; danach Englisch als Standard in `values`, Deutsch in `values-de`, `unqualifiedResLocale=en`. Dann „German only“ in `README.en.md` und en-US-Beschreibung entfernen. Englische Screenshots reicht D dann nach.

## Geräteprüfung
- Bestätigt durch D: Zeitplan und NAS-Meldungen (Build 378), Assistent für Signal und Anrufliste (vor der Jahresauswahl), Sperre auf Seite 7 bei SMS (Build 380), SMS-Erinnerung (auch nach „Beenden erzwingen“), Seite 4 nicht gemerkt, keine doppelten SMS, Zurücksetzen des aktuellen Jahres (Build 381).
- Offen:
  - SMS-Wiederherstellung: mehrere Jahre; SMS, die bei Courier als Standard-SMS-App eingeht, später in der alten App.
  - Anrufliste mit mehreren Jahren; WhatsApp-Wiederherstellung.
  - Signal: Schnellprüfung, gezielte Unterordner, fehlender Ordner `files`, Backup abbrechen; Signal schreibt → Nachlauf sichert nur Signal, Zeilen für SMS/Anrufe bleiben.
  - „Nur über WLAN“ an/aus: Warten auf Netz, Benachrichtigung „Backup wartet“ und deren Verschwinden; Log-Upload nachts ohne Ladekabel.
  - Berechtigungen: Pflicht/optional je Modul; `WRITE_CALL_LOG`, SMS-Rolle und Signal-Ordner erteilen/entziehen.

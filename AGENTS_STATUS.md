# Status

## Ziel
- Stabile Backup-/Wiederherstellungs-App für SMS, Anrufliste, Signal (WhatsApp später, separat freizugeben).

## Stand
- Baseline 1: `Version 3 (Build 291)`, Commit `431e4ea`, Branch `milestone/v3-build-291` (Rückkehrpunkt, nicht verschieben).
- Aktueller offizieller Release: Build 323 (Tag `synocourier-build-323`), gebaut und auf GitHub veröffentlicht.
- Signal: Abgleich über Dateianzahl/-größe (kein Hash). Anlage `SignalBackups/files` ist im Code umgesetzt (`SignalBackupSynchronizer.kt`).
- CI: Build nur manuell (debug/release), Release veröffentlicht automatisch ins F-Droid-Repo.

## Offen
- Modularisierung nach `AGENTS_ARCHITEKTUR.md` läuft (hat Vorrang, siehe `AGENTS.md`).
- Feature-Liste D (20.12.):
  1. Backup-Logik aller Module auf Stimmigkeit prüfen.
  2. Backup › Einstellungen: Hinweis oben zu automatisch vs. manuell (Jetzt sichern) prüfen/überarbeiten.
  3. Wiederherstellung fertigstellen: SMS aktivieren; Seite 2 Jahresauswahl (SMS + Anrufliste); Seite 3 „Nur fehlende Einträge“ (SMS + Anrufliste); finale Scharfschaltung.
  4. Neue Seite „Benachrichtigungen“: wann der Benutzer benachrichtigt wird, neu festlegen.
- Retention alter datierter SMS-Dateien (`SMS-Backup-YYYY-MM-DD…`) laut Spez ist nicht umgesetzt.
- Wiederherstellungsassistent: echte SMS-Wiederherstellung fehlt noch (bisher simuliert); WhatsApp später separat.
- Signal-Sync: Fehler „Software caused connection abort“ (zuletzt beim Auflisten `/home/phonebackup/signalbackups/files/98`) erneut prüfen; Verbindungen wiederverwenden; Performance messen.
- Signal-Retention Fall A/B gegen `SignalBackupSynchronizer.kt` prüfen (Fall B darf nicht ≥3 Tage auf NAS lassen).
- Geräteprüfungen:
  - `SignalBackups/files`: Anlage bei fehlendem Ordner, Bestand bleibt, verständlicher Fehler.
  - Berechtigungen: Pflicht/optional je aktivem Modul; `WRITE_CALL_LOG` erteilen/entziehen, SMS-Rolle, SAF-Ordner Signal; Statusblock-Buttons nur bei rotem Status aktiv.
  - Wiederherstellungsassistent: Seite 4 überspringt erfüllte Voraussetzung; Seite 5 Warnfarben, Countdown, Abstände; Fortschritt + Ergebnis; Anrufliste ohne Methodenauswahl.

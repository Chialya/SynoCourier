# Status

## Ziel
- Stabile Backup-/Wiederherstellungs-App für SMS, Anrufliste, Signal (WhatsApp später, separat freizugeben).

## Stand
- Baseline 1: `Version 3 (Build 291)`, Commit `431e4ea`, Branch `milestone/v3-build-291` (Rückkehrpunkt, nicht verschieben). Geräteprüfung von Build 291 nicht bestätigt.
- `main` enthält danach u. a.: Berechtigungs-Statusblock, Wiederherstellungsassistent (Seiten 2–7, Fortschritt/Ergebnis simuliert außer Signal und Anrufliste), echte Signal-Wiederherstellung inkl. Diagnoseprotokoll, Jahresdateien SMS/Anrufliste, `SignalBackups/files`-Anlage.
- Code implementiert, **letzter erfolgreicher Build und Geräteprüfung dieser Änderungen offen** (Build-315-Kompilierfehler behoben, noch nicht gebaut).
- CI umgestellt: Build nur manuell (debug/release), Release veröffentlicht automatisch ins F-Droid-Repo.

## Offen
- Build-291-APK dauerhaft außerhalb der GitHub-Artefakte sichern (Artefakt läuft 05.01.2027 ab).
- Build des aktuellen `main` und APK prüfen.
- Signal-Sync: Fehler „Software caused connection abort“ beim Auflisten `/home/phonebackup/signalbackups/files/98` eingrenzen; Verbindungen wiederverwenden; Performance messen (vorher 11–15 s für alle Module); MD5 statt SHA-256.
- Signal-Retention Fall A/B gegen `SignalBackupSynchronizer.kt` prüfen (Fall B darf nicht ≥3 Tage auf NAS lassen). Zwei-Tage-Retention nur für alte datierte SMS-Dateien, nie für Jahresdateien.
- Geräteprüfungen:
  - Berechtigungen: `WRITE_CALL_LOG` erteilen/entziehen (nach Prozessende `DENIED`), SMS-Rolle, SAF-Ordner Signal; Statusblock-Buttons (56×34 dp, Radius 17, Rahmen 2, Icon 18) nur bei rotem Status aktiv.
  - Wiederherstellungsassistent: Seite 4 überspringt erfüllte Voraussetzung; Seite 5 Warnfarben (#B3261E / #B26A00), Countdown 10→0, Abstände 14/12/21 dp; Fortschritt + Ergebnis (Erfolg/Fehler-Schalter); Anrufliste ohne Methodenauswahl, Jahr vor Datum.
  - Signal-Wiederherstellung: nur fehlende ergänzen, vollständiger Ersatz ersetzt abweichende Dateien, fremde lokale Dateien bleiben; Abbruch/Wiederaufnahme; DNS-Fehler; Log kompakt und nur aktueller Lauf.
  - Jahresdateien: beide Modi, manuell = automatisch, gleiche Zeitstempel/Mehrfachwerte, Upload-Abbruch erhält alte Datei, Jahreswechsel (Eintrag 31.12.), numerische Textfelder.
  - `SignalBackups/files`: Anlage bei leerem Ziel, Bestand bleibt, verständlicher Fehler bei Fehlschlag.
- Vor erstem Test der neuen Anruflisten-Umsetzung alte Anruflisten-Backups auf dem NAS entfernen (Nutzer).
- Nach echter Wiederherstellung prüfen, ob temporäre Rechte sicher widerrufen werden können.

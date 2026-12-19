# SynoCourier – KI-Index (toolneutral)

Privates Android-Projekt: Backup von SMS, Anrufliste und Signal-Backups auf ein Synology-NAS inkl. Wiederherstellung. Paket `de.dasuku.synocourier`, Veröffentlichung über eigenes F-Droid-Repo.

## Laufende Überarbeitung (Vorrang)
- App wird nach `AGENTS_ARCHITEKTUR.md` (Abschnitt 4) schrittweise modularisiert – **nur auf Branch `umbau/modular`**; `main` bleibt stabil für Releases, Zusammenführung erst nach Geräteprüfung durch D. Debug-Builds des Branches nur manuell (`workflow_dispatch` mit `ref=umbau/modular`); Commit-Check läuft dort nicht. **Bis zum Abschluss keine anderen Code-Änderungen dazwischen** (keine Features/Fixes außerhalb des Plans), außer D gibt sie ausdrücklich frei.
- Vor jeder Arbeit `AGENTS_ARCHITEKTUR.md` lesen; Fortschritt dort in der Spalte „Status“ pflegen.

## Dateien (nur gezielt lesen)
- `AGENTS_REGELN.md` – feste Regeln. **Immer lesen.**
- `AGENTS_STATUS.md` – Stand, Baseline, offene Punkte. Bei inhaltlichen Aufträgen.
- `AGENTS_WISSEN.md` – Technik, Dateien, Rahmenbedingungen. Bei Bedarf.
- `AGENTS_SPEZ.md` – verbindliche UI-/Fachspezifikation (groß!). Nur den betroffenen Abschnitt per Überschrift/grep lesen.
- `AGENTS_CI.md` – CI, Signatur, Release/F-Droid. Nur bei CI-/Release-Themen.
- `AGENTS_ARCHITEKTUR.md` – Architekturanalyse, Zielarchitektur, Umsetzungsplan mit Status. Während der Überarbeitung immer.

## Doku-Pflege
- Historie steht in der Commit-Historie (`git log`), nicht in den MD-Dateien.
- Veraltetes ersetzen, nichts anhängen. Keine Build-Listen, keine datierten Änderungsblöcke.
- Nach jeder Änderung nur die betroffene Zeile in der passenden Datei anpassen.

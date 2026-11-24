# NASBackupTest – neue Snapshot-Strategie

Diese Vorgabe ersetzt die frühere Archivierung einzelner SMS-Dateien und die inkrementelle Ergänzung der Call-Jahresdatei.

## Ziel

Die App ist ein Backup-Werkzeug und kein dauerhaftes Einzelarchiv. Sie soll den Datenbestand des Telefons für das **aktuelle Kalenderjahr** täglich als vollständigen Snapshot auf die Synology spiegeln.

## Inhalt eines Snapshots

Je Backup-Lauf werden zwei vollständige JSON-Dateien erzeugt:

- SMS: alle auf dem Gerät vorhandenen SMS des aktuellen Kalenderjahres
- Calls: alle auf dem Gerät vorhandenen Anrufe des aktuellen Kalenderjahres

Es wird nicht mehr anhand einer einzelnen SMS-Datei oder Call-ID inkrementell angehängt. Der Snapshot wird bei jedem Lauf aus dem aktuellen Gerätebestand neu erstellt.

Daraus folgt:
- Ein auf dem Gerät gelöschter Eintrag ist in der nächsten Sicherung nicht mehr enthalten.
- Ein neu hinzugekommener Eintrag ist in der nächsten Sicherung enthalten.
- Ältere Kalenderjahre werden nicht in den aktuellen Snapshot gemischt.
- Vorhandene NAS-Snapshots früherer Tage bleiben vorerst erhalten.

## Dateinamen

Tägliche Versionen mit Datum im lokalen Geräte-Zeitzonenformat:

- SMS/sms_2026_20261124.json
- Calls/calls_2026_20261124.json

Dabei ist 2026 das Datenjahr und 20261124 das Datum des Backup-Laufs. Bei einem erneuten Lauf am selben Tag wird dieselbe Datei überschrieben; ein zweiter Lauf erzeugt somit keine unnötige zusätzliche Tagesversion.

Die Jahreszahl und das Backup-Datum werden dynamisch gebildet. Am Jahreswechsel beginnt automatisch ein neues aktuelles Jahresarchiv.

## Aufbewahrung

Zunächst erfolgt **keine automatische Bereinigung**. Alle täglichen Snapshot-Dateien bleiben auf der NAS liegen.

Die spätere Aufbewahrungsregel soll die jeweils zwei neuesten gültigen SMS- und Calls-Snapshots behalten. Diese Bereinigung wird ausdrücklich erst in einem späteren Schritt implementiert und darf nicht Bestandteil der ersten Rekonstruktion sein.

## JSON-Grundstruktur

Jede Datei enthält:
- formatVersion
- dataset (sms oder calls)
- year
- createdAt (Unix-Zeit in Millisekunden)
- timeZone
- recordCount
- records (vollständige vom Android-ContentProvider gelieferte Felder)

Die Rohfelder werden nach Möglichkeit erhalten, damit beim Export keine nützlichen Geräteinformationen verloren gehen.

## NAS-Ziel

Bekanntes NAS-Zielverzeichnis:
 /volume1/Software/NASBackupTest

FileStation-Pfade sind relativ zur Freigabe, beispielsweise:
 /Software/NASBackupTest/SMS
 /Software/NASBackupTest/Calls

Der Synology FileStation Session-Parameter _sid muss bei Upload-Anfragen als URL-Query-Parameter übergeben werden.

## Bewusste Abgrenzung

- Kein Einzeldatei-Archiv pro SMS.
- Keine inkrementelle Call-ID-Logik.
- Keine Bereinigung älterer Tagesversionen im ersten Schritt.
- Kein Restore-/Importvorgang im ersten Wiederaufbau.

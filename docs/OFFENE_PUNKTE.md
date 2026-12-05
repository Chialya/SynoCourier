# SynoCourier – Offene Punkte und Prüfaufträge

Stand: 05.12.2026

## Priorität 1 – Signal-Synchronisierung
- [ ] Fehler bei der NAS-Neuauflistung von `/home/phonebackup/signalbackups/files/98` mit „Software caused connection abort“ erneut anhand aktueller Logs prüfen.
- [ ] HTTPS-Verbindungen nach Möglichkeit wiederverwenden und unnötige Verbindungsaufbauten vermeiden; HTTP/2 ist bislang nicht als umgesetzt bestätigt.
- [ ] Performance bei unveränderten Daten erneut messen; zuvor lagen alle drei Module zusammen bei etwa 11–15 Sekunden.
- [ ] Append-/neue-Dateien-orientierten Abgleich prüfen und umsetzen, sofern der aktuelle Code dies noch nicht zuverlässig erledigt.
- [ ] DS-file-MD5 bevorzugen, sofern verfügbar und zuverlässig; unnötige vollständige SHA-256-Prüfungen vermeiden.
- [ ] Bei Unsicherheit niemals Daten löschen; bei Transfer-/Verifikationsfehlern vorhandene NAS-Backups erhalten.

## Priorität 2 – Retention-Code fachlich verifizieren
- [ ] `SignalBackupSynchronizer.kt`: Auswahl der lokalen Backupordner und Retention gegen beide verbindlichen Fälle in `ENTSCHEIDUNGEN.md` prüfen.
- [ ] Signal-Fall A: zwei lokale Signal-Backups desselben Tages; beide lokalen Backups bleiben, höchstens zwei Backups dieses Tages; vorheriger Backup-Tag bleibt erhalten; ältere Tage werden entfernt.
- [ ] Signal-Fall B: zwei lokale Signal-Backups unterschiedlicher Tage; beide vollständig auf NAS aktualisieren; danach exakt diese beiden Tage behalten, ältere NAS-Daten entfernen.
- [ ] Sicherstellen, dass Fall B nicht unbeabsichtigt drei oder mehr Tage auf dem NAS belässt.
- [ ] Übertragung und Verifikation müssen vor jeder Löschung abgeschlossen sein.
- [ ] `BackupManager.kt`: pro SMS-/Anruflisten-Tag nur das neueste Backup behalten; zwei jüngste tatsächlich vorhandene Tage behalten; ältesten Tag erst löschen, wenn ein neuer Backup-Tag hinzukommt.

## Priorität 3 – UI und Kompatibilität prüfen
- [ ] Seite 1: alle vier Logos/Icons vorhanden, unverändert und korrekt zugeordnet; Kartenfarben/Rahmen/Schatten wie freigegeben.
- [ ] Seite 2: ausschließlich die Textzeilen verändert; Modul-Icons, Statuspunkte und komplette Kartenoptik unverändert.
- [ ] Neue SMS-/Call-Dateinamen mit Datum und Uhrzeit korrekt erzeugt.
- [ ] Wiederherstellung alter date-only-Dateinamen weiterhin möglich.
- [ ] Bei neuen Dateinamen Zeit aus dem Dateinamen; bei alten SMS-/Call-Dateien Zeit aus NAS-Erstellungszeit.
- [ ] Signal-Zeit aus Ordnername `signal-backup-YYYY-MM-DD-HH-MM-SS`.
- [ ] Den freigegebenen Bearbeiten-Button anhand der exakten Spezifikation in `ENTSCHEIDUNGEN.md` prüfen.

## Prozesshinweis
Keine dieser Prüfungen löst automatisch einen Commit oder Build aus. Änderungen sammeln und erst nach ausdrücklicher Freigabe gemeinsam committen und bauen.

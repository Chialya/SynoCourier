# SynoCourier – Offene Punkte und Prüfaufträge

Stand: 07.12.2026

## Aktueller Stand – 07.12.2026
- [x] Signal-Wiederherstellung für „Nur fehlende Einträge“ implementiert: ausgewählter `signal-backup-...`-Ordner plus gemeinsamer `files`-Ordner einschließlich Unterordner.
- [x] Vorhandene lokale Dateien unverändert lassen; keine vorhandenen Dateien überschreiben oder löschen.
- [x] Jede übertragene Datei anhand ihrer Größe prüfen.
- [ ] Build und Signaturprüfung durchführen.
- [ ] Auf dem Gerät mit bereits teilweise vorhandenen lokalen Dateien testen.
- [ ] Fehler-/Abbruchfall prüfen und bestätigen, dass vorhandene lokale Dateien unverändert bleiben.
- [ ] Nach erfolgreicher Bereitstellung Signal öffnen und den Import innerhalb von Signal durchführen.

## Priorität 1 – Signal-Wiederherstellung prüfen
- [ ] Den aktuellen Stand auf `development/next` bauen und Signatur sowie APK-Artefakt prüfen.
- [ ] Signal-Wiederherstellung mit einem NAS-Backup testen, dessen datierter `signal-backup-...`-Ordner und gemeinsamer `files`-Ordner sowohl neue als auch lokal bereits vorhandene Dateien enthalten.
- [ ] Prüfen, dass vorhandene lokale Dateien unverändert bleiben und ausschließlich fehlende Dateien ergänzt werden.
- [ ] Fehler-/Abbruchfall testen; bereits vorhandene Dateien und bereits erfolgreich ergänzte Dateien müssen erhalten bleiben.
- [ ] Nach erfolgreicher Bereitstellung Signal öffnen und den Import innerhalb von Signal durchführen.
- [ ] Ergebnis der manuellen Geräteprüfung in `PROJEKTSTATUS.md` dokumentieren.

## Priorität 2 – Signal-Synchronisierung
- [ ] Fehler bei der NAS-Neuauflistung von `/home/phonebackup/signalbackups/files/98` mit „Software caused connection abort“ anhand aktueller Logs reproduzieren und eingrenzen.
- [ ] HTTPS-Verbindungen nach Möglichkeit wiederverwenden und unnötige Verbindungsaufbauten vermeiden. HTTP/2 ist bislang nicht als umgesetzt bestätigt.
- [ ] Performance bei unveränderten Daten erneut messen; zuvor lagen alle drei Module zusammen bei etwa 11–15 Sekunden.
- [ ] Den Abgleich auf neue bzw. append-only hinzugekommene Signal-Dateien optimieren, sofern der aktuelle Code dies noch nicht zuverlässig erledigt.
- [ ] DS-file-MD5 bevorzugen, sofern verfügbar und zuverlässig; unnötige vollständige SHA-256-Prüfungen vermeiden.
- [ ] Bei Unsicherheit niemals Daten löschen. Bei Übertragungs- oder Verifikationsfehlern vorhandene NAS-Backups erhalten.

## Priorität 3 – Retention und Wiederherstellung verifizieren
- [ ] `SignalBackupSynchronizer.kt`: lokale Backupauswahl und Retention gegen beide verbindlichen Fälle in `ENTSCHEIDUNGEN.md` prüfen.
- [ ] Signal-Fall A (zwei lokale Backups desselben Tages): beide Backups dieses Tages berücksichtigen, vorherigen Backup-Tag erhalten und ältere Tage nur nach erfolgreicher Übertragung und Verifikation entfernen.
- [ ] Signal-Fall B (zwei lokale Backups unterschiedlicher Tage): genau diese beiden Tage vollständig auf dem NAS aktualisieren und ältere NAS-Daten erst nach erfolgreicher Verifikation entfernen.
- [ ] Sicherstellen, dass Fall B nicht unbeabsichtigt drei oder mehr Backup-Tage auf dem NAS belässt.
- [ ] `BackupManager.kt`: SMS-/Anruflisten-Retention gegen die Regel „zwei jüngste tatsächlich vorhandene Backup-Tage“ prüfen.
- [ ] Wiederherstellung sowohl mit alten date-only-Dateinamen als auch mit neuen Datum-Uhrzeit-Dateinamen prüfen.

## Entwicklungsbranch
- [ ] Die aktuellen Änderungen auf `development/next` bauen und das Ergebnis prüfen.
- [ ] Startprüfung der Hintergrundvoraussetzungen nach App-Neustart und Rückkehr aus den Android-Einstellungen auf dem Gerät testen.
- [ ] Prüfen, dass ein bereits aktivierter Zeitplan bei vollständig erfüllten Voraussetzungen nicht voreilig ausgesetzt wird und bei tatsächlich fehlenden Voraussetzungen gesperrt bleibt.
- [ ] Beide Statuszeilen auf vollständige Alpha-Darstellung (0,45), weiße Symbole und deaktivierte Buttons prüfen.
- [ ] `WRITE_CALL_LOG`-Widerrufsantrag testen: Hinweis erscheint sofort, Zeile und Button werden blass/deaktiviert, Hinweis verschwindet nach App-Neustart bei tatsächlich entzogenem Recht.
- [ ] Nach erfolgreicher Prüfung und ausdrücklicher Freigabe die Änderungen in `main` integrieren.

## Prozessregeln
- Offene Prüfpunkte lösen weder automatisch einen Commit noch einen Build aus.
- Codeänderungen zunächst sammeln. Commit und Build erst nach ausdrücklicher Freigabe.
- Für den aktuellen Berechtigungs-/Statusblock-Stand ist der gemeinsame Commit erstellt; Build und manuelle Geräteprüfung sind weiterhin offen.
- Status stets getrennt dokumentieren: Code implementiert, Build erfolgreich, manuelle Geräteprüfung abgeschlossen.

## Wiederherstellung – Seite 4 und Berechtigungstest
- [ ] Testseite öffnen und den angezeigten `WRITE_CALL_LOG`-Status mit Android abgleichen.
- [ ] „Recht erteilen“ testen und prüfen, ob Android die Berechtigung durch die aktuelle APK-Installationsquelle freigibt.
- [ ] „Recht entfernen“ testen, App-Prozess vollständig beenden und nach erneutem Start den Status `DENIED` prüfen.
- [ ] Auf Seite 4 ausschließlich den farbigen Chip-Rahmen prüfen; alle übrigen Abläufe und Inhalte bleiben unverändert.
- [ ] SMS-Rollenwechsel über den Android-Systemdialog testen und nach der Testwiederherstellung die ursprüngliche SMS-App manuell zurückstellen.
- [ ] Signal-Prüfung mit gültigem, fehlendem und widerrufenem SAF-Ordnerzugriff testen.
- [ ] Prüfen, dass Seite 4 bei bereits erfüllter Voraussetzung übersprungen wird und ausschließlich die Voraussetzung des ausgewählten Moduls bewertet.
- [ ] Nach Implementierung der echten Wiederherstellung prüfen, ob temporär benötigte Runtime-Berechtigungen nach erfolgreichem Abschluss sicher widerrufen werden können.
- [ ] WhatsApp-Ordnerprüfung erst aktivieren, wenn das WhatsApp-Modul samt separater Ordnerauswahl freigegeben wird.

- [ ] Neuen rein informativen Statusblock auf „App-Berechtigungen“ auf dem Gerät prüfen: Standard-SMS-Rolle und `WRITE_CALL_LOG` jeweils unabhängig und mit inverser Farbgebung.
- [ ] Prüfen, dass diese Anzeigen weder die Startseiten-Gesamtanzeige noch die automatische Backup-Freigabe beeinflussen.

- [ ] Statusblock auf „App-Berechtigungen“ prüfen: Bearbeiten-Button nur bei rotem SMS-Rollenstatus aktiv; Android-Auswahldialog öffnet sich.
- [ ] Mülleimer-Button nur bei rotem `WRITE_CALL_LOG`-Status aktiv; Widerruf nach Prozessende und erneutem App-Start als „Nicht erteilt“ prüfen.
- [ ] Beide Buttons bei grünem Status auf ausgegraute Darstellung und fehlende Bedienbarkeit prüfen.
- [ ] Button-Maße (56 × 34 dp), Radius (17 dp), Rahmen (2 dp), Farben und Symbolgröße (18 dp) prüfen; übriges Statusblock-Design unverändert.


## UI-Bereinigung – Wiederherstellung und Berechtigungsstatus
- [ ] Auf dem Wiederherstellungsablauf prüfen, dass nur die obere Überschrift „Berechtigungen“ über den sechs grünen Fortschrittsbalken steht und die doppelte Überschrift darunter entfällt.
- [ ] Prüfen, dass Modul-Icon, Status-Chip, Berechtigungsaktion und Weiter-Button unverändert funktionieren.
- [ ] Auf „App-Berechtigungen“ die Blocküberschrift „Wiederherstellung“ und den Eintrag „Standard SMS-App“ prüfen.
- [ ] Den reservierten 16-dp-Hinweisbereich bei ausgeblendetem und eingeblendetem Widerrufshinweis prüfen; der rote Text muss oberhalb der Systemnavigation sichtbar bleiben.
- [ ] Prüfen, dass die Testseite nicht mehr im Menü erscheint und keine Testseiten-Inhalte mehr erreichbar sind.
- [ ] Sicherstellen, dass die reguläre WRITE_CALL_LOG-Statusanzeige und der Widerrufsbutton weiterhin funktionieren.
- Schriftgrößen und Schriftstärken bleiben unverändert.


## Wiederherstellungsseite 5 – Build 303 und Layoutkorrektur
- [ ] Weißen Informationsblock direkt unter den sechs grünen Fortschrittsbalken prüfen: Modul, Backup-Datum mit Uhrzeit und Wiederherstellungsmethode müssen der Auswahl entsprechen.
- [ ] Warndreieck mit abgerundeter, nicht ausgefüllter Kontur und mittigem Ausrufezeichen in 84 dp prüfen.
- [ ] Warntext und Symbolfarbe beim vollständigen Ersatz rot (#B3261E), bei der Methode „Nur fehlende Einträge“ orange (#B26A00) prüfen.
- [ ] Beide Warntexte wortgetreu mit den freigegebenen Formulierungen vergleichen.
- [ ] Countdown 10 bis 0 prüfen; währenddessen darf ausschließlich die 24-sp-Zahl sichtbar sein und der Wischregler erst danach bedienbar werden.
- [ ] Nach Countdown-Ende ausschließlich „Zum Starten wischen“ mit unveränderter Schriftgröße 15 sp anzeigen.
- [ ] Die drei sichtbaren Abstände Informationsblock → Warnsymbol, Warnsymbol → Warntext und Warntext → Swipe-Regler mit jeweils ungefähr 21 dp prüfen (Compose-Abstände: 14 / 12 / 21 dp).
- [ ] Bestätigen, dass das Wischen weiterhin nur „Ablauf simuliert“ öffnet und keinerlei Daten auf dem Handy oder NAS verändert.
- Quellcode vor der Änderung: `docs/recovery/WIEDERHERSTELLUNG_SEITE_5_BUILD_299.md`.
- Status der Korrektur vom 07.12.2026: Code implementiert und committet; Build ausstehend; manuelle Geräteprüfung offen.


## Wiederherstellungsassistent – Ergebnisgestaltung Seiten 3, 5 und 6
- [ ] Seite 3 prüfen: Die zusätzliche Zeile „Ausgewähltes Backup: Datum Uhrzeit“ ist entfernt; Auswahlkarten und übriges Layout bleiben unverändert.
- [ ] Seite 5 prüfen: dritte Informationszeile lautet „Methode: Nur fehlende Einträge“ bzw. „Methode: Vollständiger Ersatz“.
- [ ] Seite 6 prüfen: oberer Informationsblock entspricht Seite 5; kein doppelter unterer Informationsblock und keine Testmodus-Abschlusszeile.
- [ ] Erfolg und Fehler über den Schalter unter „zurück“ manuell umschalten.
- [ ] Erfolgssymbol (grünes Häkchen) und Fehlersymbol (rotes X) auf gleiche Größe, Position und Abstände prüfen.
- [ ] Ergebnistext für SMS, Anrufliste sowie Dateien (Signal/WhatsApp) prüfen; Beispielanzahlen und Backup-Vollständigkeit sind simuliert.
- [ ] Fehlertext prüfen: modulbezogene Fehlermeldung und Hinweis, die Log-Datei an den Ersteller zu senden.
- [ ] „zurück“ auf Seite 6 muss ausgegraut und ohne Funktion sein; der Schalter darunter muss bedienbar bleiben.
- [ ] Vorhandene SMS-Hinweise zum Zurückstellen der Standard-SMS-App prüfen.
- Status: Code implementiert; Build/Signaturprüfung und manuelle Geräteprüfung ausstehend.


## Wiederherstellungsassistent – Fortschrittsseite
- [ ] Neue Seite 6 nach dem Swipe auf Seite 5 prüfen: Ladekreis, Fortschrittsbalken, Prozentwert und modulabhängiger Zähler.
- [ ] Prüfen, dass der Simulationslauf automatisch zur bisherigen Ergebnismeldung auf Seite 7 wechselt.
- [ ] Erfolg-/Fehlerumschalter auf Seite 7 prüfen.
- [ ] Sicherstellen, dass während und nach der Simulation keinerlei Gerätedaten oder NAS-Daten verändert werden.
- [ ] Prüfen, dass der Zurück-Eintrag während des Fortschritts und auf der Ergebnisseite deaktiviert bleibt.
- Status: Code committed; Build und manuelle Geräteprüfung ausstehend.

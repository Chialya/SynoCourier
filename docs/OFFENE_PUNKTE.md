# SynoCourier – Offene Punkte und Prüfaufträge

Stand: 18.12.2026

## Priorität 1 – Build 291 dauerhaft absichern und prüfen
- [ ] Die Build-291-APK vor dem 05.01.2027 zusätzlich dauerhaft außerhalb der zeitlich begrenzten GitHub-Actions-Artefaktablage sichern.
- [ ] Build 291 auf dem Android-Gerät als Baseline prüfen: Start, Navigation, Berechtigungsübersicht, Backup-Einstellungen, manueller Backup-Lauf und Wiederherstellungsseiten.
- [ ] Ergebnis der manuellen Prüfung anschließend hier und in `PROJEKTSTATUS.md` dokumentieren.

Build-291-Referenzen:
- Quellcode-Commit: `431e4eac8082de9b3ff5de2ce2fb585d4ef75262`
- Workflow-Run: https://github.com/Chialya/SynoCourier/actions/runs/47640347863
- Artefakt-ID: `15983449748`
- Wiederherstellungsbranch: `milestone/v3-build-291`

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
- [ ] Die Zwei-Tage-Retention gilt weiterhin ausschließlich für ältere, datierte SMS-Backups. Neue SMS-Jahresdateien und Anruflisten-Jahresdateien dürfen von dieser Bereinigung nicht erfasst werden.
- [ ] SMS-Wiederherstellung sowohl mit alten date-only-Dateinamen als auch mit neuen Datum-Uhrzeit-Dateinamen prüfen. Anruflisten verwenden ausschließlich `calls_YYYY.json`.

## Arbeitsweise
- Neue Änderungen ausschließlich auf `main`; keine neuen Branches oder Pull Requests.
- Historische Branches bleiben unverändert.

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
- [ ] Warntext und Symbolfarbe beim vollständigen Ersatz rot (#B3261E), bei Zusammenführung orange (#B26A00) prüfen.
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


## Signal-Wiederherstellung – Geräteprüfung
- [ ] NAS-Bestandsaufnahme: Ordnerzähler und aktueller Ordnername ändern sich während des Scans.
- [ ] DNS-Fehler mit nicht auflösbarem Hostnamen wird zeitnah und eindeutig angezeigt.
- [ ] Fehlende Signal-Dateien werden ergänzt; vorhandene Dateien bleiben unverändert.
- [ ] Bei unterbrochener Verbindung bleiben bereits ergänzte Dateien erhalten; erneuter Lauf ergänzt nur fehlende Dateien.
- Status: Code auf `main` implementiert; Build und Geräteprüfung offen.


## Signal-Wiederherstellung – Diagnose
- [ ] Nach einem Wiederherstellungslauf zeigt die Log-Seite den aktuellen Lauf ohne alte Protokolleinträge.
- [ ] Die Logdatei enthält den letzten geprüften NAS-Ordner und den Übergang von NAS-Scan zu lokaler Prüfung und Dateiabgleich.
- [ ] Bei einem Stillstand ist anhand des letzten Protokolleintrags erkennbar, welche Operation zuletzt begonnen wurde.
- [ ] Protokoll bleibt kompakt; NAS-Dateilisten werden nicht mehr als vollständige JSON-Antworten gespeichert.
- Status: Implementierung auf `main`; Build/Gerätetest offen.


## Signal-Wiederherstellung – lokale Prüfung und Protokollierung
- [ ] NAS-Bestandsaufnahme: Ordnerzähler und aktueller Ordnername ändern sich während des Scans; Log enthält nur Sammelmeldungen statt jeden einzelnen Ordner.
- [ ] Lokale SAF-Bestandsaufnahme auf dem Gerät prüfen: Ordnerinhalte werden zwischengespeichert und nicht bei jedem Pfad erneut vollständig aufgelistet.
- [ ] Prüfen, dass lokale Ordner- und Dateikonflikte vollständig erkannt werden und die Prüfung anschließend in den Dateiabgleich übergeht.
- [ ] DNS-Fehler mit nicht auflösbarem Hostnamen wird zeitnah und eindeutig angezeigt.
- [ ] Fehlende Signal-Dateien werden ergänzt; vorhandene Dateien bleiben unverändert.
- [ ] Bei unterbrochener Verbindung bleiben bereits ergänzte Dateien erhalten; erneuter Lauf ergänzt nur fehlende Dateien.
- Status: lokale SAF-Prüfung und kompakte NAS-Protokollierung auf `main` committet; APK-Build und Geräteprüfung offen.


## Signal-Wiederherstellung – vollständiger Ersatz
- [ ] Seite 3 prüfen: Überschrift „Wiederherstellungsmethode“ und erste Auswahl „Nur fehlende Einträge“.
- [ ] Bei Signal „Vollständiger Ersatz“ auswählen und prüfen, dass alle NAS-Dateien des ausgewählten Backups übertragen werden.
- [ ] Eine bereits lokal vorhandene Datei mit abweichendem NAS-Inhalt ersetzen; Inhalt und Dateigröße nach dem Lauf prüfen.
- [ ] Eine lokal fehlende Datei ergänzen.
- [ ] Eine zusätzliche lokale Datei im Ordner `files`, die nicht auf dem NAS liegt, muss erhalten bleiben.
- [ ] Andere lokale `signal-backup-*`-Ordner und deren Inhalte müssen unverändert bleiben.
- [ ] Bei einem Übertragungs- oder Schreibfehler prüfen, dass die vorherige lokale Datei erhalten bleibt bzw. zurückgeschrieben wird.
- Status: Code auf `main` implementiert; Build und Geräteprüfung ausstehend.


## SMS- und Anruflisten-Backups – Jahresdateien und gemeinsamer Modus

**Status: Quellcode implementiert; Build und manuelle Geräteprüfung offen.** SMS- und Anruflisten-Backups verwenden dieselbe dauerhaft gespeicherte Einstellung für manuelle und automatische Läufe. Alte Anruflisten-Backupdateien müssen vor dem ersten Test der neuen Umsetzung entfernt werden.

- [x] Gemeinsamen Schalter „Fortlaufendes Backup“ im Block „Backup → Einstellungen“ ergänzen und dauerhaft speichern.
- [x] Für SMS und Anrufliste je Kalenderjahr eine Datei `sms_YYYY.json` bzw. `calls_YYYY.json` verwenden.
- [x] Vollständigen Jahresabgleich implementieren: alle lokalen Einträge des Jahres vergleichen und nur fehlende Vorkommen ergänzen.
- [x] Fortlaufenden Jahresabgleich implementieren: höchsten NAS-`date`-Zeitstempel je Jahresdatei verwenden und lokale Einträge ab einschließlich des Grenzwerts vergleichen.
- [x] Für beide Modi identische Mehrfachvorkommen berücksichtigen; Upload nur bei Änderungen.
- [x] Anruflisten-JSON auf exakt `number`, `date`, `type`, `duration`, `subject`, `subscription_id`, `phone_account_address` und `block_reason` umstellen.
- [x] Anruflisten-Wiederherstellung auf das neue JSON-Format und ausschließlich „Nur fehlende Einträge“ begrenzen.
- [x] „Vollständiger Ersatz“ nur für die Anrufliste ausblenden; Signal-Methoden unverändert erhalten.
- [x] Jahresdateien vor dem Austausch temporär übertragen und prüfen; vorherige NAS-Datei bis zur erfolgreichen Veröffentlichung erhalten.

### Geräteprüfung
- [ ] Schalter aus: vollständigen Jahresabgleich für SMS und Anrufliste testen.
- [ ] Schalter an: fortlaufenden Jahresabgleich für SMS und Anrufliste mit leerer, unveränderter und zu ergänzender NAS-Datei testen.
- [ ] Manuelles und automatisches Backup mit identischer Schalterstellung prüfen.
- [ ] Mehrere Anrufe mit gleichem Zeitstempel sowie mehrfach identische Datensatzwerte testen.
- [ ] Prüfen, dass ein fehlerhafter oder unterbrochener Upload die vorherige NAS-Jahresdatei erhält.
- [ ] Wiederherstellung ergänzt fehlende Anrufe, verändert vorhandene Anrufe nicht und bietet keinen vollständigen Ersatz an.
- [ ] Prüfen, dass SMS-Backups und SMS-Wiederherstellung durch die Anruflisten-Änderungen nicht beeinträchtigt werden.

## Build 315 – Kompilierfehler
- [x] Ursache identifiziert: fehlerhafte Kotlin-String-Interpolation `$prefix_` in der Regex für SMS-/Anruflisten-Backupdateien.
- [x] Korrektur auf `${prefix}_` vorbereitet; keine Änderung an der fachlichen Regex oder Backup-Logik.
- [ ] Korrigierten Quellcode erfolgreich bauen und APK-Artefakt prüfen.
- [ ] SMS-/Anruflisten-Jahresdateien auf dem Gerät in beiden Backup-Modi testen.

## Fortlaufender Jahresabgleich und Anruflisten-Feldtypen – 08.12.2026
- [x] Jahresauswahl im fortlaufenden Modus anhand der NAS-Jahresdateien festlegen: aktuelles NAS-Jahr vorhanden → nur aktuelles Jahr; andernfalls ab dem jüngsten vorhandenen NAS-Jahr bis zum aktuellen Jahr; ohne NAS-Jahresdatei lokaler Bestand als Ausgangspunkt.
- [x] Vollständigen Jahresabgleich unverändert lassen.
- [x] Numerische Textwerte der optionalen Anruflistenfelder `subscription_id` und `block_reason` vor Validierung und Vergleich in JSON-Zahlen normalisieren.
- [ ] Build erfolgreich abschließen und APK-Artefakt prüfen.
- [ ] Fortlaufenden Abgleich über einen Jahreswechsel testen, einschließlich eines verspäteten Eintrags vom 31.12.
- [ ] Anruflisten-Backup mit numerisch als Text gelieferten optionalen Feldern testen.

## Wiederherstellungsassistent – Anruflisten-Auswahl und Jahresanzeige – 08.12.2026
- [ ] Seite 2 prüfen: Anruflisten-Jahresdateien zeigen das jeweilige Jahr vor dem NAS-Erstellungsdatum, z. B. „2026 - 08.12.2026 00:34“.
- [ ] Prüfen, dass mehrere im selben Backup-Vorgang erstellte Jahresdateien anhand des Jahres unterscheidbar sind.
- [ ] Prüfen, dass die Methodenauswahl bei Anruflisten vollständig übersprungen wird und kein Chip „Empfohlen“ erscheint.
- [ ] Prüfen, dass bei fehlender Berechtigung direkt die Berechtigungsseite und bei bereits erfüllter Berechtigung direkt die Bestätigungsseite folgt.
- [ ] SMS- und Signal-Wiederherstellung weiterhin mit unverändertem Methodenauswahl-Ablauf prüfen.
- Status: Code implementiert; Build und manuelle Geräteprüfung offen.


## Signal-Backup – NAS-Unterordner 'files' – 18.12.2026
- [x] Vor Statistik und rekursivem Abgleich den Inhalt von 'SignalBackups' auflisten.
- [x] Fehlenden Unterordner 'files' anlegen und durch erneute Auflistung verifizieren.
- [x] Abbrechen, wenn 'files' auf dem NAS als Datei statt als Ordner existiert.
- [x] DSM-Authentifizierungsfehler von FileStation-/NAS-API-Fehlern unterscheiden, damit Fehlercode 408 beim Ordnerzugriff nicht fälschlich als Passwortablauf erscheint.
- [ ] Geräteprüfung mit vorhandenem, aber leerem NAS-Zielordner: 'SignalBackups/files' wird automatisch angelegt und der Signal-Abgleich läuft weiter.
- [ ] Geräteprüfung mit bereits vorhandenem 'SignalBackups/files' einschließlich vorhandener Unterordner: Bestand bleibt erhalten und wird regulär abgeglichen.
- [ ] Geräteprüfung bei fehlgeschlagener Erstellung: verständlicher Fehler; keine Bestandslöschung.
- Status: Quellcode auf 'main' committet; Build nicht ausgelöst; Geräteprüfung offen.

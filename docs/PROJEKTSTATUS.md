# SynoCourier – Projektstatus

Stand: 18.12.2026

## Projektidentität
- GitHub-Repository: `Chialya/SynoCourier`
- Aktueller Integrationsbranch: `main`
- Android-Paket: `de.dasuku.synocourier`
- Kotlin-Hauptdatei: `app/src/main/java/de/dasuku/nasbackuptest/MainActivity.kt`
- Backup-Manager: `app/src/main/java/de/dasuku/nasbackuptest/backup/BackupManager.kt`
- Scheduler: `app/src/main/java/de/dasuku/nasbackuptest/backup/BackupScheduler.kt`
- Worker: `app/src/main/java/de/dasuku/nasbackuptest/backup/BackupWorker.kt`
- Laufzeitstatus: `app/src/main/java/de/dasuku/synocourier/backup/BackupRuntimeSettings.kt`
- FileStation-Client: `app/src/main/java/de/dasuku/synocourier/network/SynologyFileStationClient.kt`
- Signal-Synchronisierung: `app/src/main/java/de/dasuku/synocourier/backup/SignalBackupSynchronizer.kt`
- Versionsanzeige ausschließlich: `Version 3 (Build N)`

## Aktueller Git- und Quellcode-Stand
- Baseline 1 ist `Version 3 (Build 291)`.
- Der Build-291-Quellcode entspricht Commit `431e4eac8082de9b3ff5de2ce2fb585d4ef75262`.
- Build 291 bleibt der dokumentierte Baseline-Meilenstein. Der aktuelle Anwendungscode auf `main` enthält die späteren Änderungen bis zum Build-307-Quellstand sowie die nun ergänzte echte Signal-Wiederherstellung.
- Ausschließlich `main` wird für neue Arbeiten verwendet. Es werden keine neuen Branches oder Pull Requests angelegt.
- Historische Branches bleiben unverändert und werden nicht für neue Arbeiten verwendet.
- Die nachfolgend beschriebenen Berechtigungs- und Statuszeilenänderungen sind im Quellcode implementiert. Ein Build und die manuelle Geräteprüfung stehen noch aus.

## Build 291 – Baseline 1
- GitHub-Actions-Workflow: `SynoCourier Android APK`
- Run-ID: `47640347863`
- Ergebnis: erfolgreich abgeschlossen.
- Job: `Build signed SynoCourier release APK`
- Release-APK erstellt; Signatur- und Dateigrößenprüfung erfolgreich; Artefakt hochgeladen.
- Artefakt: `SynoCourier-APK`, ID `15983449748`, Größe 2.276.492 Bytes.
- SHA-256: `6ca0fa2a50cc5ff6c253c854a19aa83fd8aefe5f9e99ce76ef228c94a5c3ae36`.
- GitHub-Actions-Artefakt läuft am 05.01.2027 ab. Das betrifft nur die temporäre APK-Ablage, nicht den Quellcode oder den Meilensteinbranch.
- Eine gesonderte manuelle Geräteprüfung genau dieser Build-291-APK ist nicht bestätigt.
- Workflow: https://github.com/Chialya/SynoCourier/actions/runs/47640347863
- Wiederherstellungsbranch: https://github.com/Chialya/SynoCourier/tree/milestone/v3-build-291

## Implementierter Funktionsstand
- DSM-/Synology-FileStation-Anmeldung über Session-Cookie funktioniert; unnötige wiederholte Trusted-Client-/Login-Einträge wurden vermieden.
- SMS- und Anruflisten-Backups funktionieren grundsätzlich.
- Backup-Zeitplan verwendet WorkManager; Exaktzeit/AlarmManager ist als alternativer Ausführungsmodus vorgesehen.
- Die Verfügbarkeit automatischer Backups wird zentral über `BackupRuntimeSettings.evaluateAutoBackupAvailability` bewertet. UI, Scheduler und Laufzeitschutz verwenden dieselbe fachliche Freigabe.
- Bei fehlenden Pflichtvoraussetzungen oder deaktivierten Backup-Modulen wird die automatische Ausführung gesperrt, ohne den gespeicherten Schalterzustand zu verändern.
- Die Startseiten-Berechtigungsübersicht wird zentral von `PermissionStatusManager` bewertet. Sie liefert `ALL_GRANTED`, `OPTIONAL_MISSING` oder `REQUIRED_MISSING`.
- SMS- und Anruflistenberechtigung sind nur bei aktiviertem jeweiligem Modul verpflichtend. Exaktalarm ist nur bei ausgewählter Exaktzeit verpflichtend. Benachrichtigungen bleiben optional; lokale Netzwerk- und Hintergrundvoraussetzungen sind verpflichtend.
- Signal-Synchronisierung bleibt der wesentliche bekannte Fehler- und Optimierungsschwerpunkt.

## Relevante UI- und Funktionsvorgaben
Die verbindlichen Einzelheiten stehen in `docs/ENTSCHEIDUNGEN.md`. Besonders zu beachten:
- Compose / Material 3; Box-Hintergrund `#ECE1CE`; App-Bar und Statusleiste `#B1E9FC`; zentrierter App-Bar-Titel 24 sp.
- Schriftgröße 1 und 2 jeweils 15 sp; Größe 1 immer fett (FontWeight.Bold), Größe 2 in normaler vorgesehener Stärke.
- Wiederherstellungs-Modulkarten und ihre vier Icons unverändert nach der festgelegten Auswahlgestaltung erhalten.
- Bearbeiten-Buttons nach der festgelegten kompakten, vollständig abgerundeten Gestaltung; neue Buttons verwenden das Standardsymbolmaß 18 dp. Bestehende ausdrücklich dokumentierte Ausnahmen bleiben bestehen.
- Neue SMS-Backups verwenden eine Jahresdatei je Kalenderjahr (`sms_YYYY.json`); ältere datierte SMS-Backups bleiben weiterhin unterstützt. Anruflisten verwenden ausschließlich `calls_YYYY.json` im neuen JSON-Format ohne Abwärtskompatibilität.
- Retention- und Löschregeln für SMS, Anrufliste und Signal sind verbindlich in `ENTSCHEIDUNGEN.md` festgelegt.

## Bekannte technische Rahmenbedingungen
- Synology DS920+, DSM 7.4.1-90080 Update 1, NAS-Adresse im bestehenden Setup: `192.168.0.31`.
- Signaturdatei: `/volume1/Software/SynoCourier/keys/synocourier-signing.jks`, Alias `synocourier`.
- GitHub Secret: `DSK_SIGNING`.
- APK-Builds sollen weiterhin als GitHub-Actions-Artefakt `SynoCourier-APK` verfügbar sein.
- Keine Play-Store- oder ADB-Installation als Standardworkflow voraussetzen.

## Arbeitsweise
- Ausschließlich `main` ist Arbeits- und Integrationsbranch.
- Keine neuen Entwicklungsbranches, Forks oder Pull Requests.
- Commit und Build erfolgen erst nach ausdrücklicher Freigabe.

## Wiederherstellungsseite 4 – Berechtigungsprüfung
- Die dynamische Berechtigungsseite ist auf `development/next` implementiert.
- Die Seite wird nur bei fehlender Voraussetzung des einzeln ausgewählten Moduls angezeigt; andernfalls wird sie übersprungen.
- SMS prüft die Standard-SMS-Rolle und kann den Android-Rollendialog öffnen.
- Anrufliste fordert `WRITE_CALL_LOG` zur Laufzeit an. Die Manifestdeklaration ist ergänzt; die tatsächliche Erteilbarkeit durch die aktuelle APK-Installationsquelle muss am Gerät geprüft werden.
- Signal prüft den gespeicherten SAF-Ordnerzugriff einschließlich persistierter Schreibfreigabe, Existenz, Beschreibbarkeit und Ordnername `SignalBackups`.
- WhatsApp ist weiterhin als Wiederherstellungsmodul deaktiviert; die Prüfung ist auf den separaten Schlüssel `whatsapp_folder_uri` ausgelegt. Eine WhatsApp-Ordnerauswahl wurde nicht ergänzt.
- Die Seite führt keine Wiederherstellung aus. Seiten 5 und 6 bleiben unverändert.
- Die Statuschips auf Seite 4 erhalten einen 1-dp-Rahmen in derselben Farbe wie ihr Text; sonst wurde die Wiederherstellungsseite nicht verändert.
- Eine separate Testseite für `WRITE_CALL_LOG` ist ergänzt: Status, Android-API und Rationale-Wert sowie die Aktionen „Recht erteilen“ und „Recht entfernen“.
- Der Widerruf wird über `revokeSelfPermissionOnKill` vorgemerkt und greift erst nach Ende des App-Prozesses.
- Build- und Geräteprüfung: nach dem aktuellen Commit/Workflow-Run ergänzen.

- Build 294 auf Commit `c0aaf0f`: erfolgreich abgeschlossen; der Nutzer hat den Berechtigungsverlauf von `WRITE_CALL_LOG` auf dem Gerät bestätigt.
- Die Testseite für `WRITE_CALL_LOG` bleibt bis zum finalen App-Abschluss enthalten.
- Auf „App-Berechtigungen“ wird unterhalb von „Manuell“ ein zusätzlicher, rein informativer Statusblock ergänzt. Er zeigt die Standard-SMS-Rolle und `WRITE_CALL_LOG` unabhängig voneinander an.
- Diese beiden Anzeigezustände sind ausdrücklich von `PermissionStatusManager`, `BackupRuntimeSettings`, Scheduler und Worker entkoppelt und beeinflussen weder die Backup-Freigabe noch die Startseiten-Gesamtanzeige.
- Umsetzung auf `development/next`; Build für diese Änderung steht noch aus.


## Statusblock auf „App-Berechtigungen“ – Aktionsbuttons
- Der Statusblock enthält rechtsbündig je einen Button auf Höhe des zugehörigen zweizeiligen Status.
- „Standard SMS App“: Bearbeiten-Button (56 × 34 dp, Radius 17 dp, Rahmen 2 dp #202020, Hintergrund #303030, weißes Stiftsymbol 18 dp). Aktiv nur bei „Ausgewählt“ (rot); öffnet den Android-Dialog zur Auswahl der Standard-SMS-App.
- „WRITE_CALL_LOG“: Mülleimer-Button mit identischen Maßen und Farben. Aktiv nur bei „Erteilt“ (rot); ab Android 13 wird der Widerruf mit `revokeSelfPermissionOnKill` vorgemerkt und nach Ende des App-Prozesses wirksam. Unter Android-Versionen vor 13 öffnet der Button die App-Info zum manuellen Widerruf.
- Bei grünem Status sind die jeweiligen Buttons ausgegraut und nicht bedienbar.
- Umsetzung im Quellcode committed; Build und manuelle Geräteprüfung stehen noch aus.


## Berechtigungsinitialisierung und Statusblock – 06.12.2026
- Die drei verpflichtenden Hintergrundvoraussetzungen (Hintergrundnutzung, Hintergrunddatennutzung und automatische Pausierung bei Nichtnutzung) werden bereits beim App-Start unabhängig von der geöffneten Seite ermittelt.
- Die Startseiten- und Backup-Freigabe wartet auf den Abschluss dieser ersten Prüfung. Ein anfänglicher unbekannter Status löst deshalb nicht mehr voreilig die technische Aussetzung des Zeitplans aus.
- Bei `ON_RESUME` werden die Hintergrundvoraussetzungen erneut im IO-Kontext geprüft. Die zentrale Laufzeitprüfung für Scheduler und Worker bleibt unabhängig bestehen.
- Im informativen Statusblock werden deaktivierte Zeilen vollständig mit Alpha 0,45 dargestellt; die Symbole bleiben weiß und die Buttons sind deaktiviert.
- Nach dem Widerrufsantrag für `WRITE_CALL_LOG` wird die Zeile sofort blass und der Button deaktiviert. Darunter erscheint „Wird nach App-Neustart wirksam.“ in Rot und Schriftgröße 3. Die bisherige Toast-Meldung entfällt.
- Status: Code auf `development/next` implementiert; Build nicht ausgeführt; manuelle Geräteprüfung offen.


## UI-Bereinigung und Statusblock – 06.12.2026
- Auf dem Wiederherstellungsablauf bleibt die obere dynamische Schrittüberschrift „Berechtigungen“ mit den sechs grünen Fortschrittsbalken erhalten. Die darunter doppelt angezeigte Überschrift „Berechtigungen“ wurde entfernt; Modul-Icon, Berechtigungsstatus und Ablauf bleiben unverändert.
- Im Statusblock der Seite „App-Berechtigungen“ heißt die Überschrift jetzt „Wiederherstellung“. Der Eintrag lautet „Standard SMS-App“.
- Unter der WRITE_CALL_LOG-Zeile bleibt dauerhaft eine 16-dp-Zeile reserviert. Bei vorgemerktem Widerruf erscheint darin der rote Hinweis „Wird nach App-Neustart wirksam.“; sonst bleibt die Fläche leer.
- Die separate Testseite einschließlich Menüeintrag und ausschließlich dafür benötigtem Zustand/Launcher wurde entfernt. Die reguläre WRITE_CALL_LOG-Statusanzeige und ihre Widerrufsfunktion bleiben erhalten.
- Schriftgrößen, Schriftstärken, Farben und übrige Abstände wurden nicht verändert.
- Status: Code implementiert und gemeinsam committed; Build/Signaturprüfung läuft über den bestehenden Pull-Request-Workflow. Manuelle Geräteprüfung steht noch aus.


## Wiederherstellungsseite 5 – Informations- und Warnansicht

- Die fünfte Seite behält die Überschrift „Wiederherstellung starten“ und die sechs grünen Fortschrittsbalken.
- Der Informationsblock zeigt Modul, Backup-Datum und Wiederherstellungsmethode in drei linksbündigen Zeilen im Schema „Bezeichnung: Wert“ und Schriftgröße 3 (12 sp).
- Der Informationsblock verwendet exakt den App-Hintergrundton `#FFF8F1`, nicht den Sandton der übrigen Boxen `#ECE1CE`.
- Unter dem Informationsblock steht ein nicht ausgefülltes Warndreieck mit abgerundeter Kontur und mittigem Ausrufezeichen (84 dp).
- Beim vollständigen Ersatz sind Dreieck und Warntext rot (#B3261E); bei Zusammenführung sind beide orange (#B26A00).
- Im roten Warntext wird ausschließlich „vollständig ersetzt“ fett dargestellt; an der festgelegten Stelle steht „welche“ statt „die“.
- Zwischen Informationsblock und Warnsymbol, Warnsymbol und Warntext sowie Warntext und Swipe-Regler liegen jeweils exakt 14 dp.
- Der Swipe-Regler ist 62 dp hoch; der gelbe Swipe-Kreis bleibt 54 dp groß. Die Abmessungen entsprechen damit wieder der gesicherten Ausführung vor der vorherigen Seite-5-Änderung.
- Der Countdown dauert zehn Sekunden. Währenddessen wird ausschließlich die weiße Countdown-Zahl angezeigt; nach Ablauf ausschließlich „Zum Starten wischen“.
- Der vorhandene „Zurück“-Eintrag bleibt unverändert.
- Die Aktion nach dem Wischen bleibt ausdrücklich im Testmodus: Es werden noch keine Daten wiederhergestellt oder verändert.
- Quellcode-Rückkehrpunkt vor der vorherigen Seite-5-Änderung: `docs/recovery/WIEDERHERSTELLUNG_SEITE_5_BUILD_299.md`.
- Status: Änderungen im Quellcode implementiert; Build wird durch den Commit ausgelöst; manuelle Geräteprüfung steht noch aus.


## Wiederherstellungsseite 5 – sichtbare Abstände und Countdown – 07.12.2026
- Der Informationsblock bleibt in #FFF8F1; Warnsymbol (84 dp), Swipe-Regler (62 dp) und Swipe-Kreis (54 dp) bleiben unverändert.
- Die drei sichtbaren Abstände zwischen Informationsblock, Warnsymbol, Warntext und Swipe-Regler sind auf jeweils ungefähr 21 dp abgestimmt. Wegen der transparenten Zeichenfläche des Warnsymbols verwendet Compose dafür 14 dp nach dem Informationsblock, 12 dp nach dem Warnsymbol und 21 dp nach dem Warntext.
- Ausschließlich die Countdown-Zahl wurde von 30 sp auf 24 sp verkleinert. „Zum Starten wischen“ bleibt bei 15 sp.
- Countdown-Dauer bleibt zehn Sekunden.
- Status: Quellcodeänderung implementiert und committet; Build ausstehend; manuelle Geräteprüfung ausstehend.


## Wiederherstellungsassistent – Seiten 3, 5 und 6 – 07.12.2026
- Seite 3: Die zusätzliche Zeile „Ausgewähltes Backup: Datum Uhrzeit“ oberhalb der Auswahlkarten wurde entfernt.
- Seite 5: Die dritte Informationszeile heißt „Methode“ und zeigt „Nur fehlende Einträge“ oder „Vollständiger Ersatz“.
- Seite 6: Der doppelte untere Informationsblock und die Testmodus-Abschlusszeile entfallen. Der obere Informationsblock entspricht optisch und inhaltlich dem Block auf Seite 5.
- Das Ergebnis wird zentral mit einem 76-dp-Symbol dargestellt: grünes Häkchen bei Erfolg, rotes X bei Fehler. Beide Zustände verwenden dieselbe Position und Abstandsstruktur.
- Der Ergebnistext ist nach SMS, Anrufliste und Dateien differenziert. Signal und WhatsApp verwenden die Dateivariante. Die Beispieldaten und Vollständigkeitsangaben sind ausschließlich simuliert.
- Bei Fehlern fordert der Text dazu auf, die Log-Datei an den Ersteller zu senden.
- „zurück“ ist auf Seite 6 ausgegraut und funktionslos. Darunter befindet sich ein Schalter zum manuellen Wechsel zwischen Erfolg und Fehler.
- Die vorhandenen SMS-Hinweise zum Zurückstellen der Standard-SMS-App bleiben erhalten.
- Status: Code und Dokumentation auf `development/next` committet; Build/Signaturprüfung und manuelle Geräteprüfung für diesen Stand noch ausstehend.


## Wiederherstellungsassistent – simulierte Fortschrittsseite – 07.12.2026
- Zwischen der Bestätigungsseite 5 und der bisherigen Ergebnismeldung ist eine neue Seite 6 „Wiederherstellung läuft“ eingefügt.
- Die Fortschrittsseite zeigt den identischen Informationsblock (Modul, Backup-Datum, Methode), einen animierten Ladekreis, einen zeitlich simulierten Fortschrittsbalken, Prozentwert und modulabhängigen Eintragszähler.
- Der Simulationsablauf dauert ungefähr sechs Sekunden und wechselt anschließend automatisch zur Ergebnismeldung auf Seite 7.
- Die Simulation führt ausdrücklich keine Lese-, Schreib-, Kopier- oder Löschoperationen an Gerät oder NAS aus.
- Der Fortschritts- und Ergebniszustand bleibt vom späteren echten Wiederherstellungsprozess getrennt.
- Status: Code und Dokumentation implementiert und committet; Build und manuelle Geräteprüfung ausstehend.


## Signal-Wiederherstellung – Implementierung auf main
- Umsetzung auf `main`; Build nicht ausgelöst (`[skip ci]`).
- Die Methode „Nur fehlende Einträge“ stellt Signal-Dateien tatsächlich aus dem ausgewählten datierten Backup-Ordner und dem gemeinsamen NAS-Ordner `files` bereit.
- Bereits lokal vorhandene Dateien werden übersprungen und nicht überschrieben. Bei Fehlern bleiben bereits ergänzte Dateien erhalten; ein erneuter Lauf ergänzt nur noch fehlende Dateien.
- Während der NAS-Bestandsaufnahme wird der aktuell geprüfte Ordner und die Zahl bereits geprüfter Ordner angezeigt. Die Bestandsaufnahme läuft iterativ statt rekursiv.
- DNS-Auflösungsfehler werden als solche mit dem betroffenen NAS-Host gemeldet; die App verändert die konfigurierte Adresse nicht automatisch.
- Code auf `main` implementiert. Build und Geräteprüfung stehen noch aus.


## Signal-Wiederherstellung – Diagnoseprotokoll
- Jeder neue Backup- oder Wiederherstellungslauf beginnt mit einem vollständigen Zurücksetzen des bisherigen Protokolls. Die Bereinigung erfolgt synchron, bevor der erste neue Eintrag geschrieben wird.
- Die Signal-Wiederherstellung protokolliert Anmeldung, NAS-Verzeichnisprüfung, Anzahl und Dauer geprüfter Ordner, erkannte Datei-/Verzeichniszahlen, lokale Konfliktprüfung, Vorbereitung lokaler Ordner, Dateiabgleich und Fehler.
- NAS-JSON-Antworten werden kompakt zusammengefasst statt vollständig in das Protokoll geschrieben. Die maximale Protokolllänge ist auf 60.000 Zeichen begrenzt.
- Die Log-Seite zeigt das aktuelle Vorgangsprotokoll beim Öffnen und kann es weiterhin manuell aktualisieren oder als TXT exportieren.
- Status: Code auf `main` implementiert; Build und Geräteprüfung offen.


## Signal-Wiederherstellung – lokale Bestandsaufnahme optimiert – 07.12.2026
- Die lokale SAF-Verzeichnisprüfung verwendet einen Zwischenspeicher pro Ordner. Jeder lokale Ordnerinhalt wird während eines Wiederherstellungslaufs höchstens einmal eingelesen und für Datei-/Ordnerkonflikte sowie das Anlegen fehlender Verzeichnisse wiederverwendet.
- Dadurch entfallen die wiederholten vollständigen Elternordner-Auflistungen durch zahlreiche `DocumentFile.findFile()`-Aufrufe.
- NAS-Ordnerprüfungen werden im Log nur noch in Sammelmeldungen alle 25 Ordner protokolliert. Der aktuelle NAS-Ordner bleibt als Fortschrittsstatus sichtbar.
- Die lokale Prüfung meldet zusammengefasste Fortschritte und Dauer für Ordner- und Dateikonflikte.
- Status: Quellcode auf `main` committet; APK-Build und Geräteprüfung stehen noch aus.


## Signal-Wiederherstellung – Methodenbezeichnung und vollständiger Ersatz – 07.12.2026
- Seite 3 verwendet als Überschrift „Wiederherstellungsmethode“; die erste Auswahl heißt „Nur fehlende Einträge“ statt „Zusammenführung“.
- Für Signal sind beide Methoden aktiv: „Nur fehlende Einträge“ überspringt vorhandene lokale Dateien; „Vollständiger Ersatz“ lädt jede Datei des ausgewählten NAS-Backupstands herunter und ersetzt vorhandene lokale Dateien nach erfolgreicher Downloadprüfung.
- Vor dem Überschreiben wird der bisherige lokale Dateiinhalt im App-Zwischenspeicher gesichert. Nach dem Schreiben wird die Dateigröße geprüft; bei einem Schreibfehler wird die vorherige Datei zurückgeschrieben. Scheitert auch die Rücksicherung, bleibt die temporäre Sicherung im App-Zwischenspeicher erhalten und der Fehler wird protokolliert.
- Dateien, die ausschließlich lokal vorhanden sind, werden nicht gelöscht. Andere datierte `signal-backup-*`-Ordner bleiben unangetastet. Es wird kein Ordner `files` gelöscht.
- Ergebnis und Protokoll unterscheiden ergänzte, ersetzte und unverändert gelassene Dateien.
- Status: Die bisherige Implementierung mit beiden Methoden liegt auf `main` und wird durch die neue Festlegung weiter oben abgelöst. Die neue Umsetzung ist noch nicht begonnen; Build und Geräteprüfung des bisherigen Stands stehen noch aus.


## Anruflisten-Wiederherstellung – bisheriger Code-Stand vor der Umstellung – 07.12.2026
- Die echte Anruflisten-Wiederherstellung ist für „Nur fehlende Einträge“ und „Vollständiger Ersatz“ implementiert.
- Das ausgewählte JSON-Backup aus `Calls` wird vor jeder Änderung vollständig heruntergeladen und auf Dateigröße, Format, Datensatzanzahl und Jahr geprüft. Alte Dateinamen ohne Uhrzeit und neue Dateinamen mit Uhrzeit bleiben unterstützt.
- Datensätze werden anhand von Zeitstempel, Rufnummer, Anruftyp, Rufnummerndarstellung und Telefonkonto zugeordnet; die lokale Android-ID wird nicht als geräteübergreifender Schlüssel verwendet.
- „Nur fehlende Einträge“ fügt ausschließlich nicht vorhandene Datensätze hinzu. Vorhandene Datensätze bleiben unverändert.
- „Vollständiger Ersatz“ aktualisiert passende vorhandene Datensätze und fügt fehlende Datensätze hinzu. Lokale Anrufe, die im ausgewählten Backup nicht enthalten sind, werden nicht gelöscht.
- Für den Abgleich werden `READ_CALL_LOG` und `WRITE_CALL_LOG` benötigt; Seite 4 prüft und fordert beide Rechte an.
- Teilweise erfolgreich verarbeitete Datensätze bleiben bei einem Fehler erhalten; ein erneuter Lauf kann anhand derselben Zuordnung fortgesetzt werden.
- Status: Quellcode und Dokumentation implementiert; Build und manuelle Geräteprüfung stehen noch aus.


## Anruflisten-Backup – ursprüngliche Anforderungen vor der gemeinsamen Jahresdatei-Entscheidung – 07.12.2026

Historischer Anforderungsstand. Die Felddefinition, Mengen-/Duplikaterkennung und Wiederherstellungsvorgaben bleiben gültig. Die dort beschriebene einzelne fortlaufende Datei und der damalige Implementierungsstatus wurden durch den späteren Abschnitt „SMS- und Anruflisten-Backups – Jahresdateien und gemeinsamer Modus“ aktualisiert. Der Nutzer löscht vor der Umstellung sämtliche bisherigen Anruflisten-Backupdateien.

### JSON-Datensatz
Jeder Anruf enthält ausschließlich diese Felder:
- `number`: internationale Rufnummer; bei nicht verfügbarer Rufnummer der Literalwert `"unknown"`.
- `date`: Unix-Zeitstempel in Millisekunden.
- `type`: originaler Android-Anruftyp einschließlich blockierter Anrufe.
- `duration`: Dauer in Sekunden.
- `subject`: Anrufnotiz.
- `subscription_id`
- `phone_account_address`
- `block_reason`

Das Feld `presentation` wird nicht gespeichert. Weitere Android-Call-Log-Felder sind ausgeschlossen.

### Vollständiges Backup
- Eine JSON-Datei je Kalenderjahr.
- Vorhandene Jahresdatei vor dem Abgleich vom NAS herunterladen.
- Jeden lokalen Anruf einzeln mit dem vorhandenen Dateiinhalt vergleichen.
- Bereits vorhandene Datensätze nicht erneut hinzufügen; fehlende Datensätze ergänzen.
- Jahresdatei nur hochladen, wenn sich ihr Inhalt geändert hat. Keine pauschale Überschreibung.
- Bei fehlender oder nicht lesbarer/ungültiger vorhandener Datei darf ein vorhandenes NAS-Backup nicht ungesichert überschrieben werden.

### Fortlaufendes Backup
- Eine einzige dauerhaft verwendete JSON-Datei mit stabilem Dateinamen.
- Bei jedem Lauf die vorhandene Datei vom NAS herunterladen.
- Den höchsten `date`-Zeitstempel aus dem Dateiinhalt bestimmen; kein lokal gespeicherter letzter Backupzeitpunkt und keine App-Einstellung ist dafür maßgeblich.
- Lokale Anrufe ab diesem Zeitstempel einschließlich des Grenzwerts prüfen, damit weitere Anrufe mit identischem Zeitstempel nicht übergangen werden.
- Jeden Kandidaten anhand der gespeicherten Datensatzfelder mit dem NAS-Inhalt vergleichen und nur fehlende Vorkommen ergänzen.
- Datei nur bei tatsächlichen Ergänzungen hochladen; bei unverändertem Inhalt kein Upload.
- Ist noch keine Datei vorhanden, wird der lokale Bestand vollständig als Ausgangsbestand geprüft.

### Duplikaterkennung
- Der Vergleich basiert auf den gespeicherten Datensatzfeldern, nicht allein auf `date`.
- Mehrfach vorkommende Datensätze mit gleichem Zeitstempel bleiben unterscheidbar.
- Die Anzahl identischer zusammengesetzter Datensätze ist zu berücksichtigen, damit mehrere tatsächlich vorhandene Anrufe mit identischen Feldwerten nicht versehentlich zusammenfallen.

### Wiederherstellung
- Ausschließlich das neue JSON-Format unterstützen; keine Legacy-Formate für Anruflisten.
- Für Anruflisten ausschließlich „Nur fehlende Einträge“ anbieten.
- Vorhandene lokale Anrufe unverändert lassen und ausschließlich fehlende Datensätze ergänzen.
- „Vollständiger Ersatz“ wird für Anruflisten entfernt. Die Signal-Wiederherstellung mit ihren beiden Methoden bleibt davon unberührt.


## SMS- und Anruflisten-Backups – Jahresdateien und gemeinsamer Modus – 07.12.2026
- Auf „Backup → Einstellungen“ ist der Schalter „Fortlaufendes Backup“ ergänzt. Der Zustand wird in `module_settings/continuous_backup_enabled` gespeichert.
- Manuelle und automatische Backups verwenden denselben gespeicherten Modus.
- SMS und Anrufliste führen je Kalenderjahr eine Datei `sms_YYYY.json` bzw. `calls_YYYY.json`.
- Vollständiger Modus: alle lokalen Jahresdatensätze werden mit der vorhandenen NAS-Jahresdatei verglichen und nur fehlende Vorkommen ergänzt.
- Fortlaufender Modus: je Jahresdatei wird der höchste vorhandene `date`-Zeitstempel verwendet; lokale Datensätze ab einschließlich dieses Grenzwerts werden geprüft und fehlende Vorkommen ergänzt.
- Beide Modi berücksichtigen identische Mehrfachvorkommen und laden nur bei Änderungen hoch. Eine neue Jahresdatei wird vor dem Austausch temporär übertragen und geprüft; die alte Version bleibt bis zur erfolgreichen Veröffentlichung erhalten.
- SMS-Datensatzschema bleibt unverändert. Anruflisten verwenden Formatversion 2 und ausschließlich die acht festgelegten Felder.
- Die echte Anruflisten-Wiederherstellung ergänzt ausschließlich fehlende Einträge; vorhandene Anrufe werden nicht verändert oder gelöscht. Die Auswahl „Vollständiger Ersatz“ wird nur für die Anrufliste ausgeblendet; Signal behält beide Methoden.
- Status: Quellcode auf `main` implementiert. Build und manuelle Geräteprüfung stehen noch aus.

## Build 315 – Kotlin-Kompilierkorrektur – 07.12.2026
- Build 315 scheiterte bei der Kotlin-Kompilierung in `MainActivity.kt`, weil die Regex-Interpolation `$prefix_` als Variablenname `prefix_` gelesen wurde.
- Korrektur: `${prefix}_` verwenden. Die Regex-Erkennung und das Backup-Verhalten bleiben ansonsten unverändert.
- Status: Quellcodekorrektur auf `main`; neuer Build und manuelle Geräteprüfung stehen aus.

## Fortlaufender Jahresabgleich – NAS-basierte Jahresauswahl – 08.12.2026
- Die Auswahl der zu prüfenden Jahre richtet sich im fortlaufenden Modus nach den tatsächlich vorhandenen Jahresdateien auf dem NAS.
- Existiert die Jahresdatei des aktuellen Kalenderjahres, wird nur dieses Jahr fortlaufend abgeglichen.
- Fehlt sie, wird die jüngste vorhandene Jahresdatei gesucht. Ab deren Jahr werden lokale Jahresbestände bis einschließlich des aktuellen Jahres fortgeschrieben. So werden verspätete Einträge am Jahresende auch nach einem Jahreswechsel ergänzt.
- Existiert noch keine passende NAS-Jahresdatei, wird der lokale Bestand als Ausgangspunkt verwendet.
- Der vollständige Jahresabgleich bleibt unverändert und verarbeitet weiterhin alle lokal vorhandenen Jahre.
- Die Auswahl gilt unabhängig für SMS und Anrufliste anhand des jeweiligen Modulordners.
- Status: Quellcodekorrektur implementiert; Build und manuelle Geräteprüfung stehen aus.

## Anruflisten-Feldtypen – 08.12.2026
- Die optionalen numerischen Felder `subscription_id` und `block_reason` werden bei numerischer Textdarstellung vor Validierung und Vergleich in JSON-Zahlen normalisiert.
- Nichtnumerische Werte bleiben ungültig. Bei ungültigen vorhandenen NAS-Daten wird weiterhin abgebrochen; die bisherige Datei bleibt erhalten.
- Status: Quellcodekorrektur implementiert; Build und manuelle Geräteprüfung stehen aus.

## Wiederherstellungsassistent – Anruflisten-Auswahl und Jahresanzeige – 08.12.2026
- Seite 2 zeigt bei Anruflisten-Backups das Kalenderjahr aus dem Dateinamen vor dem NAS-Erstellungsdatum, z. B. „2026 - 08.12.2026 00:34“. Dadurch bleiben Jahresdateien unterscheidbar, auch wenn sie im selben Backup-Vorgang erstellt wurden.
- Die bestehende Datums-/Uhrzeitquelle und Sortierung bleiben unverändert; die Jahresangabe ergänzt ausschließlich die sichtbare Zeile.
- Die Methodenauswahl wird für Anruflisten vollständig übersprungen, da nur „Nur fehlende Einträge“ verfügbar ist. Der Ablauf führt direkt zur Berechtigungsprüfung oder bei bereits erfüllter Berechtigung zur Bestätigungsseite.
- SMS- und Signal-Auswahlabläufe bleiben unverändert.
- Status: Quellcode auf `main` implementiert; Build und manuelle Geräteprüfung stehen aus.


## Signal-Backup – NAS-Unterordner 'files' automatisch sicherstellen – 18.12.2026
- Ursache: Die Signal-Synchronisierung legte bei Bedarf den Hauptordner 'SignalBackups' an, verwendete danach aber 'SignalBackups/files' direkt für Statistik und rekursiven Scan, ohne dessen Existenz zu prüfen oder den Unterordner anzulegen.
- Vor der Statistik und vor dem rekursiven Abgleich wird jetzt der Inhalt von 'SignalBackups' aufgelistet. Fehlt 'files', wird es angelegt und durch eine erneute Auflistung verifiziert. Existiert 'files' als Datei, wird mit einer eindeutigen Fehlermeldung abgebrochen.
- Die Prüfung erfolgt auch vor dem frühen Rücksprung bei unverändertem Nachrichten-Backup. Damit bleibt die erforderliche Ordnerstruktur unabhängig vom Änderungsindikator vorhanden.
- Die bereits gelesene Ordnerliste wird für die Ermittlung der datierten Nachrichten-Backups wiederverwendet; unnötige zusätzliche NAS-Auflistungen entfallen.
- NAS-Fehlercodes werden nur bei der DSM-Authentifizierungs-API als Passwort-/Kontofehler interpretiert. FileStation- und sonstige NAS-API-Fehler werden nicht mehr pauschal als Passwortablauf bezeichnet.
- Bestehender Dateiabgleich, Upload, Verifikation, Retention und Löschschutz bleiben unverändert.
- Status: Quellcode auf 'main' committet. Build wurde nicht ausgelöst; manuelle Prüfung mit fehlendem und bereits vorhandenem 'files'-Ordner steht aus.

# SynoCourier – Projektstatus

Stand: 07.12.2026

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
- Aktueller freigegebener Ausgangsstand: Version 3 (Build 306), Commit `ca8c53014412a5051bc93ae7ad35bc97dd65e631`.
- Das GitHub-Actions-Artefakt zu Build 306 hat die ID `16067178111`; der erfolgreiche Workflow-Run ist https://github.com/Chialya/SynoCourier/actions/runs/47838152888.
- `main` bleibt auf Build 306 unverändert. Die aktive Weiterentwicklung erfolgt auf `development/next`.
- Build 306 enthält den siebenstufigen Wiederherstellungsassistenten; dessen tatsächliche Ausführung war zuvor simuliert.
- Auf `development/next` ist die echte Signal-Bereitstellung für „Nur fehlende Einträge“ implementiert. SMS und Anrufliste bleiben simuliert.
- Der Quellcode auf `development/next` ist noch nicht gebaut und nicht manuell auf dem Gerät geprüft.
- Build 291 ist die historische Baseline 1. Der frühere Branch `milestone/v3-build-291` wurde am 07.12.2026 gelöscht; der Commit bleibt in der Git-Historie erhalten.

## Build 291 – historische Baseline
- GitHub-Actions-Workflow: `SynoCourier Android APK`
- Run-ID: `47640347863`
- Ergebnis: erfolgreich abgeschlossen.
- Job: `Build signed SynoCourier release APK`
- Release-APK erstellt; Signatur- und Dateigrößenprüfung erfolgreich; Artefakt hochgeladen.
- Artefakt: `SynoCourier-APK`, ID `15983449748`, Größe 2.276.492 Bytes.
- SHA-256: `6ca0fa2a50cc5ff6c253c854a19aa83fd8aefe5f9e99ce76ef228c94a5c3ae36`.
- GitHub-Actions-Artefakt läuft am 05.01.2027 ab. Das betrifft nur die temporäre APK-Ablage; der Build-291-Commit bleibt in der Git-Historie.
- Eine gesonderte manuelle Geräteprüfung genau dieser Build-291-APK ist nicht bestätigt.
- Workflow: https://github.com/Chialya/SynoCourier/actions/runs/47640347863
- Der frühere Meilensteinbranch wurde am 07.12.2026 gelöscht.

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
- SMS-/Anruflisten-Backups verwenden neue Dateinamen mit Datum und Uhrzeit; alte Backupformate müssen wiederherstellbar bleiben.
- Retention- und Löschregeln für SMS, Anrufliste und Signal sind verbindlich in `ENTSCHEIDUNGEN.md` festgelegt.

## Bekannte technische Rahmenbedingungen
- Synology DS920+, DSM 7.4.1-90080 Update 1, NAS-Adresse im bestehenden Setup: `192.168.0.31`.
- Signaturdatei: `/volume1/Software/SynoCourier/keys/synocourier-signing.jks`, Alias `synocourier`.
- GitHub Secret: `DSK_SIGNING`.
- APK-Builds sollen weiterhin als GitHub-Actions-Artefakt `SynoCourier-APK` verfügbar sein.
- Keine Play-Store- oder ADB-Installation als Standardworkflow voraussetzen.

## Branch- und Wiederherstellungsstrategie
- `main` bleibt der stabile Integrationsstand und steht derzeit auf Build 306.
- `development/next` ist der aktive Arbeitsbranch für die laufende Entwicklung.
- Der frühere Meilensteinbranch `milestone/v3-build-291` wurde gelöscht; sein Commit bleibt in der Git-Historie erhalten.
- Nach abgeschlossener Entwicklung, erfolgreichem Build und ausdrücklicher Freigabe werden Änderungen gesammelt in `main` integriert.
- Ein Fehlschlag führt nicht zu einem automatischen Reset von `main`.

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
- Beim vollständigen Ersatz sind Dreieck und Warntext rot (#B3261E); bei der Methode „Nur fehlende Einträge“ sind beide orange (#B26A00).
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


## Aktive Signal-Wiederherstellung – 07.12.2026
- Seite 3 heißt „Wiederherstellungsmethode“. Die verbindliche Methodenbezeichnung lautet „Nur fehlende Einträge“; abweichende Bezeichnungen werden nicht verwendet.
- Für Signal ist zunächst ausschließlich „Nur fehlende Einträge“ verfügbar. „Vollständiger Ersatz“ wird für Signal vorerst nicht angeboten.
- Die echte Bereitstellung kopiert vom NAS den ausgewählten datierten `signal-backup-...`-Ordner und den gemeinsamen Ordner `files` einschließlich aller Unterordner in den lokalen `SignalBackups`-Ordner.
- Vorhandene lokale Dateien bleiben unverändert. Es werden nur fehlende Ordner und Dateien angelegt; keine vorhandenen Dateien werden überschrieben oder gelöscht.
- Jede heruntergeladene Datei wird anhand ihrer erwarteten Größe geprüft und nach dem Schreiben lokal erneut geprüft. Unvollständige neu angelegte Dateien werden entfernt; vorhandene Dateien bleiben unberührt.
- Nach erfolgreicher Bereitstellung startet Signal den Import selbst. SMS und Anrufliste bleiben zunächst Simulationen.
- Status: Quellcode implementiert; Build und manuelle Geräteprüfung ausstehend.

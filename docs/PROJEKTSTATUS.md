# SynoCourier – Projektstatus

Stand: 06.12.2026

## Projektidentität
- GitHub: `Chialya/SynoCourier`
- Arbeitsbranch: `main`
- Android-Paket: `de.dasuku.synocourier`
- Kotlin-Hauptdatei: `app/src/main/java/de/dasuku/nasbackuptest/MainActivity.kt`
- Backup-Manager: `app/src/main/java/de/dasuku/nasbackuptest/backup/BackupManager.kt`
- Scheduler: `app/src/main/java/de/dasuku/nasbackuptest/backup/BackupScheduler.kt`
- Worker: `app/src/main/java/de/dasuku/nasbackuptest/backup/BackupWorker.kt`
- Laufzeitstatus: `app/src/main/java/de/dasuku/synocourier/backup/BackupRuntimeSettings.kt`
- FileStation-Client: `app/src/main/java/de/dasuku/synocourier/network/SynologyFileStationClient.kt`
- Signal-Synchronisierung: `app/src/main/java/de/dasuku/synocourier/backup/SignalBackupSynchronizer.kt`
- Build-Anzeige exakt: `Version 3 (Build N)`; keine zusätzlichen Unterversionen.

## Aktueller GitHub- und Build-Stand
- Der Berechtigungseintrag „Wecker und Erinnerungen“ ist im aktuellen Quellcode im Block „Manuell“ direkt oberhalb von „App-Info öffnen“ angeordnet; Bezeichnung und Status sind linksbündig und jeweils 15 sp groß.
- GitHub-Actions-Build 284, Run-ID `47567310008`: erfolgreich abgeschlossen; er baut noch den vorherigen Commit `f6b9c5734d8e521c2a0a51908812175dbfd755f7` und enthält die nachfolgenden Korrekturen daher nicht.
- APK-Artefakt von Build 284: `SynoCourier-APK`, Artefakt-ID `15952980896`, Größe 2.274.032 Bytes; nicht abgelaufen, Ablaufdatum 04.01.2027.
- Die aktuelle Korrektur enthält eine explizite Links-Ausrichtung. Für diesen Änderungsstand wurde kein Build ausgelöst; Build und manuelle Geräteprüfung stehen noch aus.
- GitHub-Actions-Build 281, Run-ID `47550205347`: erfolgreich abgeschlossen.
- Run: https://github.com/Chialya/SynoCourier/actions/runs/47550205347
- APK-Artefakt `SynoCourier-APK` vorhanden, Artefakt-ID `15945721825`, Größe 2.274.760 Bytes; nicht abgelaufen, Ablaufdatum 04.01.2027.
- Build, Signaturprüfung und Artefakt wurden am 05.12.2026 live über GitHub geprüft.
- Der erfolgreiche Build bestätigt Kompilierung, Signaturprüfung und Artefakterstellung. Die manuelle Prüfung auf dem Android-Gerät steht noch aus.

## Zuletzt umgesetzte Änderungen in Build 278
- Uhrzeitfeld auf der Backup-Seite: bisheriger Textbutton „Ändern“ durch den kompakten Bearbeiten-Button ersetzt.
- Auswahl „Exaktzeit / AlarmManager“ besteht im Code aus zwei Textzeilen; der zusätzliche Abstand wurde entfernt.
- Ausführungsmodus wird in `module_settings` gespeichert und beim erneuten Öffnen wieder eingelesen.
- Bei fehlender Exaktalarm-Berechtigung wird die Zeile „Automatisches Backup“ ausgegraut und der Schalter deaktiviert.
- Der gespeicherte Schalterzustand wird bei fehlender Berechtigung nicht automatisch auf Aus gesetzt. Die automatische Ausführung wird über `auto_suspended` ausgesetzt; Scheduler und Worker prüfen, ob automatische Ausführung zulässig ist.
- Bei wieder vorhandener Berechtigung ist die Wiederaufnahme des zuvor aktivierten Zeitplans implementiert.
- Diese Änderungen sind Bestandteil von Commit `27a1719` und Build 278. Die manuelle Geräteprüfung steht noch aus.

## Funktionaler Bestand
- DSM-/Synology-FileStation-Anmeldung über Session-Cookie funktioniert; keine wiederholten Trusted-Client-/Login-Einträge.
- SMS- und Anruflisten-Backup funktionieren grundsätzlich.
- Signal-Synchronisierung bleibt ein Fehler-/Optimierungsschwerpunkt.
- Module Anrufliste, SMS und Signal sind standardmäßig deaktiviert; WhatsApp ist sichtbar, aber deaktiviert.
- Signal-Ordnerauswahl ist nur gültig, wenn der ausgewählte letzte Ordner `SignalBackups` heißt.
- Backup-Zeitplan läuft über WorkManager.

## Zuletzt dokumentierte UI-/Backup-Anforderungen
- Schriftgröße 1: dieselbe Größe wie Schriftgröße 2 (15 sp), aber immer `FontWeight.Bold` (700). Die Unterscheidung erfolgt ausschließlich über die Schriftstärke.
- Wiederherstellungs-Modulkarten: ausgewählter Hintergrund `#E4EAD9`, nicht ausgewählt `#ECE1CE`; grüner Rahmen `#35A853` (2 dp ausgewählt), sonst `#D2C5B1` (1 dp); Schatten 2 dp. Die vier Icons bleiben unverändert.
- Backup-Liste: Datum und Uhrzeit als einzige Textzeile pro Eintrag; nicht-textliche Gestaltung bleibt erhalten.
- SMS- und Anruflisten-Dateinamen enthalten Datum und Uhrzeit. Alte Dateinamen bleiben wiederherstellbar.
- Retentionslogik für SMS/Anrufliste und Signal muss gegen die verbindlichen Regeln in `ENTSCHEIDUNGEN.md` geprüft werden.
- Der Bearbeiten-Button ist gestalterisch freigegeben; genaue Spezifikation steht in `ENTSCHEIDUNGEN.md`.

## Wichtige Infrastruktur
- Synology DS920+, DSM 7.4.1-90080 Update 1, NAS `192.168.0.31`.
- Signaturdatei liegt auf dem NAS unter `/volume1/Software/SynoCourier/keys/synocourier-signing.jks`, Alias `synocourier`.
- GitHub Secret: `DSK_SIGNING`.
- APK soll als GitHub-Actions-Artefakt im üblichen Build-Downloadbereich verfügbar sein.


## Änderungen aus dem UI-Auftrag vom 05.12.2026
- Backup-Status zeigt nur noch eine kompakte, dynamische Zusammenfassung der aktivierten Module; Signal-Diagnosezeilen werden nicht mehr an den Ergebnistext angehängt.
- Das vollständige technische Protokoll bleibt auf der separaten Seite „Log“ erhalten. Dort steht oberhalb des Protokollfeldes der Startzeitpunkt der zugehörigen Sicherung.
- Exaktzeit-Auswahl wird bei fehlender Exaktalarm-Berechtigung rot dargestellt.
- WorkManager und AlarmManager verwenden Schriftgröße 3.
- Der Ordner-Bearbeiten-Button entspricht 56 × 34 dp, Radius 17 dp, 2 dp dunkler Rahmen, dunkler Hintergrund und weißes Stiftsymbol 20 dp.
- Der direkte Button zum Öffnen der Wecker-Einstellungen wurde entfernt.
- „Wecker und Erinnerungen“ zeigt bei fehlender Berechtigung orange im WorkManager-Modus und rot im Exaktzeit-Modus.
- Manuelle Geräteprüfung dieser Änderungen steht noch aus.


## Änderungen nach Build 281
- Backup → Einstellungen → Exaktzeit: Rot nur bei ausgewählter Exaktzeit und fehlender Berechtigung. Nicht ausgewählt bleibt das Feld neutral.
- Startseite → Berechtigungen: „Wecker und Erinnerungen“ wird separat angezeigt; fehlend orange bei WorkManager und rot bei Exaktzeit, erteilt grün.
- Startseite → Backup: WhatsApp wird zusätzlich als deaktivierter Eintrag angezeigt.
- Navigationsmenü: „Über“ steht an letzter Position; die Seitenzuordnung der bestehenden Menüpunkte bleibt erhalten.
- Manuelle Geräteprüfung und Build des Quellcode-Commits stehen noch aus.


## Korrektur der Berechtigungsanzeige auf der Startseite
- Die zusätzliche Einzelzeile „Wecker und Erinnerungen“ wurde entfernt.
- Die vorhandene Gesamtanzeige berücksichtigt die Exaktalarm-Berechtigung: Bei WorkManager führt eine fehlende Exaktalarm-Berechtigung zur orangefarbenen Stufe „Notwendige Berechtigungen vorhanden“; bei ausgewählter Exaktzeit zur roten Stufe „Berechtigungen fehlen“. Grün („Alle Berechtigungen vorhanden“) erscheint nur, wenn auch die Exaktalarm-Berechtigung erteilt ist.


## Änderungen aus dem freigegebenen Auftrag vom 05.12.2026
- App-Berechtigungen: „Wecker und Erinnerungen“ steht ausschließlich im Block „Manuell“, als letzter Berechtigungseintrag unmittelbar oberhalb des Buttons „App-Info öffnen“.
- Bezeichnung und Status stehen in zwei linksbündigen Zeilen. „Erteilt“ ist grün; „Nicht erteilt“ ist bei ausgewählter Exaktzeit rot und bei WorkManager orange.
- Die vorhandene Statusprüfung bei Rückkehr in die App (ON_RESUME) aktualisiert auch den Status der Exaktalarm-Berechtigung; dafür war keine zusätzliche Lifecycle-Logik erforderlich.
- Backup → Module → Signal-Ordner: Der Bearbeiten-Button wurde auf 52 × 32 dp mit 16 dp Radius angepasst, passend zum vorhandenen Bearbeiten-Button unter Einstellungen.
- Codeänderungen sind vorbereitet für den nächsten Build; Build- und Geräteprüfung stehen noch aus.


## Berechtigungen als Voraussetzung für automatische Backups – 06.12.2026
- Exaktzeit macht ausschließlich „Wecker und Erinnerungen“ verpflichtend. Die Exaktzeit-Auswahl bleibt nur bei ausgewählter Exaktzeit und fehlender Wecker-Berechtigung rot.
- Für automatische Backups müssen SMS- bzw. Anruflistenberechtigung nur dann erfüllt sein, wenn das jeweilige Modul aktiviert ist. Lokale Netzwerkberechtigung (ab Android 17) und alle drei Hintergrundbedingungen bleiben unabhängig von den Modulen verpflichtend.
- Die Wecker-Berechtigung wird zusätzlich nur im Modus Exaktzeit verpflichtend. Benachrichtigungen bleiben optional.
- Fehlt mindestens eine verpflichtende Voraussetzung, bleibt der gespeicherte Schalterzustand erhalten; der Zeitplan wird ausgesetzt und der Schalter ausgegraut/deaktiviert.
- Die Aussetzung wird in Scheduler und Worker anhand einer zentralen Laufzeitprüfung durchgesetzt. Bei wieder erfüllten Voraussetzungen wird ein zuvor aktivierter Zeitplan fortgesetzt.
- Auf der Backup-Seite erscheint „Berechtigungen fehlen“ als roter Chip. Im WorkManager-Modus steht er rechts neben „Empfohlen“; beide Chips sind gleichzeitig sichtbar.
- Der Status „Erteilt“ für „Wecker und Erinnerungen“ wird fett dargestellt.
- Quellcodeänderung vorbereitet und committed; Build- und manuelle Geräteprüfung stehen noch aus.


## Modulabhängige Berechtigungen und Statusdarstellung – 06.12.2026
- SMS-Berechtigung ist für automatische Backups nur verpflichtend, wenn das SMS-Modul aktiviert ist.
- Anruflistenberechtigung ist für automatische Backups nur verpflichtend, wenn das Anruflisten-Modul aktiviert ist.
- Bei deaktiviertem Modul bleibt die zugehörige Berechtigung optional. Die Änderung eines Modulschalters wird unmittelbar in der Laufzeitprüfung des automatischen Backup-Zeitplans berücksichtigt.
- Auf „App-Berechtigungen“ verwenden sämtliche Statusmeldungen einheitlich 15 sp und FontWeight.Medium (500).
- Statusfarben: Grün #2E7D32, Rot #B3261E, Orange #B26A00. Unbekannte oder noch geprüfte Zustände sind orange; „Nicht verfügbar – keine Einschränkung“ ist grün.
- Die Codeänderung ist committed; Build und manuelle Geräteprüfung stehen noch aus.


## Automatisches Backup bei vollständig deaktivierten Modulen – 06.12.2026
- Sind Anrufliste, SMS und Signal deaktiviert, ist das automatische Backup nicht ausführbar.
- Der Schalter „Automatisches Backup“ wird in diesem Zustand ausgegraut und deaktiviert; sein gespeicherter Ein-/Aus-Zustand bleibt unverändert.
- Beim Deaktivieren des letzten Moduls wird ein bereits eingeplanter automatischer Auftrag ausgesetzt und entfernt. Wird wieder mindestens ein Modul aktiviert, kann ein zuvor eingeschalteter Zeitplan bei erfüllten Voraussetzungen fortgesetzt werden.
- Die Berechtigungsprüfung und die Berechtigungsanzeige bleiben von dieser Regel unberührt.
- Die Laufzeitprüfung verhindert zusätzlich, dass ein bereits gestarteter/geplanter Worker ohne aktiviertes Backup-Modul eine Sicherung ausführt.
- Codeänderung vorbereitet; Build und manuelle Geräteprüfung stehen noch aus.


## App-Berechtigungen: optionale Statusfarben und Anforderungsbutton – 06.12.2026
- Auf der Seite „App-Berechtigungen“ wird eine fehlende Anruflistenberechtigung orange angezeigt, wenn das Anruflisten-Modul deaktiviert ist; bei aktiviertem Modul bleibt sie rot. Erteilte Berechtigungen bleiben grün.
- Die SMS-Berechtigung wird entsprechend orange angezeigt, wenn das SMS-Modul deaktiviert ist, und rot, wenn das Modul aktiviert ist; erteilte Berechtigungen bleiben grün.
- Der Button „Berechtigungen anfordern“ ist deaktiviert, wenn alle Runtime-Berechtigungen erteilt sind oder keine der noch fehlenden Berechtigungen erneut angefragt werden kann.
- Bereits angefragte Runtime-Berechtigungen werden dauerhaft markiert. Zusammen mit Androids `shouldShowRequestPermissionRationale()` wird zwischen noch anfragbaren und endgültig abgelehnten Berechtigungen unterschieden. Der erste Antrag bleibt möglich.
- SMS wird weiterhin nicht über diesen Button angefordert, sondern manuell über die Android-App-Einstellungen.
- Codeänderung vorbereitet; Build und manuelle Geräteprüfung stehen noch aus.


## Einheitliche Freigabe des automatischen Backups – 06.12.2026
- Die fachliche Verfügbarkeit des automatischen Backups wird zentral in `BackupRuntimeSettings.evaluateAutoBackupAvailability` ausgewertet.
- Das Ergebnis berücksichtigt aktive Backup-Module und sämtliche verpflichtenden Voraussetzungen/Berechtigungen.
- Die Backup-Oberfläche verwendet dasselbe Ergebnis für die ausgegraute Zeile und die Deaktivierung des Schalters. Fehlende Module und fehlende Berechtigungen werden dadurch identisch dargestellt.
- Scheduler und Laufzeitschutz verwenden dieselbe zentrale Prüfung; getrennte Modul-/Berechtigungsentscheidungen an diesen Stellen entfallen.
- Der gespeicherte Schalterzustand bleibt bei einer vorübergehenden Sperre unverändert. NAS-Verbindungsstatus und laufende UI-Vorgänge bleiben zusätzliche Bedienbedingungen.
- Implementierung committed; Build und manuelle Geräteprüfung stehen noch aus.


## Zentrale Berechtigungsübersicht auf der Startseite – 06.12.2026
- Die Einstufung verpflichtender und optionaler Berechtigungen erfolgt zentral in `PermissionStatusManager`.
- SMS und Anrufliste sind nur bei aktiviertem jeweiligem Modul verpflichtend; die Exaktalarm-Berechtigung nur bei ausgewählter Exaktzeit.
- Lokale Netzwerkberechtigung und Hintergrundvoraussetzungen sind verpflichtend. Benachrichtigungen sind immer optional.
- Der Manager liefert ausschließlich `ALL_GRANTED`, `OPTIONAL_MISSING` oder `REQUIRED_MISSING`.
- Die Startseite enthält keine eigene Berechtigungs- oder Modulprüfung mehr, sondern bildet das Ergebnis nur auf Text und Farbe ab.
- Die Freigabeprüfung für automatische Backups in `BackupRuntimeSettings` bleibt davon getrennt und unverändert.
- Codeänderung committed; Build und manuelle Geräteprüfung stehen noch aus.


## Meilenstein Baseline 1 – Version 3 (Build 291) – 06.12.2026
- Gesicherter Quellcode-Stand: Commit `431e4eac8082de9b3ff5de2ce2fb585d4ef75262` (`Centralize dashboard permission status`).
- GitHub-Actions-Build 291, Run-ID `47640347863`: erfolgreich; Release-APK erstellt, Signatur und Dateigröße erfolgreich geprüft und Artefakt hochgeladen.
- APK-Artefakt: `SynoCourier-APK`, ID `15983449748`, SHA-256 `6ca0fa2a50cc5ff6c253c854a19aa83fd8aefe5f9e99ce76ef228c94a5c3ae36`; GitHub-Artefaktablauf am 05.01.2027.
- Wiederherstellungsreferenz: Branch `milestone/v3-build-291`, angelegt direkt auf dem genannten Commit. Dieser Branch ist ausschließlich als Rückkehrpunkt vorgesehen und wird nicht für die laufende Entwicklung verwendet.
- Die laufende Entwicklung wird auf `main` fortgesetzt. Der Meilenstein-Branch bleibt davon getrennt.
- Eine gesonderte manuelle Geräteprüfung genau dieser Build-291-APK ist in diesem Eintrag nicht bestätigt.

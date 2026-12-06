# SynoCourier – Offene Punkte und Prüfaufträge

Stand: 06.12.2026

## Build 278 – manuelle Geräteprüfung
Der Code für die folgenden drei Änderungen ist in Commit `27a1719` enthalten und Build 278 war erfolgreich. Die manuelle Geräteprüfung ist noch nicht bestätigt.
- [ ] Bearbeiten-Button am Uhrzeitfeld: Darstellung, 56 × 34 dp, Radius 17 dp, Rahmen 2 dp `#202020`, Hintergrund `#303030`, weißes Stiftsymbol 20 dp.
- [ ] „Exaktzeit / AlarmManager“ zeigt zwei Textzeilen und hat dieselbe Feldhöhe wie „Energiesparend / WorkManager“; Gestaltung des WorkManager-Feldes bleibt unverändert.
- [ ] Bei fehlender Exaktalarm-Berechtigung ist „Automatisches Backup“ ausgegraut und der Schalter nicht bedienbar.
- [ ] Vorher gespeicherter Schalterzustand bleibt erhalten; solange die Berechtigung fehlt, wird kein automatisches Backup ausgeführt.
- [ ] Nach Wiedererteilung der Berechtigung wird der Zeitplan entsprechend dem vorher gespeicherten Schalterzustand fortgesetzt.
- [ ] Bestehende vollständige Deaktivierung des Einstellungen-Blocks bei fehlgeschlagenem NAS-Verbindungstest bleibt unverändert.
- [ ] Prüfen, dass ein bereits eingeplanter automatischer WorkManager-Auftrag während der Aussetzung nicht ausgeführt wird.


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


## Build 281 – manuelle Geräteprüfung
Build 281 ist mit Quellcode-Commit `90ddefa` erfolgreich; APK-Artefakt `15945721825` ist vorhanden. Die folgenden Punkte sind noch auf dem Android-Gerät zu prüfen.
- [ ] Backup → Status: keine technische Protokollliste mehr unter dem Ergebnistext.
- [ ] Backup → Status: kurze dynamische Zusammenfassung mit den jeweiligen SMS-/Anrufzahlen und Signalstatus.
- [ ] Log: Datum und Uhrzeit der zugehörigen Sicherung stehen zwischen Buttons und Protokollfeld; Aktualisieren lädt Text und Zeitstempel gemeinsam.
- [ ] Backup: Exaktzeit-Auswahl ist bei fehlender Exaktalarm-Berechtigung rot (Hintergrund #FCE4E4, Rahmen #B3261E).
- [ ] Backup: WorkManager und AlarmManager sind in Schriftgröße 3 dargestellt.
- [ ] Backup → Modul → Ordner: Bearbeiten-Button 56 × 34 dp, Radius 17 dp, Rahmen 2 dp #202020, Hintergrund #303030, Stiftsymbol weiß 20 dp.
- [ ] App-Berechtigungen → Automatisch: Button „Einstellungen für Wecker öffnen“ ist entfernt.
- [ ] App-Berechtigungen → Automatisch: „Wecker und Erinnerungen“ ist bei fehlender Berechtigung orange im WorkManager-Modus und rot bei Exaktzeit; „Erteilt“ bleibt grün.


## Neuer UI-Auftrag – nächste Geräteprüfung
- [ ] Backup → Einstellungen: Exaktzeit ist nicht ausgewählt und bleibt trotz fehlender Exaktalarm-Berechtigung neutral.
- [ ] Backup → Einstellungen: Exaktzeit ist ausgewählt und die Berechtigung fehlt; Feld ist rot.
- [ ] Startseite → Berechtigungen: Die vorhandene Gesamtanzeige berücksichtigt „Wecker und Erinnerungen“: orange bei fehlender Berechtigung im WorkManager-Modus, rot bei fehlender Berechtigung im Exaktzeit-Modus, grün nur bei vollständig erteilten Berechtigungen. Keine separate Einzelzeile.
- [ ] Startseite → Backup: WhatsApp wird als deaktivierter Eintrag mit rotem X angezeigt.
- [ ] Navigationsmenü: „Über“ steht am Ende; Auswahl öffnet weiterhin die Über-Seite, „Log“ weiterhin die Log-Seite.
- [ ] Bestehende Übersichtsinformationen und alle übrigen Menüpunkte bleiben unverändert.

- [ ] Startseite: Die Gesamtanzeige wechselt bei fehlender Exaktalarm-Berechtigung zwischen orange (WorkManager) und rot (Exaktzeit); die zusätzliche Einzelzeile ist nicht vorhanden.


## Berechtigungsanzeige „Wecker und Erinnerungen“ – Quellcode umgesetzt
- [x] Der Eintrag steht ausschließlich im Block „Manuell“, unmittelbar oberhalb von „App-Info öffnen“.
- [x] Bezeichnung und Status stehen linksbündig in zwei Zeilen mit jeweils 15 sp.
- [x] „Erteilt“ ist grün; „Nicht erteilt“ ist bei Exaktzeit rot und bei WorkManager orange.
- [x] Die bestehende Statusprüfung bei Rückkehr in die App (ON_RESUME) aktualisiert den Berechtigungsstatus weiterhin.
- [ ] Neuer Build und manuelle Geräteprüfung stehen noch aus.
- [ ] Der separate Bearbeiten-Button des Signal-Ordners (52 × 32 dp, Radius 16 dp) ist nicht Bestandteil dieses Auftrags und bleibt ein eigener Prüfpunkt.


## Berechtigungsabhängige Aktivierung des Backup-Zeitplans – 06.12.2026
- [x] Exaktzeit macht ausschließlich die Berechtigung „Wecker und Erinnerungen“ verpflichtend.
- [x] Exaktzeit-Feld bleibt nur bei ausgewählter Exaktzeit und fehlender Wecker-Berechtigung rot.
- [x] Verpflichtende Berechtigungen zentral für automatische Backups prüfen; Benachrichtigungen bleiben optional.
- [x] Bei fehlenden Voraussetzungen Zeitplan aussetzen, Schalter ausgegraut/deaktiviert anzeigen und gespeicherten Schalterzustand erhalten.
- [x] Bei Wiederherstellung aller Voraussetzungen den zuvor aktivierten Zeitplan automatisch fortsetzen.
- [x] Roter Chip „Berechtigungen fehlen“ rechts neben „Empfohlen“ anzeigen, wenn beide Bedingungen zutreffen.
- [x] Status „Erteilt“ bei „Wecker und Erinnerungen“ fett darstellen.
- [ ] Neuer GitHub-Actions-Build erfolgreich abschließen.
- [ ] Verhalten auf dem Android-Gerät manuell prüfen.


## Modulabhängige Berechtigungen und Statusdarstellung – nächster Build
- [ ] App-Berechtigungen: Alle Statusmeldungen sind 15 sp und FontWeight.Medium (500); keine Statusmeldung ist fett.
- [ ] App-Berechtigungen: Grün #2E7D32, Rot #B3261E, Orange #B26A00; unbekannte/geprüfte Zustände orange, „Nicht verfügbar – keine Einschränkung“ grün.
- [ ] Backup → Module: SMS aus, SMS-Berechtigung fehlt – automatischer Zeitplan bleibt bezüglich SMS ausführbar.
- [ ] Backup → Module: SMS an, SMS-Berechtigung fehlt – automatischer Zeitplan wird ausgesetzt und der Schalter deaktiviert; nach Berechtigungserteilung wird er fortgesetzt.
- [ ] Backup → Module: Anrufliste aus, Anruflistenberechtigung fehlt – automatischer Zeitplan bleibt bezüglich Anrufliste ausführbar.
- [ ] Backup → Module: Anrufliste an, Anruflistenberechtigung fehlt – automatischer Zeitplan wird ausgesetzt und nach Berechtigungserteilung fortgesetzt.
- [ ] Prüfen, dass lokale Netzwerk- und Hintergrundvoraussetzungen sowie die Exaktzeit-Berechtigung weiterhin unverändert verpflichtend bleiben.
- [ ] Build erfolgreich abschließen und Verhalten auf dem Android-Gerät manuell prüfen.


## Automatisches Backup ohne aktive Module – nächster Build
- [ ] Alle drei Module (Anrufliste, SMS, Signal) deaktiviert: Schalter „Automatisches Backup“ ist ausgegraut und nicht bedienbar.
- [ ] Der zuvor gespeicherte Schalterstatus bleibt beim Deaktivieren des letzten Moduls erhalten.
- [ ] Ein bereits eingeplanter automatischer Auftrag wird ausgesetzt und ohne aktive Module nicht ausgeführt.
- [ ] Nach Aktivierung mindestens eines Moduls wird ein zuvor eingeschalteter Zeitplan bei erfüllten Voraussetzungen fortgesetzt.
- [ ] Die bestehende Berechtigungsprüfung und sämtliche Berechtigungsanzeigen bleiben unverändert.
- [ ] Build erfolgreich abschließen und Verhalten auf dem Android-Gerät manuell prüfen.


## App-Berechtigungen – nächster Build
- [ ] Anrufliste erteilt: Status grün.
- [ ] Anrufliste nicht erteilt und Modul deaktiviert: Status orange.
- [ ] Anrufliste nicht erteilt und Modul aktiviert: Status rot.
- [ ] SMS erteilt: Status grün.
- [ ] SMS nicht erteilt und Modul deaktiviert: Status orange.
- [ ] SMS nicht erteilt und Modul aktiviert: Status rot.
- [ ] „Berechtigungen anfordern“ ist aktiv, solange mindestens eine fehlende Runtime-Berechtigung noch angefragt werden kann.
- [ ] Nach erstmaliger Ablehnung bleibt der Button aktiv, sofern Android einen weiteren Antrag zulässt.
- [ ] Nach endgültiger Ablehnung aller fehlenden Runtime-Berechtigungen ist der Button deaktiviert.
- [ ] Sind alle Runtime-Berechtigungen erteilt, ist der Button deaktiviert.
- [ ] SMS bleibt aus dem Runtime-Anforderungssatz ausgeschlossen und wird weiterhin manuell erteilt.
- [ ] Übrige Statusfarben, Berechtigungsprüfungen und Backup-Abläufe bleiben unverändert.
- [ ] Build erfolgreich abschließen und Verhalten auf dem Android-Gerät manuell prüfen.


## Einheitliche Freigabe des automatischen Backups – nächster Build
- [ ] Fehlende verpflichtende Berechtigungen: Zeile „Automatisches Backup“ und Schalter sind ausgegraut/deaktiviert.
- [ ] Alle Backup-Module deaktiviert: Zeile und Schalter sind optisch identisch ausgegraut/deaktiviert.
- [ ] Mindestens ein Modul aktiv und alle Pflichtvoraussetzungen erfüllt: normale Darstellung und Bedienbarkeit (sofern NAS-Konfiguration gültig und kein Vorgang läuft).
- [ ] Bei einer Sperre bleibt der gespeicherte Ein-/Aus-Zustand erhalten; nach Wegfall des Sperrgrunds wird ein zuvor aktivierter Zeitplan fortgesetzt.
- [ ] Scheduler und Laufzeitschutz verwenden dieselbe zentrale Verfügbarkeitsprüfung.
- [ ] Exaktzeit-, WorkManager-, NAS-Verbindungs- und Hintergrundvoraussetzungen bleiben unverändert.
- [ ] Build erfolgreich abschließen und Verhalten auf dem Android-Gerät manuell prüfen.


## Startseiten-Berechtigungsübersicht – nächster Build
- [ ] Alle Berechtigungen erteilt: Grün, „Alle Berechtigungen vorhanden“.
- [ ] Alle verpflichtenden Berechtigungen erteilt, mindestens eine optionale fehlt: Orange, „Notwendige Berechtigungen vorhanden“.
- [ ] Mindestens eine verpflichtende Berechtigung fehlt oder ist noch nicht zuverlässig ermittelt: Rot, „Berechtigungen fehlen“.
- [ ] SMS und Anrufliste sind abhängig vom jeweiligen Modul optional/verpflichtend.
- [ ] Exaktalarm ist nur bei ausgewählter Exaktzeit verpflichtend.
- [ ] Benachrichtigungen bleiben immer optional.
- [ ] Lokale Netzwerk- und Hintergrundvoraussetzungen bleiben verpflichtend.
- [ ] Startseite stellt ausschließlich das Ergebnis von `PermissionStatusManager` dar.
- [ ] `BackupRuntimeSettings`, Scheduler und Worker bleiben unverändert.
- [ ] Build erfolgreich abschließen und Verhalten auf dem Android-Gerät manuell prüfen.


## Meilenstein Baseline 1 – Build 291
- [x] Build 291 erfolgreich abgeschlossen.
- [x] Release-APK erstellt, Signaturprüfung erfolgreich und GitHub-Artefakt vorhanden.
- [x] Wiederherstellungsbranch `milestone/v3-build-291` auf Commit `431e4eac8082de9b3ff5de2ce2fb585d4ef75262` angelegt.
- [ ] Build-291-APK auf dem Android-Gerät manuell prüfen.
- [ ] APK-Artefakt vor dem 05.01.2027 zusätzlich dauerhaft außerhalb der zeitlich begrenzten GitHub-Actions-Artefaktablage sichern.

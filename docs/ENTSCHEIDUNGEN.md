# SynoCourier – Festgehaltene Entscheidungen und Sollverhalten

Stand: 07.12.2026

## Versionierung und Veröffentlichung
- App-Anzeige ausschließlich `Version 3 (Build N)`.
- Keine zusätzlichen Unterversionen wie `3.x` oder `1.3.x`.
- APK als signiertes GitHub-Actions-Artefakt.
- Kein Play-Store-/ADB-Installationsworkflow als Standard voraussetzen.
- Paketname `de.dasuku.synocourier`; die ältere App mit anderem Paketnamen soll parallel installierbar bleiben.

## UI-Grundgestaltung
- Compose / Material 3.
- Haupt-Hintergrund der Boxen: `#ECE1CE`.
- App-Bar und Statusleiste: `#B1E9FC`; App-Bar bleibt beim Scrollen statisch.
- App-Bar-Titel zentriert, 24 sp.
- Schriftgröße 2 entspricht 15 sp. Schriftgröße 1 entspricht ebenfalls 15 sp, wird aber grundsätzlich mit `FontWeight.Bold` (700) dargestellt. Größe 1 ist damit keine größere Schrift und keine Soft-Bold-/SemiBold-Variante. Für jede Verwendung von Größe 1 im Quelltext gilt `FontWeight.Bold`; Größe 2 bleibt in ihrer vorgesehenen normalen Schriftstärke. Beschreibungen bleiben kleiner.
- Keine eigenmächtigen Layoutänderungen bei Aufträgen, die nur einzelne Text-/Designmerkmale betreffen.

## Wiederherstellungs-Modulkarten auf Seite 1
- Vier Module/Icons beibehalten; WhatsApp bleibt sichtbar, aber deaktiviert.
- Nicht ausgewählt: Hintergrund `#ECE1CE`, Rahmen 1 dp `#D2C5B1`.
- Ausgewählt: Hintergrund `#E4EAD9`, grüner Rahmen 2 dp `#35A853`.
- Äußerer Schatten/Elevation 2 dp, keine inneren Schatten.
- Hinweistext „Wähle genau ein Modell aus“ entfernen.

## Backup-Liste auf Seite 2
- Pro Eintrag nur eine Textzeile: Datum und Uhrzeit fett.
- Die zwei kleineren Textzeilen darunter entfallen.
- Nicht-textliche Gestaltung vollständig erhalten: passendes Modul-Mini-Icon, grüner Statuspunkt, Karten, Abstände, Farben, Schatten und Anordnung.
- Überschrift „Signal Backups auf dem NAS“ in normaler Schriftstärke.
- Zeitquelle:
  - Signal: Zeit aus Ordnername `signal-backup-YYYY-MM-DD-HH-MM-SS`.
  - Neue SMS-/Anruflisten-Backups: Zeit aus Dateiname.
  - Alte SMS-/Anruflisten-Backups ohne Uhrzeit: NAS-Dateierstellungszeit.

## Bearbeiten-Button
- Kompakter Button direkt unter dem zugehörigen Schalter.
- Exakt gleiche Breite und Höhe wie der Schalter; Referenzmaß 56 × 34 dp.
- Vollständig halbrunde Enden, Radius = halbe Höhe (17 dp).
- Umrandung 2 dp, dunkel `#202020`.
- Hintergrund dunkel `#303030`.
- Helles/weißes Stiftsymbol `#FFFFFF`, Symbolgröße 18 dp.
- Kein Textlabel.
- Button-Abmessungen, Radius und Rahmen bleiben konstant, auch wenn die Symbolgröße verändert wird.

## SMS-Backups
- Neue Dateinamen enthalten Datum UND Uhrzeit, z. B. `SMS-Backup-2026-12-04-21-35-00`.
- Die Wiederherstellung unterstützt bei SMS weiterhin neue und alte Dateinamen.
- Retention:
  1. Das neueste Backup eines Tages ersetzt das vorhandene Backup desselben Tages.
  2. Backups unterschiedlicher Tage bleiben erhalten.
  3. Immer die zwei jüngsten tatsächlich vorhandenen Backup-Tage behalten.
  4. Erst wenn ein neuer Backup-Tag hinzukommt, den ältesten Backup-Tag löschen.
- Löschen erst nach erfolgreicher Übertragung und Verifikation.

## Signal-Retention – verbindliche zwei Fälle

### Fall A: Beide Signal-Backups stammen vom selben Tag
Beispiel: beide Ordner tragen das Datum 03.12.
- Beide Backups gelten als auf dem NAS vorhanden.
- Vorhandene NAS-Backups des vorherigen Backup-Tages bleiben unangetastet.
- Ältere Backup-Tage werden entfernt.
- Höchstens zwei unterschiedliche Backup-Tage behalten.
- Höchstens zwei Backups desselben Tages behalten.

### Fall B: Die beiden Signal-Backups stammen von unterschiedlichen Tagen
Beispiel: 03.12. und 01.12.
- Beide Backups vollständig auf dem NAS aktualisieren.
- Ältere NAS-Daten entfernen.
- Auf dem NAS danach exakt diese beiden Backup-Tage behalten.

Diese Regeln dürfen nicht vereinfacht oder anders interpretiert werden. Vor dem Löschen müssen Transfer und Verifikation erfolgreich sein; bei Fehlern vorherige NAS-Backups erhalten.

## Backup-Zeitplan und Signal-Pfad
- Zeitplan über WorkManager.
- Die Auswahl „Exaktzeit / AlarmManager“ besteht aus genau zwei Textzeilen und muss dieselbe Höhe wie „Energiesparend / WorkManager“ haben.
- Der ausgewählte Ausführungsmodus wird dauerhaft gespeichert und nach erneutem Öffnen der Backup-Seite wiederhergestellt.
- Fehlen bei ausgewählter Exaktzeit die Berechtigungen für Wecker und Erinnerungen, wird die Zeile „Automatisches Backup“ ausgegraut und nicht bedienbar.
- Der gespeicherte Schalterzustand bleibt dabei unverändert; die automatische Ausführung wird technisch ausgesetzt und nach Erteilung der Berechtigung mit dem vorherigen Zustand fortgesetzt.
- Diese Aussetzung muss auch die Ausführung bereits eingeplanter automatischer WorkManager-Aufträge verhindern.
- Bei aktivem Zeitplan ohne Ladevorgang: Hinweis „Zeitplan: aktiviert – es wird nicht geladen“, wenn „Nur während des Ladens“ aktiv ist.
- Signal-Schalter nur aktivierbar, wenn der ausgewählte Pfad im Ordner `SignalBackups` endet.
- Vorgabetext zur Pfadauswahl: „Gib den Pfad für den Ordner SignalBackups an.“
- Zielordnerfeld erhält `/home` nur, wenn es leer ist.

## Technische Leitlinien
- DSM DS-file Session-Cookie-Login gilt als funktionierend; keine unnötigen erneuten Logins/Trusted-Client-Einträge einführen.
- HTTPS-Verbindungen nach Möglichkeit wiederverwenden; Verbindungsaufbau und NAS-Auflistungen minimieren.
- Für Signal möglichst inkrementell/neue Dateien erkennen; MD5 über DS-file bevorzugen, sofern verfügbar und zuverlässig; keine unnötig teuren Voll-Hashes, wenn vermeidbar.
- Synchronisierung darf bei Unsicherheit niemals Daten löschen.


## Backup-Status und Log-Anzeige
- Im Statusblock auf der Backup-Seite wird keine technische Schritt-/Diagnoseliste angezeigt. Das vollständige Protokoll bleibt ausschließlich auf der separaten Seite „Log“.
- Die Ergebniszeile ist kurz und dynamisch: aktivierte SMS-/Anruflisten-Module zeigen ihre Gesamtzahlen; Signal liefert eine knappe Zusammenfassung zum Nachrichten-Backup und zum Abgleich des Ordners „Files“. Keine technischen HTTP-, Zeit- oder Prüfschritte in dieser Zeile.
- Die Log-Seite zeigt zwischen Aktionsbuttons und Protokollfeld Datum und Uhrzeit des Starts genau des Backuplaufs, dessen Protokoll angezeigt wird. Quelle ist der im Log gespeicherte Startzeitstempel.

## Exaktzeit-Berechtigung und zugehörige UI
- Die Auswahlkarte „Exaktzeit“ wird nur dann rot dargestellt (Hintergrund #FCE4E4, Rahmen #B3261E), wenn Exaktzeit ausgewählt UND die Berechtigung für exakte Alarme nicht erteilt ist. Ist Exaktzeit nicht ausgewählt, bleibt die Karte neutral.
- Auf „App-Berechtigungen → Automatisch“ bleibt „Wecker und Erinnerungen“ bei fehlender Berechtigung orange, solange WorkManager gewählt ist. Bei ausgewählter Exaktzeit ist „Nicht erteilt“ rot. „Erteilt“ bleibt grün.
- Kein zusätzlicher Button zum direkten Öffnen der Wecker-Einstellungen im Berechtigungsblock.
- Die Bezeichnungen „WorkManager“ und „AlarmManager“ verwenden Schriftgröße 3.
- Der Ordner-Bearbeiten-Button verwendet 56 × 34 dp, Radius 17 dp, 2 dp Rahmen #202020, Hintergrund #303030 und weißes Stiftsymbol 20 dp.


## Startseite, Exaktzeit-Feld und Navigation – 05.12.2026
- Auf der Startseite wird „Wecker und Erinnerungen“ nicht separat angezeigt. Die Berechtigung fließt in die bestehende dreistufige Gesamtanzeige ein: fehlend orange bei WorkManager, fehlend rot bei ausgewählter Exaktzeit; grün nur bei vollständig erteilten Berechtigungen.
- Die Auswahlkarte „Exaktzeit“ ist nur dann rot, wenn Exaktzeit ausgewählt ist UND die Berechtigung für exakte Alarme fehlt. Bei nicht ausgewählter Exaktzeit bleibt sie neutral, unabhängig vom Berechtigungsstatus.
- Im Startseiten-Backupüberblick wird WhatsApp als deaktiviertes Modul mit rotem X angezeigt, solange kein WhatsApp-Backup verfügbar ist.
- Im Navigationsmenü steht „Über“ an letzter Position. Die interne Seitenzuordnung bleibt unverändert.

- Korrektur: Die Startseiten-Gesamtanzeige bewertet die Exaktalarm-Berechtigung mit. Eine fehlende Berechtigung ist im WorkManager-Modus nicht verpflichtend und führt daher zur orangefarbenen Stufe „Notwendige Berechtigungen vorhanden“; bei ausgewählter Exaktzeit ist sie verpflichtend und führt zu Rot („Berechtigungen fehlen“). Grün ist nur bei erteilten Berechtigungen einschließlich Exaktalarm-Berechtigung zulässig.


## App-Berechtigungen und Ordner-Bearbeiten-Button – 05.12.2026
- „Wecker und Erinnerungen“ wird im Berechtigungsbildschirm ausschließlich im Block „Manuell“ als letzter Berechtigungseintrag unmittelbar oberhalb des Buttons „App-Info öffnen“ angezeigt, nicht im Block „Automatisch“.
- Bezeichnung und Status stehen in zwei linksbündigen Zeilen.
- Statusdarstellung: „Erteilt“ grün; „Nicht erteilt“ bei ausgewählter Exaktzeit rot und bei WorkManager orange. Die vorhandene Prüfung bei ON_RESUME aktualisiert den tatsächlichen Status nach Rückkehr aus den Android-Einstellungen.
- Ausnahme für den Ordner-Bearbeiten-Button im Backup-Modulblock: Er verwendet 52 × 32 dp und 16 dp Radius, damit er exakt dem vorhandenen Bearbeiten-Button unter „Einstellungen“ entspricht. Die allgemeine Standardvorgabe für neu hinzukommende Bearbeiten-Buttons bleibt 56 × 34 dp / 17 dp Radius.


## Verpflichtende Berechtigungen für automatische Backups – 06.12.2026
- Exaktzeit verpflichtet ausschließlich zur Berechtigung „Wecker und Erinnerungen“. Die Auswahlkarte wird nur dann rot markiert, wenn Exaktzeit ausgewählt und diese Berechtigung nicht erteilt ist.
- Allgemeine Voraussetzungen für automatische Backups: SMS-Berechtigung nur bei aktiviertem SMS-Modul; Anruflistenberechtigung nur bei aktiviertem Anruflisten-Modul; lokale Netzwerkberechtigung (ab Android 17), Hintergrundnutzung der App, Hintergrunddatennutzung und keine automatische Pausierung bei Nichtnutzung sind unabhängig von den Modulen verpflichtend.
- „Wecker und Erinnerungen“ kommt nur hinzu, wenn der Ausführungsmodus Exaktzeit ist. Benachrichtigungen sind optional und dürfen den Zeitplan nicht sperren.
- Ist mindestens eine verpflichtende Voraussetzung nicht erfüllt oder noch nicht zuverlässig ermittelt, wird der automatische Zeitplan ausgesetzt. Der gespeicherte Schalterzustand bleibt unverändert; die UI zeigt den Schalter ausgegraut und nicht bedienbar.
- Nach Wiederherstellung aller Voraussetzungen wird ein zuvor eingeschalteter Zeitplan automatisch fortgesetzt.
- Backup-Seite: Der rote Chip „Berechtigungen fehlen“ steht rechts neben dem grünen Chip „Empfohlen“, wenn WorkManager empfohlen wird und zugleich verpflichtende Berechtigungen fehlen. Ohne „Empfohlen“ wird nur der rote Chip angezeigt.


## Modulabhängige Berechtigungen für automatische Backups – 06.12.2026
- Ist das SMS-Modul auf „Backup → Module“ aktiviert, ist die SMS-Berechtigung für automatische Backups verpflichtend. Bei deaktiviertem SMS-Modul ist sie optional.
- Ist das Anruflisten-Modul aktiviert, ist die Anruflistenberechtigung für automatische Backups verpflichtend. Bei deaktiviertem Modul ist sie optional.
- Die Modulschalter steuern die Pflichtprüfung unmittelbar. Bei fehlender Berechtigung eines aktivierten Moduls wird ein bereits aktivierter automatischer Zeitplan ausgesetzt; der gespeicherte Schalterzustand bleibt erhalten und der Zeitplan wird nach Wiederherstellung der Voraussetzungen fortgesetzt.
- Alle anderen Pflichtvoraussetzungen, insbesondere lokale Netzwerkberechtigung, Hintergrundbedingungen und die zusätzliche Exaktzeit-Berechtigung, bleiben unverändert.
- Auf „App-Berechtigungen“ haben sämtliche Statusmeldungen 15 sp und FontWeight.Medium (500). Farben: Grün #2E7D32, Rot #B3261E, Orange #B26A00; unbekannte Zustände orange, „Nicht verfügbar – keine Einschränkung“ grün.


## Automatisches Backup bei deaktivierten Modulen – 06.12.2026
- Sind Anrufliste, SMS und Signal gleichzeitig deaktiviert, darf kein automatisches Backup ausgeführt werden.
- Der Schalter „Automatisches Backup“ ist dann deaktiviert und ausgegraut. Der gespeicherte Schalterzustand wird nicht verändert.
- Beim Deaktivieren des letzten Moduls wird der Zeitplan technisch ausgesetzt; bei erneut aktiviertem Modul wird ein zuvor eingeschalteter Zeitplan nach Erfüllung der bestehenden Voraussetzungen fortgesetzt.
- Diese Regel ergänzt ausschließlich die Ausführungsfreigabe. Die Pflichtberechtigungen, ihre Prüfung, Statusanzeige und Fehlermeldungen werden dadurch nicht verändert.
- Scheduler und Worker müssen die Modulaktivität zusätzlich zur bestehenden Berechtigungsprüfung berücksichtigen.


## Statusfarben optionaler Berechtigungen und Runtime-Anforderungsbutton – 06.12.2026
- Auf „App-Berechtigungen“ wird eine fehlende SMS- bzw. Anruflistenberechtigung orange dargestellt, wenn das zugehörige Modul deaktiviert und die Berechtigung damit optional ist. Ist das Modul aktiviert, bleibt der fehlende Status rot; erteilte Berechtigungen sind grün.
- Der Button „Berechtigungen anfordern“ ist nur aktiv, wenn mindestens eine fehlende Runtime-Berechtigung noch angefragt werden kann.
- Zur Erkennung endgültiger Ablehnung wird je Runtime-Anforderung persistent gespeichert, dass der Antrag bereits gestellt wurde. Eine fehlende Berechtigung gilt als erneut anfragbar, wenn sie noch nie angefragt wurde oder Android `shouldShowRequestPermissionRationale()` meldet. Bei bereits angefragter Berechtigung ohne Rationale wird sie als nicht erneut anfragbar behandelt.
- Der Button berücksichtigt ausschließlich den vorhandenen Runtime-Anforderungssatz (Anrufliste, Benachrichtigungen und lokale Netzwerkberechtigung ab Android 17). SMS bleibt ausdrücklich ausgenommen und wird manuell in den App-Einstellungen erteilt.


## Zentrale Freigabeprüfung für automatische Backups – 06.12.2026
- Die Verfügbarkeit des automatischen Backups wird durch eine zentrale fachliche Auswertung in `BackupRuntimeSettings.evaluateAutoBackupAvailability` bestimmt.
- Eingangsbedingungen sind mindestens ein aktiviertes Backup-Modul sowie sämtliche für die gewählte Konfiguration verpflichtenden Berechtigungen und Hintergrundvoraussetzungen.
- UI-Darstellung (ausgegraute Zeile und deaktivierter Schalter), Scheduler und Laufzeitschutz müssen dasselbe Freigabeergebnis verwenden. Keine parallelen, voneinander abweichenden Einzelentscheidungen.
- Die Ursache einer Sperre wird im Ergebnis mitgeführt (keine aktiven Module oder fehlende Pflichtvoraussetzungen), damit spätere Statushinweise darauf aufbauen können.
- Vorübergehende Sperren verändern den gespeicherten Schalterzustand nicht. Zusätzliche UI-Bedingungen wie ungültige NAS-Konfiguration oder laufende Vorgänge dürfen die Bedienbarkeit weiter einschränken, ändern aber nicht die fachliche Freigabe.


## Zentrale Berechtigungsübersicht der Startseite – 06.12.2026
- Die Klassifizierung und Gesamtbewertung der Berechtigungen erfolgt ausschließlich in `PermissionStatusManager`.
- SMS ist nur bei aktiviertem SMS-Modul verpflichtend; die Anruflistenberechtigung nur bei aktiviertem Anruflisten-Modul.
- Die Berechtigung für exakte Alarme ist nur im Ausführungsmodus Exaktzeit verpflichtend.
- Lokale Netzwerkberechtigung und sämtliche Hintergrundvoraussetzungen sind verpflichtend; Benachrichtigungen sind immer optional.
- Eine noch nicht zuverlässig ermittelte verpflichtende Hintergrundvoraussetzung gilt als nicht erfüllt.
- Das Ergebnis ist einer von drei Statuswerten: `ALL_GRANTED`, `OPTIONAL_MISSING` oder `REQUIRED_MISSING`.
- Die Startseite prüft keine Einzelberechtigungen und Modulbedingungen. Sie zeigt ausschließlich den gelieferten Status mit dem festgelegten Text und der zugehörigen Farbe.
- Diese Statusübersicht ist unabhängig von der Freigabe automatischer Backups. `BackupRuntimeSettings`, Scheduler und Worker werden dadurch nicht verändert.


## Rückkehrpunkt Baseline 1 – Version 3 (Build 291) – 06.12.2026
- Der Entwicklungsstand Build 291 ist über den Commit `431e4eac8082de9b3ff5de2ce2fb585d4ef75262` festgelegt.
- Der Branch `milestone/v3-build-291` dient als separater Wiederherstellungspunkt und darf nicht für normale Weiterentwicklung verwendet oder verschoben werden.
- `main` bleibt der stabile Integrationsstand. Die nächste reguläre Entwicklungsphase erfolgt auf `development/next`; dieser Branch wird erst beim ausdrücklichen Start der nächsten Entwicklungsarbeiten angelegt.
- Bei fehlgeschlagener Folgeentwicklung wird der Meilenstein-Branch als Basis für die Wiederaufnahme verwendet. Ein Rücksetzen von `main` erfolgt nicht automatisch; spätere Commits bleiben in der Git-Historie erhalten.
- Das zugehörige GitHub-Actions-Artefakt ist zeitlich begrenzt und ersetzt keine zusätzliche dauerhafte APK-Sicherung.


## Arbeitsweise auf GitHub
- Ausschließlich `main` ist Arbeits- und Integrationsbranch.
- Keine neuen Entwicklungsbranches, Hilfsbranches, Forks oder Pull Requests anlegen.
- Historische Branches bleiben unverändert und werden nicht für neue Arbeiten verwendet.
- Commits und Builds erfolgen erst nach ausdrücklicher Freigabe.

## Baseline 1 – Statusabgrenzung
- Build 291 ist als Build erfolgreich und als Quellcode-Meilenstein gesichert.
- Der erfolgreiche Build bestätigt Kompilierung, Signaturprüfung und Artefakterstellung, nicht automatisch die vollständige manuelle Geräteprüfung.
- Das GitHub-Actions-Artefakt ist zeitlich begrenzt. Eine zusätzliche dauerhafte APK-Sicherung ist erforderlich und bleibt offen.

## Wiederherstellung – dynamische Berechtigungsprüfung auf Seite 4 – 06.12.2026
- Seite 4 heißt „Berechtigungen“ und wird nur angezeigt, wenn die für das einzeln ausgewählte Wiederherstellungsmodul erforderliche Voraussetzung fehlt. Sind die zutreffenden Voraussetzungen erfüllt, wird Seite 4 übersprungen.
- Es wird immer nur die Voraussetzung des aktuell ausgewählten Moduls geprüft; fehlende Berechtigungen anderer Module sind für diesen Wiederherstellungsvorgang irrelevant.
- SMS: Prüfung der Rolle `ROLE_SMS`; bei fehlender Rolle kann der Android-Systemdialog zur Auswahl als Standard-SMS-App geöffnet werden.
- Anrufliste: `WRITE_CALL_LOG` wird im Manifest deklariert und auf Seite 4 zur Laufzeit angefordert. Die tatsächliche Erteilbarkeit muss insbesondere wegen der Hard-Restricted-Eigenschaft auf dem Gerät getestet werden. Eine fehlgeschlagene Anforderung führt zur Anleitung und zum Button „App-Info öffnen“.
- Signal: Der gespeicherte `signal_folder_uri` muss eine persistierte Schreibfreigabe besitzen; der Ordner muss existieren, beschreibbar sein und `SignalBackups` heißen.
- WhatsApp: Die Prüfung verwendet ausschließlich den für WhatsApp gespeicherten Ordnerzugriff (`whatsapp_folder_uri`); der Signal-Pfad darf nicht ersatzweise verwendet werden.
- Die Seite zeigt den Titel „Berechtigungen“, den sechsstelligen Fortschrittsbalken, den modulbezogenen Berechtigungsnamen mit Status-Chip, eine Beschreibung in Schriftgröße 2 und den Weiter-Button.
- Fehlender Status: roter Chip „Erforderlich“; erfüllter Status: grüner Chip „Erteilt“. Der jeweilige Aktivierungsbutton ist nach erfolgreicher Erteilung deaktiviert. „Weiter“ ist nur bei erfüllter Voraussetzung aktiv.
- Die Statusprüfung wird nach Rückkehr in die App erneut ausgeführt. Seite 5 und Seite 6 sowie deren bestehender Ablauf bleiben unverändert.
- Seite 4 führt keine Wiederherstellung aus. Ein späterer Widerruf temporär benötigter Berechtigungen nach einer tatsächlich abgeschlossenen Wiederherstellung ist für die Implementierung der realen Wiederherstellung vorgesehen und wird nicht durch den Testschritt ausgelöst.


## Wiederherstellung – Chip-Rahmen und separate Berechtigungstestseite – 06.12.2026
- Auf der Wiederherstellungsseite werden ausschließlich die Statuschips um einen 1-dp-Rahmen ergänzt. Die Rahmenfarbe entspricht der jeweiligen Textfarbe. Alle sonstigen Inhalte, Abläufe, Zustände und Layouts bleiben unverändert.
- Hinter „Über“ steht im Navigationsmenü eine separate „Testseite“.
- Die Testseite zeigt den tatsächlichen Status von `android.permission.WRITE_CALL_LOG` (`GRANTED` / `DENIED`), Android-API-Level und `shouldShowRequestPermissionRationale`.
- „Recht erteilen“ startet die Android-Runtime-Berechtigungsabfrage.
- „Recht entfernen“ verwendet `PackageManager.revokeSelfPermissionOnKill`. Der Widerruf wird nach Ende des App-Prozesses wirksam; der angezeigte Status wird beim erneuten Öffnen der Testseite aktualisiert.
- Die Testseite ist ausschließlich ein Prüfwerkzeug und verändert keine Wiederherstellungsabläufe.


## Rein informative Statusanzeige auf „App-Berechtigungen“ – 06.12.2026
- Direkt unterhalb des bestehenden Blocks „Manuell“ wird ein eigener Statusblock angezeigt.
- Eintrag „Standard SMS App“: Status „Ausgewählt“ in Rot (#B3261E), „Nicht ausgewählt“ in Grün (#2E7D32).
- Eintrag „WRITE_CALL_LOG“: Status „Erteilt“ in Rot (#B3261E), „Nicht erteilt“ in Grün (#2E7D32).
- Beide Werte werden jeweils direkt und unabhängig aus dem Android-System gelesen. Sie werden bei der initialen Statusaktualisierung und nach Rückkehr in die App (ON_RESUME) aktualisiert.
- Die Anzeige ist rein informativ. Sie darf keinerlei Einfluss auf die Startseiten-Gesamtanzeige, `PermissionStatusManager`, die Freigabe automatischer Backups, `BackupRuntimeSettings`, Scheduler oder Worker haben.
- Die beiden Statuswerte dürfen nicht voneinander abgeleitet oder miteinander verknüpft werden.
- Die separate `WRITE_CALL_LOG`-Testseite bleibt bis zum finalen App-Abschluss Bestandteil der App.


## Aktionsbuttons im informativen Statusblock – 06.12.2026
- Jeder der beiden Statuswerte erhält rechtsbündig einen Button, vertikal mittig zum zweizeiligen Status.
- Standard-SMS-App: Bearbeiten-Button mit 56 × 34 dp, Radius 17 dp, 2-dp-Rahmen #202020, Hintergrund #303030 und weißem Stiftsymbol 18 dp. Er ist nur bei „Ausgewählt“ (rot) aktiv und öffnet den Android-Rollendialog zur Auswahl der Standard-SMS-App.
- WRITE_CALL_LOG: Mülleimer-Button mit denselben Maßen, Farben und Symbolgröße. Er ist nur bei „Erteilt“ (rot) aktiv. Ab Android 13 wird `revokeSelfPermissionOnKill` verwendet; der Widerruf wird nach Ende des App-Prozesses wirksam. Unter Android 12 und älter öffnet der Button die App-Info, damit die Berechtigung dort manuell widerrufen werden kann.
- Bei jeweils grünem Status ist der zugehörige Button ausgegraut und deaktiviert.
- Das bestehende Karten-, Text- und Abstandsdesign des Statusblocks bleibt unverändert.


## Hintergrundvoraussetzungen beim App-Start und Statusblock – 06.12.2026
- Die Hintergrundvoraussetzungen werden unabhängig von der Berechtigungsseite bereits beim App-Start ermittelt und bei `ON_RESUME` erneut geprüft.
- Die Prüfung erfolgt über eine gemeinsame Funktion in `BackupRuntimeSettings`. Ein nicht zuverlässig ermittelbarer Wert bleibt `null` und gilt für die fachliche Freigabe weiterhin als nicht erfüllt.
- Die UI darf den automatischen Zeitplan während der ersten Prüfung nicht allein wegen des anfänglichen `null`-Werts voreilig aussetzen. Erst nach Abschluss der Prüfung wird die gemeinsame Freigabelogik angewendet.
- Scheduler und Worker behalten ihre unabhängige tatsächliche Laufzeitprüfung; die fachlichen Pflichtvoraussetzungen werden nicht gelockert.

## Deaktivierte Zeilen im informativen Statusblock – 06.12.2026
- Bei deaktiviertem Statusbutton wird die gesamte zugehörige Zeile mit Alpha 0,45 dargestellt, analog zur Zeile „Automatisches Backup“.
- Die Symbole bleiben weiß. Der Button ist technisch deaktiviert; eine separate Graufärbung des Symbols findet nicht statt.
- Dies gilt für „Standard SMS App“ und „WRITE_CALL_LOG“.

## Vorgemerkter Widerruf von WRITE_CALL_LOG – 06.12.2026
- Nach erfolgreichem Aufruf von `revokeSelfPermissionOnKill` wird der Widerruf als vorgemerkt im UI-Zustand gehalten.
- Die gesamte `WRITE_CALL_LOG`-Zeile wird sofort mit Alpha 0,45 dargestellt und der Mülleimer-Button deaktiviert.
- Direkt unter der Zeile erscheint in Rot (#B3261E) und Schriftgröße 3 der Hinweis „Wird nach App-Neustart wirksam.“
- Die bisherige Toast-/Popup-Meldung entfällt.
- Nach einem echten App-Prozessneustart wird der Widerrufszustand nicht wiederhergestellt; maßgeblich ist dann ausschließlich der erneut aus Android gelesene Berechtigungsstatus. Ist das Recht entzogen, verschwindet der Hinweis.
- Unter Android-Versionen vor 13 bleibt das Öffnen der App-Info zum manuellen Widerruf unverändert.


## Korrektur: Wiederherstellungsanzeige und Berechtigungsstatus – 06.12.2026
- Im Wiederherstellungsschritt „Berechtigungen“ bleibt die dynamische Schrittüberschrift oberhalb der sechs Fortschrittsbalken erhalten. Die identische Überschrift direkt unter den Balken entfällt. Modul-Icon, Status-Chip, Berechtigungsaktion und Weiter-Ablauf bleiben unverändert.
- Im Statusblock auf „App-Berechtigungen“ wird die Blocküberschrift von „Status“ in „Wiederherstellung“ geändert.
- Der Eintrag heißt „Standard SMS-App“.
- Unter der WRITE_CALL_LOG-Zeile ist dauerhaft eine 16-dp-Zeile reserviert. Der Hinweis „Wird nach App-Neustart wirksam.“ wird bei vorgemerktem Widerruf rot in dieser Zeile angezeigt; andernfalls bleibt sie leer.
- Schriftgrößen, Schriftstärken, Farben und die übrige Gestaltung werden nicht geändert.
- Die separate Testseite einschließlich Menüeintrag und ausschließlich dafür benötigtem UI-Zustand/Launcher ist entfernt. Die reguläre Statusanzeige und Widerrufsfunktion auf „App-Berechtigungen“ bleiben bestehen.
- Diese Korrektur ersetzt die frühere Entscheidung, die Testseite bis zum finalen App-Abschluss beizubehalten.


## Wiederherstellungsseite 5 – Warn- und Startansicht – 06.12.2026
- Die dynamische Überschrift „Wiederherstellung starten“ und die sechs Fortschrittsbalken bleiben unverändert.
- Die Wartezeit-Karte wird vollständig entfernt. An ihrer Stelle steht ein mittig ausgerichtetes gelbes Warnsymbol mit 84 dp Größe.
- Der Warntext steht mittig, rot (#B3261E) und in Schriftgröße 2 (15 sp).
- Bei „Vollständiger Ersatz“ weist der Text ausdrücklich auf den Ersatz der vorhandenen Daten des ausgewählten Moduls bzw. des SignalBackups-Ordners und den möglichen Datenverlust hin. Bei „Zusammenführung“ wird klargestellt, dass vorhandene Daten erhalten bleiben und nur fehlende Einträge ergänzt werden.
- Die bisherige weiße Erklärungskarte um den Wischregler entfällt vollständig. Der Wischregler bleibt als alleinstehendes Element bestehen.
- Während des fünfsekündigen Countdowns wird im Wischregler eine große weiße Zahl angezeigt. Nach Ablauf erscheint „Zum Starten wischen“.
- Der bestehende „Zurück“-Eintrag bleibt unverändert.
- Das Wischen führt weiterhin nur zum bestehenden Testschritt „Ablauf simuliert“. Eine echte Datenwiederherstellung ist damit nicht implementiert.
- Der vorherige Quellcode ist in `docs/recovery/WIEDERHERSTELLUNG_SEITE_5_BUILD_299.md` unverändert gesichert.

## Wiederherstellungsseite 5 – Informations- und Warnansicht – 06.12.2026
- Direkt unter den sechs grünen Fortschrittsbalken und oberhalb des Warnsymbols steht ein weißer Informationsblock.
- Der Block zeigt das ausgewählte Modul, das Datum und die Uhrzeit des ausgewählten Backups sowie die Wiederherstellungsmethode.
- Die Methodenbezeichnungen lauten „Vollständiger Ersatz“ und „Zusammenführung“.
- Das Warnsymbol ist ein nicht ausgefülltes Warndreieck mit abgerundeter Kontur und mittigem Ausrufezeichen, Größe 84 dp.
- Beim vollständigen Ersatz sind Symbol und Warntext rot (#B3261E); bei Zusammenführung sind Symbol und Warntext orange (#B26A00).
- Die Warntexte werden wortgetreu gemäß den freigegebenen Formulierungen verwendet.
- Der Wischregler bleibt 88 dp hoch. Während des Countdowns wird ausschließlich die Countdown-Zahl angezeigt; nach Ablauf ausschließlich „Zum Starten wischen“. Kein zusätzlicher Wartetext.
- Das Wischen führt weiterhin nur zur Testseite „Ablauf simuliert“. Eine tatsächliche Wiederherstellung, Überschreibung, Ergänzung oder Löschung von Daten ist nicht implementiert.


## Wiederherstellungsseite 5 – Layoutkorrektur und Countdown – 06.12.2026
- Der Informationsblock verwendet exakt den App-Hintergrundton `#FFF8F1`, nicht den Sandton `#ECE1CE`.
- Alle drei Informationszeilen verwenden dasselbe Schema „Bezeichnung: Wert“: linksbündig, einzeilig und Schriftgröße 3 (12 sp).
- Im roten Warntext wird ausschließlich „vollständig ersetzt“ fett dargestellt. Das Wort „die“ wird an der betreffenden Stelle durch „welche“ ersetzt; der übrige Warntext bleibt unverändert.
- Die drei sichtbaren Abstände Informationsblock → Warnsymbol, Warnsymbol → Warntext und Warntext → Swipe-Regler betragen jeweils ungefähr 21 dp. Wegen der transparenten Zeichenfläche des 84-dp-Warnsymbols betragen die dafür verwendeten Compose-Abstände 14 dp, 12 dp und 21 dp.
- Die ursprünglichen Swipe-Abmessungen aus der Sicherung vor der vorherigen Seite-5-Änderung werden wiederhergestellt: Reglerhöhe 62 dp, gelber Swipe-Kreis 54 dp.
- Der Countdown beträgt zehn Sekunden. Währenddessen wird ausschließlich die Countdown-Zahl angezeigt; ihre Schriftgröße beträgt 24 sp. Danach erscheint ausschließlich „Zum Starten wischen“ mit unveränderter Schriftgröße 15 sp.
- Diese Festlegung ersetzt für die genannten Eigenschaften die früheren Angaben zum Sandton im Informationsblock, zum 54-dp-Swipe-Regler und zum zusätzlichen Abstand vor dem Swipe-Regler.
- Der Swipe führt weiterhin ausschließlich zum Testschritt „Ablauf simuliert“; eine echte Datenwiederherstellung ist nicht implementiert.


## Wiederherstellungsassistent – Ergebnisgestaltung – 07.12.2026
- Seite 3 zeigt oberhalb der Auswahlkarten keine zusätzliche Zeile „Ausgewähltes Backup: Datum Uhrzeit“.
- Auf Seite 5 lautet die dritte Informationszeile „Methode: Nur fehlende Einträge“ oder „Methode: Vollständiger Ersatz“.
- Seite 6 verwendet denselben oberen Informationsblock wie Seite 5: Modul, Backup-Datum und Methode. Ein zweiter Informationsblock und die bisherige Testmodus-Abschlusszeile entfallen.
- Das Ergebnis steht unter dem Informationsblock als großes Symbol mit Beschreibungstext. Erfolg: grünes Häkchen; Fehler: rotes X. Beide Symbole haben dieselbe Größe (76 dp), Position und Abstände.
- Der Erfolgstext unterscheidet SMS-Einträge, Anruflisteneinträge und Dateien. Signal und WhatsApp gehören zur Dateivariante. Anzahl und Vollständigkeit des Backups sind während der Designphase frei simulierte Beispieldaten.
- Der Fehlertext benennt die betroffene Datenart und fordert zum Senden der Log-Datei an den Ersteller auf.
- Auf Seite 6 ist „zurück“ klein, ausgegraut und funktionslos. Direkt darunter steht ein Schalter, mit dem die Ergebnisansicht manuell zwischen Erfolg und Fehler umgeschaltet wird.
- Die vorhandenen SMS-Hinweise zum Zurückstellen der vorherigen Standard-SMS-App bleiben erhalten.
- Die Simulation führt weiterhin keine Datenänderungen auf dem Gerät oder NAS aus.


## Wiederherstellungsassistent – Fortschrittssimulation – 07.12.2026
- Nach Bestätigung über den Swipe-Regler wird eine zusätzliche Seite 6 „Wiederherstellung läuft“ angezeigt; die bisherige Ergebnismeldung rückt auf Seite 7.
- Die Seite zeigt den Informationsblock mit Modul, Backup-Datum und Methode, einen animierten Ladekreis, einen Fortschrittsbalken, Prozentwert, Statusphase und einen modulabhängigen simulierten Eintragszähler.
- Die Simulation läuft ungefähr sechs Sekunden und wechselt danach automatisch auf die Ergebnisseite.
- Alle angezeigten Fortschrittswerte sind ausdrücklich simuliert. Es werden keine Daten vom NAS gelesen und keine Daten auf Gerät oder NAS geschrieben, kopiert oder gelöscht.
- Die sieben Fortschrittssegmente bilden die sieben Assistentenseiten ab. Während der Fortschrittssimulation ist die Rücknavigation deaktiviert.


## Signal-Wiederherstellung – Nur fehlende Einträge
- Die echte Wiederherstellung ist zunächst ausschließlich für Signal und die Methode „Nur fehlende Einträge“ aktiviert.
- Quellen sind der ausgewählte datierte Ordner `SignalBackups/signal-backup-…` sowie der gemeinsame Ordner `SignalBackups/files` einschließlich benötigter Unterordner.
- Lokal vorhandene Dateien werden niemals überschrieben. Es werden keine vorhandenen lokalen Dateien oder NAS-Backups gelöscht.
- Downloads erfolgen zunächst in temporäre Dateien. Erst nach erfolgreicher Größenprüfung werden sie lokal angelegt und erneut geprüft. Bei Fehlern wird nur die unvollständige neu angelegte Datei entfernt; bereits vorhandene und zuvor erfolgreich ergänzte Dateien bleiben erhalten.
- Während der Bestandsaufnahme werden geprüfte Ordner und der aktuelle Pfad fortlaufend angezeigt.
- Ein DNS-Auflösungsfehler wird ausdrücklich als Hostnamen-/DNS-Problem gemeldet. Die App darf keine andere NAS-Adresse erraten oder automatisch einsetzen.


## Diagnoseprotokoll für Backup und Wiederherstellung
- Vor jedem neuen Backup- oder Wiederherstellungslauf werden alte Protokolleinträge vollständig entfernt. Der Startzeitpunkt und die erste Startmeldung gehören zum neuen Lauf.
- Die Signal-Wiederherstellung protokolliert nachvollziehbare Phasen und NAS-Ordnerpfade, damit ein Abbruch/Stillstand auf den letzten begonnenen Schritt eingegrenzt werden kann.
- Große NAS-JSON-Antworten werden nicht vollständig gespeichert. Dateilisten werden nur mit Eintragszahl und Gesamtzahl zusammengefasst; sonstige Antworten werden auf höchstens 500 Zeichen gekürzt.
- Die gesamte gespeicherte Protokolllänge ist auf 60.000 Zeichen begrenzt.
- Die Log-Seite verwendet die neutrale Bezeichnung „Vorgang“ statt ausschließlich „Sicherung“, da sie Backup- und Wiederherstellungsprotokolle enthält.


## Signal-Wiederherstellung – lokale Bestandsaufnahme und kompakte Logs – 07.12.2026
- Die lokale SAF-Bestandsaufnahme liest jeden lokalen Ordnerinhalt pro Wiederherstellungslauf höchstens einmal ein und verwendet einen Zwischenspeicher für weitere Konfliktprüfungen sowie das Anlegen fehlender Ordner.
- NAS-Ordnerprüfungen werden im Log in Sammelmeldungen je 25 Ordner zusammengefasst. Der aktuelle NAS-Ordner bleibt in der Fortschrittsanzeige sichtbar.
- Die lokale Prüfung meldet zusammengefasste Fortschritte und die Dauer der Ordner- und Dateikonfliktprüfung. Einzelne lokale Ordner müssen nicht jeweils als Log-Eintrag erscheinen.


## Signal-Wiederherstellung – Methode „Vollständiger Ersatz“ – 07.12.2026
- Die erste Auswahl auf Seite 3 heißt „Nur fehlende Einträge“; die Seitenüberschrift lautet „Wiederherstellungsmethode“.
- „Nur fehlende Einträge“ bleibt unverändert: lokal vorhandene Dateien werden nicht überschrieben; fehlende Dateien werden ergänzt.
- „Vollständiger Ersatz“ bezieht sich bei Signal auf den Inhalt des ausgewählten NAS-Backupstands: Jede dort vorhandene Datei wird lokal angelegt oder überschreibt die gleichnamige lokale Datei.
- Vorhandene lokale Dateien werden erst überschrieben, nachdem der NAS-Download vollständig und anhand der erwarteten Größe geprüft wurde. Der bisherige lokale Dateiinhalt wird vor dem Schreiben temporär gesichert; bei einem Schreibfehler wird eine Rücksicherung versucht.
- Lokale Dateien, die nicht im ausgewählten NAS-Backup enthalten sind, werden nicht gelöscht. Das gilt insbesondere für zusätzliche Dateien im gemeinsamen Ordner `files` und für andere datierte `signal-backup-*`-Ordner. Kein vollständiges Löschen oder Ersetzen des Ordners `SignalBackups`.
- Diese Methode ist ausschließlich für Signal implementiert; andere Module behalten ihren bisherigen Ablauf.


## Frühere Anruflisten-Festlegung – durch Jahresdatei-Entscheidung ersetzt – 07.12.2026

Historischer Stand vor der späteren gemeinsamen Jahresdatei-Entscheidung. Die Anforderungen an JSON-Felder, Duplikaterkennung und Wiederherstellung bleiben gültig. Die dort beschriebene einzelne fortlaufende Datei wird durch die nachfolgende Festlegung „SMS- und Anruflisten-Backups – gemeinsame Jahresdateien und Sicherungsart“ ersetzt. Der Nutzer löscht vor der Umstellung sämtliche bisherigen Anruflisten-Backupdateien. Alte Anruflisten-JSON-Formate und deren Wiederherstellung werden nicht mehr unterstützt.

### JSON-Format
Jeder Datensatz enthält ausschließlich:
- `number`: internationale Rufnummer oder `"unknown"`, wenn keine Rufnummer verfügbar ist.
- `date`: Unix-Zeitstempel in Millisekunden.
- `type`: originaler Android-Anruftyp, einschließlich blockierter Anrufe.
- `duration`: Sekunden.
- `subject`: Anrufnotiz.
- `subscription_id`
- `phone_account_address`
- `block_reason`

`presentation` und alle anderen Android-Call-Log-Felder werden nicht gespeichert.

### Vollständiges Backup
- Eine JSON-Datei pro Kalenderjahr.
- Die vorhandene Jahresdatei wird vor dem Abgleich vom NAS heruntergeladen.
- Jeder lokale Anruf wird einzeln mit den vorhandenen Einträgen verglichen.
- Vorhandene Einträge werden nicht erneut hinzugefügt; fehlende Einträge werden ergänzt.
- Upload nur, wenn neue Einträge hinzukommen. Eine Jahresdatei wird niemals pauschal überschrieben.
- Bei nicht lesbarem oder ungültigem vorhandenem Inhalt wird abgebrochen; das bestehende NAS-Backup bleibt erhalten.

### Fortlaufendes Backup
- Eine einzige, dauerhaft verwendete JSON-Datei mit stabilem Dateinamen.
- Vor jedem Lauf wird diese Datei vom NAS heruntergeladen.
- Der höchste `date`-Zeitstempel wird aus dem Inhalt dieser NAS-Datei ermittelt, nicht aus App-Einstellungen oder einem lokal gespeicherten Backupzeitpunkt.
- Lokale Anrufe ab diesem Zeitstempel einschließlich des Grenzwerts werden geprüft, damit weitere Anrufe mit identischem Zeitstempel berücksichtigt werden.
- Fehlende Datensätze werden ergänzt; Upload nur bei Änderungen. Ohne neue Einträge erfolgt kein Upload.
- Wenn noch keine Datei existiert, wird der lokale Bestand vollständig als Ausgangsbestand geprüft.

### Vergleich und Duplikate
- Der Vergleich verwendet die gespeicherten Datensatzfelder und nicht nur den Zeitstempel.
- Die Anzahl identischer zusammengesetzter Datensätze wird berücksichtigt. Mehrere tatsächlich vorhandene Anrufe mit identischem Zeitstempel und identischen Feldwerten müssen erhalten bleiben.
- Für beide Backuparten gilt: nur ergänzen, niemals die vorhandene Datei pauschal ersetzen.

### Wiederherstellung
- Nur das neue JSON-Format wird unterstützt.
- Für Anruflisten gibt es ausschließlich „Nur fehlende Einträge“.
- Vorhandene lokale Anrufe bleiben unverändert; nur fehlende Datensätze werden eingefügt.
- „Vollständiger Ersatz“ wird für Anruflisten nicht angeboten. Die beiden Signal-Wiederherstellungsmethoden bleiben unverändert.

**Umsetzungsstatus:** beschlossen, noch nicht implementiert. Die konkreten Dateinamen werden bei der Umsetzung festgelegt.


## SMS- und Anruflisten-Backups – gemeinsame Jahresdateien und Sicherungsart – 07.12.2026

Diese Festlegung aktualisiert die vorherigen Dateinamen- und Retention-Regeln für SMS sowie die vorherige Dateistruktur für Anruflisten. Die Signal-Sicherung bleibt unverändert.

### Jahresdateien
- Für SMS und Anrufliste wird je Kalenderjahr genau eine aktive NAS-Datei geführt: `sms_YYYY.json` bzw. `calls_YYYY.json`.
- Jede Datei enthält den fortgeschriebenen Datenbestand des jeweiligen Jahres. Bei einem neuen Kalenderjahr wird eine neue Jahresdatei angelegt.
- Vorhandene Jahresdateien bleiben erhalten, auch wenn auf dem Gerät für das betreffende Jahr aktuell keine lokalen Einträge mehr vorhanden sind.
- Die bisherigen datierten SMS-Dateien bleiben als ältere Sicherungsstände lesbar. Ihre bisherige Zwei-Tage-Retention gilt nur für diese alten datierten Dateien; die neuen Jahresdateien werden dadurch nicht gelöscht.

### Gemeinsamer Schalter
- Im Block „Backup → Einstellungen“ gibt es den Schalter „Fortlaufendes Backup“.
- Schalter aus: „Vollständiger Jahresabgleich“. Alle lokal vorhandenen Einträge jedes betroffenen Kalenderjahres werden mit der dazugehörigen NAS-Jahresdatei verglichen.
- Schalter an: „Fortlaufender Jahresabgleich“. Für jedes Kalenderjahr wird der höchste `date`-Zeitstempel aus der vorhandenen NAS-Jahresdatei bestimmt. Lokale Einträge ab diesem Zeitstempel einschließlich des Grenzwerts werden verglichen.
- Beide Modi ergänzen ausschließlich fehlende Datensatzvorkommen. Der Vergleich berücksichtigt alle gespeicherten Felder und die Anzahl identischer Datensätze.
- Existiert für ein Jahr noch keine NAS-Datei, wird der lokale Bestand dieses Jahres vollständig als Ausgangsbestand geprüft.
- Nur wenn neue Datensätze hinzukommen, wird die Jahresdatei veröffentlicht. Ohne Ergänzungen erfolgt kein Upload.
- Die gewählte Einstellung wird dauerhaft gespeichert und gilt gleichermaßen für manuelle und automatische Backup-Läufe. Der Auslöser des Backups verändert den Modus nicht.

### JSON und Wiederherstellung
- Das SMS-Datensatzschema bleibt unverändert.
- Anruflisten verwenden ausschließlich das neue JSON-Format (Formatversion 2) mit genau den Feldern `number`, `date`, `type`, `duration`, `subject`, `subscription_id`, `phone_account_address` und `block_reason`.
- Rufnummern werden, soweit die Android-Systemdaten dies mit dem verfügbaren Ländercode erlauben, in E.164 normalisiert. Fehlt die Rufnummer, wird `"unknown"` gespeichert.
- Alte Anruflisten-JSON-Formate werden nicht unterstützt. Alte datierte Anruflisten-Dateien müssen vor der Umstellung entfernt werden.
- Die Anruflisten-Wiederherstellung bietet ausschließlich „Nur fehlende Einträge“. Vorhandene lokale Anrufe werden weder aktualisiert noch gelöscht. Mehrfach identische Einträge werden mengenbasiert abgeglichen.
- SMS- und Anruflisten-Jahresdateien werden zunächst unter einem temporären NAS-Namen übertragen und anhand der Dateigröße geprüft. Erst danach wird die bisherige Jahresdatei umbenannt und die geprüfte neue Datei veröffentlicht. Die vorherige Datei wird erst nach erfolgreicher Prüfung der veröffentlichten Datei entfernt. Bei Fehlern bleibt eine vorherige Version erhalten.

**Umsetzungsstatus:** Quellcode auf `main` vorbereitet; Build und manuelle Geräteprüfung stehen noch aus.

## Fortlaufender Jahresabgleich – NAS-basierte Jahresauswahl – 08.12.2026

Die Auswahl der zu verarbeitenden Kalenderjahre richtet sich im fortlaufenden Modus nach dem NAS-Bestand und nicht nach einer festen Anzahl zurückliegender Jahre.

1. **Aktuelles Jahresfile vorhanden:** Existiert im Modulordner bereits die Jahresdatei des aktuellen Kalenderjahres (z. B. `calls_2027.json`), wird davon ausgegangen, dass die Sicherung im laufenden Jahr bereits begonnen hat. Es wird nur das aktuelle Jahr fortlaufend abgeglichen.
2. **Aktuelles Jahresfile fehlt:** Die jüngste vorhandene Jahresdatei des Moduls wird ermittelt. Ab diesem Jahr werden lokale Jahresbestände bis einschließlich des aktuellen Jahres geprüft und fortgeschrieben. Dadurch werden auch verspätete Einträge des Vorjahres erfasst.
3. **Keine NAS-Jahresdatei vorhanden:** Der lokale Bestand ist der Ausgangspunkt; alle lokal vorhandenen Jahre werden verarbeitet.
4. **Jahresgrenze:** Bei einer Sicherung am 02.01.2027 ohne `calls_2027.json` wird beispielsweise `calls_2026.json` geprüft und ein noch fehlender Anruf vom 31.12.2026 ergänzt. Der Anruf vom 01.01.2027 wird in `calls_2027.json` geführt.
5. **Vollständiger Jahresabgleich:** Die bisherige Verarbeitung aller lokal vorhandenen Jahre bleibt unverändert.

Die Auswahl gilt unabhängig für SMS und Anrufliste anhand des jeweiligen Modulordners. Der Datensatzabgleich, die mengenbasierte Duplikaterkennung und die sichere Veröffentlichung der Jahresdateien bleiben bestehen.

### Normalisierung optionaler Anruflistenfelder
- `subscription_id` und `block_reason` sind optionale numerische JSON-Felder.
- Werden diese Werte vom Android-Anruflistenanbieter oder in einer vorhandenen NAS-Datei als numerischer Text geliefert, werden sie vor Validierung und Datensatzvergleich in JSON-Zahlen umgewandelt.
- Nichtnumerische Textwerte bleiben ungültig und führen weiterhin zum sicheren Abbruch; vorhandene NAS-Dateien werden nicht überschrieben.

## Wiederherstellungsassistent – Anruflisten-Jahresanzeige und übersprungene Methodenauswahl – 08.12.2026
- Auf Seite 2 wird bei Anruflisten-Jahresdateien das Kalenderjahr aus dem Dateinamen vor dem vorhandenen Erstellungsdatum und der Uhrzeit angezeigt. Format: „YYYY - dd.MM.yyyy HH:mm“ (die vorhandene Zeitdarstellung bleibt ansonsten unverändert).
- Das Jahr bezieht sich auf die Jahresdatei (`calls_YYYY.json`), nicht auf das Erstellungsdatum. So bleiben Dateien unterscheidbar, die während desselben Backup-Vorgangs erstellt wurden.
- Da für Anruflisten ausschließlich „Nur fehlende Einträge“ verfügbar ist, wird die Methodenauswahlseite vollständig übersprungen. Der nächste Schritt ist die Berechtigungsprüfung, sofern erforderlich; andernfalls wird die Berechtigungsseite ebenfalls übersprungen und direkt die Bestätigungsseite angezeigt.
- Auf der Anruflisten-Wiederherstellung erscheint deshalb auch kein Chip „Empfohlen“.
- Der Ablauf und die Methodenauswahl für SMS und Signal bleiben unverändert.

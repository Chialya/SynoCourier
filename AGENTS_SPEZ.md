# Spezifikation – gültiges Sollverhalten (UI + Fachlogik)

Verbindlich. Nur gültiger Stand; Verlauf steht im `git log`.

## UI-Grundlagen
- Compose / Material 3. App-Hintergrund `#FFF8F1`, Boxen `#ECE1CE`, Schatten (Elevation) 4 dp + Rahmen 1 dp `#D2C5B1`; Auswahlkarten innerhalb von Boxen 2 dp. App-Bar + Statusleiste `#B1E9FC`, App-Bar statisch, Titel linksbündig neben dem Logo, 24 sp, zweiteilig: „Syno“ Black #5C666D, „Courier“ Medium #111111.
- Schriftgröße 1 = 15 sp **immer `FontWeight.Bold`**; Größe 2 = 15 sp normal; Größe 3 = 12 sp (Beschreibungen kleiner).
- Statusfarben: Grün `#2E7D32`, Rot `#B3261E`, Orange `#B86E00` (`PermOrange`). Akzentgrün Rahmen `#35A853`.
- Ausgegraute/deaktivierte Zeilen: Alpha 0,45; Symbole bleiben weiß.
- Navigationsmenü: „Über“ an letzter Position. Icons (Outlined, `menuIconFor`) links im Menü und in der Seitenüberschrift (`PageTitle`) (Startseite: bei „Übersicht“): Home, VerifiedUser, Lan, Backup, Restore, Article, Info. Wischen links/rechts blättert in Menü-Reihenfolge (kein Umlauf an den Enden, Schwelle 60 dp ≈ 1 cm); Seitenwechsel (auch per Menü) gleitet horizontal, 400 ms.

## Bearbeiten-Buttons
- Standard (auch für neue Buttons): 56 × 34 dp, Radius 17 dp, Rahmen 2 dp `#202020`, Hintergrund `#303030`, weißes Symbol 18 dp, kein Text. Maße bleiben konstant, auch bei anderer Symbolgröße. Direkt unter dem zugehörigen Schalter, gleiche Größe wie dieser. Schalter auf dieselbe Größe angeglichen (`StandardSwitchModifier`). Zeilen mit Schalter/Button mind. 40 dp hoch + 8 dp Abstand (Raster 48 dp) (Referenz: Block „Manuell“ auf „Berechtigungen“).
- Ausnahme Ordner-Bearbeiten-Button im Backup-Modulblock: 52 × 32 dp, Radius 16 dp, Symbol 20 dp (entspricht Button unter „Einstellungen“).

## Startseite
- Berechtigungs-Gesamtanzeige nur aus `PermissionStatusManager`: `ALL_GRANTED` (grün) / `OPTIONAL_MISSING` (orange, „Notwendige Berechtigungen vorhanden“) / `REQUIRED_MISSING` (rot, „Berechtigungen fehlen“). Startseite prüft nichts selbst; unabhängig von Auto-Backup-Freigabe.
- „Wecker und Erinnerungen“ nicht separat, fließt in Gesamtanzeige ein.
- Backupüberblick: WhatsApp deaktiviert mit rotem X, solange kein WhatsApp-Backup existiert.
- Überschriften: „App-Berechtigungen“, „Synology NAS“, „Backup-Module“, „Backup-Zeitplan“. Ergebniszeilen einzeilig „Verbindungstest: ✓/✕ Datum Uhrzeit“ und „Zuletzt: ✓/✕ Datum Uhrzeit“ (Zeichen + Datum grün bzw. rot, abgebrochen mit Zusatz). Verbindungstest zeigt den letzten NAS-Kontakt (jede DSM-Anmeldung: Test, Backup, Ordnerauswahl; `CredentialVault.recordNasContact`); ohne gültigen Test rot „nicht getestet“.

## Berechtigungen: Pflicht vs. optional
- Pflicht: SMS nur bei aktivem SMS-Modul; Anrufliste nur bei aktivem Anruflisten-Modul; Exaktalarm nur im Modus Exaktzeit; lokales Netzwerk (ab Android 17), Hintergrundnutzung, keine Auto-Pausierung immer. Hintergrunddaten: vorübergehend KEINE Pflicht (`REQUIRE_BACKGROUND_DATA=false`, Entscheidung D), Anzeige bleibt.
- Benachrichtigungen immer optional, dürfen Zeitplan nie sperren.
- Nicht zuverlässig ermittelter Pflichtwert (`null`) gilt in der UI als nicht erfüllt, im Worker/Scheduler gilt der zuletzt sicher ermittelte Wert (Timeout im Doze ist kein Nein). Worker prüft bei Fehlen nach 5 s genau einmal erneut; danach gilt der Lauf als fehlgeschlagen (Benachrichtigung + Protokoll), der nächste Termin bleibt geplant. UI setzt aber während der ersten Prüfung nicht voreilig aus. Hintergrundvoraussetzungen beim App-Start und bei `ON_RESUME` prüfen (gemeinsame Funktion in `BackupRuntimeSettings`). Auffälligkeiten im Hintergrund stehen als Hinweis (`recordNotice`) auf der Startseite unter „Zuletzt“, bleiben nach erfolgreichem Backup erhalten und werden nur per „Hinweis ausblenden“ gelöscht.

## Seite „App-Berechtigungen“
- Statusmeldungen 15 sp, `FontWeight.Medium`. Erteilt grün; fehlend rot wenn Pflicht, orange wenn optional (Modul aus / WorkManager); unbekannt orange; „Nicht verfügbar – keine Einschränkung“ grün.
- „Wecker und Erinnerungen“ nur im Block „Manuell“, letzter Eintrag über „App-Info öffnen“, zwei linksbündige Zeilen. Kein extra Button zu den Wecker-Einstellungen. Aktualisierung bei `ON_RESUME`.
- „Berechtigungen anfordern“ nur, wenn eine fehlende Runtime-Berechtigung noch anfragbar ist (nie angefragt oder `shouldShowRequestPermissionRationale`; „angefragt“ persistent gespeichert). Umfasst Anrufliste, Benachrichtigungen, lokales Netzwerk; SMS ausgenommen (manuell in App-Einstellungen). Sonst heißt der Button „App-Info öffnen“, wirkt ausgegraut, öffnet aber die App-Info.
- Block „Wiederherstellung“ (unter „Manuell“, rein informativ, ohne Einfluss auf Startseite/Freigabe/Scheduler/Worker; beide Werte unabhängig aus Android gelesen, bei Start und `ON_RESUME`):
  - „Standard SMS-App“: „Ausgewählt“ rot, „Nicht ausgewählt“ grün. Bearbeiten-Button (Standardmaße) nur bei rot aktiv → Android-Rollendialog.
  - „WRITE_CALL_LOG“: „Erteilt“ rot, „Nicht erteilt“ grün. Mülleimer-Button (Standardmaße) nur bei rot aktiv → `revokeSelfPermissionOnKill`. Danach Zeile sofort Alpha 0,45, Button aus, darunter in reservierter 16-dp-Zeile rot, Größe 3: „Wird nach App-Neustart wirksam.“ Kein Toast. Nach Prozessneustart zählt nur der echte Android-Status.
  - Buttons rechtsbündig, vertikal mittig.

## Seite „Verbindungen“
- Gespeichert, aber noch nie getestet (`connectionTestAt == 0`): „Bitte Verbindung testen“ rot, Button „Testen“ mit Schimmer (`ShimmerText`, Lichtstreifen links → rechts, 2,6 s, wie Shade „Aktivieren“); nach dem ersten Test (egal ob ok) kein Schimmer.
- Nach jedem Test ist „Testen“ 5 s gesperrt (Countdown im Button), damit das NAS nicht wegen zu vieler Versuche sperrt.
- NAS-Fehlermeldungen in Klartext mit Pfad (`network/NasErrors.kt`), Fehlernummer nur in Klammern am Ende. Das Passwort wird nur bei Anmeldefehlern erwähnt (gleiche Nummern bedeuten dort anderes). Fehlender Zielordner: Meldung „Bitte den Zielordner überprüfen“, nie automatisch anlegen (auch nicht durch den Log-Upload).
- Abgelaufene Sitzung (106/107/119): eine automatische Neuanmeldung je Verbindung. Nach gescheiterter Anmeldung kein weiterer Anmeldeversuch durch den Log-Upload.

## Backup-Seite
- Ausführungsmodus „Energiesparend / WorkManager“ oder „Exaktzeit / AlarmManager“ (je genau zwei Zeilen, gleiche Höhe; „WorkManager“/„AlarmManager“ in Größe 3), dauerhaft gespeichert.
- Karte „Exaktzeit“ nur rot (Hintergrund `#FCE4E4`, Rahmen `#B3261E`), wenn ausgewählt UND Exaktalarm fehlt; sonst neutral.
- Chip „Berechtigungen fehlen“ (rot) rechts neben „Empfohlen“ (grün), wenn Pflichtrechte fehlen.
- Auto-Backup-Freigabe zentral `BackupRuntimeSettings.evaluateAutoBackupAvailability` (mind. ein Modul aktiv + alle Pflichtvoraussetzungen + Verbindungstest ok und NAS-Zielordner bestätigt; Sperrgrund wird mitgeführt). UI, Scheduler, Worker nutzen dasselbe Ergebnis. Bei Sperre: Zeile „Automatisches Backup“ ausgegraut, gespeicherter Schalter unverändert, geplante Termine führen kein Backup aus (Worker prüft selbst, benachrichtigt, plant nächsten Termin); nach Behebung setzt es ohne App-Öffnen automatisch fort. Abgleich Zeitplan ↔ Freigabe nur in `BackupScheduler.reconcile`. Zusätzliche UI-Sperren (ungültige NAS-Konfig, laufender Vorgang) ändern die fachliche Freigabe nicht.
- Ohne erfolgreichen Verbindungstest: Block Einstellungen ausgegraut, Zielordner und „Automatisches Backup“ gesperrt; Uhrzeit, „Nur während des Ladens“, „Nur über WLAN“ und Ausführungsmodus bleiben bedienbar (sofort gespeichert). Während eines Backups sehen Buttons/Schalter normal aus, reagieren aber nicht (kein Layoutsprung, keine Hinweiszeile).
- Termin und Lauf sind getrennt: Zum Termin wird zuerst der nächste geplant, dann geprüft. Fehlt (falls verlangt) das Ladekabel, wird der Lauf übersprungen und als fehlgeschlagen gemeldet; nächster Versuch zum nächsten Termin. Fehlt das Netz, wartet der Lauf per Netz-Bedingung, bis es da ist, längstens bis der nächste Termin ihn ersetzt; ebenso, wenn es während des Laufs wegfällt.
- Schalter „Nur über WLAN“ unter „Nur während des Ladens“ (Standard aus, gilt nicht für „Jetzt sichern“). Aus: WLAN oder mobile Daten; ohne Internet oder ohne WLAN bei von Android gesperrten mobilen Daten sofort eine Benachrichtigung „Backup wartet“ je Termin (Schalter „fehlgeschlagen“), verschwindet mit dem nächsten Ergebnis. An: mobile Daten nie benutzen, fehlendes WLAN nur ins Log; gemeldet wird erst „3 Tage ohne Backup“. Netz, Sperre und Schalterstellung stehen bei jedem Termin im Ablaufprotokoll. Regeln in `RunConditions`.
- Jedes Modul läuft einzeln mit eigenem Ergebnis; Fehler eines Moduls hält die übrigen nicht auf. Fehlt vor dem Start die SMS-/Anruflisten-Berechtigung eines eingeschalteten Moduls, startet weder das automatische noch das manuelle Backup (Hinweis im Status). Ganzer Lauf scheitert nur bei NAS-Anmeldung/Zielordner; „Abbrechen“ beendet alles. Teilweise gesichert = „unvollständig“ (rot; auch Startseite und Benachrichtigung), Fehlerzeilen zuerst: „<Modul>: nicht gesichert. <Grund>“.
- Geplantes Backup scheitert: 5 s warten, ein zweiter Versuch nur für die gescheiterten Module, dann Fehlermeldung (kein zweiter Versuch bei endgültigen Fehlern wie falschem Passwort). Keine weiteren Wiederholungen; einzige Ausnahme ist der Nachlauf nach 5 min, wenn Signal/WhatsApp schreibt.
- Hält Android einen geplanten Lauf an, stehen Zeitpunkt und Grund im Ablaufprotokoll; gescheitert gibt der alte Lauf ohne Meldung an den Neustart ab, beide laufen nie gleichzeitig. Ein gescheiterter Log-Upload ändert die Anzeige „Verbindungstest“ nicht.
- Einstellungsänderungen (Uhrzeit, Laden, Modus, Automatik aus) betreffen nur geplante Termine; ein laufendes Backup endet nur durch „Abbrechen“. Scheitert das Neuplanen zweimal (5 s Abstand): Automatik ausschalten + Fehlermeldung.
- Hinweis „Zeitplan: aktiviert – es wird nicht geladen“, wenn „Nur während des Ladens“ aktiv und nicht geladen wird.
- Signal-Schalter nur aktivierbar, wenn Pfad auf `SignalBackups` endet. Zeile „Quellordner für SignalBackups:“ + Pfad (Schriftgröße 3) + Button 56×34 wie NAS-Zielordner; „Gib den Pfad für den Ordner SignalBackups an.“ nur rot, wenn kein/falscher Ordner. NAS-Zielordner (Standard `/home`) nur per Ordner-Dialog wählbar (Stil Android-Ordnerauswahl: Titel „Ordner auswählen“, Pfadleiste mit festem „NAS“-Feld, Ordnerliste ohne Elementanzahl, Plus-Button für neuen Ordner, unten „Abbrechen“/„OK“), erst nach erfolgreichem Verbindungstest; Auswahl wird sofort gespeichert, Verbindungstest bleibt gültig. Zustand `AppSettings.NasTargetState`: nie gewählt → statt Pfad rot „Wähle den Zielordner auf dem NAS aus.“; nach Speichern neuer Zugangsdaten → Pfad + rot „Zielordner bitte bestätigen.“ (Bestätigen = Dialog „OK“). Ohne bestätigten Zielordner: „Jetzt sichern“ gesperrt; „Automatisches Backup“ über die zentrale Freigabe gesperrt (ausgegraut, Schalterstellung bleibt, wie bei fehlender Exaktzeit-Berechtigung).
- WhatsApp: Bedienung wie Signal, aber Quellordner genau `Android/media/com.whatsapp/WhatsApp` (Ordnerauswahl öffnet dort). Ablauf siehe „WhatsApp-Backup“.
- Statusblock: Button „Jetzt sichern“ wird während des Backups zu „Abbrechen“ (ausgegraut dargestellt, bedienbar); abgebrochenes Backup als „abgebrochen“ rot (auch Startseite), keine Benachrichtigung. Keine technische Schrittliste; kurze Ergebniszeile (SMS/Anrufliste Gesamtzahlen, Signal knapp: Nachrichten-Backup + Abgleich „Files“).

## Warnung und Log-Upload
- Block „Benachrichtigungen“ ganz unten auf App-Berechtigungen: Backup erfolgreich (aus), fehlgeschlagen, Rechte fehlen, 3 Tage ohne Backup (alle an).
- „Rechte fehlen“ nur bei Feststellung im Hintergrund (`RightsWatch`: geplanter Lauf und 12-h-Prüfung), ohne gesperrte mobile Daten (siehe „Nur über WLAN“); je Änderung, höchstens 1×/Tag.
- Automatik an + Modul aktiv und seit 3 Tagen kein erfolgreiches Backup: Benachrichtigung, höchstens 1×/Tag (`StaleBackupWorker`, unabhängig vom Zeitplan; zusätzlich zu jedem Termin geprüft).
- Nach jedem Backup-Lauf (auch fehlgeschlagen) und bei der Warnung: Ablauf- und Backup-Log nach `<NAS-Ziel>/Logs/<Modell>_<Kennung>_{Ablauf,Backup}.txt`, wird überschrieben (`LogUploader`). Ohne Wartezeit direkt nach dem Lauf: Im Ruhezustand kann das Netz wenige Sekunden später weg sein.

## Log
- Separate Seite „Log“ mit zwei untereinander liegenden Feldern (je ca. 50 % der Bildschirmhöhe, intern scrollbar, Seite scrollt nach unten): „Ablaufprotokoll“ (`FlowLog`: Worker, Zeitplan, Voraussetzungsprüfung, alle Aktionen und Einstellungsänderungen (Module, Schalter, Zeitplan, NAS, Berechtigungsstatus, Verbindungstest, manuelles Backup); wird nie geleert, max. 30.000 Zeichen) und „Backup-Protokoll“ (`BackupLog`, nur der Backup-Vorgang). Bezeichnung „Vorgang“ zeigt Startdatum/-zeit des Backup-Protokolls. TXT-Export enthält beide.
- Vor jedem Lauf alte Einträge löschen. Phasen und NAS-Pfade nachvollziehbar; NAS-Ordner in Sammelmeldungen je 25; Dateilisten nur als Anzahl; sonstige Antworten max. 500 Zeichen; Gesamtlog max. 30.000 Zeichen.

## SMS und Anrufliste
- Je Kalenderjahr eine NAS-Datei `sms_YYYY.json` / `calls_YYYY.json`; bleibt erhalten, auch wenn lokal keine Einträge mehr existieren.
- Kein Schalter: „Jetzt sichern“ = vollständiger Jahresabgleich (alle lokalen Jahre); geplante Läufe = fortlaufend: höchster `date` aus NAS-Jahresdatei, lokale Einträge ab einschließlich diesem Wert vergleichen.
- Jahresauswahl fortlaufend (je Modulordner): aktuelles Jahresfile vorhanden → nur aktuelles Jahr; fehlt es → ab jüngstem NAS-Jahr bis heute (erfasst verspätete Einträge vom 31.12.); keine NAS-Datei → alle lokalen Jahre.
- Nur fehlende Einträge ergänzen, nie doppelt. Anrufliste: Vergleich über alle Felder, mengenbasiert. SMS: gleich bei gleicher Zeit, Art, Nummer und gleichem Text (`SnapshotExporter.smsKey`, auch für die Wiederherstellung); nur der Gelesen-Status wird im gesicherten Eintrag nachgezogen. Upload nur bei Änderungen. Ungültige NAS-Datei → sicherer Abbruch, nichts überschreiben.
- Veröffentlichung: temporär hochladen, Größe prüfen, alte Datei umbenennen, neue veröffentlichen, prüfen, erst dann alte löschen.
- Anruflisten-JSON (Formatversion 2) exakt: `number` (E.164 soweit möglich, sonst `"unknown"`), `date` (ms), `type` (Android-Typ inkl. blockiert), `duration` (s), `subject`, `subscription_id`, `phone_account_address`, `block_reason`. `subscription_id`/`block_reason` numerischer Text → Zahl; nichtnumerisch → Abbruch. Alte Anruflisten-Formate nicht unterstützt.
- SMS-Datensatzschema unverändert. Alte datierte SMS-Dateien (`sms_YYYY_yyyyMMdd[_HHmmss].json`) bleiben lesbar; die App legt keine neuen an und löscht keine.

## Signal-Backup
- Vor Abgleich `SignalBackups` auflisten; fehlenden Unterordner `files` anlegen und verifizieren; Abbruch, wenn `files` eine Datei ist. DSM-Auth-Fehler von FileStation-Fehlern (z. B. 408) unterscheiden.
- Ablauf (Entscheidung D): 1) Schnellprüfung: Nachrichtenordner-Namen Handy/NAS + Anzahl/Größe von `files` (Android-Metadaten / DSM DirSize) gleich → fertig. 2) Fehlende Nachrichtenordner hochladen (unter `.partial-…`, nach Upload umbenennen). 3) `files` gezielt: nur Unterordner neu oder geändert seit letztem erfolgreichem Lauf (Änderungsdatum, 1 h Puffer); ohne gespeicherten Stand direkt 4. Danach Statistik erneut; gleich → fertig. 4) Sonst vollständiger Abgleich aller Unterordner in beide Richtungen. 5) Rotation: NAS behält genau die (2) Nachrichtenordner des Handys.
- Sicherheit: Löschen erst nach Upload + Prüfung bzw. erneuter lokaler Prüfung; ohne genau 2 lokale Nachrichtenordner oder bei leerem `files` Abbruch ohne Änderungen. Stand (Startzeit) nur nach komplett erfolgreichem Lauf speichern.
- Signal schreibt gerade (vorläufiger Ordner `signal-backup-…-tmp` jünger als 1 h oder letzte Änderung < 5 min, im Nachlauf < 1 min; Regeln in `FolderActivity`): Signal auslassen, Rest sichern, einmaliger Nachlauf nach 5 min (Auslöser ohne Bedingung startet ihn als dringenden Auftrag mit Netz-Bedingung) nur für Signal (bzw. WhatsApp; beide zusammen in einem Auftrag); schreibt Signal dann noch → Fehlermeldung nur für Signal, kein weiterer Versuch. Ergebnisse der übrigen Module bleiben stehen.

## WhatsApp-Backup
- Kompletter Ordner `WhatsApp` mit allen Unterordnern nach `WhatsAppBackups/WhatsApp` auf dem NAS (Entscheidung D). Regeln in `WhatsAppSyncPlan`, Ablauf in `WhatsAppBackupSynchronizer`.
- Übertragen wird nur Neues und Geändertes: Größe + Änderungsdatum gegen den gespeicherten Stand des letzten Laufs; ohne Stand genügt bei `Media` die Größe, der Rest wird neu übertragen. Vorhandene NAS-Datei erst nach geprüftem Upload ersetzen (`.syno-neu`/`.syno-alt`).
- Auf dem Handy Gelöschtes bleibt 2 Tage auf dem NAS, gelöscht wird beim nächsten Backup danach (Entscheidung D). Ausnahme `Databases`: sofort, weil die Teilsicherungen aufeinander aufbauen und Reste nicht zum neuen Stand passen.
- Fehlt der Ordner oder die Chat-Sicherung `Databases/msgstore.db.crypt*` auf dem Handy: Fehlermeldung, auf dem NAS nichts ändern. Ganz anderer Chatverlauf (z. B. frisch eingerichtetes WhatsApp): bisherigen NAS-Stand als `WhatsApp-alt-<Zeit>` behalten, neu sichern.
- WhatsApp schreibt gerade = letzte Änderung in `Databases` < 5 min (Nachlauf < 1 min) oder Änderung während der Übertragung → Nachlauf wie bei Signal. `Media` zählt nicht, dort kommt laufend Neues dazu.

## Wiederherstellungsassistent (7 Seiten, 7 Fortschrittssegmente)
1. Modul: vier Karten, alle wählbar. Nicht gewählt `#ECE1CE` + Rahmen 1 dp `#D2C5B1`; gewählt `#E4EAD9` + Rahmen 2 dp `#35A853`. Elevation 2 dp, keine Innenschatten, kein Hinweistext.
2. Backup-Liste: je Eintrag eine Zeile Datum + Uhrzeit fett; Mini-Icon, grüner Punkt, Karten, Abstände unverändert. Überschrift „Signal Backups auf dem NAS“ normal. Zeit: Signal aus Ordnername `signal-backup-YYYY-MM-DD-HH-MM-SS`; SMS und Anrufliste „YYYY - dd.MM.yyyy HH:mm“ (Jahr aus Dateiname, Zeit aus Dateiname bzw. NAS-Erstellzeit), jüngstes Jahr oben. Jahresauswahl bei SMS/Anrufliste: Antippen wählt an/ab, mehrere Jahre möglich, jüngstes vorausgewählt; Signal/WhatsApp genau ein Backup.
3. „Wiederherstellungsmethode“: „Nur fehlende Einträge“ / „Vollständiger Ersatz“. Keine Zeile „Ausgewähltes Backup“. Bei SMS und Anrufliste übersprungen (nur „Nur fehlende Einträge“).
4. „Berechtigungen“: nur wenn Voraussetzung des gewählten Moduls fehlt, sonst übersprungen. SMS: `ROLE_SMS` (Systemdialog). Anrufliste: `WRITE_CALL_LOG` zur Laufzeit, bei Fehlschlag Anleitung + „App-Info öffnen“. Signal: `signal_folder_uri` mit persistierter Schreibfreigabe, Ordner `SignalBackups`. WhatsApp: nur `whatsapp_folder_uri`. Chip rot „Erforderlich“ / grün „Erteilt“ mit 1-dp-Rahmen in Textfarbe; Aktionsbutton nach Erteilung aus; „Weiter“ nur wenn erfüllt; Prüfung bei Rückkehr. Nur eine Überschrift (über den Balken).
5. „Wiederherstellung starten“: weißer Infoblock `#FFF8F1` (Modul, Backup-Datum/-Zeit bzw. bei mehreren „Backup-Jahre“, „Methode: …“; „Bezeichnung: Wert“, einzeilig, 12 sp). Warndreieck 84 dp, Kontur abgerundet, nicht gefüllt, Ausrufezeichen; rot bei Ersatz, orange bei „Nur fehlende Einträge“. Warntext mittig, 15 sp, wortgetreu freigegeben, bei Ersatz nur „vollständig ersetzt“ fett. Abstände Compose 14 / 12 / 21 dp (sichtbar je ~21 dp). Swipe-Regler 62 dp hoch, gelber Kreis 54 dp; Countdown 10 s nur Zahl 24 sp, danach nur „Zum Starten wischen“ 15 sp. Keine Wartezeit-/Erklärungskarte.
6. „Wiederherstellung läuft“: Infoblock, Ladekreis, Balken, Prozent, Phase, modulabhängiger Zähler; Rücknavigation aus; danach automatisch Seite 7.
7. Ergebnis: Infoblock wie Seite 5; Symbol 76 dp grünes Häkchen / rotes X; Text nach Datenart (SMS, Anrufe, Dateien für Signal/WhatsApp); Fehler nennt Datenart + bittet um Log an Ersteller. „zurück“ klein, ausgegraut, funktionslos. SMS: Solange SynoCourier Standard-SMS-App ist, roter Hinweis zum Zurückstellen auf Seite 4 (nach Erteilung, über „Weiter“) und Seite 7 („Stelle jetzt wieder deine vorherige SMS-App ein!“), dort Button „App-Info“ aktiv und „Abschließen“ ausgegraut; nach dem Zurückstellen umgekehrt, Hinweis weg.
- Erinnerung (`SmsAppReminder`): Benachrichtigung, solange SynoCourier Standard-SMS-App ist; ohne Schalter. Geprüft bei jedem Aktivwerden der App und im Hintergrund (Backup-Lauf, 12-h-Prüfung, Geräteneustart, Wechsel der SMS-App). Kommt nach Wegwischen sofort lautlos wieder, Antippen öffnet „Standard-Apps“, verschwindet nach dem Zurückstellen. Grund: MMS werden nicht gespeichert, SMS schon (`SmsDeliverReceiver`).
- SMS: Solange SynoCourier Standard-SMS-App ist, wird nur Seite 7 gespeichert; die App öffnet nach einem Neustart direkt dort. Nach dem Zurückstellen erscheint sie noch einmal mit aktivem „Abschließen“, danach wird nichts mehr gemerkt. Seiten 1–6 werden nicht gemerkt (Entscheidung D). In den übrigen Fällen bleiben Seite und Auswahl erhalten, wenn Android die Ansicht neu aufbaut; ein unterbrochener Lauf startet nie von selbst.

## SMS-/Anruflisten-Wiederherstellung
- Alle gewählten Jahresdateien erst laden und prüfen; ist eine ungültig, wird nichts geschrieben. Vorhandene Einträge nie ändern oder löschen.
- Anrufliste: Vergleich über alle acht Felder, mengenbasiert.
- SMS: Vergleich nur über Zeit, Art, Nummer, Text (`_id`, `thread_id`, `read` … sind gerätespezifisch); mehrfach gesicherte Fassungen einmal ergänzen, zuletzt gesicherte gilt. Entwürfe auslassen (Android löscht sonst vorhandene). Postausgang/Warteschlange als „fehlgeschlagen“, damit nichts gesendet wird. SIM-Zuordnung entfällt. Danach Abschlussprüfung. Auch alte `sms_YYYY_yyyyMMdd[_HHmmss].json`.

## WhatsApp-Wiederherstellung
- Wie Signal, aber ein Ordner: `WhatsAppBackups/WhatsApp` (oder `WhatsApp-alt-…`) → `Android/media/com.whatsapp/WhatsApp`. Angezeigte Zeit = neueste Chat-Datei auf dem NAS.
- „Nur fehlende Einträge“: Liegt auf dem Handy schon eine Chat-Sicherung, bleibt `Databases` ganz unverändert (Stände nie mischen).
- Ob WhatsApp danach die lokale oder die Google-Sicherung nimmt, kann SynoCourier nicht beeinflussen.

## Signal-Wiederherstellung
- Quellen: gewählter Ordner `SignalBackups/signal-backup-…` + gemeinsamer `SignalBackups/files` inkl. Unterordner.
- Download temporär, Größenprüfung, dann lokal anlegen und erneut prüfen; bei Fehler nur die unvollständige neue Datei entfernen.
- „Nur fehlende Einträge“: vorhandene lokale Dateien nie überschreiben.
- „Vollständiger Ersatz“: jede Datei des NAS-Stands anlegen oder gleichnamige überschreiben – erst nach geprüftem Download, alter Inhalt temporär gesichert, bei Schreibfehler Rücksicherung. Lokale Zusatzdateien und andere `signal-backup-*`-Ordner nie löschen; `SignalBackups` nie komplett ersetzen.
- Lokale SAF-Inhalte pro Lauf höchstens einmal lesen (Cache). Fortschritt zeigt geprüfte Ordner + aktuellen Pfad.
- DNS-Fehler ausdrücklich als Hostname/DNS melden; keine andere NAS-Adresse raten.

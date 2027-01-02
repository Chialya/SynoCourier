# Wissen

## Herkunft
- Wiederaufbau der verlorenen App `de.dasuku.nasbackuptest` (läuft parallel, unabhängig). Keine erfundenen APIs/Endpunkte übernehmen.

## Wichtige Dateien (`app/src/main/java/de/dasuku/synocourier/`)
- UI (Compose/Material 3): `MainActivity.kt`, `RestoreWizard.kt`, gemeinsame Bausteine `CommonComponents.kt`, NAS-Ordnerauswahl `NasFolderPicker.kt`.
- `backup/BackupScheduler.kt` (Termine, Nachlauf) → `BackupWorker.kt` (Lauf, zweiter Versuch, Ergebnis) → `BackupManager.kt` (NAS-Sitzung, Module).
- `backup/modules/`: `BackupModule` (Schnittstelle), `BackupModules.all` (Reihenfolge), `YearFileModule` (SMS + Anrufliste), `SignalModule`, `WhatsAppModule`, `ModuleStatus.kt` (`runEachModule`: Ergebnis je Modul, Zusammenführen mit Nachlauf/zweitem Versuch).
- Wiederherstellung: `RestoreModule` in `RestoreModules.all`, NAS-Liste über `RestoreCatalog`. SMS + Anrufliste teilen `backup/YearFileRestorer.kt` (Unterklassen `SmsBackupRestorer`, `CallLogBackupRestorer`).
- `backup/SnapshotExporter.kt`: SMS/Anrufe lesen und zusammenführen. `SignalBackupSynchronizer.kt` / `WhatsAppBackupSynchronizer.kt`: Abgleich mit dem NAS, lokal über `SafTree.kt`.
- `backup/BackupRuntimeSettings.kt`: Auto-Backup-Freigabe (`evaluateAutoBackupAvailability`), Ergebnis des letzten Laufs je Modul.
- `backup/RunCoordinator.kt`: gemeinsame Sperre für Backup und alle Wiederherstellungen; „Abbrechen“.
- `backup/SmsAppReminder.kt`: Erinnerung, solange SynoCourier Standard-SMS-App ist. Alle Benachrichtigungen in `Notifier.kt`.
- `network/SynologyFileStationClient.kt`, Klartextmeldungen `NasErrors.kt`.
- `settings/AppSettings.kt`: einzige Stelle für Einstellungen.
- `permissions/Requirements.kt` fragt Android ab, `PermissionStatusManager.kt` entscheidet Pflicht/optional (`ALL_GRANTED` / `OPTIONAL_MISSING` / `REQUIRED_MISSING`).
- Fortschritt: `RunContext.report` → `BackupProgress` → `BackupWorker.setProgressAsync` (250 ms gedrosselt) → `OperationProgressPanel`.

## Funktionsstand
- DSM-FileStation-Login per Session-Cookie (`_sid`), HTTPS; keine unnötigen Neu-Logins/Trusted-Client-Einträge.
- SMS/Anrufliste: Jahresdateien `sms_YYYY.json` / `calls_YYYY.json`; manuell vollständiger, geplant fortlaufender Jahresabgleich (kein Schalter). Upload erst temporär, prüfen, dann ersetzen. Alte datierte SMS-Dateien weiter lesbar.
- Anruflisten-JSON exakt: `number`, `date`, `type`, `duration`, `subject`, `subscription_id`, `phone_account_address`, `block_reason`.
- Zeitplan (`BackupScheduler`): Termin immer über Wecker (`ExactAlarmScheduler` → `ExactAlarmReceiver`): Energiesparend ungenau (`setAndAllowWhileIdle`, keine Freigabe nötig), Exaktzeit `setExactAndAllowWhileIdle`. Kein WorkManager-Termin: Nach ca. 8 Tagen ohne App-Nutzung (Gruppe RESTRICTED) führt Android normale Aufträge nur noch beim Laden in Ruhe aus, den Wecker weiter 1×/Tag. Beide rufen `BackupScheduler.onPlannedTime` → nächsten Termin planen, `RunConditions` prüfen, `BackupWorker` als eigenen Auftrag starten, immer dringend (`setExpedited`) mit Netz-Bedingung: WorkManager startet ihn sofort im Prozess, und ohne laufenden JobScheduler-Auftrag sperrt Android das Netz 5 s nach dem Ende des Auslösers; normale Aufträge hält Android mit Akku-Optimierung zurück. Ziel (D): zuverlässig MIT Akku-Optimierung. Protokollzeile „Android-Auftrag …“ (`SystemJobInfo`) zeigt, ob es greift; Wirkung am Gerät noch ungeprüft. Wiederholungen sind laut WorkManager nie dringend. Ohne Exaktalarm-Freigabe ungenauer Wecker. Planungsschritte laufen nacheinander (`planLock`). Neustart/Zeit-/Zeitzonenwechsel/Update/Freigabeänderung → `ScheduleEventsReceiver` → `reschedule`. Manuelles Backup ebenfalls über `BackupWorker` (`runNow`). Pflichtrechte modulabhängig, Benachrichtigung optional.
- Signal: Abgleich über Anzahl/Größe, WhatsApp über Größe/Änderungsdatum, kein Hash; Ablauf in `AGENTS_SPEZ.md` › Signal-Backup, WhatsApp-Backup.
- Zugangsdaten: AES-256-GCM im Android Keystore (StrongBox, Fallback TEE). Speichern neuer Zugangsdaten löscht alle gespeicherten DSM-Sitzungen (`clearAllSessions`); Benutzername geändert → Passwort muss neu eingegeben werden.

## Leitlinien Technik
- HTTPS-Verbindungen wiederverwenden, NAS-Auflistungen minimieren.
- Kotlin-String-Interpolation vor `_` immer `${name}_` (Build-315-Fehler).

## Umgebung
- Synology DS920+, DSM 7.4.1, HTTPS-Port 5001.
- Keine Play-Store-/ADB-Installation als Standard. Play-Protect-Sperre bei privater APK-Verteilung ungelöst (Diagnose nur mit exaktem Blockiertext).

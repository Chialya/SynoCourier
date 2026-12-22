# Wissen

## Herkunft
- Wiederaufbau der verlorenen App `de.dasuku.nasbackuptest` (läuft parallel, unabhängig). Keine erfundenen APIs/Endpunkte übernehmen.

## Wichtige Dateien (`app/src/main/java/de/dasuku/…`)
- `synocourier/MainActivity.kt` (UI, Compose/Material 3; Wizard in `RestoreWizard.kt`, gemeinsame Bausteine in `CommonComponents.kt`)
- `synocourier/backup/BackupManager.kt`, `BackupScheduler.kt`, `BackupWorker.kt`
- `synocourier/backup/modules/`: `BackupModule` (gemeinsame Schnittstelle), `BackupModules.all` (Registrierung/Reihenfolge), `YearFileModule` (SMS + Anrufliste: Jahresauswahl, Merge, sicheres Veröffentlichen), `SignalModule`, `ModuleStatus.kt` (`runEachModule`: Ergebnis je Modul, Zusammenführen mit Nachlauf/zweitem Versuch). Neues Modul = Klasse + Eintrag in `BackupModules.all`. Wiederherstellung: `RestoreModule` (restore, Fortschritt, Ergebnis-/Fehlertexte) in `RestoreModules.all`, NAS-Liste über `RestoreCatalog`; Wizard ruft nur noch `RestoreModules.byId`. SMS + Anrufliste teilen `backup/YearFileRestorer.kt` (Unterklassen `SmsBackupRestorer`, `CallLogBackupRestorer`).
- Fortschritt manuelles Backup: Module melden über `RunContext.report` → `BackupProgress` → `BackupWorker.setProgressAsync` (250 ms gedrosselt) → `OperationProgressPanel` in MainActivity (gleiche Komponente wie Wiederherstellung).
- `synocourier/backup/BackupRuntimeSettings.kt` (zentrale Auto-Backup-Freigabe `evaluateAutoBackupAvailability`)
- `synocourier/backup/RunCoordinator.kt`: gemeinsame Sperre für Backup und alle Wiederherstellungen (immer nur ein Vorgang; schützt NAS-Zugriff und Lauf-Log).
- `synocourier/backup/SignalBackupSynchronizer.kt`
- `synocourier/network/SynologyFileStationClient.kt`
- `synocourier/settings/AppSettings.kt` (einzige Stelle für Einstellungs-Prefs: Module, Modus, Ordner, Zeitplan, Berechtigungsanfragen, Signal-Sync-Stand)
- `synocourier/permissions/Requirements.kt`: einzige Stelle, die Berechtigungen/Hintergrundvoraussetzungen bei Android abfragt (`readPermissions`, `readBackground`, `isGranted`).
- `synocourier/permissions/PermissionStatusManager.kt`: einzige Pflicht-/Optional-Regel (`requiredGranted`, `evaluate` → `ALL_GRANTED` / `OPTIONAL_MISSING` / `REQUIRED_MISSING`); genutzt von UI, Freigabe, Scheduler, Worker.

## Funktionsstand
- DSM-FileStation-Login per Session-Cookie (`_sid`), HTTPS; keine unnötigen Neu-Logins/Trusted-Client-Einträge.
- SMS/Anrufliste: Jahresdateien `sms_YYYY.json` / `calls_YYYY.json`; manuell vollständiger, geplant fortlaufender Jahresabgleich (kein Schalter). Upload erst temporär, prüfen, dann ersetzen. Alte datierte SMS-Dateien weiter lesbar.
- Anruflisten-JSON exakt: `number`, `date`, `type`, `duration`, `subject`, `subscription_id`, `phone_account_address`, `block_reason`.
- Zeitplan (`BackupScheduler`): Termin über WorkManager (`BackupTriggerWorker`, verzögert, ohne Bedingungen) oder Exaktzeit (`ExactAlarmScheduler`: `setExactAndAllowWhileIdle` → `ExactAlarmReceiver`); beide rufen `BackupScheduler.onPlannedTime` → nächsten Termin planen, `RunConditions` prüfen, `BackupWorker` als eigenen Auftrag starten (Netz-Bedingung nur wegen Netzzugriff im Doze). Ohne Exaktalarm-Freigabe Termin über WorkManager. Planungsschritte laufen nacheinander (`planLock`). Neustart/Zeit-/Zeitzonenwechsel/Update/Freigabeänderung → `ScheduleEventsReceiver` → `reschedule`. Manuelles Backup ebenfalls über `BackupWorker` (`runNow`). Pflichtrechte modulabhängig, Benachrichtigung optional.
- Signal: Sync nach `SignalBackups/files` (Ordner wird bei Bedarf angelegt); Ablauf/Rotation (NAS = 2 Nachrichtenordner des Handys) in `AGENTS_SPEZ.md`. Wiederherstellung „Nur fehlende Einträge“ oder „Vollständiger Ersatz“.
- Zugangsdaten: AES-256-GCM im Android Keystore (StrongBox, Fallback TEE). Speichern neuer Zugangsdaten löscht alle gespeicherten DSM-Sitzungen (`clearAllSessions`); Benutzername geändert → Passwort muss neu eingegeben werden.

## Leitlinien Technik
- HTTPS-Verbindungen wiederverwenden, NAS-Auflistungen minimieren. Signal: Abgleich über Anzahl/Größe, kein Hash.
- Kotlin-String-Interpolation vor `_` immer `${name}_` (Build-315-Fehler).

## Umgebung
- Synology DS920+, DSM 7.4.1, NAS `192.168.0.31`, HTTPS-Port 5001.
- Keine Play-Store-/ADB-Installation als Standard. Play-Protect-Sperre bei privater APK-Verteilung ungelöst (Diagnose nur mit exaktem Blockiertext).

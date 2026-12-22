# SynoCourier – Architekturanalyse & Modularisierungsplan

Analyse-Stand: `main` @ `4068aa0`. Ausgenommen: WhatsApp- und SMS-Wiederherstellung.

**Überarbeitung läuft nach Plan (Abschnitt 4).** Fortschritt nur in der Spalte „Status“ pflegen.

## 1. Ist-Architektur (kurz)

~7.500 Zeilen Kotlin, 18 Dateien, keine Tests, kein ViewModel.

| Bereich | Datei(en) | Zeilen |
|---|---|---|
| UI komplett (Start, Backup, Einstellungen, Berechtigungen, Log, Wiederherstellungsassistent) | `MainActivity.kt` | 3.328 |
| Hintergrund-Status-UI | `BackgroundSettingsCard.kt` | 208 |
| Backup-Ablauf SMS/Anrufe + Orchestrierung | `BackupManager.kt` | 369 |
| SMS/Anrufe lesen + Mergen | `SnapshotExporter.kt` | 310 |
| Signal-Sync | `SignalBackupSynchronizer.kt` | 666 |
| Restore Signal / Anrufliste | `SignalBackupRestorer.kt`, `CallLogBackupRestorer.kt` | 473 / 341 |
| NAS-Client | `SynologyFileStationClient.kt` | 780 |
| Zeitplan | `BackupScheduler.kt`, `BackupWorker.kt` | 163 / 55 |
| Einstellungen + Freigabe + Laufergebnis + Signal-Diagnose | `BackupRuntimeSettings.kt` | 190 |
| Log / Benachrichtigung / Zugangsdaten | `BackupLog.kt`, `Notifier.kt`, `CredentialVault.kt` | |

Abhängigkeiten: UI ruft direkt Scheduler, BackupManager, Restorer, NAS-Client und SharedPreferences. Keine Schicht dazwischen.

## 2. Schwachstellen (Ursachen für „1 Änderung → 5 Brüche“)

### A. Berechtigungs-/Voraussetzungsprüfung – 4 parallele Implementierungen
- `MainActivity.kt:373-480` eigener UI-State + `refreshPermissionStatus()` (18× `checkSelfPermission`).
- `MainActivity.kt:422-447` rechnet Pflichtrechte **selbst** nach (`necessaryPermissionsGranted`, `requiredBackupPermissionsGranted`) und reicht das Ergebnis an `evaluateAutoBackupAvailability` – die „zentrale“ Freigabe ist also nur eine `when`-Hülle; die Logik existiert doppelt.
- `BackupRuntimeSettings.areRequiredPermissionsGranted` (`:68-91`) – dritte Kopie, liest Prefs.
- `PermissionStatusManager.evaluate` – vierte Kopie derselben Pflicht-/Optional-Regel.
- `BackgroundSettingsCard.kt:46-105` prüft Hintergrund-Voraussetzungen erneut (eigene Logik neben `BackupRuntimeSettings.areBackgroundRequirementsGranted`).
- `runBackupNow()` (`MainActivity.kt:771-787`) + `BackupManager.checkPermission` + `CallLogBackupRestorer.requirePermission` – weitere Einzelprüfungen.
- Tote Versionsprüfungen (`< S`, `< 33`) bei minSdk 36.

### B. Einstellungen – kein Single Source of Truth
- 6 Prefs-Dateien (`module_settings`, `backup_runtime`, `signal_sync_state`, `backup_diagnostic_log`, `permission_state`, Vault), Keys als String-Literale verstreut: `"sms_enabled"` u. a. in `MainActivity`, `BackupManager:50`, `BackupRuntimeSettings:71/122`, `SignalBackupSynchronizer:70`, `SignalBackupRestorer:58`.
- UI hält Kopien als `mutableStateOf` und schreibt parallel in Prefs → UI-State und Hintergrund-Logik können auseinanderlaufen.
- `BackupConfig` mischt NAS-Zugang mit Zeitplan (`backupHour`, `requireCharging`) → Zeitplanänderung = Vault-Schreibvorgang; `nasConnectionPart()`-Workaround in `MainActivity.kt:676`.

### C. Zeitplan/Worker
- **Modus „Exaktzeit / AlarmManager“ ist nicht implementiert**: nur Pref + Pflichtrecht; `BackupScheduler` nutzt immer WorkManager. (grep: kein `setExact*`, kein Receiver.)
- Zustand verteilt auf `auto_enabled` + `auto_suspended` + `schedule_toggle` + WorkManager-Status; Suspend/Resume wird aus der **UI** (`LaunchedEffect`, `MainActivity.kt:492-525`) gesteuert → ohne App-Öffnen kein automatisches Fortsetzen.
- Worker prüft Voraussetzungen mit `Thread.sleep` + Retry nach (`BackupWorker.kt`), weil die Prüfung im Hintergrund unzuverlässig/uneinheitlich ist – Symptom von A.
- Keine Reaktion auf Zeitzonen-/Uhrzeitwechsel, Boot (WorkManager überlebt Boot, Exaktzeit würde es nicht).
- Manuelles Backup läuft im UI-Coroutine-Scope (`MainActivity.kt:793`), nicht als Worker → bricht bei Activity-Ende ab; Nachbearbeitung (`recordRun`, `Notifier`) dupliziert zu `BackupWorker`.

### D. Nebenläufigkeit
- Sperre nur in `BackupManager` (`ReentrantLock`). Restore (Signal, Anrufliste) läuft ohne Sperre parallel zu einem geplanten Backup möglich; beide rufen `BackupLog.begin()` → löschen gegenseitig das Log.

### E. Log
- Drei Logs: `BackupLog` (Lauf, 60k), `FlowLog` (Ablauf, 60k), `signal_diagnostics` (12k, nur geschrieben, nie gelesen → in Schritt 1 entfernt).
- Speicherung in SharedPreferences, jede Zeile liest+schreibt den Gesamtstring (O(n²), `apply()`-Rennen bei vielen Events). Statische `@Volatile`-Zeitstempel statt Lauf-Objekt.

### F. Duplikate / toter Code
- `normalizeNumber`, `nullableCursorValue`, kanonisches JSON: doppelt in `SnapshotExporter` und `CallLogBackupRestorer`.
- SMS- und Anruf-Zweig in `BackupManager.kt:117-163` fast identisch (Copy/Paste).
- SAF-Walk mehrfach: `scanLocalFiles`, `scanLocal` (unbenutzt), `summarizeLocalFiles`, `listLocalBackupFolders`, dazu eigener Walk in `SignalBackupRestorer`.
- Unbenutzt: `BackupManager.cleanupDatedFiles`, `SignalBackupSynchronizer.scanLocal`, `latestLocalBackup`, `latestRemoteBackup`, `protectedByBackupRetention`. `SynologyFileStationClient.md5` unbenutzt, bleibt als NAS-API-Fähigkeit.
- Abschlussblock „neue Nachrichtenordner übertragen / veraltete löschen / Stand merken“ dreifach kopiert in `SignalBackupSynchronizer.sync` (zweiter `scanLocalFiles`-Aufruf vor dem Löschen ist dagegen gewollt: Sicherheitsprüfung).
- `cleanupDatedFiles` (unbenutzt) passt nicht zum Spez-Format `SMS-Backup-YYYY-MM-DD`; die Spez-Retention für alte datierte SMS-Dateien ist damit faktisch **nicht umgesetzt** (offen, außerhalb des Plans).
- ~~Ordner `nasbackuptest/` enthält Package `de.dasuku.synocourier.*` (Pfad ≠ Package).~~ Behoben in Schritt 14.

### G. UI
- Ein Composable `BackupScreen` von ~1.800 Zeilen mit ~60 `remember`-States, Navigation per `currentPage`-Int; Restore-Assistent ~800 Zeilen inkl. NAS-Zugriff (`loadRestoreBackups`, `MainActivity.kt:2052`) direkt in der UI.
- Theme/Farben inline statt zentral (Spez-Farben mehrfach als Hex-Literal).

## 3. Zielarchitektur

```
ui/            Screens je Seite (Start, Backup, Einstellungen, Berechtigungen, Log, Restore-Wizard) + ViewModels
domain/
  Requirements      EINE Prüfung → RequirementSnapshot (alle Rechte, Pflicht/optional, unknown)
  AutoBackupPolicy  Freigabe aus Snapshot + Settings (einzige Stelle)
  BackupOrchestrator  Lauf: Sperre, Log, NAS-Session, Module nacheinander, Ergebnis, Notify
  RestoreOrchestrator gleiche Sperre/Log, Modul-Restore
modules/
  BackupModule (Interface) → SmsModule, CallLogModule, SignalModule, (WhatsAppModule)
data/
  SettingsRepository (alle Prefs-Keys, Flow/StateFlow), CredentialVault (nur NAS-Zugang)
  nas/ SynologyFileStationClient + YearFilePublisher (sicheres Ersetzen)
  local/ SafTree (ein SAF-Walk), TelephonyReader (SMS/Calls-Cursor-Helfer)
infra/
  Scheduler (Interface) → WorkManagerScheduler, ExactAlarmScheduler
  RunLog (Datei statt Prefs), Notifier
```

**Gemeinsame Modul-Abstraktion**
```kotlin
interface BackupModule {
  val id: ModuleId                       // SMS, CALLS, SIGNAL, WHATSAPP
  fun requirements(): List<Requirement>  // z. B. READ_SMS, SAF-Ordner
  fun isConfigured(s: Settings): Boolean // Signal: Pfad endet auf SignalBackups
  suspend fun backup(ctx: RunContext): ModuleResult
  suspend fun listBackups(ctx: RunContext): List<BackupItem>   // für Wizard Seite 2
  suspend fun restore(ctx: RunContext, item: BackupItem, mode: RestoreMode): ModuleResult
}
```
- `RunContext` = NAS-Session, Log, Fortschritt, Abbruch, Basispfad.
- SMS + Anrufliste teilen `YearFileModule` (Jahresauswahl, Merge, sicheres Veröffentlichen) – nur Datensatz-Mapping unterscheidet sich.
- Neue Module/Änderungen: eine Klasse + Registrierung; UI, Freigabe, Berechtigungsseite, Wizard lesen die Liste.

**Regeln**
- Berechtigungen/Freigabe nur über `Requirements` + `AutoBackupPolicy`; UI beobachtet nur.
- Settings nur über `SettingsRepository`; keine Literale außerhalb.
- Suspend/Resume des Zeitplans im Domain-Layer (bei App-Start, `ON_RESUME`, Worker-Start), nicht in Composables.
- Jeder Lauf (manuell, automatisch, Restore) über denselben Orchestrator → eine Sperre, ein Log, ein Ergebnisweg.

## 4. Umsetzungsplan (je Schritt einzeln baubar, ohne UI-Änderung sichtbar)

| # | Schritt | Prio | Risiko | Status |
|---|---|---|---|---|
| 1 | Toten Code entfernen (Liste F), dreifachen Signal-Abschlussblock zusammenlegen | hoch | niedrig | erledigt (Build 325) |
| 2 | `SettingsRepository`: alle Prefs-Keys zentral, Aufrufer umstellen (Werte/Dateinamen unverändert → keine Migration) | hoch | niedrig | erledigt (Build 326, `settings/AppSettings.kt`) |
| 3 | `Requirements`-Snapshot + `AutoBackupPolicy`; `PermissionStatusManager`, `BackupRuntimeSettings`, `BackgroundSettingsCard`, `MainActivity`, `runBackupNow` nutzen nur noch das | **sehr hoch** | mittel | erledigt (Build 327: `permissions/Requirements.kt` liest, `PermissionStatusManager` entscheidet; `runBackupNow`-Meldungen bleiben UI-Vorprüfung) |
| 4 | Gemeinsame Sperre + Lauf-Log für Backup und Restore (`RunCoordinator`); `signal_diagnostics` in `BackupLog` aufgehen lassen | hoch | niedrig | erledigt (Build 328: `backup/RunCoordinator.kt`; Signal-Diagnose bereits in Schritt 1 entfernt) |
| 5 | `BackupLog` auf Datei im App-Speicher umstellen (Grenze heute 30.000 Zeichen je Log) | mittel | niedrig | erledigt (Build 332: `backup/TextLogFile.kt`, BackupLog + FlowLog als Datei, alter Inhalt wird übernommen; Gerät ok mit Build 333) |
| 6 | Manuelles Backup als expedited OneTimeWork über denselben Worker; Ergebnis/Notify nur noch dort | hoch | mittel | erledigt (Build 330: `BackupScheduler.runNow` → `BackupWorker`, UI wartet nur auf Ergebnis; Gerät ok mit Build 331) |
| 7 | Zeitplan-Suspend/Resume aus der UI in Scheduler/Worker verlagern | hoch | mittel | erledigt (Build 329: `BackupScheduler.reconcile`/`updateSuspension`; Kette läuft bei Sperre weiter; UI blockiert nicht mehr) |
| 8 | Exaktzeit korrigieren (Entscheidung D: beibehalten): `ExactAlarmScheduler` mit AlarmManager + Receiver + Boot/Zeitänderung | hoch | mittel | erledigt (Build 331: `backup/ExactAlarmScheduler.kt` mit `ExactAlarmReceiver` + `ScheduleEventsReceiver`; Gerät ok mit Build 331) |
| 9 | `TelephonyReader` (Cursor/Nummern-Helfer) aus Exporter + CallLog-Restorer zusammenführen | mittel | niedrig | erledigt (Build 333: Restorer nutzt `SnapshotExporter.callRecord`; behebt Doppel-Einträge durch Text-vs.-Zahl bei `subscription_id`; Gerät ok mit Build 333) |
| 10 | `BackupModule`-Interface; SMS/Anrufe als `YearFileModule`, Signal als Modul; `BackupManager` → Orchestrator | hoch | mittel–hoch | Build 335 (Backup) + 340 (Wiederherstellung: `RestoreModule`/`RestoreModules` mit Anrufe+Signal, Liste in `RestoreCatalog`; SMS + Anrufe über `YearFileRestorer`, keine Simulation mehr) |
| 11 | `SafTree`-Helfer für Signal-Sync + Signal-Restore | mittel | mittel | Build 341 (`backup/SafTree.kt`; Signal-Sync nutzt nur noch SafTree, Restore für Berechtigungsprüfung – Schreibpfad bleibt DocumentFile mit Cache) |
| 12 | `BackupConfig` trennen: NAS-Zugang (Vault) vs. Zeitplan (Settings) mit einmaliger Migration | mittel | mittel | Build 342 (`AppSettings.Schedule` in `module_settings`; Vault ohne Zeitplan; Migration beim ersten Vault-Laden) |
| 13 | UI zerlegen: je Seite eigene Datei + ViewModel; Wizard nutzt `module.listBackups/restore`; Theme-Konstanten zentral. Design 1:1 erhalten | mittel | mittel (nur Struktur) | teilweise, Build 343 (Wizard → `RestoreWizard.kt`, Bausteine → `CommonComponents.kt`, Wizard nutzt `RestoreModules`). Offen: `BackupScreen` (~1.800 Zeilen) in Seiten + ViewModel zerlegen |
| 14 | Ordner `nasbackuptest/` → `synocourier/` verschieben (reiner Move) | niedrig | niedrig | Build 344 (alle Dateien unter `synocourier/`, Pfad = Package) |
| 15 | Unit-Tests für Policy, Jahresauswahl, Merge, Signal-Retention A/B | mittel | niedrig | Build 345 (`app/src/test`: PermissionStatusManager, RunCoordinator, `selectYears`, `SignalBackupNames` A/B; CI-Debug führt `testDebugUnitTest` aus. Merge braucht Context → nicht getestet) |

Empfohlene Reihenfolge: 1 → 2 → 3 → 4 → 7 → 6 → 8 → 5 → 9 → 10 → 11 → 12 → 13 → 14; 15 parallel ab 3. (5 war in der ersten Fassung vergessen.)
Nach jedem Schritt Debug-Build + kurze Geräteprüfung.

# Architektur

Merge-Funktionen in `SnapshotExporter` sind nicht unit-getestet (brauchen Android-Context).

## Aufbau
```
UI            MainActivity (Rahmen, Navigation, Systemdialoge), MainViewModel (Zustand, Abläufe), *Page.kt, NasDialogs, RestoreWizard, CommonComponents, NasFolderPicker, BackgroundSettingsCard
Regeln        permissions/Requirements (lesen) → PermissionStatusManager (Pflicht/optional) → BackupRuntimeSettings (Auto-Backup-Freigabe)
Ablauf        BackupScheduler → BackupWorker → BackupManager → backup/modules/*
Gemeinsam     RunCoordinator (eine Sperre), BackupLog/FlowLog (TextLogFile), Notifier
Daten         settings/AppSettings, security/CredentialVault (nur NAS-Zugang), network/SynologyFileStationClient, SafTree
```

## Regeln
- Berechtigungen nur über `Requirements` + `PermissionStatusManager`; Freigabe nur über `BackupRuntimeSettings`. UI zeigt nur an.
- Einstellungen nur über `AppSettings`; keine Schlüssel-Literale außerhalb.
- Aussetzen/Fortsetzen des Zeitplans nur in `BackupScheduler`, nicht in Composables.
- Jedes Backup (manuell, geplant, Nachlauf) läuft über `BackupWorker`: ein Ergebnisweg, ein Log, eine Benachrichtigung.
- Backup und Wiederherstellung teilen die Sperre in `RunCoordinator`.
- Neues Modul = eine Klasse + Registrierung in `BackupModules.all` bzw. `RestoreModules.all`.

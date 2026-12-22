# Architektur & Umbauplan

Umbau auf Branch `umbau/modular`: Schritte 1–12, 14 und 15 erledigt, Schritt 13 auf Branch `umbau/hauptseite` (Geräteprüfung offen). Verlauf im `git log`.

## Offen
| Schritt | Status |
|---|---|
| 13. UI zerlegen: je Seite eigene Datei + ViewModel, Farben/Theme zentral, Design 1:1 erhalten | Umgesetzt auf `umbau/hauptseite`: je Seite eine Datei, gemeinsames `MainViewModel`. Offen: Geräteprüfung |
| Abschluss: Geräteprüfung durch D, dann Merge nach `main` | offen |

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

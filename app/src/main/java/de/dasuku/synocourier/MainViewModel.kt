package de.dasuku.synocourier

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import de.dasuku.synocourier.backup.BackupLog
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.BackupWorker
import de.dasuku.synocourier.backup.FlowLog
import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.permissions.PermissionState
import de.dasuku.synocourier.permissions.PermissionStatusManager
import de.dasuku.synocourier.permissions.RequirementInput
import de.dasuku.synocourier.permissions.Requirements
import de.dasuku.synocourier.security.CredentialVault
import de.dasuku.synocourier.settings.AppSettings
import de.dasuku.synocourier.backup.WhatsAppSyncPlan
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zustand und Abläufe der Hauptseiten; übersteht einen Neuaufbau der Activity. */
internal class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context get() = getApplication()

    var logText by mutableStateOf(BackupLog.read(context))
    var logStartedAt by mutableStateOf(BackupLog.startedAt(context))
    var flowLogText by mutableStateOf(FlowLog.read(context))
    val runtimePermissions = buildList {
        add(Manifest.permission.READ_SMS)
        add(Manifest.permission.READ_CALL_LOG)
        add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
    }.toTypedArray()
    var requestedRuntimePermissions by mutableStateOf(
            AppSettings.requestedRuntimePermissions(context)
        )

    private val initialConfig = runCatching { CredentialVault.load(context) }.getOrNull()
    var savedConfig by mutableStateOf(initialConfig)

    private val initialUri = runCatching { URI(initialConfig?.nasUrl.orEmpty()) }.getOrNull()
    var nasHost by mutableStateOf(initialUri?.host ?: "")
    var nasPort by mutableStateOf((initialUri?.port?.takeIf { it > 0 } ?: 5001).toString())
    var username by mutableStateOf(initialConfig?.username ?: "")
    var storedPassword by mutableStateOf(initialConfig?.password.orEmpty())
    var passwordDraft by mutableStateOf("")
    var passwordInput by mutableStateOf("")
    var passwordFocused by mutableStateOf(false)
    var passwordVisible by mutableStateOf(false)
    var showDeletePasswordDialog by mutableStateOf(false)
    var showDeleteFingerprintDialog by mutableStateOf(false)
    var showResetNasDialog by mutableStateOf(false)
    var callLogModuleEnabled by mutableStateOf(AppSettings.isCallLogEnabled(context))
    var smsModuleEnabled by mutableStateOf(AppSettings.isSmsEnabled(context))
    var signalModuleEnabled by mutableStateOf(AppSettings.isSignalEnabled(context))
    var whatsappModuleEnabled by mutableStateOf(AppSettings.isWhatsAppEnabled(context))
    var notifySuccess by mutableStateOf(AppSettings.notifySuccess(context))
    var notifyFailure by mutableStateOf(AppSettings.notifyFailure(context))
    var notifyRights by mutableStateOf(AppSettings.notifyRights(context))
    var notifyStale by mutableStateOf(AppSettings.notifyStale(context))
    var signalFolderDisplay by mutableStateOf(AppSettings.signalFolderDisplay(context).orEmpty())
    val signalFolderValid get() = signalFolderDisplay.trimEnd('/').substringAfterLast('/') == "SignalBackups"
    var whatsappFolderDisplay by mutableStateOf(AppSettings.whatsappFolderDisplay(context).orEmpty())
    val whatsappFolderValid get() = WhatsAppSyncPlan.isValidSource(whatsappFolderDisplay)
    var targetPath by mutableStateOf(initialConfig?.targetPath?.takeIf { it.isNotBlank() } ?: "/home")
    var showNasFolderPicker by mutableStateOf(false)
    var nasTargetState by mutableStateOf(
            AppSettings.nasTargetState(
                context,
                if (initialConfig != null) AppSettings.NasTargetState.CONFIRMED else AppSettings.NasTargetState.NONE
            )
        )
    val nasTargetConfirmed get() = nasTargetState == AppSettings.NasTargetState.CONFIRMED
    var certPin by mutableStateOf(initialConfig?.certPin ?: "")
    var acceptSelfSignedCertificates by mutableStateOf(initialConfig?.acceptSelfSignedCertificates ?: false)
    private val initialSchedule = AppSettings.schedule(context)
    var hourText by mutableStateOf(initialSchedule.hour.toString())
    var minuteText by mutableStateOf(initialSchedule.minute.toString().padStart(2, '0'))
    var requireCharging by mutableStateOf(initialSchedule.requireCharging)
    var wifiOnly by mutableStateOf(initialSchedule.wifiOnly)
    var securityText by mutableStateOf(
            runCatching { CredentialVault.securityLevel() }
                .getOrDefault(tr(R.string.noch_kein_android_keystore_schluessel))
        )
    // Alle Berechtigungs-Rohwerte kommen ausschließlich aus Requirements.readPermissions.
    var permissionState by mutableStateOf(Requirements.readPermissions(context))
    val smsPermissionGranted get() = permissionState.sms
    val callLogPermissionGranted get() = permissionState.callLog
    val exactAlarmPermissionGranted get() = permissionState.exactAlarm
    val notificationPermissionGranted get() = permissionState.notifications
    val localNetworkGranted get() = permissionState.localNetwork
    // Rein informative Statuswerte für den Berechtigungsbildschirm (Block „Wiederherstellung“).
    // Sie werden nicht für Freigabe- oder Pflichtprüfungen verwendet.
    val permissionDisplayDefaultSmsAppSelected get() = permissionState.defaultSmsApp
    val permissionDisplayWriteCallLogGranted get() = permissionState.writeCallLog
    var dailyEnabled by mutableStateOf(BackupRuntimeSettings.isAutoEnabled(context))
    var backupExecutionMode by mutableStateOf(AppSettings.executionMode(context))
    var busy by mutableStateOf(false)
    // Fortschritt des manuellen Backups (vom BackupWorker gemeldet).
    var backupProgressFraction by mutableStateOf(0f)
    var backupProgressPhase by mutableStateOf("")
    var backupProgressDetail by mutableStateOf("")
    var saving by mutableStateOf(false)
    var nasFeedback by mutableStateOf(NasFeedback())
    var connectionTestSuccessful by mutableStateOf(initialConfig != null && CredentialVault.hasSuccessfulConnectionTest(context))
    var connectionTestAt by mutableStateOf(CredentialVault.connectionTestAt(context))
    var nasContactAt by mutableStateOf(CredentialVault.lastNasContactAt(context))
    var nasContactOk by mutableStateOf(CredentialVault.lastNasContactOk(context))
    var nasValidationMessage by mutableStateOf("")
    var scheduleBusy by mutableStateOf(false)
    var backgroundRequirementsGranted by mutableStateOf<Boolean?>(null)
    var backgroundRequirementsInitialized by mutableStateOf(false)
    var writeCallLogRevocationPending by mutableStateOf(false)
    // Pflicht-/Optional-Regel und Freigabe ausschließlich über PermissionStatusManager.
    private val requirementInput get() = RequirementInput(
        smsModuleEnabled = smsModuleEnabled,
        callLogModuleEnabled = callLogModuleEnabled,
        exactModeSelected = backupExecutionMode == AppSettings.MODE_EXACT,
        permissions = permissionState,
        backgroundGranted = backgroundRequirementsGranted
    )
    val dashboardPermissionStatus get() = PermissionStatusManager.evaluate(requirementInput)
    val requiredBackupPermissionsGranted get() = PermissionStatusManager.requiredGranted(requirementInput)
    val autoBackupAvailability get() = BackupRuntimeSettings.evaluateAutoBackupAvailability(
        hasEnabledModules = callLogModuleEnabled || smsModuleEnabled || signalModuleEnabled || whatsappModuleEnabled,
        requiredPermissionsGranted = requiredBackupPermissionsGranted,
        nasConfirmed = connectionTestSuccessful && nasTargetConfirmed
    )
    // Anzeige „Zeitplan aktiv“ aus UI-Zustand (kein blockierender Android-Aufruf im Main-Thread).
    val scheduleActive get() = dailyEnabled && if (backgroundRequirementsInitialized) {
        autoBackupAvailability.isAvailable
    } else {
        !BackupRuntimeSettings.isAutoSuspended(context)
    }
    private var lastPermissionLine by mutableStateOf("")
    val appVersion = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: tr(R.string.unbekannt)

    // Restsekunden bis zum nächsten erlaubten Verbindungstest (Schutz vor Sperre durch das NAS).
    var testLockSeconds by mutableStateOf(0)
    var status by mutableStateOf(
            BackupRuntimeSettings.lastRunMessage(context).ifBlank {
                tr(R.string.noch_kein_backup_ausgefuehrt)
            }
        )
    var lastRunAt by mutableStateOf(BackupRuntimeSettings.lastRunAt(context))
    var noticeText by mutableStateOf(BackupRuntimeSettings.noticeText(context))
    var noticeAt by mutableStateOf(BackupRuntimeSettings.noticeAt(context))
    var lastRunOk by mutableStateOf(BackupRuntimeSettings.lastRunOk(context))
    var lastRunCancelled by mutableStateOf(BackupRuntimeSettings.lastRunCancelled(context))
    var backupCancelRequested by mutableStateOf(false)
    var externalBackupRunning by mutableStateOf(RunCoordinator.running() == RunCoordinator.BACKUP)

    fun refreshPermissionStatus(): PermissionState {
        val current = Requirements.readPermissions(context)
        permissionState = current
        val permissionLine = "SMS=${current.sms}, Anrufliste=${current.callLog}, " +
            "Benachrichtigungen=${current.notifications}, Lokales Netzwerk=${current.localNetwork}, " +
            "Exaktalarm=${current.exactAlarm}"
        if (permissionLine != lastPermissionLine) {
            FlowLog.event(context, "BERECHTIGUNG", "Status: $permissionLine")
            lastPermissionLine = permissionLine
        }
        return current
    }

    suspend fun refreshBackgroundRequirements() {
        backgroundRequirementsGranted = withContext(Dispatchers.IO) {
            BackupRuntimeSettings.areBackgroundRequirementsGranted(context)
        }
        backgroundRequirementsInitialized = true
    }

    suspend fun reconcileSchedule() {
        if (!backgroundRequirementsInitialized) return
        // Abgleich Zeitplan ↔ Freigabe ausschließlich im Scheduler (läuft auch ohne geöffnete App im Worker).
        scheduleBusy = true
        try {
            withContext(Dispatchers.IO) { BackupScheduler.reconcile(context) }
        } catch (_: Exception) {
            // Die Nutzereinstellung bleibt unverändert; der Worker prüft beim nächsten Termin erneut.
        } finally {
            scheduleBusy = false
        }
    }

    /** App kommt in den Vordergrund: Anzeige mit dem gespeicherten Stand abgleichen. */
    fun onResume() {
        refreshPermissionStatus()
        backgroundRequirementsInitialized = false
        viewModelScope.launch { refreshBackgroundRequirements() }
        connectionTestSuccessful = CredentialVault.hasSuccessfulConnectionTest(context)
        connectionTestAt = CredentialVault.connectionTestAt(context)
        nasContactAt = CredentialVault.lastNasContactAt(context)
        nasContactOk = CredentialVault.lastNasContactOk(context)
        dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
        lastRunAt = BackupRuntimeSettings.lastRunAt(context)
        noticeText = BackupRuntimeSettings.noticeText(context)
        noticeAt = BackupRuntimeSettings.noticeAt(context)
        lastRunOk = BackupRuntimeSettings.lastRunOk(context)
        lastRunCancelled = BackupRuntimeSettings.lastRunCancelled(context)
        status = BackupRuntimeSettings.lastRunMessage(context).ifBlank { tr(R.string.noch_kein_backup_ausgefuehrt) }
        logText = BackupLog.read(context)
    }

    /** Ergebnisse von Worker-Läufen sofort übernehmen. */
    fun onStoredResultChanged() {
        nasContactAt = CredentialVault.lastNasContactAt(context)
        nasContactOk = CredentialVault.lastNasContactOk(context)
        lastRunAt = BackupRuntimeSettings.lastRunAt(context)
        lastRunOk = BackupRuntimeSettings.lastRunOk(context)
        lastRunCancelled = BackupRuntimeSettings.lastRunCancelled(context)
        noticeText = BackupRuntimeSettings.noticeText(context)
        noticeAt = BackupRuntimeSettings.noticeAt(context)
        dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
        if (!busy) status = BackupRuntimeSettings.lastRunMessage(context).ifBlank { tr(R.string.noch_kein_backup_ausgefuehrt) }
        logText = BackupLog.read(context)
    }

    fun onPermissionsResult() {
        val current = refreshPermissionStatus()
        status = when {
            !current.callLog -> tr(R.string.die_anruflistenberechtigung_wurde_nicht)
            !current.localNetwork -> tr(R.string.zugriff_auf_geraete_in_der_naehe_wurde_nicht)
            !current.notifications -> tr(R.string.benachrichtigungen_sind_noch_nicht_erlaubt)
            else -> tr(R.string.alle_anforderbaren_berechtigungen_wurden)
        }
    }

    fun onSignalFolderPicked(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            val documentId = DocumentsContract.getTreeDocumentId(uri)
            val relativePath = documentId.substringAfter(':', documentId).trim('/')
            val selectedFolderDisplay = if (relativePath.isBlank()) "/" else "/$relativePath"
            signalFolderDisplay = selectedFolderDisplay
            val selectedFolderValid = selectedFolderDisplay.trimEnd('/').substringAfterLast('/') == "SignalBackups"
            if (!selectedFolderValid && signalModuleEnabled) {
                signalModuleEnabled = false
                AppSettings.setSignalEnabled(context, false)
            }
            FlowLog.event(context, "EINSTELLUNG", "Signal-Ordner gewählt: $selectedFolderDisplay (${if (selectedFolderValid) "gültig" else "ungültig"})")
            AppSettings.setSignalFolder(context, uri.toString(), selectedFolderDisplay)
        }
    }

    fun onWhatsAppFolderPicked(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            val documentId = DocumentsContract.getTreeDocumentId(uri)
            val relativePath = documentId.substringAfter(':', documentId).trim('/')
            val selectedFolderDisplay = if (relativePath.isBlank()) "/" else "/$relativePath"
            whatsappFolderDisplay = selectedFolderDisplay
            val selectedFolderValid = WhatsAppSyncPlan.isValidSource(selectedFolderDisplay)
            if (!selectedFolderValid && whatsappModuleEnabled) {
                whatsappModuleEnabled = false
                AppSettings.setWhatsAppEnabled(context, false)
            }
            FlowLog.event(context, "EINSTELLUNG", "WhatsApp-Ordner gewählt: $selectedFolderDisplay (${if (selectedFolderValid) "gültig" else "ungültig"})")
            AppSettings.setWhatsAppFolder(context, uri.toString(), selectedFolderDisplay)
        }
    }

    fun exportLog(uri: Uri) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write("=== Ablaufprotokoll ===\n" + FlowLog.read(context) + "\n=== Backup-Protokoll ===\n" + BackupLog.read(context))
            } ?: throw java.io.IOException(tr(R.string.logdatei_konnte_nicht_geschrieben_werden))
        }.onSuccess {
            logText = BackupLog.read(context)
            logStartedAt = BackupLog.startedAt(context)
            android.widget.Toast.makeText(context, tr(R.string.logdatei_gespeichert), android.widget.Toast.LENGTH_SHORT).show()
        }.onFailure { error ->
            android.widget.Toast.makeText(context, tr(R.string.logdatei_konnte_nicht_gespeichert_werden, error.message), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun currentConfig(): BackupConfig = BackupConfig(
        nasUrl = "https://" + nasHost.trim().removePrefix("https://").removeSuffix("/") + ":" + (nasPort.toIntOrNull() ?: 5001),
        username = username.trim(),
        password = passwordDraft.ifEmpty { storedPassword },
        targetPath = targetPath.trim(),
        certPin = certPin.trim(),
        acceptSelfSignedCertificates = acceptSelfSignedCertificates
    )

    fun validatedConfig(): BackupConfig {
        require(nasHost.isNotBlank()) { tr(R.string.die_nas_domain_fehlt) }
        val port = nasPort.toIntOrNull()
        require(port != null && port in 1..65535) { tr(R.string.der_nas_port_fehlt_oder_ist_ungueltig) }
        require(username.isNotBlank()) { tr(R.string.der_dsm_benutzername_fehlt) }
        val config = currentConfig()
        require(config.password.isNotBlank()) { tr(R.string.das_nas_passwort_fehlt) }
        return config.also { it.validate() }
    }

    fun nasValidationError(): String? = runCatching {
        require(nasHost.isNotBlank()) { tr(R.string.die_nas_domain_fehlt) }
        val port = nasPort.toIntOrNull()
        require(port != null && port in 1..65535) { tr(R.string.der_nas_port_fehlt_oder_ist_ungueltig) }
        require(username.isNotBlank()) { tr(R.string.der_dsm_benutzername_fehlt) }
        require((passwordDraft.isNotBlank() || storedPassword.isNotBlank())) { tr(R.string.das_nas_passwort_fehlt) }
        currentConfig().validate()
    }.exceptionOrNull()?.message

    fun hasRequiredNasFields(): Boolean = nasValidationError() == null

    fun updateNasValidationMessage() {
        nasValidationMessage = nasValidationError().orEmpty()
    }

    fun clearTransientNasFeedback() {
        if (nasFeedback.transient) nasFeedback = NasFeedback()
    }

    fun onNasFieldFocusLost() {
        clearTransientNasFeedback()
        updateNasValidationMessage()
    }

    fun resetNasConfig() {
        FlowLog.event(context, "EINSTELLUNG", "NAS-Konfiguration zurückgesetzt")
        CredentialVault.clearAll(context)
        AppSettings.clearSchedule(context)
        BackupScheduler.cancel(context)
        nasHost = ""
        nasPort = "5001"
        username = ""
        storedPassword = ""
        passwordDraft = ""
        passwordInput = ""
        passwordFocused = false
        passwordVisible = false
        targetPath = "/home"
        nasTargetState = AppSettings.NasTargetState.NONE
        AppSettings.setNasTargetState(context, AppSettings.NasTargetState.NONE)
        certPin = ""
        acceptSelfSignedCertificates = false
        hourText = "3"
        minuteText = "00"
        requireCharging = false
        wifiOnly = false
        dailyEnabled = false
        savedConfig = null
        securityText = tr(R.string.noch_nicht_initialisiert)
        connectionTestSuccessful = false
        connectionTestAt = 0L
        nasFeedback = NasFeedback(tr(R.string.alle_gespeicherten_einstellungen_und_session), transient = true)
        nasValidationMessage = tr(R.string.die_nas_domain_fehlt)
        showResetNasDialog = false
        showDeletePasswordDialog = false
        showDeleteFingerprintDialog = false
    }

    val nasInputValid get() = hasRequiredNasFields()
    val nasConfigValid get() = connectionTestSuccessful

    fun hasUnsavedNasChanges(): Boolean =
        savedConfig == null || currentConfig() != savedConfig
    // Gespeichert, aber seit dem Speichern noch nie getestet → Hinweis rot + „Testen“ schimmert.
    val connectionTestPending get() = savedConfig != null && !hasUnsavedNasChanges() && connectionTestAt == 0L

    fun saveConfig(): BackupConfig {
        val config = validatedConfig()
        // Alle alten Sitzungen verwerfen, damit ein früherer Benutzer nicht ohne Passwort weiterläuft.
        CredentialVault.clearAllSessions(context)
        securityText = CredentialVault.save(context, config, invalidateConnectionTest = true)
        FlowLog.event(context, "EINSTELLUNG", "NAS-Einstellungen gespeichert (${config.nasUrl}), Verbindungstest zurückgesetzt")
        storedPassword = config.password
        passwordDraft = ""
        passwordInput = ""
        passwordVisible = false
        passwordFocused = false
        savedConfig = config
        connectionTestSuccessful = false
        connectionTestAt = 0L
        // Zielordner muss nach neuen Zugangsdaten erneut bestätigt werden (nie gewählt bleibt nie gewählt).
        if (nasTargetState == AppSettings.NasTargetState.CONFIRMED) nasTargetState = AppSettings.NasTargetState.NEEDS_CONFIRM
        AppSettings.setNasTargetState(context, nasTargetState)
        // Automatisches Backup bleibt eingeschaltet, ist aber über die zentrale Freigabe gesperrt
        // (NAS_NOT_CONFIRMED), bis Test + Zielordner-Bestätigung erfolgt sind.
        nasFeedback = NasFeedback.saved()
        return config
    }

    /** Zeitplan liegt in AppSettings (nicht mehr im Vault); NAS-Zugang wird nur gespeichert, falls noch keiner existiert. */
    /** Uhrzeit/Laden nur lokal merken (auch ohne gültige NAS-Verbindung). */
    fun saveScheduleOnly() {
        val schedule = AppSettings.Schedule(
            hour = hourText.toIntOrNull() ?: -1,
            minute = minuteText.toIntOrNull() ?: -1,
            requireCharging = requireCharging,
            wifiOnly = wifiOnly
        )
        if (AppSettings.schedule(context) != schedule) {
            AppSettings.setSchedule(context, schedule)
            FlowLog.event(context, "EINSTELLUNG", "Zeitplan gespeichert: ${schedule.hour}:${schedule.minute.toString().padStart(2, '0')} Uhr, nur beim Laden=${schedule.requireCharging}, nur über WLAN=${schedule.wifiOnly}")
        }
    }

    fun showPlanningFailed() {
        android.widget.Toast.makeText(
            context,
            tr(R.string.termin_konnte_nicht_geplant_werden),
            android.widget.Toast.LENGTH_LONG
        ).show()
    }

    /** Geänderte Zeitplan-Einstellung übernehmen; betrifft nur geplante, nie laufende Backups. */
    fun replanBackup(networkChanged: Boolean = false) {
        viewModelScope.launch {
            scheduleBusy = true
            try {
                val planned = withContext(Dispatchers.IO) { BackupScheduler.reschedule(context, networkChanged) }
                dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
                if (!planned) showPlanningFailed()
            } finally {
                scheduleBusy = false
            }
        }
    }

    fun saveScheduleConfig(): BackupConfig {
        val config = savedConfig ?: validatedConfig().also {
            securityText = CredentialVault.save(context, it)
            savedConfig = it
        }
        val schedule = AppSettings.Schedule(
            hour = hourText.toIntOrNull() ?: -1,
            minute = minuteText.toIntOrNull() ?: -1,
            requireCharging = requireCharging,
            wifiOnly = wifiOnly
        )
        val previous = AppSettings.schedule(context)
        AppSettings.setSchedule(context, schedule)
        if (previous != schedule) {
            FlowLog.event(context, "EINSTELLUNG", "Zeitplan gespeichert: ${schedule.hour}:${schedule.minute.toString().padStart(2, '0')} Uhr, nur beim Laden=${schedule.requireCharging}, nur über WLAN=${schedule.wifiOnly}")
        }
        return config
    }

    /** Merkt die Anforderung und liefert die anzufragenden Rechte. */
    fun markPermissionsRequested(): Array<String> {
        val updatedRequestedPermissions = (requestedRuntimePermissions + runtimePermissions.toSet()).toMutableSet()
        AppSettings.setRequestedRuntimePermissions(context, updatedRequestedPermissions)
        requestedRuntimePermissions = updatedRequestedPermissions
        FlowLog.event(context, "BERECHTIGUNG", "Anforderung gestartet: ${runtimePermissions.joinToString { it.substringAfterLast('.') }}")
        return runtimePermissions
    }

    fun testConnection() {
        if (busy || testLockSeconds > 0) return
        FlowLog.event(context, "AKTION", "Verbindungstest gestartet")
        if (hasUnsavedNasChanges()) {
            nasFeedback = NasFeedback(tr(R.string.bitte_zuerst_die_geaenderten_nas))
            return
        }
        if (Build.VERSION.SDK_INT >= 37 && !localNetworkGranted) {
            nasFeedback = NasFeedback(tr(R.string.berechtigung_fuer_lokale_netzwerkgeraete))
            return
        }
        val config = try {
            currentConfig().also { it.validate() }
        } catch (e: Exception) {
            connectionTestSuccessful = false
            CredentialVault.setSuccessfulConnectionTest(context, false)
            connectionTestAt = 0L
            nasFeedback = NasFeedback.error(e.message ?: tr(R.string.bitte_pruefe_die_nas_einstellungen))
            return
        }

        viewModelScope.launch {
            busy = true
            nasFeedback = NasFeedback(tr(R.string.verbindungstest_laeuft))
            try {
                val result = kotlinx.coroutines.withTimeout(15_000) {
                    withContext(Dispatchers.IO) {
                        BackupManager.testConnection(context, config)
                    }
                }
                connectionTestSuccessful = true
                FlowLog.event(context, "AKTION", "Verbindungstest erfolgreich")
                CredentialVault.recordConnectionTest(context, true)
                connectionTestAt = CredentialVault.connectionTestAt(context)
                nasContactAt = connectionTestAt
                nasContactOk = true
                nasFeedback = NasFeedback(result.message, NasFeedback.Kind.SUCCESS)
            } catch (e: Exception) {
                connectionTestSuccessful = false
                FlowLog.event(context, "AKTION", "Verbindungstest fehlgeschlagen: ${e.message.orEmpty().take(200)}")
                CredentialVault.recordConnectionTest(context, false)
                connectionTestAt = CredentialVault.connectionTestAt(context)
                nasContactAt = connectionTestAt
                nasContactOk = false
                nasFeedback = NasFeedback.error(if (e is kotlinx.coroutines.TimeoutCancellationException) {
                    tr(R.string.zeitueberschreitung_die_nas_hat_innerhalb_von)
                } else {
                    e.message ?: tr(R.string.verbindungstest_fehlgeschlagen)
                })
            } finally {
                testLockSeconds = 5
                busy = false
            }
        }
    }

    fun runBackupNow() {
        backupProgressFraction = 0f
        backupProgressPhase = ""
        backupProgressDetail = tr(R.string.backup_wird_vorbereitet)
        FlowLog.event(context, "AKTION", "Manuelles Backup angefordert (Module: " +
            listOfNotNull(
                "Anrufe".takeIf { callLogModuleEnabled }, "SMS".takeIf { smsModuleEnabled }, "Signal".takeIf { signalModuleEnabled }, "WhatsApp".takeIf { whatsappModuleEnabled }
            ).ifEmpty { listOf("keine") }.joinToString() + ")")
        if (!callLogModuleEnabled && !smsModuleEnabled && !signalModuleEnabled && !whatsappModuleEnabled) {
            status = tr(R.string.kein_backup_modul_aktiviert_es_wurde_nichts)
            return
        }
        if (Build.VERSION.SDK_INT >= 37 && !localNetworkGranted) {
            status = tr(R.string.fuer_den_zugriff_auf_die_nas_im_wlan_wird)
            return
        }
        if (callLogModuleEnabled && !callLogPermissionGranted) {
            status = tr(R.string.die_anruflistenberechtigung_fehlt_bitte_auf)
            return
        }
        if (smsModuleEnabled && !smsPermissionGranted) {
            status = tr(R.string.die_sms_berechtigung_muss_manuell_in_den)
            return
        }

        try {
            saveScheduleConfig()
        } catch (e: Exception) {
            status = e.message ?: tr(R.string.einstellungen_konnten_nicht_gespeichert)
            return
        }

        viewModelScope.launch {
            busy = true
            status = tr(R.string.backup_wird_vorbereitet_und_zur_nas)
            try {
                // Ausführung im BackupWorker (gleicher Weg wie automatisch); Ergebnis, Log und
                // Benachrichtigung schreibt ausschließlich der Worker.
                withContext(Dispatchers.IO) { BackupScheduler.runNow(context) }
                val finished = WorkManager.getInstance(context)
                    .getWorkInfosForUniqueWorkFlow(BackupScheduler.MANUAL_NAME)
                    .onEach { infos ->
                        val progress = infos.lastOrNull()?.progress ?: return@onEach
                        val fraction = progress.getFloat(BackupWorker.KEY_PROGRESS_FRACTION, -1f)
                        if (fraction >= 0f) backupProgressFraction = fraction
                        progress.getString(BackupWorker.KEY_PROGRESS_PHASE)?.let { backupProgressPhase = it }
                        progress.getString(BackupWorker.KEY_PROGRESS_DETAIL)?.let { backupProgressDetail = it }
                    }
                    .first { infos -> infos.isNotEmpty() && infos.all { it.state.isFinished } }
                val output = finished.lastOrNull()?.outputData
                val skipped = output?.getBoolean(BackupWorker.KEY_SKIPPED, false) == true
                status = if (skipped) {
                    output?.getString(BackupWorker.KEY_MESSAGE).orEmpty()
                } else {
                    BackupRuntimeSettings.lastRunMessage(context)
                }
                lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                lastRunOk = BackupRuntimeSettings.lastRunOk(context)
                lastRunCancelled = BackupRuntimeSettings.lastRunCancelled(context)
                nasContactAt = CredentialVault.lastNasContactAt(context)
                nasContactOk = CredentialVault.lastNasContactOk(context)
                FlowLog.event(context, "AKTION", "Manuelles Backup beendet: ${if (skipped) "übersprungen" else if (lastRunOk) "erfolgreich" else "fehlgeschlagen"}")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                status = e.message ?: tr(R.string.backup_konnte_nicht_gestartet_werden)
            } finally {
                logText = BackupLog.read(context)
                logStartedAt = BackupLog.startedAt(context)
                busy = false
            }
        }
    }

    fun setAutoBackup(enabled: Boolean) {
        if (busy || scheduleBusy) return
        FlowLog.event(context, "AKTION", "Schalter Automatisches Backup: ${if (enabled) "an" else "aus"}")
        viewModelScope.launch {
            scheduleBusy = true
            try {
                if (enabled) {
                    saveScheduleConfig()
                    dailyEnabled = withContext(Dispatchers.IO) { BackupScheduler.scheduleDaily(context) }
                    if (!dailyEnabled) showPlanningFailed()
                } else {
                    withContext(Dispatchers.IO) { BackupScheduler.cancel(context) }
                    dailyEnabled = false
                }
            } catch (e: Exception) {
                dailyEnabled = BackupRuntimeSettings.isAutoEnabled(context)
            } finally {
                scheduleBusy = false
            }
        }
    }
}

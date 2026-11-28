package de.dasuku.synocourier

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.ContextCompat
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.backup.BackupRuntimeSettings
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.backup.Notifier
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.security.CredentialVault
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BackupScheduler.ensureScheduled(this)
        setContent {
            val dark = isSystemInDarkTheme()
            val scheme = when {
                Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(this)
                Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(this)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = scheme, typography = SynoTypography) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    BackupScreen()
                }
            }
        }
    }
}

@Composable
private fun BackupScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var passwordFocused by remember { mutableStateOf(false) }
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    val backupPermissions = remember {
        arrayOf(Manifest.permission.READ_SMS, Manifest.permission.READ_CALL_LOG)
    }
    val runtimePermissions = remember {
        arrayOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.POST_NOTIFICATIONS
        )
    }

    val initialConfig = remember {
        runCatching { CredentialVault.load(context) }.getOrNull()
    }

    var nasUrl by remember { mutableStateOf(initialConfig?.nasUrl ?: "") }
    var username by remember { mutableStateOf(initialConfig?.username ?: "") }
    var password by remember { mutableStateOf(initialConfig?.password ?: "") }
    var targetPath by remember { mutableStateOf(initialConfig?.targetPath ?: "/Software/SynoCourier") }
    var certPin by remember { mutableStateOf(initialConfig?.certPin ?: "") }
    var hourText by remember { mutableStateOf((initialConfig?.backupHour ?: 3).toString()) }
    var minuteText by remember {
        mutableStateOf((initialConfig?.backupMinute ?: 0).toString().padStart(2, '0'))
    }
    var requireCharging by remember { mutableStateOf(initialConfig?.requireCharging ?: false) }
    var securityText by remember {
        mutableStateOf(
            runCatching { CredentialVault.securityLevel() }
                .getOrDefault("Noch kein Android-Keystore-Schlüssel angelegt")
        )
    }
    var permissionsGranted by remember {
        mutableStateOf(
            backupPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isDefaultSmsApp by remember {
        mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true)
    }
    var dailyEnabled by remember { mutableStateOf(BackupRuntimeSettings.isAutoEnabled(context)) }
    var busy by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf(
            BackupRuntimeSettings.lastRunMessage(context).ifBlank {
                "Noch kein Backup ausgeführt."
            }
        )
    }
    var lastRunAt by remember { mutableStateOf(BackupRuntimeSettings.lastRunAt(context)) }
    var lastRunOk by remember { mutableStateOf(BackupRuntimeSettings.lastRunOk(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        permissionsGranted = backupPermissions.all {
            grants[it] == true ||
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        notificationPermissionGranted = Build.VERSION.SDK_INT < 33 ||
            grants[Manifest.permission.POST_NOTIFICATIONS] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        status = when {
            !permissionsGranted -> "Für das Backup fehlen die SMS- oder Anruflistenberechtigungen."
            !notificationPermissionGranted -> "Datenzugriff freigegeben. Android-Benachrichtigungen sind noch nicht erlaubt."
            else -> "Berechtigungen wurden erteilt."
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isDefaultSmsApp = roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        status = if (result.resultCode == Activity.RESULT_OK && isDefaultSmsApp) {
            "SynoCourier ist jetzt als Standard-SMS-App ausgewählt."
        } else {
            "Die Auswahl als Standard-SMS-App wurde nicht abgeschlossen."
        }
    }

    fun currentConfig(): BackupConfig = BackupConfig(
        nasUrl = nasUrl.trim(),
        username = username.trim(),
        password = password,
        targetPath = targetPath.trim(),
        backupHour = hourText.toIntOrNull() ?: -1,
        backupMinute = minuteText.toIntOrNull() ?: -1,
        requireCharging = requireCharging,
        certPin = certPin.trim()
    )

    fun saveConfig(): BackupConfig {
        val config = currentConfig()
        securityText = CredentialVault.save(context, config)
        return config
    }

    fun requestRuntimePermissions() {
        permissionLauncher.launch(runtimePermissions)
    }

    fun testConnection() {
        val config = try {
            currentConfig().also { it.validate() }
        } catch (e: Exception) {
            status = e.message ?: "Bitte prüfe die NAS-Einstellungen."
            return
        }

        scope.launch {
            busy = true
            status = "Verbindung zur NAS wird geprüft ..."
            try {
                status = withContext(Dispatchers.IO) {
                    BackupManager.testConnection(config)
                }
            } catch (e: Exception) {
                status = e.message ?: "Verbindungstest fehlgeschlagen."
            } finally {
                busy = false
            }
        }
    }

    fun runBackupNow() {
        if (!permissionsGranted) {
            status = "Bitte zuerst den Zugriff auf SMS und Anrufliste freigeben."
            requestRuntimePermissions()
            return
        }

        val config = try {
            saveConfig()
        } catch (e: Exception) {
            status = e.message ?: "Einstellungen konnten nicht gespeichert werden."
            return
        }

        scope.launch {
            busy = true
            status = "Backup wird vorbereitet und zur NAS übertragen ..."
            try {
                val outcome = withContext(Dispatchers.IO) {
                    BackupManager.runBackup(context, config)
                }
                status = outcome.message
                if (!outcome.skipped) {
                    BackupRuntimeSettings.recordRun(context, outcome.ok, outcome.message)
                    lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                    lastRunOk = outcome.ok
                    Notifier.show(context, outcome.ok, outcome.message)
                }
            } catch (e: Exception) {
                status = e.message ?: "Backup fehlgeschlagen."
                BackupRuntimeSettings.recordRun(context, false, status)
                lastRunAt = BackupRuntimeSettings.lastRunAt(context)
                lastRunOk = false
                Notifier.show(context, false, status)
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { focusManager.clearFocus() }
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("SynoCourier", style = MaterialTheme.typography.headlineLarge)
            Text(
                "SMS und Anrufliste sicher auf deiner Synology speichern.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Synology NAS", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = nasUrl,
                    onValueChange = { nasUrl = it },
                    label = { Text("NAS-Adresse (HTTPS)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("DSM-Benutzername") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("DSM-Passwort") },
                    visualTransformation = if (password.isNotEmpty() && !passwordFocused) FixedFiveDotsTransformation else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { passwordFocused = it.isFocused }
                )
                OutlinedTextField(
                    value = targetPath,
                    onValueChange = { targetPath = it },
                    label = { Text("Zielordner innerhalb der Freigabe") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = certPin,
                    onValueChange = { certPin = it },
                    label = { Text("NAS-Zertifikat SHA-256 (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Bei einem selbstsignierten NAS-Zertifikat kann hier dessen SHA-256-Fingerabdruck hinterlegt werden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Zugangsdaten: AES-256-GCM, Android Keystore: $securityText",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            try {
                                saveConfig()
                                status = "Einstellungen verschlüsselt gespeichert."
                            } catch (e: Exception) {
                                status = e.message ?: "Einstellungen konnten nicht gespeichert werden."
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Speichern") }
                    Button(
                        onClick = { focusManager.clearFocus(); testConnection() },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Verbindung testen") }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Backup-Zeitplan", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Tägliche Vollsicherung des laufenden Kalenderjahres. In den ersten Januartagen wird zusätzlich das Vorjahr abgeschlossen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Stunde") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Minute") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nur während des Ladens")
                    Switch(
                        checked = requireCharging,
                        onCheckedChange = { requireCharging = it }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            try {
                                saveConfig()
                                BackupScheduler.scheduleDaily(context)
                                dailyEnabled = true
                                status = "Tägliches Backup wurde eingeplant. Android kann den genauen Startzeitpunkt verschieben."
                            } catch (e: Exception) {
                                status = e.message ?: "Zeitplan konnte nicht aktiviert werden."
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Aktivieren") }
                    TextButton(
                        onClick = {
                            BackupScheduler.cancel(context)
                            dailyEnabled = false
                            status = "Täglicher Backup-Zeitplan wurde deaktiviert."
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Deaktivieren") }
                }
                Text(
                    if (dailyEnabled) "Zeitplan: aktiviert" else "Zeitplan: deaktiviert",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Android-Berechtigungen", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (permissionsGranted) "SMS und Anrufliste: freigegeben"
                    else "SMS und/oder Anrufliste: noch nicht freigegeben",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    if (notificationPermissionGranted) "Benachrichtigungen: erlaubt"
                    else "Benachrichtigungen: noch nicht erlaubt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { requestRuntimePermissions() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Berechtigungen prüfen / anfordern") }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    if (isDefaultSmsApp) "Standard-SMS-App: SynoCourier ist ausgewählt"
                    else "Standard-SMS-App: SynoCourier ist nicht ausgewählt",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = {
                        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                            roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS))
                        } else {
                            status = "Die Android-SMS-Rolle ist auf diesem Gerät nicht verfügbar."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Als Standard-SMS-App auswählen") }
                Text(
                    "Die SMS-/MMS-Empfangs- und Antwortkomponenten bleiben im Manifest erhalten. Die vollständige SMS-/MMS-Wiederherstellung und Nachrichtenoberfläche folgt später; bis dahin sollte SynoCourier nicht als tägliche Nachrichten-App verwendet werden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Backup-Status", style = MaterialTheme.typography.titleLarge)
                if (lastRunAt > 0L) {
                    Text(
                        "Letzter Lauf: ${formatTimestamp(lastRunAt)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        if (lastRunOk) "Letztes Backup erfolgreich" else "Letztes Backup nicht erfolgreich",
                        color = if (lastRunOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Text("Bisher wurde noch kein Backup abgeschlossen.", style = MaterialTheme.typography.bodySmall)
                }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = { runBackupNow() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (busy) "Bitte warten ..." else "Jetzt sichern")
                }
            }
        }
    }
}

private fun formatTimestamp(timestamp: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))


private val SynoTypography: Typography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontSize = 22.sp),
        displayMedium = base.displayMedium.copy(fontSize = 22.sp),
        displaySmall = base.displaySmall.copy(fontSize = 22.sp),
        headlineLarge = base.headlineLarge.copy(fontSize = 22.sp),
        headlineMedium = base.headlineMedium.copy(fontSize = 22.sp),
        headlineSmall = base.headlineSmall.copy(fontSize = 22.sp),
        titleLarge = base.titleLarge.copy(fontSize = 14.sp),
        titleMedium = base.titleMedium.copy(fontSize = 14.sp),
        titleSmall = base.titleSmall.copy(fontSize = 14.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 14.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp),
        bodySmall = base.bodySmall.copy(fontSize = 12.sp),
        labelLarge = base.labelLarge.copy(fontSize = 14.sp),
        labelMedium = base.labelMedium.copy(fontSize = 14.sp),
        labelSmall = base.labelSmall.copy(fontSize = 12.sp)
    )
}

private object FixedFiveDotsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.isEmpty()) return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        val originalLength = text.length
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offset.coerceIn(0, 5)
            override fun transformedToOriginal(offset: Int): Int = offset.coerceIn(0, originalLength)
        }
        return TransformedText(AnnotatedString("•••••"), mapping)
    }
}

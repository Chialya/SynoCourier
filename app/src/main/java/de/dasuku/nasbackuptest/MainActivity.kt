package de.dasuku.synocourier

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.backup.BackupScheduler
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.security.CredentialVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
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
    val requiredPermissions = arrayOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.READ_CALL_LOG
    )

    val storedConfig = remember {
        runCatching { CredentialVault.load(context) }.getOrNull()
    }

    var nasUrl by remember { mutableStateOf(storedConfig?.nasUrl ?: "") }
    var username by remember { mutableStateOf(storedConfig?.username ?: "") }
    var password by remember { mutableStateOf(storedConfig?.password ?: "") }
    var targetPath by remember {
        mutableStateOf(storedConfig?.targetPath ?: "/Software/NASBackupTest")
    }
    var hourText by remember { mutableStateOf((storedConfig?.backupHour ?: 3).toString()) }
    var minuteText by remember { mutableStateOf((storedConfig?.backupMinute ?: 0).toString().padStart(2, '0')) }
    var requireCharging by remember { mutableStateOf(storedConfig?.requireCharging ?: false) }
    var status by remember { mutableStateOf("Noch kein Backup ausgeführt.") }
    var securityText by remember {
        mutableStateOf(runCatching { CredentialVault.securityLevel() }.getOrDefault("Kein Keystore-Schlüssel angelegt"))
    }
    var busy by remember { mutableStateOf(false) }
    var permissionsGranted by remember {
        mutableStateOf(requiredPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        permissionsGranted = requiredPermissions.all { grants[it] == true ||
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        status = if (permissionsGranted) {
            "SMS- und Anruflistenberechtigungen erteilt."
        } else {
            "Es fehlen Berechtigungen. Ohne beide Berechtigungen ist kein vollständiges Backup möglich."
        }
    }

    // Ask for all backup permissions immediately on the first screen,
    // rather than waiting until the user starts a backup.
    LaunchedEffect(Unit) {
        if (!permissionsGranted) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    fun currentConfig(): BackupConfig = BackupConfig(
        nasUrl = nasUrl.trim(),
        username = username.trim(),
        password = password,
        targetPath = targetPath.trim(),
        backupHour = hourText.toIntOrNull() ?: -1,
        backupMinute = minuteText.toIntOrNull() ?: -1,
        requireCharging = requireCharging
    )

    fun saveConfig(): BackupConfig {
        val config = currentConfig()
        securityText = CredentialVault.save(context, config)
        return config
    }

    fun requestPermissions() {
        permissionLauncher.launch(requiredPermissions)
    }

    fun startBackup() {
        if (!permissionsGranted) {
            requestPermissions()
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
            status = "Backup läuft ..."
            try {
                val uploaded = withContext(Dispatchers.IO) {
                    BackupManager.runBackup(context, config)
                }
                status = "Backup erfolgreich: " + uploaded.joinToString(", ")
            } catch (e: Exception) {
                status = "Backup fehlgeschlagen: " + (e.message ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SynoCourier", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Tägliche Vollsicherung der SMS und Anrufe des aktuellen Kalenderjahres.",
            style = MaterialTheme.typography.bodyMedium
        )

        OutlinedTextField(
            value = nasUrl,
            onValueChange = { nasUrl = it },
            label = { Text("NAS-Adresse (HTTPS)") },
            placeholder = { Text("https://nas.example.de:5001") },
            singleLine = true,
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
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = targetPath,
            onValueChange = { targetPath = it },
            label = { Text("NAS-Zielpfad") },
            placeholder = { Text("/Software/NASBackupTest") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Tägliche Sicherung", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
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
            Text("Nur während des Ladens sichern", modifier = Modifier.weight(1f))
            Switch(checked = requireCharging, onCheckedChange = { requireCharging = it })
        }

        Text("Verschlüsselung: $securityText", style = MaterialTheme.typography.bodySmall)
        Text(
            if (permissionsGranted) "Berechtigungen: SMS und Anrufliste freigegeben"
            else "Berechtigungen: noch nicht vollständig freigegeben",
            style = MaterialTheme.typography.bodySmall
        )

        Button(
            onClick = { requestPermissions() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SMS- und Anruflisten-Zugriff freigeben")
        }

        Button(
            onClick = {
                try {
                    saveConfig()
                    status = "Einstellungen verschlüsselt gespeichert."
                } catch (e: Exception) {
                    status = e.message ?: "Speichern fehlgeschlagen."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Einstellungen sicher speichern")
        }

        Button(
            onClick = { startBackup() },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Backup läuft ..." else "Backup jetzt ausführen")
        }

        Button(
            onClick = {
                if (!permissionsGranted) {
                    requestPermissions()
                } else {
                    try {
                        val config = saveConfig()
                        BackupScheduler.scheduleDaily(context, config)
                        status = "Tägliches Backup wurde eingeplant. Android kann den genauen Ausführungszeitpunkt verschieben."
                    } catch (e: Exception) {
                        status = e.message ?: "Zeitplan konnte nicht gespeichert werden."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Tägliches Backup aktivieren")
        }

        Button(
            onClick = {
                BackupScheduler.cancel(context)
                status = "Geplantes Backup wurde deaktiviert."
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Zeitplan deaktivieren")
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(status, style = MaterialTheme.typography.bodyMedium)
    }
}

package de.dasuku.synocourier

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import de.dasuku.synocourier.backup.BackupManager
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.network.SynologyFileStationClient.RemoteEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Zielordner-Auswahl auf der NAS (FileStation): oberste Ebene = Freigaben,
 * Antippen öffnet die nächste Ebene, „Diesen Ordner wählen" übernimmt den aktuellen Pfad.
 */
@Composable
fun NasFolderPickerDialog(
    config: BackupConfig,
    initialPath: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // null = Ebene der Freigaben
    // Start im zuletzt gewählten Ordner; ist er nicht (mehr) lesbar, Rückfall auf die Freigaben.
    var currentPath by remember { mutableStateOf(initialPath?.trim()?.trimEnd('/')?.takeIf { it.startsWith("/") && it.length > 1 }) }
    var startFallbackDone by remember { mutableStateOf(false) }
    var folders by remember { mutableStateOf<List<RemoteEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var showNewFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    LaunchedEffect(currentPath) {
        loading = true
        error = ""
        folders = emptyList()
        try {
            folders = withContext(Dispatchers.IO) { BackupManager.listNasFolders(context, config, currentPath) }
            startFallbackDone = true
        } catch (e: Exception) {
            if (!startFallbackDone && currentPath != null) {
                startFallbackDone = true
                currentPath = null
                return@LaunchedEffect
            }
            error = e.message ?: "Ordner konnten nicht geladen werden."
        } finally {
            loading = false
        }
    }

    fun goUp() {
        val path = currentPath ?: return
        val parent = path.substringBeforeLast('/', "")
        currentPath = parent.ifEmpty { null }
    }

    BackHandler(enabled = currentPath != null) { goUp() }

    // Eigener Dialog statt AlertDialog: dessen feste Abstände um den Button-Bereich waren zu groß.
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = Color(0xFFECE1CE), tonalElevation = 6.dp) {
            Column(
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Pfad als Titel (fett, 20 sp), keine eigene Überschrift.
                Text(
                    currentPath?.trimStart('/')?.replace("/", " › ") ?: "Freigaben",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider()
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 360.dp)) {
                    when {
                        loading -> CircularProgressIndicator(
                            modifier = Modifier.size(28.dp).align(Alignment.Center),
                            strokeWidth = 2.dp
                        )
                        error.isNotEmpty() -> Text(
                            "Fehler: $error",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3261E)
                        )
                        else -> LazyColumn {
                            if (currentPath != null) {
                                item {
                                    FolderRow(name = "..", showChevron = false) { goUp() }
                                }
                            }
                            if (folders.isEmpty()) {
                                item {
                                    Text(
                                        "Keine Unterordner.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    )
                                }
                            }
                            items(folders, key = { it.path }) { folder ->
                                FolderRow(name = folder.name, showChevron = true) { currentPath = folder.path }
                            }
                        }
                    }
                }
                if (currentPath != null) {
                    if (showNewFolder) {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            label = { Text("Name des neuen Ordners") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {}),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { showNewFolder = false; newFolderName = "" }) { Text("Abbrechen") }
                            TextButton(
                                enabled = newFolderName.isNotBlank() && !loading,
                                onClick = {
                                    val parent = currentPath ?: return@TextButton
                                    scope.launch {
                                        loading = true
                                        try {
                                            val created = withContext(Dispatchers.IO) {
                                                BackupManager.createNasFolder(context, config, parent, newFolderName)
                                            }
                                            showNewFolder = false
                                            newFolderName = ""
                                            currentPath = created
                                        } catch (e: Exception) {
                                            error = e.message ?: "Ordner konnte nicht angelegt werden."
                                            loading = false
                                        }
                                    }
                                }
                            ) { Text("Anlegen") }
                        }
                    } else {
                        TextButton(onClick = { showNewFolder = true }, enabled = !loading) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Neuer Ordner")
                        }
                    }
                }
                Button(
                    enabled = currentPath != null && !loading,
                    onClick = { currentPath?.let(onSelect) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Diesen Ordner verwenden") }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Abbrechen") }
            }
        }
    }
}

@Composable
private fun FolderRow(name: String, showChevron: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            name,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium
        )
        if (showChevron) {
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

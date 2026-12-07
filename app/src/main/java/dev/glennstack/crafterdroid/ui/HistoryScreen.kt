package dev.glennstack.crafterdroid.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.glennstack.crafterdroid.UploadRecord
import dev.glennstack.crafterdroid.UploadViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(viewModel: UploadViewModel, modifier: Modifier = Modifier) {
    val records by viewModel.records.collectAsState()
    var deleting by remember { mutableStateOf<UploadRecord?>(null) }
    var extending by remember { mutableStateOf<UploadRecord?>(null) }

    if (records.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "No uploads yet",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 16.dp, vertical = 8.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(records, key = { it.url }) { record ->
            HistoryCard(
                record = record,
                onDelete = { deleting = record },
                onExtend = { extending = record }
            )
        }
    }

    deleting?.let { record ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete upload?") },
            text = { Text("Deletes ${record.fileName} from the server. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRecord(record)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel") }
            }
        )
    }

    extending?.let { record ->
        var hours by remember(record) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { extending = null },
            title = { Text("Extend expiry") },
            text = {
                OutlinedTextField(
                    value = hours,
                    onValueChange = { hours = it.filter { c -> c.isDigit() } },
                    label = { Text("Hours from now") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        hours.toLongOrNull()?.let { viewModel.extendExpiry(record, it) }
                        extending = null
                    },
                    enabled = hours.toLongOrNull()?.let { it > 0 } == true
                ) { Text("Extend") }
            },
            dismissButton = {
                TextButton(onClick = { extending = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HistoryCard(
    record: UploadRecord,
    onDelete: () -> Unit,
    onExtend: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                record.fileName.ifEmpty { record.url.substringAfterLast('/') },
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                record.url,
                color = Accent,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall
            )
            val uploaded = DateFormat.getDateTimeInstance().format(Date(record.uploadedAt))
            Text(
                "Uploaded $uploaded",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = {
                    clipboard.setText(AnnotatedString(record.url))
                }) {
                    Icon(Icons.Filled.ContentCopy, "Copy link")
                }
                IconButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(record.url)))
                }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open")
                }
                IconButton(onClick = {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, record.url),
                            "Share link"
                        )
                    )
                }) {
                    Icon(Icons.Filled.Share, "Share")
                }
                IconButton(onClick = onExtend) {
                    Icon(Icons.Filled.Schedule, "Extend expiry")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, "Delete")
                }
            }
        }
    }
}

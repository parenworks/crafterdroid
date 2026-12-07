package dev.glennstack.crafterdroid.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.InsertPhoto
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.glennstack.crafterdroid.UploadRecord
import dev.glennstack.crafterdroid.UploadState
import dev.glennstack.crafterdroid.UploadViewModel
import java.io.File

@Composable
fun UploadScreen(viewModel: UploadViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by viewModel.uploadState.collectAsState()

    var text by rememberSaveable { mutableStateOf("") }
    var remoteUrl by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf("") }
    var secret by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(secret, expiry) {
        viewModel.secret = secret
        viewModel.expiryHours = expiry.trim().toLongOrNull()?.takeIf { it > 0 }
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(viewModel::uploadUri) }

    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::uploadUri) }

    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok -> if (ok) cameraUri?.let(viewModel::uploadUri) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            pickImage.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.InsertPhoto, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Photo")
                    }
                    FilledTonalButton(
                        onClick = { pickFile.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Description, null)
                        Spacer(Modifier.width(6.dp))
                        Text("File")
                    }
                    FilledTonalButton(
                        onClick = {
                            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                            val file = File(dir, "IMG_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(
                                context, "${context.packageName}.fileprovider", file
                            )
                            cameraUri = uri
                            takePicture.launch(uri)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CameraAlt, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Paste text") },
                    minLines = 3
                )
                Button(
                    onClick = { viewModel.uploadText(text); text = "" },
                    enabled = text.isNotBlank() && state !is UploadState.Uploading,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Upload text") }

                OutlinedTextField(
                    value = remoteUrl,
                    onValueChange = { remoteUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Fetch from URL") },
                    singleLine = true
                )
                Button(
                    onClick = { viewModel.uploadRemoteUrl(remoteUrl); remoteUrl = "" },
                    enabled = remoteUrl.isNotBlank() && state !is UploadState.Uploading,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Fetch and upload") }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = secret, onCheckedChange = { secret = it })
                    Text("Secret URL (longer, harder to guess)")
                }
                OutlinedTextField(
                    value = expiry,
                    onValueChange = { expiry = it.filter { c -> c.isDigit() } },
                    modifier = Modifier.fillMaxWidth(0.6f),
                    label = { Text("Expiry (hours, optional)") },
                    singleLine = true
                )
            }
        }

        when (val s = state) {
            is UploadState.Uploading -> Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
            }
            is UploadState.Success -> ResultCard(s.record, onDismiss = viewModel::dismiss)
            is UploadState.Error -> Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Upload failed",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        s.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = viewModel::dismiss) { Text("Dismiss") }
                }
            }
            UploadState.Idle -> {}
        }
    }
}

@Composable
fun ResultCard(record: UploadRecord, onDismiss: () -> Unit, title: String = "Upload successful") {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CodeBg)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Accent, style = MaterialTheme.typography.titleMedium)
            Text(
                record.url,
                color = Accent,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    clipboard.setText(AnnotatedString(record.url))
                }) {
                    Icon(Icons.Filled.ContentCopy, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
                FilledTonalButton(onClick = {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, record.url),
                            "Share link"
                        )
                    )
                }) {
                    Icon(Icons.Filled.Share, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
                FilledTonalButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(record.url)))
                }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Open")
                }
            }
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    }
}

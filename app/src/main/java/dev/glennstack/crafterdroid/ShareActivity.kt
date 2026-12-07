package dev.glennstack.crafterdroid

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.glennstack.crafterdroid.ui.CrafterdroidTheme
import dev.glennstack.crafterdroid.ui.CodeBg
import dev.glennstack.crafterdroid.ui.ResultCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val streams = extractStreams(intent)
        val sharedText = if (streams.isEmpty() && intent.type?.startsWith("text/") == true) {
            intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        } else {
            null
        }

        val shareViewModel = ViewModelProvider(this)[ShareViewModel::class.java]
        shareViewModel.prepare(sharedText, streams)

        setContent {
            CrafterdroidTheme {
                ShareScreen(
                    viewModel = shareViewModel,
                    onFinished = { finish() }
                )
            }
        }
    }

    private fun extractStreams(intent: Intent): List<Uri> {
        @Suppress("DEPRECATION")
        fun single(): Uri? = if (intent.action == Intent.ACTION_SEND) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        } else {
            null
        }

        @Suppress("DEPRECATION")
        fun multiple(): List<Uri>? = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
        } else {
            null
        }

        single()?.let { return listOf(it) }
        return multiple()?.filterNotNull().orEmpty()
    }
}

class ShareViewModel(app: android.app.Application) : androidx.lifecycle.AndroidViewModel(app) {

    private val client = CrafterbinClient(app)
    private val history = HistoryStore(app).also { it.load() }

    var sharedText: String? = null
        private set
    var streams: List<Uri> = emptyList()
        private set

    private val _state = MutableStateFlow<ShareState>(ShareState.Ready)
    val state = _state.asStateFlow()

    fun prepare(text: String?, uris: List<Uri>) {
        sharedText = text?.takeIf { it.isNotBlank() }
        streams = uris
    }

    fun uploadAll(secret: Boolean, expiresHours: Long?) {
        val targets = streams.ifEmpty { return }
        _state.value = ShareState.Working(0, targets.size)
        viewModelScope.launch {
            val results = mutableListOf<UploadRecord>()
            for ((index, uri) in targets.withIndex()) {
                try {
                    val record = client.uploadUri(CrafterbinClient.DEFAULT_BASE, uri, secret, expiresHours)
                    history.add(record)
                    results += record
                } catch (e: Exception) {
                    _state.value = ShareState.Failed(index, e.message ?: "Upload failed")
                    return@launch
                }
                _state.value = ShareState.Working(index + 1, targets.size)
            }
            _state.value = ShareState.Done(results)
        }
    }

    fun uploadText(secret: Boolean, expiresHours: Long?) {
        val text = sharedText ?: return
        _state.value = ShareState.Working(0, 1)
        viewModelScope.launch {
            try {
                val record = client.uploadText(CrafterbinClient.DEFAULT_BASE, text, secret, expiresHours)
                history.add(record)
                _state.value = ShareState.Done(listOf(record))
            } catch (e: Exception) {
                _state.value = ShareState.Failed(0, e.message ?: "Upload failed")
            }
        }
    }
}

sealed interface ShareState {
    data object Ready : ShareState
    data class Working(val done: Int, val total: Int) : ShareState
    data class Done(val records: List<UploadRecord>) : ShareState
    data class Failed(val index: Int, val message: String) : ShareState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareScreen(viewModel: ShareViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var secret by rememberSaveable { mutableStateOf(false) }
    var expiry by rememberSaveable { mutableStateOf("") }
    val expiresHours = expiry.trim().toLongOrNull()?.takeIf { it > 0 }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Upload to Crafterbin") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val s = state) {
                is ShareState.Ready, is ShareState.Working -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            viewModel.streams.forEach { uri ->
                                Text(
                                    uri.lastPathSegment ?: uri.toString(),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            viewModel.sharedText?.let { text ->
                                Text(
                                    text.take(200),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (viewModel.streams.isEmpty() && viewModel.sharedText == null) {
                                Text("Nothing to upload")
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = secret, onCheckedChange = { secret = it })
                        Text("Secret URL")
                    }
                    OutlinedTextField(
                        value = expiry,
                        onValueChange = { expiry = it.filter { c -> c.isDigit() } },
                        modifier = Modifier.fillMaxWidth(0.6f),
                        label = { Text("Expiry (hours, optional)") },
                        singleLine = true
                    )

                    val working = state is ShareState.Working
                    Button(
                        onClick = {
                            if (viewModel.streams.isNotEmpty()) {
                                viewModel.uploadAll(secret, expiresHours)
                            } else {
                                viewModel.uploadText(secret, expiresHours)
                            }
                        },
                        enabled = !working && (viewModel.streams.isNotEmpty() || viewModel.sharedText != null),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (working) {
                            val w = state as ShareState.Working
                            Text("Uploading ${w.done + 1} / ${w.total}")
                        } else {
                            Text("Upload")
                        }
                    }
                    if (working) {
                        CircularProgressIndicator()
                    }
                    if (state is ShareState.Ready) {
                        TextButton(onClick = onFinished) { Text("Cancel") }
                    }
                }

                is ShareState.Done -> {
                    val records = s.records
                    if (records.size == 1) {
                        ResultCard(records.first(), onDismiss = onFinished)
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = CodeBg)
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "${records.size} uploads",
                                    color = MaterialTheme.colorScheme.primary
                                )
                                records.forEach { r ->
                                    Text(
                                        r.url,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val shareContext = androidx.compose.ui.platform.LocalContext.current
                            FilledTonalButton(onClick = {
                                val links = records.joinToString("\n") { it.url }
                                val send = Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, links)
                                shareContext.startActivity(Intent.createChooser(send, "Share links"))
                                onFinished()
                            }) {
                                Text("Share links")
                            }
                            FilledTonalButton(onClick = onFinished) {
                                Text("Done")
                            }
                        }
                    }
                }

                is ShareState.Failed -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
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
                        }
                    }
                    TextButton(onClick = onFinished) { Text("Close") }
                }
            }
        }
    }
}

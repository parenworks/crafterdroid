package dev.glennstack.crafterdroid

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UploadState {
    data object Idle : UploadState
    data object Uploading : UploadState
    data class Success(val record: UploadRecord) : UploadState
    data class Error(val message: String) : UploadState
}

class UploadViewModel(app: Application) : AndroidViewModel(app) {

    private val client = CrafterbinClient(app)
    private val history = HistoryStore(app).also { it.load() }
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val records: StateFlow<List<UploadRecord>> = history.records

    private val _uploadState = MutableStateFlow<UploadState>(UploadState.Idle)
    val uploadState: StateFlow<UploadState> = _uploadState.asStateFlow()

    private val _serverBase = MutableStateFlow(
        CrafterbinClient.normalizeBase(
            prefs.getString("server_base", CrafterbinClient.DEFAULT_BASE).orEmpty()
        )
    )
    val serverBase: StateFlow<String> = _serverBase.asStateFlow()

    var secret = false
    var expiryHours: Long? = null

    fun setServerBase(raw: String) {
        val base = CrafterbinClient.normalizeBase(raw)
        prefs.edit().putString("server_base", base).apply()
        _serverBase.value = base
    }

    fun uploadUri(uri: Uri) {
        launchUpload { client.uploadUri(_serverBase.value, uri, secret, expiryHours) }
    }

    fun uploadText(text: String) {
        launchUpload { client.uploadText(_serverBase.value, text, secret, expiryHours) }
    }

    fun uploadRemoteUrl(remoteUrl: String) {
        launchUpload { client.uploadRemoteUrl(_serverBase.value, remoteUrl, secret, expiryHours) }
    }

    fun deleteRecord(record: UploadRecord) {
        viewModelScope.launch {
            try {
                client.delete(record.url, record.token)
                history.remove(record.url)
            } catch (e: Exception) {
                _uploadState.value = UploadState.Error(e.message ?: "Delete failed")
            }
        }
    }

    fun extendExpiry(record: UploadRecord, hours: Long) {
        viewModelScope.launch {
            try {
                client.extendExpiry(record.url, record.token, hours)
                _uploadState.value = UploadState.Success(record)
            } catch (e: Exception) {
                _uploadState.value = UploadState.Error(e.message ?: "Expiry update failed")
            }
        }
    }

    fun dismiss() {
        _uploadState.value = UploadState.Idle
    }

    private fun launchUpload(block: suspend () -> UploadRecord) {
        _uploadState.value = UploadState.Uploading
        viewModelScope.launch {
            try {
                val record = block()
                history.add(record)
                _uploadState.value = UploadState.Success(record)
            } catch (e: Exception) {
                _uploadState.value =
                    UploadState.Error(e.message ?: "Upload failed")
            }
        }
    }
}

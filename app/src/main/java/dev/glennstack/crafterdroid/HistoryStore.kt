package dev.glennstack.crafterdroid

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class HistoryStore(context: Context) {

    private val file = File(context.filesDir, "history.json")

    private val _records = MutableStateFlow<List<UploadRecord>>(emptyList())
    val records: StateFlow<List<UploadRecord>> = _records.asStateFlow()

    fun load() {
        _records.value = if (file.exists()) {
            try {
                val arr = JSONArray(file.readText())
                (0 until arr.length()).map { arr.getJSONObject(it).toRecord() }
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    fun add(record: UploadRecord) {
        _records.value = listOf(record) + _records.value
        persist()
    }

    fun remove(url: String) {
        _records.value = _records.value.filterNot { it.url == url }
        persist()
    }

    private fun persist() {
        val arr = JSONArray()
        _records.value.forEach { arr.put(it.toJson()) }
        try {
            val tmp = File(file.absolutePath + ".tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(file)) {
                file.writeText(arr.toString())
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun JSONObject.toRecord(): UploadRecord = UploadRecord(
        url = optString("url"),
        token = optString("token"),
        fileName = optString("fileName"),
        sizeBytes = optLong("sizeBytes"),
        uploadedAt = optLong("uploadedAt"),
        expiresAt = if (has("expiresAt") && !isNull("expiresAt")) optLong("expiresAt") else null,
        secret = optBoolean("secret")
    )

    private fun UploadRecord.toJson(): JSONObject = JSONObject()
        .put("url", url)
        .put("token", token)
        .put("fileName", fileName)
        .put("sizeBytes", sizeBytes)
        .put("uploadedAt", uploadedAt)
        .put("expiresAt", expiresAt ?: JSONObject.NULL)
        .put("secret", secret)
}

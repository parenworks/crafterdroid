package dev.glennstack.crafterdroid

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class CrafterbinClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(5, TimeUnit.MINUTES)
        .build()

    suspend fun uploadUri(
        base: String,
        uri: Uri,
        secret: Boolean,
        expiresHours: Long?
    ): UploadRecord = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = queryDisplayName(uri) ?: "upload"
        val type = resolver.getType(uri) ?: "application/octet-stream"
        val size = querySize(uri)
        val body = object : RequestBody() {
            override fun contentType() = type.toMediaTypeOrNull()
            override fun contentLength(): Long = size
            override fun writeTo(sink: okio.BufferedSink) {
                val input = resolver.openInputStream(uri)
                    ?: throw IOException("Cannot open $uri")
                input.use { it.copyTo(sink.outputStream()) }
            }
        }
        val part = MultipartBody.Part.createFormData("file", name, body)
        executeUpload(base, part, null, secret, expiresHours, name, size)
    }

    suspend fun uploadText(
        base: String,
        text: String,
        secret: Boolean,
        expiresHours: Long?
    ): UploadRecord = withContext(Dispatchers.IO) {
        val name = "paste-${System.currentTimeMillis()}.txt"
        val body = text.toByteArray(Charsets.UTF_8)
            .toRequestBody("text/plain; charset=utf-8".toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", name, body)
        executeUpload(base, part, null, secret, expiresHours, name, body.contentLength())
    }

    suspend fun uploadRemoteUrl(
        base: String,
        remoteUrl: String,
        secret: Boolean,
        expiresHours: Long?
    ): UploadRecord = withContext(Dispatchers.IO) {
        val name = remoteUrl.substringAfterLast('/').takeIf { it.isNotEmpty() } ?: "download"
        executeUpload(base, null, remoteUrl, secret, expiresHours, name, 0)
    }

    suspend fun delete(fileUrl: String, token: String): String =
        executeManage(fileUrl, token, delete = true, expiresHours = null)

    suspend fun extendExpiry(fileUrl: String, token: String, hours: Long): String =
        executeManage(fileUrl, token, delete = false, expiresHours = hours)

    private fun executeUpload(
        base: String,
        filePart: MultipartBody.Part?,
        remoteUrl: String?,
        secret: Boolean,
        expiresHours: Long?,
        fileName: String,
        size: Long
    ): UploadRecord {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
        if (filePart != null) form.addPart(filePart)
        if (remoteUrl != null) form.addFormDataPart("url", remoteUrl)
        if (secret) form.addFormDataPart("secret", "")
        expiresHours?.let { form.addFormDataPart("expires", it.toString()) }

        val request = Request.Builder()
            .url(base)
            .header("User-Agent", "Crafterdroid/1.0")
            .post(form.build())
            .build()

        client.newCall(request).execute().use { response ->
            val text = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(cleanError(text, response.code))
            }
            val url = text.lineSequence().firstOrNull { it.startsWith("http") }
                ?: throw IOException("Unexpected response: $text")
            return UploadRecord(
                url = url,
                token = response.header("X-Token").orEmpty(),
                fileName = fileName,
                sizeBytes = size,
                uploadedAt = System.currentTimeMillis()
            )
        }
    }

    private suspend fun executeManage(
        fileUrl: String,
        token: String,
        delete: Boolean,
        expiresHours: Long?
    ): String = withContext(Dispatchers.IO) {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("token", token)
        if (delete) {
            form.addFormDataPart("delete", "")
        } else {
            expiresHours?.let { form.addFormDataPart("expires", it.toString()) }
        }
        val request = Request.Builder()
            .url(fileUrl)
            .header("User-Agent", "Crafterdroid/1.0")
            .post(form.build())
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) throw IOException(cleanError(text, response.code))
            text
        }
    }

    private fun cleanError(body: String, code: Int): String {
        val message = body.removePrefix("Error:").trim()
        return message.ifEmpty { "HTTP $code" }
    }

    private fun queryDisplayName(uri: Uri): String? =
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        } ?: uri.lastPathSegment

    private fun querySize(uri: Uri): Long {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (idx >= 0 && cursor.moveToFirst() && !cursor.isNull(idx)) return cursor.getLong(idx)
        }
        return -1L
    }

    companion object {
        const val DEFAULT_BASE = "https://crafterbin.glennstack.dev"

        fun normalizeBase(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            return if (trimmed.isEmpty()) DEFAULT_BASE else trimmed
        }
    }
}

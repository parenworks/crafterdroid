package dev.glennstack.crafterdroid

data class UploadRecord(
    val url: String,
    val token: String,
    val fileName: String,
    val sizeBytes: Long,
    val uploadedAt: Long,
    val expiresAt: Long? = null,
    val secret: Boolean = false
)

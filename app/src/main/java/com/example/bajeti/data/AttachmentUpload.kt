package com.example.bajeti.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

private fun displayNameForUri(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
        }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "attachment"
}

suspend fun uploadTransactionAttachments(
    context: Context,
    authorization: String,
    transactionId: String,
    uris: List<Uri>,
): List<TransactionAttachment> {
    if (uris.isEmpty()) return emptyList()
    val uploaded = mutableListOf<TransactionAttachment>()
    for (uri in uris) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read attachment")
        val mediaType = context.contentResolver.getType(uri)?.toMediaTypeOrNull()
        val name = displayNameForUri(context, uri)
        val fileBody = bytes.toRequestBody(mediaType)
        val filePart = MultipartBody.Part.createFormData("file", name, fileBody)
        val txPart = transactionId.toRequestBody("text/plain".toMediaTypeOrNull())
        uploaded += ApiClient.summaryApi.uploadAttachment(authorization, filePart, txPart)
    }
    return uploaded
}

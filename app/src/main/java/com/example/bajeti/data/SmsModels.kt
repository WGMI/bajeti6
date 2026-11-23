package com.example.bajeti.data

data class SmsBulkMessage(val message: String, val timestamp: Long)

data class SmsBulkRequest(
    val messages: List<SmsBulkMessage>,
    val accountId: String? = null,
    val timestamp: Long? = null,
    val includeFeeInExpense: Boolean = false,
)

data class SmsBulkResults(
    val created: Int,
    val duplicates: Int,
    val ignored: Int,
    val failed: Int,
)

data class SmsBulkResponse(
    val summary: SmsBulkResults,
)

data class DeleteTransactionResponse(
    val ok: Boolean,
    val deletedIds: List<String>? = null,
)

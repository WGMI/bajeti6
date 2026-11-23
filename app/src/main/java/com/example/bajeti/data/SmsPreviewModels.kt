package com.example.bajeti.data

data class SmsPreviewRequest(
    val message: String,
    val timestamp: Long,
)

data class PreviewTransaction(
    val amount: Double,
    val transactionCharges: Double = 0.0,
    val categoryId: String?,
    val date: String,
    val notes: String,
    val smsMessage: String? = null,
    val type: String,
    val smsCounterparty: String? = null,
    val smsCounterpartyKey: String? = null,
    /** Single-leg SMS transfer (typically Wallet). */
    val accountId: String? = null,
    val accountName: String? = null,
    /** Paired transfer (e.g. Wallet → Savings from counterparty rule). */
    val fromAccountId: String? = null,
    val fromAccountName: String? = null,
    val toAccountId: String? = null,
    val toAccountName: String? = null,
)

/** Account fields for POST/PATCH — matches MOBILE-API transfer vs income/expense shapes. */
data class TransactionAccountFields(
    val accountId: String? = null,
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
)

fun resolveTransactionAccountFields(
    type: String,
    accountId: String?,
    fromAccountId: String?,
    toAccountId: String?,
): TransactionAccountFields = when (type) {
    "transfer" -> TransactionAccountFields(
        fromAccountId = fromAccountId,
        toAccountId = toAccountId,
    )
    else -> TransactionAccountFields(accountId = accountId)
}

fun PreviewTransaction.initialTransferFromId(): String? = fromAccountId ?: accountId

fun PreviewTransaction.initialTransferFromName(): String? = fromAccountName ?: accountName

fun PreviewTransaction.initialTransferToId(): String? = toAccountId

fun PreviewTransaction.initialTransferToName(): String? = toAccountName

/** Transfers are always saved as a pair and therefore require two distinct accounts. */
fun canSaveTransferPreview(
    fromAccountId: String?,
    toAccountId: String?,
    preview: PreviewTransaction,
): Boolean {
    val from = fromAccountId ?: preview.initialTransferFromId()
    val to = toAccountId ?: preview.initialTransferToId()
    return !from.isNullOrBlank() && !to.isNullOrBlank() && from != to
}

data class SmsPreviewResponse(
    val status: String,
    val reason: String?,
    val parsed: ParsedSms? = null,
    val preview: PreviewTransaction?,
    val smsIdempotencyKey: String?,
)

data class ParsedSms(
    val message: String? = null,
    val type: String? = null,
    val amount: Double = 0.0,
    val date: String? = null,
    val charges: Double = 0.0,
    val transactionRef: String? = null,
    val counterparty: String? = null,
    val counterpartyKey: String? = null,
    val accountReference: String? = null,
)

data class SmsCategory(
    val id: String,
    val name: String,
    val type: String,
    val isDefault: Boolean,
)

data class CreateTransactionRequest(
    val amount: Double,
    val categoryId: String,
    val date: String,
    val notes: String,
    val smsMessage: String? = null,
    val type: String,
    val idempotencyKey: String? = null,
    val transactionCharges: Double? = null,
    val accountId: String? = null,
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
    val attachments: List<TransactionAttachment>? = null,
)

data class CreateTransactionResponse(
    val id: String,
    val amount: Double? = null,
    val categoryId: String? = null,
    val date: String? = null,
    val notes: String? = null,
    val smsMessage: String? = null,
    val type: String? = null,
    val transactionCharges: Double? = null,
    val status: String,
    val message: String? = null,
)

data class UpdateTransactionRequest(
    val amount: Double,
    val categoryId: String,
    val date: String,
    val notes: String,
    val smsMessage: String? = null,
    val type: String,
    val transactionCharges: Double? = null,
    val accountId: String? = null,
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
    val attachments: List<TransactionAttachment>? = null,
)

data class CreateAccountRequest(val name: String)

data class UpdateAccountRequest(val name: String)

data class DeleteAccountResponse(val ok: Boolean)

data class CreateCategoryRequest(
    val name: String,
    val type: String,
)

data class UpdateCategoryRequest(
    val name: String,
    val type: String,
)

/** Sent as body for DELETE /api/categories/{id} when the category has transactions. */
data class DeleteCategoryRequest(
    val reassignToCategoryId: String? = null,
    val deleteTransactions: Boolean? = null,
)

data class DeleteCategoryResponse(val ok: Boolean)

/** Shape of the 409 error body when a category still has transactions. */
data class DeleteCategoryConflictResponse(
    val transactionCount: Int? = null,
)

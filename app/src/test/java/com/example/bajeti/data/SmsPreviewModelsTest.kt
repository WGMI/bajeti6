package com.example.bajeti.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsPreviewModelsTest {

    private val transferPreview = PreviewTransaction(
        amount = 100.0,
        categoryId = "transfer-category",
        date = "2026-06-20",
        notes = "Transfer",
        smsMessage = "Transfer",
        type = "transfer",
    )

    @Test
    fun transferPayloadUsesFromAndToAccounts() {
        val fields = resolveTransactionAccountFields(
            type = "transfer",
            accountId = "legacy-account",
            fromAccountId = "wallet",
            toAccountId = "savings",
        )

        assertNull(fields.accountId)
        assertEquals("wallet", fields.fromAccountId)
        assertEquals("savings", fields.toAccountId)
    }

    @Test
    fun transferCannotSaveWithoutBothAccounts() {
        assertFalse(canSaveTransferPreview("wallet", null, transferPreview))
        assertFalse(canSaveTransferPreview(null, "savings", transferPreview))
    }

    @Test
    fun transferRequiresDifferentAccounts() {
        assertFalse(canSaveTransferPreview("wallet", "wallet", transferPreview))
        assertTrue(canSaveTransferPreview("wallet", "savings", transferPreview))
    }
}

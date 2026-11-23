package com.example.bajeti.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesModelsTest {

    @Test
    fun scopedCounterpartyKeyNormalizesAccountReference() {
        val key = makeScopedCounterpartyKey("my savings bank", " ACC 123 ")

        assertEquals("my savings bank|account:acc123", key)
    }

    @Test
    fun splitScopedCounterpartyKeyReturnsBaseAndAccountReference() {
        val split = splitScopedCounterpartyKey("shop name|account:abc-123")

        assertEquals("shop name", split.baseKey)
        assertEquals("abc-123", split.accountReference)
    }

    @Test
    fun ruleMatchesParsedSmsForBaseRule() {
        assertTrue(
            ruleMatchesParsedSms(
                ruleKey = "shop name",
                expectedType = "expense",
                parsedType = "expense",
                parsedCounterpartyKey = "shop name",
                parsedAccountReference = null,
            )
        )
    }

    @Test
    fun scopedRuleRequiresMatchingAccountReference() {
        assertTrue(
            ruleMatchesParsedSms(
                ruleKey = "shop name|account:abc123",
                expectedType = "expense",
                parsedType = "expense",
                parsedCounterpartyKey = "shop name",
                parsedAccountReference = "ABC 123",
            )
        )
        assertFalse(
            ruleMatchesParsedSms(
                ruleKey = "shop name|account:abc123",
                expectedType = "expense",
                parsedType = "expense",
                parsedCounterpartyKey = "shop name",
                parsedAccountReference = "other",
            )
        )
    }

    @Test
    fun ruleMatchFailsWhenTypeDiffers() {
        assertFalse(
            ruleMatchesParsedSms(
                ruleKey = "shop name",
                expectedType = "income",
                parsedType = "expense",
                parsedCounterpartyKey = "shop name",
                parsedAccountReference = null,
            )
        )
    }
}

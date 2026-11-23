package com.example.bajeti.data

data class CounterpartyRule(
    val id: String,
    val counterpartyKey: String,
    val transactionType: String,
    val categoryId: String,
    val categoryName: String,
    val transferToAccountId: String? = null,
    val transferToAccountName: String? = null,
)

data class CounterpartyRulesResponse(
    val rules: List<CounterpartyRule> = emptyList(),
)

data class UpsertCounterpartyRuleRequest(
    val counterpartyKey: String,
    val transactionType: String,
    val categoryId: String,
    val counterpartyLabel: String? = null,
    val transferToAccountId: String? = null,
)

data class CounterpartyRuleUpsertResponse(
    val updatedCount: Int = 0,
    val transactions: List<Transaction> = emptyList(),
)

data class DeleteCounterpartyRuleResponse(
    val ok: Boolean,
)

data class CounterpartySuggestion(
    val counterpartyKey: String,
    val label: String,
    val transactionType: String,
    val count: Int,
)

data class CounterpartySuggestionsResponse(
    val windowDays: Int = 90,
    val minOccurrences: Int = 3,
    val suggestions: List<CounterpartySuggestion> = emptyList(),
)

data class CounterpartyMessage(
    val id: String,
    val date: String,
    val amount: Double,
    val body: String,
)

data class CounterpartyMessagesResponse(
    val messages: List<CounterpartyMessage> = emptyList(),
)

data class ScopedCounterpartyKey(
    val baseKey: String,
    val accountReference: String?,
)

fun normalizeSmsCounterpartyKey(label: String): String {
    val withoutPhones = label
        .lowercase()
        .replace(Regex("""\b\+?254\d{9}\b"""), " ")
        .replace(Regex("""\b0\d{9}\b"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .removeSuffix(".")
    return if (withoutPhones.length >= 2) withoutPhones else ""
}

fun normalizeSmsAccountReference(raw: String): String =
    raw.lowercase().replace(Regex("""\s+"""), "").trim()

fun makeScopedCounterpartyKey(counterpartyKey: String, accountReference: String): String =
    "${normalizeSmsCounterpartyKey(counterpartyKey)}|account:${normalizeSmsAccountReference(accountReference)}"

fun splitScopedCounterpartyKey(counterpartyKey: String): ScopedCounterpartyKey {
    val match = Regex("""^(.*)\|account:([a-z0-9-]{3,})$""", RegexOption.IGNORE_CASE)
        .matchEntire(counterpartyKey.trim())
    return if (match == null) {
        ScopedCounterpartyKey(counterpartyKey, null)
    } else {
        ScopedCounterpartyKey(
            baseKey = match.groupValues[1].trim(),
            accountReference = normalizeSmsAccountReference(match.groupValues[2]),
        )
    }
}

fun formatCounterpartyLabel(counterpartyKey: String): String =
    splitScopedCounterpartyKey(counterpartyKey).baseKey
        .split(Regex("""\s+"""))
        .filter { it.isNotBlank() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

fun buildCounterpartyRuleKey(
    counterpartyKey: String,
    scope: String,
    accountReference: String,
): String {
    val base = normalizeSmsCounterpartyKey(counterpartyKey)
    return if (scope == "account") makeScopedCounterpartyKey(base, accountReference) else base
}

fun ruleMatchesParsedSms(
    ruleKey: String,
    expectedType: String,
    parsedType: String?,
    parsedCounterpartyKey: String?,
    parsedAccountReference: String?,
): Boolean {
    if (parsedType != expectedType || parsedCounterpartyKey.isNullOrBlank()) return false
    val split = splitScopedCounterpartyKey(ruleKey)
    val parsedBase = normalizeSmsCounterpartyKey(parsedCounterpartyKey)
    if (split.baseKey != parsedBase) return false
    return split.accountReference == null ||
        split.accountReference == normalizeSmsAccountReference(parsedAccountReference.orEmpty())
}

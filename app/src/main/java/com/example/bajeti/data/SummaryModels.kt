package com.example.bajeti.data

data class Period(
    val label: String,
    val dateRange: String,
)

data class MonthStats(
    val income: Double,
    val expenses: Double,
    val balance: Double,
    val transactionsCount: Int,
)

data class TrendEntry(
    val month: String,
    val income: Double,
    val expenses: Double,
    val balance: Double,
)

data class CategoryExpense(
    val categoryId: String? = null,
    val categoryName: String? = null,
    val amount: Double,
)

data class TransactionCategoryRef(
    val id: String,
    val name: String,
)

data class SummaryResponse(
    val period: Period,
    val currentMonth: MonthStats,
    val allTime: MonthStats,
    val trend: List<TrendEntry>,
    val expenseByCategory: List<CategoryExpense>,
)

data class SettingsOptionsResponse(
    val currency: List<String>,
    val dateFormat: List<String>,
    val firstDayOfWeek: List<String>,
    val theme: List<String>,
)

data class Account(
    val id: String,
    val name: String,
    val isDefault: Boolean,
    val balance: Double,
)

data class Transaction(
    val id: String,
    val amount: Double,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val category: TransactionCategoryRef? = null,
    val date: String,
    val notes: String? = null,
    val type: String,
    val transactionCharges: Double = 0.0,
    val accountId: String? = null,
    val accountName: String? = null,
    val transferGroupId: String? = null,
    val transferLeg: String? = null,
    val counterAccountId: String? = null,
    val counterAccountName: String? = null,
    val smsCounterparty: String? = null,
    val smsCounterpartyKey: String? = null,
)

val Transaction.displayCategoryName: String?
    get() = categoryName?.takeIf { it.isNotBlank() } ?: category?.name

fun Transaction.expenseTotal(): Double =
    if (type == "expense") amount + transactionCharges else amount

data class TransactionsResponse(
    val transactions: List<Transaction>,
    val nextCursor: String?,
    val totalIncome: Double,
    val totalExpense: Double,
)

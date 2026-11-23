package com.example.bajeti.data

data class BudgetPlan(
    val id: String,
    val type: String,
    val month: String,
    val amount: Double,
    val categoryId: String? = null,
)

data class UpsertBudgetPlanRequest(
    val type: String,
    val month: String,
    val amount: Double,
    val categoryId: String? = null,
)

data class DeleteBudgetPlanResponse(val ok: Boolean)

data class BudgetUsage(
    val plan: BudgetPlan,
    val label: String,
    val budget: Double,
    val spent: Double,
) {
    val remaining: Double get() = budget - spent
    val percentUsed: Double get() = if (budget > 0.0) (spent / budget) * 100.0 else 0.0
}

fun currentMonthKey(): String {
    val calendar = java.util.Calendar.getInstance()
    return "%04d-%02d".format(
        calendar.get(java.util.Calendar.YEAR),
        calendar.get(java.util.Calendar.MONTH) + 1,
    )
}

fun budgetUsages(
    plans: List<BudgetPlan>,
    month: String,
    totalExpenses: Double,
    categoryExpenses: List<CategoryExpense>,
    categories: List<SmsCategory>,
): List<BudgetUsage> {
    val categoryNames = categories.associate { it.id to it.name }
    val expenseByCategory = categoryExpenses
        .mapNotNull { expense -> expense.categoryId?.let { it to expense.amount } }
        .groupBy({ it.first }, { it.second })
        .mapValues { entry -> entry.value.sum() }

    return plans
        .filter { it.month == month && it.amount > 0.0 }
        .map { plan ->
            val spent = if (plan.type == "overall") {
                totalExpenses
            } else {
                expenseByCategory[plan.categoryId] ?: 0.0
            }
            BudgetUsage(
                plan = plan,
                label = if (plan.type == "overall") {
                    "Monthly budget"
                } else {
                    categoryNames[plan.categoryId] ?: "Deleted category"
                },
                budget = plan.amount,
                spent = spent,
            )
        }
}

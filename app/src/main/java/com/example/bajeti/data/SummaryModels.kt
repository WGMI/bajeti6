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

data class TransactionAttachment(
    val id: String,
    val publicId: String? = null,
    val public_id: String? = null,
    val secureUrl: String? = null,
    val secure_url: String? = null,
    val resourceType: String? = null,
    val resource_type: String? = null,
    val format: String? = null,
    val originalFilename: String? = null,
    val original_filename: String? = null,
    val bytes: Long? = null,
)

val TransactionAttachment.displayName: String
    get() = originalFilename?.takeIf { it.isNotBlank() }
        ?: original_filename?.takeIf { it.isNotBlank() }
        ?: publicId
        ?: public_id
        ?: "Attachment"

val TransactionAttachment.openUrl: String?
    get() = secureUrl ?: secure_url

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
    val smsTransactionDateSource: List<String> = listOf("message", "received_at"),
)

data class SharedSettingsResponse(
    val currency: String,
    val dateFormat: String,
    val firstDayOfWeek: String,
    val smsTransactionDateSource: String,
)

data class UpdateSharedSettingsRequest(
    val currency: String? = null,
    val dateFormat: String? = null,
    val firstDayOfWeek: String? = null,
    val smsTransactionDateSource: String? = null,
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
    val smsMessage: String? = null,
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
    val attachments: List<TransactionAttachment> = emptyList(),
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

data class AssistantQueryRequest(
    val question: String,
)

data class AssistantFilters(
    val type: String? = null,
    val categoryName: String? = null,
    val accountName: String? = null,
    val search: String? = null,
    val excludeCategoryNames: List<String> = emptyList(),
    val dateFrom: String? = null,
    val dateTo: String? = null,
)

data class AssistantCategoryBreakdown(
    val categoryId: String,
    val categoryName: String,
    val amount: Double,
    val count: Int,
)

data class AssistantInsight(
    val title: String,
    val value: String,
    val detail: String,
    val direction: String,
)

data class AssistantQueryResponse(
    val answer: String,
    val total: Double = 0.0,
    val count: Int = 0,
    val average: Double? = null,
    val transactions: List<Transaction> = emptyList(),
    val categoryBreakdown: List<AssistantCategoryBreakdown> = emptyList(),
    val insights: List<AssistantInsight> = emptyList(),
    val filters: AssistantFilters? = null,
    val source: String? = null,
)

data class GroupSummary(
    val id: String,
    val name: String,
    val currency: String,
    val timezone: String,
    val role: String,
    val memberCount: Int = 0,
    val pendingInvites: Int = 0,
    val createdAt: String? = null,
)

data class GroupsResponse(
    val groups: List<GroupSummary> = emptyList(),
)

data class CreateGroupRequest(
    val name: String,
    val currency: String = "KES",
    val timezone: String = "Africa/Nairobi",
)

data class UpdateGroupRequest(
    val name: String? = null,
    val currency: String? = null,
    val timezone: String? = null,
)

data class GroupMember(
    val id: String,
    val userId: String? = null,
    val user_id: String? = null,
    val role: String,
    val displayName: String? = null,
    val display_name: String? = null,
    val email: String? = null,
    val joinedAt: String? = null,
    val joined_at: String? = null,
)

val GroupMember.displayLabel: String
    get() = displayName?.takeIf { it.isNotBlank() }
        ?: display_name?.takeIf { it.isNotBlank() }
        ?: email?.takeIf { it.isNotBlank() }
        ?: userId
        ?: user_id
        ?: "Member"

data class GroupInvite(
    val id: String,
    val email: String? = null,
    val role: String,
    val token: String? = null,
    val status: String,
    val createdAt: String? = null,
    val created_at: String? = null,
)

data class GroupAuditEvent(
    val id: String,
    val actorUserId: String? = null,
    val actor_user_id: String? = null,
    val entityType: String? = null,
    val entity_type: String? = null,
    val action: String,
    val createdAt: String? = null,
    val created_at: String? = null,
)

data class TransactionsByMember(
    val userId: String? = null,
    val user_id: String? = null,
    val transactionCount: Int = 0,
    val transaction_count: Int = 0,
)

data class GroupDetail(
    val id: String,
    val name: String,
    val currency: String,
    val timezone: String,
    val ownerUserId: String? = null,
    val owner_user_id: String? = null,
    val inviteToken: String? = null,
    val invite_token: String? = null,
    val createdAt: String? = null,
    val created_at: String? = null,
)

val GroupDetail.inviteLinkToken: String?
    get() = inviteToken ?: invite_token

data class GroupDetailResponse(
    val group: GroupDetail,
    val members: List<GroupMember> = emptyList(),
    val invites: List<GroupInvite> = emptyList(),
    val auditEvents: List<GroupAuditEvent> = emptyList(),
    val transactionsByMember: List<TransactionsByMember> = emptyList(),
)

data class CreateGroupInviteRequest(
    val email: String,
    val role: String = "viewer",
)

data class GroupInvitePreview(
    val invite_type: String? = null,
    val email: String? = null,
    val role: String,
    val status: String,
    val expires_at: String? = null,
    val group_id: String,
    val group_name: String,
    val currency: String,
    val timezone: String,
)

data class AcceptGroupInviteResponse(
    val ok: Boolean,
    val groupId: String? = null,
)

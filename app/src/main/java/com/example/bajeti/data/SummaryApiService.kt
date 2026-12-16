package com.example.bajeti.data

import android.content.Context
import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import io.sentry.okhttp.SentryOkHttpInterceptor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.Part
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SummaryApiService {
    @DELETE("api/account")
    suspend fun deleteUserAccount(
        @Header("Authorization") authorization: String,
    ): DeleteUserAccountResponse

    @GET("api/accounts")
    suspend fun getAccounts(
        @Header("Authorization") authorization: String,
    ): List<Account>

    @POST("api/accounts")
    suspend fun createAccount(
        @Header("Authorization") authorization: String,
        @Body request: CreateAccountRequest,
    ): Account

    @PATCH("api/accounts/{id}")
    suspend fun updateAccount(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body request: UpdateAccountRequest,
    ): Account

    @DELETE("api/accounts/{id}")
    suspend fun deleteAccount(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
    ): DeleteAccountResponse

    @GET("api/budgets")
    suspend fun getBudgets(
        @Header("Authorization") authorization: String,
        @Query("month") month: String? = null,
    ): List<BudgetPlan>

    @POST("api/budgets")
    suspend fun upsertBudget(
        @Header("Authorization") authorization: String,
        @Body request: UpsertBudgetPlanRequest,
    ): BudgetPlan

    @DELETE("api/budgets/{id}")
    suspend fun deleteBudget(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
    ): DeleteBudgetPlanResponse

    @GET("api/categories")
    suspend fun getCategories(
        @Header("Authorization") authorization: String,
    ): List<SmsCategory>

    @POST("api/categories")
    suspend fun createCategory(
        @Header("Authorization") authorization: String,
        @Body request: CreateCategoryRequest,
    ): SmsCategory

    @PATCH("api/categories/{id}")
    suspend fun updateCategory(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body request: UpdateCategoryRequest,
    ): SmsCategory

    /** DELETE with optional body: empty body for no-transaction categories;
     *  body with reassignToCategoryId or deleteTransactions=true when 409. */
    @HTTP(method = "DELETE", path = "api/categories/{id}", hasBody = true)
    suspend fun deleteCategory(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body request: DeleteCategoryRequest,
    ): DeleteCategoryResponse

    @GET("api/summary")
    suspend fun getSummary(
        @Header("Authorization") authorization: String,
        @Query("month") month: String,
        @Query("trendMonths") trendMonths: Int = 6,
    ): SummaryResponse

    @GET("api/settings/options")
    suspend fun getSettingsOptions(
        @Header("Authorization") authorization: String,
    ): SettingsOptionsResponse

    @GET("api/settings")
    suspend fun getSettings(
        @Header("Authorization") authorization: String,
    ): SharedSettingsResponse

    @PATCH("api/settings")
    suspend fun updateSettings(
        @Header("Authorization") authorization: String,
        @Body request: UpdateSharedSettingsRequest,
    ): SharedSettingsResponse

    @GET("api/transactions")
    suspend fun getTransactions(
        @Header("Authorization") authorization: String,
        @Query("limit") limit: Int? = null,
        @Query("cursor") cursor: String? = null,
        @Query("type") type: String? = null,
        @Query("accountId") accountId: String? = null,
        @Query("dateFrom") dateFrom: String? = null,
        @Query("dateTo") dateTo: String? = null,
        @Query("search") search: String? = null,
    ): TransactionsResponse

    @POST("api/assistant/query")
    suspend fun queryAssistant(
        @Header("Authorization") authorization: String,
        @Body request: AssistantQueryRequest,
    ): AssistantQueryResponse

    @GET("api/groups")
    suspend fun getGroups(
        @Header("Authorization") authorization: String,
    ): GroupsResponse

    @POST("api/groups")
    suspend fun createGroup(
        @Header("Authorization") authorization: String,
        @Body request: CreateGroupRequest,
    ): GroupSummary

    @GET("api/groups/{id}")
    suspend fun getGroupDetail(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
    ): GroupDetailResponse

    @PATCH("api/groups/{id}")
    suspend fun updateGroup(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body request: UpdateGroupRequest,
    ): GroupSummary

    @POST("api/groups/{id}/invites")
    suspend fun createGroupInvite(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body request: CreateGroupInviteRequest,
    ): GroupInvite

    @GET("api/group-invites/{token}")
    suspend fun getGroupInvite(
        @Path("token") token: String,
    ): GroupInvitePreview

    @POST("api/group-invites/{token}")
    suspend fun acceptGroupInvite(
        @Header("Authorization") authorization: String,
        @Path("token") token: String,
    ): AcceptGroupInviteResponse

    @Multipart
    @POST("api/attachments/upload")
    suspend fun uploadAttachment(
        @Header("Authorization") authorization: String,
        @Part file: MultipartBody.Part,
        @Part("transactionId") transactionId: RequestBody,
    ): TransactionAttachment

    @GET("api/counterparty-rules")
    suspend fun getCounterpartyRules(
        @Header("Authorization") authorization: String,
    ): CounterpartyRulesResponse

    @POST("api/counterparty-rules")
    suspend fun createCounterpartyRule(
        @Header("Authorization") authorization: String,
        @Body request: UpsertCounterpartyRuleRequest,
    ): CounterpartyRuleUpsertResponse

    @PATCH("api/counterparty-rules/{id}")
    suspend fun updateCounterpartyRule(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
        @Body request: UpsertCounterpartyRuleRequest,
    ): CounterpartyRuleUpsertResponse

    @DELETE("api/counterparty-rules/{id}")
    suspend fun deleteCounterpartyRule(
        @Header("Authorization") authorization: String,
        @Path("id") id: String,
    ): DeleteCounterpartyRuleResponse

    @GET("api/counterparty-suggestions")
    suspend fun getCounterpartySuggestions(
        @Header("Authorization") authorization: String,
    ): CounterpartySuggestionsResponse

    @GET("api/counterparty-messages")
    suspend fun getCounterpartyMessages(
        @Header("Authorization") authorization: String,
        @Query("counterpartyKey") counterpartyKey: String,
        @Query("transactionType") transactionType: String,
    ): CounterpartyMessagesResponse
}

data class DeleteUserAccountResponse(
    val ok: Boolean,
)

/**
 * Retries server errors and network failures, but only for requests that are safe to send twice:
 * everything except POST, plus POSTs that carry an [IDEMPOTENCY_KEY_HEADER]. A POST without a
 * key may already have been applied when its response was lost, so resending it could duplicate
 * data (for example a transaction).
 */
private class RetryInterceptor(private val maxAttempts: Int = 3) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val retryable = request.method != "POST" || request.header(IDEMPOTENCY_KEY_HEADER) != null
        if (!retryable) return chain.proceed(request)

        var attempt = 0
        var lastResponse: Response? = null
        while (attempt < maxAttempts) {
            if (attempt > 0) {
                lastResponse?.close()
                lastResponse = null
                Thread.sleep(1000L shl (attempt - 1)) // 1s, 2s
            }
            try {
                val response = chain.proceed(request)
                if (response.code < 500) return response
                // The database is down: retrying in a couple of seconds won't help and adds load.
                if (response.code == 503 && response.peekBody(4096).string().contains("DB_UNAVAILABLE")) {
                    return response
                }
                lastResponse = response
            } catch (e: IOException) {
                if (attempt == maxAttempts - 1) throw e
            }
            attempt++
        }
        return lastResponse!!
    }
}

object ApiClient {
    const val BASE_URL = "https://bajeti-v2.vercel.app/"
    private const val PREFS_NAME = "bajeti_settings"
    private const val SELECTED_GROUP_ID_KEY = "selected_group_id"

    @Volatile
    private var appContext: Context? = null
    private val _selectedGroupIdFlow = MutableStateFlow<String?>(null)
    val selectedGroupIdFlow: StateFlow<String?> = _selectedGroupIdFlow.asStateFlow()

    fun initialize(context: Context) {
        appContext = context.applicationContext
        _selectedGroupIdFlow.value = selectedGroupId()
    }

    fun selectedGroupId(): String? =
        appContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(SELECTED_GROUP_ID_KEY, null)
            ?.takeIf { it.isNotBlank() }

    fun setSelectedGroupId(groupId: String?) {
        val normalized = groupId?.takeIf { it.isNotBlank() }
        appContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.apply {
                if (normalized == null) remove(SELECTED_GROUP_ID_KEY) else putString(SELECTED_GROUP_ID_KEY, normalized)
            }
            ?.apply()
        _selectedGroupIdFlow.value = normalized
    }

    suspend fun refreshSharedSettings(authorization: String): SharedSettingsResponse {
        val settings = summaryApi.getSettings(authorization)
        appContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString("currency", settings.currency)
            ?.putString("date_format", settings.dateFormat)
            ?.putString("first_day_of_week", settings.firstDayOfWeek)
            ?.putString("sms_transaction_date_source", settings.smsTransactionDateSource)
            ?.apply()
        return settings
    }

    private val retrofit by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val selectedGroupId = selectedGroupId()
                val request = if (selectedGroupId != null) {
                    chain.request().newBuilder()
                        .header("x-bajeti-group-id", selectedGroupId)
                        .build()
                } else {
                    chain.request()
                }
                chain.proceed(request)
            }
            .addInterceptor(RetryInterceptor())
            .addInterceptor(SentryOkHttpInterceptor())
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val summaryApi: SummaryApiService by lazy { retrofit.create(SummaryApiService::class.java) }
    val smsApi: SmsApiService by lazy { retrofit.create(SmsApiService::class.java) }
}

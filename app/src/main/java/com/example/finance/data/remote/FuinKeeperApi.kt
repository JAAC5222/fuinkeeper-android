package com.example.finance.data.remote

import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// ── Auth / Group DTOs ─────────────────────────────────────────────────

data class LoginResponse(
    val access_token: String,
    val refresh_token: String? = null,
    val token_type: String
)

data class UserPublicDto(
    val id: String,
    val name: String,
    val email: String
)

data class GroupPublicDto(
    val id: String,
    val name: String
)

data class GroupCreateDto(
    val name: String
)

data class MemberPublicDto(
    val user: UserPublicDto,
    val role: String
)

data class InvitePayloadDto(
    val name: String,
    val email: String
)

data class BalanceEntryDto(
    val from_user: UserPublicDto,
    val to_user: UserPublicDto,
    val amount: Double
)

data class BalancePublicDto(
    val group_id: String,
    val balances: List<BalanceEntryDto>
)

data class SplitPublicDto(
    val id: String,
    val user: UserPublicDto,
    val percentage_snapshot: Double,
    val amount_owed: Double,
    val is_settled: Boolean
)

data class ExpensePublicDto(
    val id: String,
    val description: String,
    val total_amount: Double,
    val category: String?,
    val period: String,
    val is_shared: Boolean,
    val paid_by_user: UserPublicDto,
    val splits: List<SplitPublicDto>,
    // El backend desplegado no incluye created_at en ExpensePublic.
    val created_at: String? = null
)

data class ExpenseCreateDto(
    val description: String,
    val total_amount: Double,
    val category: String? = null,
    val paid_by_id: String,
    val period: String,
    val is_shared: Boolean = true
)

data class IncomeCreateDto(
    val amount: Double,
    val period: String
)

data class IncomePublicDto(
    val id: String,
    val user: UserPublicDto,
    val amount: Double,
    val period: String
)

data class UserPercentageDto(
    val user: UserPublicDto,
    val income: Double,
    val percentage: Double
)

data class PeriodPercentagesDto(
    val period: String,
    val total_income: Double,
    val breakdown: List<UserPercentageDto>
)

// ── Sync DTOs ─────────────────────────────────────────────────────────

data class CategoryDto(
    val id: String,
    val name: String,
    val type: String,
    val color_hex: String,
    val icon_name: String,
    val budget_limit: Double,
    val is_default: Boolean,
    val is_deleted: Boolean,
    val updated_at: String,
    val created_at: String
)

data class CategoryCreateDto(
    val name: String,
    val type: String,
    val color_hex: String = "#2196F3",
    val icon_name: String = "category",
    val budget_limit: Double = 0.0,
    val is_default: Boolean = false
)

data class CategoryUpdateDto(
    val name: String? = null,
    val type: String? = null,
    val color_hex: String? = null,
    val icon_name: String? = null,
    val budget_limit: Double? = null,
    val is_default: Boolean? = null
)

data class WalletDto(
    val id: String,
    val name: String,
    val type: String,
    val balance: Double,
    val currency: String,
    val color_hex: String,
    val icon_name: String,
    val is_deleted: Boolean,
    val updated_at: String,
    val created_at: String
)

data class WalletCreateDto(
    val name: String,
    val type: String = "CASH",
    val balance: Double = 0.0,
    val currency: String = "USD",
    val color_hex: String = "#4CAF50",
    val icon_name: String = "account_balance_wallet"
)

data class WalletUpdateDto(
    val name: String? = null,
    val type: String? = null,
    val balance: Double? = null,
    val currency: String? = null,
    val color_hex: String? = null,
    val icon_name: String? = null
)

data class TransactionDto(
    val id: String,
    val wallet_id: String,
    val category_id: String?,
    val to_wallet_id: String?,
    val amount: Double,
    val type: String,
    val note: String,
    val date: String,
    val is_deleted: Boolean,
    val updated_at: String,
    val created_at: String
)

data class TransactionCreateDto(
    val wallet_id: String,
    val category_id: String? = null,
    val to_wallet_id: String? = null,
    val amount: Double,
    val type: String,
    val note: String = "",
    val date: String
)

data class TransactionUpdateDto(
    val wallet_id: String? = null,
    val category_id: String? = null,
    val to_wallet_id: String? = null,
    val amount: Double? = null,
    val type: String? = null,
    val note: String? = null,
    val date: String? = null
)

data class BudgetDto(
    val id: String,
    val category_id: String,
    val month: Int,
    val year: Int,
    val limit_amount: Double,
    val is_deleted: Boolean,
    val updated_at: String,
    val created_at: String
)

data class BudgetCreateDto(
    val category_id: String,
    val month: Int,
    val year: Int,
    val limit_amount: Double
)

data class BudgetUpdateDto(
    val category_id: String? = null,
    val month: Int? = null,
    val year: Int? = null,
    val limit_amount: Double? = null
)

data class SettlementCreateDto(
    val from_user_id: String,
    val to_user_id: String,
    val amount: Double,
    val note: String? = null
)

data class SettlementPublicDto(
    val id: String,
    val from_user: UserPublicDto,
    val to_user: UserPublicDto,
    val amount: Double,
    val note: String?,
    val created_at: String
)

data class GoogleLoginDto(
    val id_token: String
)

data class RefreshTokenDto(
    val refresh_token: String
)

// ── API Interface ─────────────────────────────────────────────────────

interface FuinKeeperApi {

    // Auth
    @POST("auth/google")
    suspend fun googleLogin(@Body body: GoogleLoginDto): LoginResponse

    // Blocking on purpose: called from OkHttp's Authenticator
    @POST("auth/refresh")
    fun refresh(@Body body: RefreshTokenDto): Call<LoginResponse>

    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshTokenDto): Response<Unit>

    @GET("auth/me")
    suspend fun me(): UserPublicDto

    // Groups
    @GET("groups")
    suspend fun listGroups(): List<GroupPublicDto>

    @POST("groups")
    suspend fun createGroup(@Body body: GroupCreateDto): GroupPublicDto

    @GET("groups/{groupId}/members")
    suspend fun listMembers(@Path("groupId") groupId: String): List<MemberPublicDto>

    @POST("groups/{groupId}/invite")
    suspend fun inviteMember(
        @Path("groupId") groupId: String,
        @Body body: InvitePayloadDto
    )

    // Shared incomes / expenses / settlements
    @GET("groups/{groupId}/settlements/balance")
    suspend fun getBalance(@Path("groupId") groupId: String): BalancePublicDto

    @GET("groups/{groupId}/expenses")
    suspend fun listExpenses(
        @Path("groupId") groupId: String,
        @Query("period") period: String? = null
    ): List<ExpensePublicDto>

    @POST("groups/{groupId}/expenses")
    suspend fun createExpense(
        @Path("groupId") groupId: String,
        @Body body: ExpenseCreateDto
    ): ExpensePublicDto

    @DELETE("groups/{groupId}/expenses/{expenseId}")
    suspend fun deleteExpense(
        @Path("groupId") groupId: String,
        @Path("expenseId") expenseId: String
    )

    @GET("groups/{groupId}/incomes")
    suspend fun listIncomes(
        @Path("groupId") groupId: String,
        @Query("period") period: String? = null
    ): List<IncomePublicDto>

    @POST("groups/{groupId}/incomes")
    suspend fun registerIncome(
        @Path("groupId") groupId: String,
        @Body body: IncomeCreateDto
    ): IncomePublicDto

    @PUT("groups/{groupId}/incomes/{incomeId}")
    suspend fun updateIncome(
        @Path("groupId") groupId: String,
        @Path("incomeId") incomeId: String,
        @Body body: IncomeCreateDto
    ): IncomePublicDto

    @GET("groups/{groupId}/incomes/percentages")
    suspend fun getIncomePercentages(
        @Path("groupId") groupId: String,
        @Query("period") period: String
    ): PeriodPercentagesDto

    @GET("groups/{groupId}/settlements")
    suspend fun listSettlements(@Path("groupId") groupId: String): List<SettlementPublicDto>

    @POST("groups/{groupId}/settlements")
    suspend fun createSettlement(
        @Path("groupId") groupId: String,
        @Body body: SettlementCreateDto
    ): SettlementPublicDto

    // ── Categories ────────────────────────────────────────────────────

    @GET("me/categories")
    suspend fun listCategories(
        @Query("include_deleted") includeDeleted: Boolean = false
    ): List<CategoryDto>

    @POST("me/categories")
    suspend fun createCategory(
        @Body body: CategoryCreateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): CategoryDto

    @PUT("me/categories/{id}")
    suspend fun updateCategory(
        @Path("id") id: String,
        @Body body: CategoryUpdateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): CategoryDto

    @DELETE("me/categories/{id}")
    suspend fun deleteCategory(
        @Path("id") id: String,
        @Header("X-Device-Id") deviceId: String? = null
    )

    // ── Wallets ───────────────────────────────────────────────────────

    @GET("me/wallets")
    suspend fun listWallets(
        @Query("include_deleted") includeDeleted: Boolean = false
    ): List<WalletDto>

    @POST("me/wallets")
    suspend fun createWallet(
        @Body body: WalletCreateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): WalletDto

    @PUT("me/wallets/{id}")
    suspend fun updateWallet(
        @Path("id") id: String,
        @Body body: WalletUpdateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): WalletDto

    @DELETE("me/wallets/{id}")
    suspend fun deleteWallet(
        @Path("id") id: String,
        @Header("X-Device-Id") deviceId: String? = null
    )

    // ── Transactions ──────────────────────────────────────────────────

    @GET("me/transactions")
    suspend fun listTransactions(
        @Query("include_deleted") includeDeleted: Boolean = false,
        @Query("since") since: String? = null
    ): List<TransactionDto>

    @POST("me/transactions")
    suspend fun createTransaction(
        @Body body: TransactionCreateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): TransactionDto

    @PUT("me/transactions/{id}")
    suspend fun updateTransaction(
        @Path("id") id: String,
        @Body body: TransactionUpdateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): TransactionDto

    @DELETE("me/transactions/{id}")
    suspend fun deleteTransaction(
        @Path("id") id: String,
        @Header("X-Device-Id") deviceId: String? = null
    )

    // ── Budgets ───────────────────────────────────────────────────────

    @GET("me/budgets")
    suspend fun listBudgets(
        @Query("include_deleted") includeDeleted: Boolean = false
    ): List<BudgetDto>

    @POST("me/budgets")
    suspend fun createBudget(
        @Body body: BudgetCreateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): BudgetDto

    @PUT("me/budgets/{id}")
    suspend fun updateBudget(
        @Path("id") id: String,
        @Body body: BudgetUpdateDto,
        @Header("X-Device-Id") deviceId: String? = null
    ): BudgetDto

    @DELETE("me/budgets/{id}")
    suspend fun deleteBudget(
        @Path("id") id: String,
        @Header("X-Device-Id") deviceId: String? = null
    )
}

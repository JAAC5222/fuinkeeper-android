package com.example.finance.data.sync

import android.util.Log
import com.example.finance.data.local.dao.BudgetDao
import com.example.finance.data.local.dao.CategoryDao
import com.example.finance.data.local.dao.TransactionDao
import com.example.finance.data.local.dao.WalletDao
import com.example.finance.data.local.entity.BudgetEntity
import com.example.finance.data.local.entity.CategoryEntity
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.SyncStatus
import com.example.finance.data.local.entity.TransactionEntity
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.data.local.entity.WalletEntity
import com.example.finance.data.local.entity.WalletType
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.remote.BudgetCreateDto
import com.example.finance.data.remote.BudgetUpdateDto
import com.example.finance.data.remote.CategoryCreateDto
import com.example.finance.data.remote.CategoryUpdateDto
import com.example.finance.data.remote.ExpenseCreateDto
import com.example.finance.data.remote.ExpensePublicDto
import com.example.finance.data.remote.FuinKeeperApi
import com.example.finance.data.remote.TransactionCreateDto
import com.example.finance.data.remote.TransactionUpdateDto
import com.example.finance.data.remote.WalletCreateDto
import com.example.finance.data.remote.WalletUpdateDto
import com.example.finance.domain.model.ExpenseMode
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

data class SyncResult(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val errors: List<String> = emptyList()
) {
    val hasErrors get() = errors.isNotEmpty()
}

@Singleton
class SyncManager @Inject constructor(
    private val api: FuinKeeperApi,
    private val categoryDao: CategoryDao,
    private val walletDao: WalletDao,
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val appPreferences: AppPreferences
) {
    companion object {
        private const val TAG = "SyncManager"
        private const val LEGACY_CRUD_SYNC_ENABLED = true
    }

    // Dos sincronizaciones simultáneas duplicarían los POST.
    private val syncMutex = Mutex()

    /**
     * Full bidirectional sync: push local pending changes, then pull remote state.
     * Returns a [SyncResult] with counts and any per-item errors.
     */
    suspend fun sync(): SyncResult = syncMutex.withLock { runSync() }

    private suspend fun runSync(): SyncResult {
        if (!supportsCrudApi()) {
            val result = syncSharedApi()
            appPreferences.setLastSyncAt(System.currentTimeMillis())
            Log.d(TAG, "Sync done (shared API): pulled=${result.pulled} errors=${result.errors.size}")
            result.errors.forEach { Log.w(TAG, it) }
            return result
        }

        val errors = mutableListOf<String>()
        var pushed = 0
        var pulled = 0

        pushed += pushCategories(errors)
        createPendingWallets(errors)
        // Antes que las transacciones personales, mientras siguen pendientes.
        val sharedPush = pushSharedExpenses(errors)
        pushed += sharedPush.pushed
        pushed += pushTransactions(errors, sharedPush.failedIds)
        // Después de las transacciones: el saldo local (absoluto) es el que prevalece.
        pushed += pushWallets(errors)
        pushed += pushBudgets(errors)

        pulled += pullCategories(errors)
        pulled += pullWallets(errors)
        pulled += pullTransactions(errors)
        pulled += pullBudgets(errors)

        appPreferences.setLastSyncAt(System.currentTimeMillis())
        Log.d(TAG, "Sync done: pushed=$pushed pulled=$pulled errors=${errors.size}")
        errors.forEach { Log.w(TAG, it) }

        return SyncResult(pushed, pulled, errors)
    }

    private suspend fun syncSharedApi(): SyncResult {
        val errors = mutableListOf<String>()
        var pushed = 0
        var pulled = 0

        val groupId = resolveGroupId()
        if (groupId == null) {
            errors.add("No shared group available yet")
            return SyncResult(pushed = 0, pulled = 0, errors = errors)
        }

        pushed += pushSharedExpenses(errors).pushed

        runCatching {
            api.listIncomes(groupId).size
        }.onSuccess {
            pulled += it
        }.onFailure {
            if (!isIgnorableSharedSyncError(it)) {
                errors.add("Incomes: ${it.message}")
            }
        }

        runCatching {
            api.listExpenses(groupId).size
        }.onSuccess {
            pulled += it
        }.onFailure {
            if (!isIgnorableSharedSyncError(it)) {
                errors.add("Expenses: ${it.message}")
            }
        }

        runCatching {
            api.listSettlements(groupId).size
        }.onSuccess {
            pulled += it
        }.onFailure {
            if (!isIgnorableSharedSyncError(it)) {
                errors.add("Settlements: ${it.message}")
            }
        }

        runCatching {
            api.getBalance(groupId).balances.size
        }.onSuccess {
            pulled += it
        }.onFailure {
            if (!isIgnorableSharedSyncError(it)) {
                errors.add("Balance: ${it.message}")
            }
        }

        return SyncResult(pushed = pushed, pulled = pulled, errors = errors)
    }

    /**
     * Grupo activo: el persistido si sigue existiendo en el backend;
     * si no, el primero disponible (y se re-persiste).
     */
    private suspend fun resolveGroupId(): String? {
        val persisted = appPreferences.selectedGroupId.first()
            ?.takeIf { it.isNotBlank() && it != "personal" }
        val groups = runCatching { api.listGroups() }.getOrNull()
            ?: return persisted

        val resolved = groups.firstOrNull { it.id == persisted }?.id
            ?: groups.firstOrNull()?.id
            ?: return null
        if (resolved != persisted) {
            appPreferences.setSelectedGroupId(resolved)
        }
        return resolved
    }

    private data class SharedPushResult(val pushed: Int, val failedIds: Set<Long>)

    /**
     * Refleja en /groups/{id}/expenses los gastos pendientes etiquetados como
     * compartidos ([MODE:...]): crea, reemplaza (la API no tiene PUT) o borra.
     * Los que fallan se devuelven para que sigan pendientes y se reintenten.
     */
    private suspend fun pushSharedExpenses(errors: MutableList<String>): SharedPushResult {
        val pending = transactionDao.getPending().filter {
            it.sharedRemoteId != null || (it.syncStatus == SyncStatus.PENDING && it.isSharedExpense())
        }
        if (pending.isEmpty()) return SharedPushResult(0, emptySet())

        val groupId = resolveGroupId()
        val userId = appPreferences.userId.first()
            ?: runCatching { api.me().id }.getOrNull()
        if (groupId == null || userId == null) {
            errors.add("Shared expenses: no shared group or user available yet")
            return SharedPushResult(0, pending.map { it.id }.toSet())
        }

        var count = 0
        val failed = mutableSetOf<Long>()
        for (entity in pending) {
            try {
                val request = if (entity.syncStatus == SyncStatus.PENDING && entity.isSharedExpense()) {
                    entity.toExpenseDto(userId)
                } else {
                    null // Borrado, o dejó de ser compartido.
                }

                val remoteId = entity.sharedRemoteId
                if (remoteId != null) {
                    val unchanged = request != null &&
                        api.listExpenses(groupId).any { it.id == remoteId && it.matches(request) }
                    if (unchanged) continue
                    deleteSharedExpense(groupId, remoteId)
                    saveSharedRemoteId(entity, null)
                    count++
                }

                if (request != null) {
                    val remote = api.createExpense(groupId, request)
                    saveSharedRemoteId(entity, remote.id)
                    count++
                }
            } catch (e: Exception) {
                failed.add(entity.id)
                errors.add("Shared expense ${entity.id}: ${e.message}")
                Log.w(TAG, "Failed to push shared expense ${entity.id}", e)
            }
        }
        return SharedPushResult(count, failed)
    }

    // Las subidas tardan: antes de guardar se relee la fila para no pisar cambios del usuario.
    // Si ya no existe, se borró mientras se subía: se guarda como DELETED para borrarla en el backend.

    private suspend fun saveSharedRemoteId(snapshot: TransactionEntity, sharedRemoteId: String?) {
        val current = transactionDao.getTransactionById(snapshot.id)
            ?: snapshot.copy(syncStatus = SyncStatus.DELETED)
        transactionDao.insertTransaction(current.copy(sharedRemoteId = sharedRemoteId))
    }

    private suspend fun saveUploadedTransaction(snapshot: TransactionEntity, remoteId: String, status: SyncStatus) {
        val current = transactionDao.getTransactionById(snapshot.id)
        transactionDao.insertTransaction(
            when (current) {
                null -> snapshot.copy(remoteId = remoteId, syncStatus = SyncStatus.DELETED)
                snapshot -> snapshot.copy(remoteId = remoteId, syncStatus = status)
                else -> current.copy(remoteId = remoteId)
            }
        )
    }

    private suspend fun saveUploadedCategory(snapshot: CategoryEntity, remoteId: String) {
        val current = categoryDao.getCategoryById(snapshot.id)
        categoryDao.upsertCategory(
            when (current) {
                null -> snapshot.copy(remoteId = remoteId, syncStatus = SyncStatus.DELETED)
                snapshot -> snapshot.copy(remoteId = remoteId, syncStatus = SyncStatus.SYNCED)
                else -> current.copy(remoteId = remoteId)
            }
        )
    }

    /** La billetera queda con el estado que tenga: [pushWallets] la marca SYNCED al subir su saldo. */
    private suspend fun saveWalletRemoteId(snapshot: WalletEntity, remoteId: String) {
        val current = walletDao.getWalletById(snapshot.id)
            ?: snapshot.copy(syncStatus = SyncStatus.DELETED)
        walletDao.upsertWallet(current.copy(remoteId = remoteId))
    }

    private suspend fun saveUploadedBudget(snapshot: BudgetEntity, remoteId: String) {
        val current = budgetDao.getBudgetById(snapshot.id) ?: return
        budgetDao.upsertBudget(
            if (current == snapshot) snapshot.copy(remoteId = remoteId, syncStatus = SyncStatus.SYNCED)
            else current.copy(remoteId = remoteId)
        )
    }

    private fun TransactionEntity.isSharedExpense(): Boolean =
        type == TransactionType.EXPENSE && ExpenseMode.parseFromStoredNote(note).first != ExpenseMode.PERSONAL

    private fun TransactionEntity.toExpenseDto(userId: String): ExpenseCreateDto {
        val (mode, cleanNote) = ExpenseMode.parseFromStoredNote(note)
        val tag = mode.toApiCategory()
        return ExpenseCreateDto(
            description = cleanNote.ifBlank { tag },
            total_amount = amount,
            category = tag,
            paid_by_id = userId,
            period = millisToPeriod(date),
            is_shared = true
        )
    }

    private fun ExpensePublicDto.matches(request: ExpenseCreateDto): Boolean =
        description == request.description && total_amount == request.total_amount &&
            category == request.category && period == request.period

    private suspend fun deleteSharedExpense(groupId: String, expenseId: String) {
        try {
            api.deleteExpense(groupId, expenseId)
        } catch (e: HttpException) {
            if (e.code() != 404) throw e // 404: ya no existe en el backend.
        }
    }

    private fun ExpenseMode.toApiCategory(): String = when (this) {
        ExpenseMode.PERCENTAGES -> "percentages"
        ExpenseMode.FIFTY_FIFTY -> "50_50"
        ExpenseMode.ZERO_PERCENT -> "0_percent"
        ExpenseMode.PERSONAL -> ""
    }

    private fun millisToPeriod(millis: Long): String =
        YearMonth.from(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())).toString()

    private suspend fun supportsCrudApi(): Boolean {
        return LEGACY_CRUD_SYNC_ENABLED
    }

    /**
     * Check whether the remote account already has categories or wallets.
     */
    suspend fun hasRemoteData(): Boolean {
        if (!supportsCrudApi()) {
            return try {
                val groupId = resolveGroupId() ?: return false
                val incomes = api.listIncomes(groupId).isNotEmpty()
                val expenses = api.listExpenses(groupId).isNotEmpty()
                val settlements = api.listSettlements(groupId).isNotEmpty()
                incomes || expenses || settlements
            } catch (e: Exception) {
                if (!isIgnorableSharedSyncError(e)) {
                    Log.w(TAG, "Failed to check remote shared data", e)
                }
                false
            }
        }

        return try {
            val categories = api.listCategories(includeDeleted = false)
            val wallets = api.listWallets(includeDeleted = false)
            categories.isNotEmpty() || wallets.isNotEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check remote data", e)
            false
        }
    }

    // ── Push: local PENDING → remote ──────────────────────────────────

    private suspend fun pushCategories(errors: MutableList<String>): Int {
        var count = 0
        val pending = categoryDao.getPending()
        Log.d(TAG, "pushCategories: ${pending.size} pending")
        for (entity in pending) {
            try {
                when (entity.syncStatus) {
                    SyncStatus.PENDING -> {
                        if (entity.remoteId == null) {
                            val remote = api.createCategory(
                                CategoryCreateDto(
                                    name = entity.name,
                                    type = entity.type.name,
                                    color_hex = entity.colorHex,
                                    icon_name = entity.iconName,
                                    budget_limit = entity.budgetLimit,
                                    is_default = entity.isDefault
                                )
                            )
                            saveUploadedCategory(entity, remote.id)
                        } else {
                            api.updateCategory(
                                entity.remoteId,
                                CategoryUpdateDto(
                                    name = entity.name,
                                    type = entity.type.name,
                                    color_hex = entity.colorHex,
                                    icon_name = entity.iconName,
                                    budget_limit = entity.budgetLimit,
                                    is_default = entity.isDefault
                                )
                            )
                            saveUploadedCategory(entity, entity.remoteId)
                        }
                        count++
                    }
                    SyncStatus.DELETED -> {
                        entity.remoteId?.let { api.deleteCategory(it) }
                        categoryDao.deleteCategory(entity)
                        count++
                    }
                    SyncStatus.SYNCED -> {}
                }
            } catch (e: Exception) {
                errors.add("Category '${entity.name}': ${e.message}")
                Log.w(TAG, "Failed to push category ${entity.id} (${entity.name})", e)
            }
        }
        return count
    }

    /**
     * Crea en el backend las billeteras nuevas para que sus transacciones tengan id remoto.
     * Quedan PENDING para que [pushWallets] vuelva a subir el saldo al final.
     */
    private suspend fun createPendingWallets(errors: MutableList<String>) {
        for (entity in walletDao.getPending()) {
            if (entity.syncStatus != SyncStatus.PENDING || entity.remoteId != null) continue
            try {
                val remote = api.createWallet(entity.toCreateDto())
                saveWalletRemoteId(entity, remote.id)
            } catch (e: Exception) {
                errors.add("Wallet '${entity.name}': ${e.message}")
                Log.w(TAG, "Failed to create wallet ${entity.id} (${entity.name})", e)
            }
        }
    }

    private fun WalletEntity.toCreateDto() = WalletCreateDto(
        name = name,
        type = type.name,
        balance = balance,
        currency = currency,
        color_hex = colorHex,
        icon_name = iconName
    )

    private suspend fun pushWallets(errors: MutableList<String>): Int {
        var count = 0
        val pending = walletDao.getPending()
        Log.d(TAG, "pushWallets: ${pending.size} pending")
        for (entity in pending) {
            try {
                when (entity.syncStatus) {
                    SyncStatus.PENDING -> {
                        if (entity.remoteId == null) {
                            val remote = api.createWallet(entity.toCreateDto())
                            saveWalletRemoteId(entity, remote.id)
                            // Solo queda SYNCED si no cambió nada mientras se creaba.
                            if (walletDao.getWalletById(entity.id) == entity.copy(remoteId = remote.id)) {
                                walletDao.markSynced(entity.id, entity.balance)
                            }
                        } else {
                            api.updateWallet(
                                entity.remoteId,
                                WalletUpdateDto(
                                    name = entity.name,
                                    type = entity.type.name,
                                    balance = entity.balance,
                                    currency = entity.currency,
                                    color_hex = entity.colorHex,
                                    icon_name = entity.iconName
                                )
                            )
                            if (walletDao.getWalletById(entity.id) == entity) {
                                walletDao.markSynced(entity.id, entity.balance)
                            }
                        }
                        count++
                    }
                    SyncStatus.DELETED -> {
                        entity.remoteId?.let { api.deleteWallet(it) }
                        walletDao.deleteWallet(entity)
                        count++
                    }
                    SyncStatus.SYNCED -> {}
                }
            } catch (e: Exception) {
                errors.add("Wallet '${entity.name}': ${e.message}")
                Log.w(TAG, "Failed to push wallet ${entity.id} (${entity.name})", e)
            }
        }
        return count
    }

    private suspend fun pushTransactions(errors: MutableList<String>, sharedFailedIds: Set<Long>): Int {
        var count = 0
        val pending = transactionDao.getPending()
        Log.d(TAG, "pushTransactions: ${pending.size} pending")
        for (entity in pending) {
            try {
                when (entity.syncStatus) {
                    SyncStatus.PENDING -> {
                        // Si falló su gasto compartido, sigue pendiente para reintentarlo.
                        val statusAfterPush =
                            if (entity.id in sharedFailedIds) SyncStatus.PENDING else SyncStatus.SYNCED
                        val walletRemoteId = walletDao.getWalletById(entity.walletId)?.remoteId ?: continue
                        val categoryRemoteId = entity.categoryId?.let { categoryDao.getCategoryById(it)?.remoteId }
                        val toWalletRemoteId = entity.toWalletId?.let { walletDao.getWalletById(it)?.remoteId }
                        // Una transferencia espera a que su billetera destino exista en el backend.
                        if (entity.toWalletId != null && toWalletRemoteId == null) continue

                        if (entity.remoteId == null) {
                            val remote = api.createTransaction(
                                TransactionCreateDto(
                                    wallet_id = walletRemoteId,
                                    category_id = categoryRemoteId,
                                    to_wallet_id = toWalletRemoteId,
                                    amount = entity.amount,
                                    type = entity.type.name,
                                    note = entity.note,
                                    date = millisToIso(entity.date)
                                )
                            )
                            saveUploadedTransaction(entity, remote.id, statusAfterPush)
                        } else {
                            api.updateTransaction(
                                entity.remoteId,
                                TransactionUpdateDto(
                                    wallet_id = walletRemoteId,
                                    category_id = categoryRemoteId,
                                    to_wallet_id = toWalletRemoteId,
                                    amount = entity.amount,
                                    type = entity.type.name,
                                    note = entity.note,
                                    date = millisToIso(entity.date)
                                )
                            )
                            saveUploadedTransaction(entity, entity.remoteId, statusAfterPush)
                        }
                        markWalletsPending(entity)
                        count++
                    }
                    SyncStatus.DELETED -> {
                        // No perder la fila mientras su gasto compartido siga sin borrarse.
                        if (entity.id in sharedFailedIds) continue
                        entity.remoteId?.let { remoteId ->
                            try {
                                api.deleteTransaction(remoteId)
                            } catch (e: HttpException) {
                                if (e.code() != 404) throw e // 404: ya no existe en el backend.
                            }
                        }
                        transactionDao.deleteTransaction(entity)
                        markWalletsPending(entity)
                        count++
                    }
                    SyncStatus.SYNCED -> {}
                }
            } catch (e: Exception) {
                errors.add("Transaction ${entity.id}: ${e.message}")
                Log.w(TAG, "Failed to push transaction ${entity.id}", e)
            }
        }
        return count
    }

    private suspend fun markWalletsPending(transaction: TransactionEntity) {
        walletDao.markPending(transaction.walletId)
        transaction.toWalletId?.let { walletDao.markPending(it) }
    }

    private suspend fun pushBudgets(errors: MutableList<String>): Int {
        var count = 0
        val pending = budgetDao.getPending()
        Log.d(TAG, "pushBudgets: ${pending.size} pending")
        for (entity in pending) {
            try {
                when (entity.syncStatus) {
                    SyncStatus.PENDING -> {
                        val categoryRemoteId = categoryDao.getCategoryById(entity.categoryId)?.remoteId ?: continue

                        if (entity.remoteId == null) {
                            val remote = api.createBudget(
                                BudgetCreateDto(
                                    category_id = categoryRemoteId,
                                    month = entity.month,
                                    year = entity.year,
                                    limit_amount = entity.limitAmount
                                )
                            )
                            saveUploadedBudget(entity, remote.id)
                        } else {
                            api.updateBudget(
                                entity.remoteId,
                                BudgetUpdateDto(
                                    category_id = categoryRemoteId,
                                    month = entity.month,
                                    year = entity.year,
                                    limit_amount = entity.limitAmount
                                )
                            )
                            saveUploadedBudget(entity, entity.remoteId)
                        }
                        count++
                    }
                    SyncStatus.DELETED -> {
                        entity.remoteId?.let { api.deleteBudget(it) }
                        budgetDao.deleteBudget(entity)
                        count++
                    }
                    SyncStatus.SYNCED -> {}
                }
            } catch (e: Exception) {
                errors.add("Budget ${entity.id}: ${e.message}")
                Log.w(TAG, "Failed to push budget ${entity.id}", e)
            }
        }
        return count
    }

    // ── Pull: remote → local (last-write-wins) ───────────────────────

    private suspend fun pullCategories(errors: MutableList<String>): Int {
        return try {
            val remoteList = api.listCategories(includeDeleted = true)
            for (dto in remoteList) {
                val existing = categoryDao.getByRemoteId(dto.id)
                if (dto.is_deleted) {
                    existing?.let { categoryDao.deleteCategory(it) }
                    continue
                }
                if (existing != null && existing.syncStatus != SyncStatus.SYNCED) continue
                val entity = existing?.copy(
                    name = dto.name, type = CategoryType.valueOf(dto.type),
                    colorHex = dto.color_hex, iconName = dto.icon_name,
                    budgetLimit = dto.budget_limit, isDefault = dto.is_default,
                    updatedAt = isoToMillis(dto.updated_at), syncStatus = SyncStatus.SYNCED
                ) ?: CategoryEntity(
                    remoteId = dto.id, name = dto.name, type = CategoryType.valueOf(dto.type),
                    colorHex = dto.color_hex, iconName = dto.icon_name,
                    budgetLimit = dto.budget_limit, isDefault = dto.is_default,
                    updatedAt = isoToMillis(dto.updated_at), syncStatus = SyncStatus.SYNCED
                )
                categoryDao.upsertCategory(entity)
            }
            remoteList.size
        } catch (e: Exception) {
            errors.add("Pull categories: ${e.message}")
            Log.w(TAG, "Failed to pull categories", e)
            0
        }
    }

    private suspend fun pullWallets(errors: MutableList<String>): Int {
        return try {
            val remoteList = api.listWallets(includeDeleted = true)
            for (dto in remoteList) {
                val existing = walletDao.getByRemoteId(dto.id)
                if (dto.is_deleted) {
                    existing?.let { walletDao.deleteWallet(it) }
                    continue
                }
                // No pisar cambios locales (p. ej. saldo) que aún no se han subido.
                if (existing != null && existing.syncStatus != SyncStatus.SYNCED) continue
                val entity = existing?.copy(
                    name = dto.name, type = WalletType.valueOf(dto.type),
                    balance = dto.balance, currency = dto.currency,
                    colorHex = dto.color_hex, iconName = dto.icon_name,
                    updatedAt = isoToMillis(dto.updated_at), syncStatus = SyncStatus.SYNCED
                ) ?: WalletEntity(
                    remoteId = dto.id, name = dto.name, type = WalletType.valueOf(dto.type),
                    balance = dto.balance, currency = dto.currency,
                    colorHex = dto.color_hex, iconName = dto.icon_name,
                    updatedAt = isoToMillis(dto.updated_at), syncStatus = SyncStatus.SYNCED
                )
                walletDao.upsertWallet(entity)
            }
            remoteList.size
        } catch (e: Exception) {
            errors.add("Pull wallets: ${e.message}")
            Log.w(TAG, "Failed to pull wallets", e)
            0
        }
    }

    private suspend fun pullTransactions(errors: MutableList<String>): Int {
        return try {
            val remoteList = api.listTransactions(includeDeleted = true)
            for (dto in remoteList) {
                val existing = transactionDao.getByRemoteId(dto.id)
                if (dto.is_deleted) {
                    existing?.let { transactionDao.deleteTransaction(it) }
                    continue
                }
                // No revivir borrados ni pisar ediciones locales que aún no se han subido.
                if (existing != null && existing.syncStatus != SyncStatus.SYNCED) continue
                val localWalletId = walletDao.getByRemoteId(dto.wallet_id)?.id ?: continue
                val localCategoryId = dto.category_id?.let { categoryDao.getByRemoteId(it)?.id }
                val localToWalletId = dto.to_wallet_id?.let { walletDao.getByRemoteId(it)?.id }
                val entity = existing?.copy(
                    walletId = localWalletId, categoryId = localCategoryId,
                    toWalletId = localToWalletId, amount = dto.amount,
                    type = TransactionType.valueOf(dto.type), note = dto.note,
                    date = isoToMillis(dto.date), updatedAt = isoToMillis(dto.updated_at),
                    syncStatus = SyncStatus.SYNCED
                ) ?: TransactionEntity(
                    remoteId = dto.id, walletId = localWalletId,
                    categoryId = localCategoryId, toWalletId = localToWalletId,
                    amount = dto.amount, type = TransactionType.valueOf(dto.type),
                    note = dto.note, date = isoToMillis(dto.date),
                    updatedAt = isoToMillis(dto.updated_at), syncStatus = SyncStatus.SYNCED
                )
                transactionDao.insertTransaction(entity)
            }
            remoteList.size
        } catch (e: Exception) {
            errors.add("Pull transactions: ${e.message}")
            Log.w(TAG, "Failed to pull transactions", e)
            0
        }
    }

    private suspend fun pullBudgets(errors: MutableList<String>): Int {
        return try {
            val remoteList = api.listBudgets(includeDeleted = true)
            for (dto in remoteList) {
                val existing = budgetDao.getByRemoteId(dto.id)
                if (dto.is_deleted) {
                    existing?.let { budgetDao.deleteBudget(it) }
                    continue
                }
                if (existing != null && existing.syncStatus != SyncStatus.SYNCED) continue
                val localCategoryId = categoryDao.getByRemoteId(dto.category_id)?.id ?: continue
                val entity = existing?.copy(
                    categoryId = localCategoryId, month = dto.month, year = dto.year,
                    limitAmount = dto.limit_amount, updatedAt = isoToMillis(dto.updated_at),
                    syncStatus = SyncStatus.SYNCED
                ) ?: BudgetEntity(
                    remoteId = dto.id, categoryId = localCategoryId,
                    month = dto.month, year = dto.year, limitAmount = dto.limit_amount,
                    updatedAt = isoToMillis(dto.updated_at), syncStatus = SyncStatus.SYNCED
                )
                budgetDao.upsertBudget(entity)
            }
            remoteList.size
        } catch (e: Exception) {
            errors.add("Pull budgets: ${e.message}")
            Log.w(TAG, "Failed to pull budgets", e)
            0
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────

    private fun millisToIso(millis: Long): String =
        DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(millis))

    private fun isoToMillis(iso: String): Long =
        try {
            Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            try {
                java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli()
            } catch (_: Exception) {
                try {
                    // Sin zona horaria: se asume UTC, que es como la app envía las fechas.
                    java.time.LocalDateTime.parse(iso).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
                } catch (_: Exception) {
                    System.currentTimeMillis()
                }
            }
        }

    private fun isIgnorableSharedSyncError(error: Throwable): Boolean {
        val http = error as? HttpException ?: return false
        return http.code() == 404 || http.code() == 422
    }
}

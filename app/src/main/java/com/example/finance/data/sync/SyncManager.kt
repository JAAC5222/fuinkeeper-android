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
import com.example.finance.data.remote.TransactionDto
import com.example.finance.data.remote.TransactionUpdateDto
import com.example.finance.data.remote.WalletCreateDto
import com.example.finance.data.remote.WalletUpdateDto
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.SharedDescription
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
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

    /**
     * Id local de la transacción que originó un gasto compartido propio, o null si este
     * dispositivo no tiene ninguna. Si faltaba el enlace, lo guarda.
     */
    suspend fun linkTransaction(groupId: String, expenseId: String): Long? = syncMutex.withLock {
        val linked = transactionDao.getBySharedRemoteId(expenseId)
        if (linked != null) {
            check(linked.syncStatus != SyncStatus.DELETED) { "La transacción está pendiente de borrarse" }
            return@withLock linked.id
        }

        val userId = appPreferences.userId.first() ?: api.me().id
        val expenses = api.listExpenses(groupId)
        val expense = expenses.firstOrNull { it.id == expenseId && it.paid_by_user.id == userId }
            ?: return@withLock null
        val expenseIds = expenses.map { it.id }.toSet()
        val original = transactionDao.getAllTransactions().first().firstOrNull {
            it.syncStatus == SyncStatus.SYNCED && it.isSharedExpense() &&
                (it.sharedRemoteId == null || it.sharedRemoteId !in expenseIds) &&
                expense.reflects(it.note, it.date, it.amount)
        } ?: return@withLock null
        transactionDao.insertTransaction(original.copy(sharedRemoteId = expenseId))
        original.id
    }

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
        pushed += pushTransactions(errors, sharedPush)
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

    private data class SharedPushResult(
        val pushed: Int = 0,
        val failedIds: Set<Long> = emptySet(),
        /** Su versión anterior no debe sobrescribirse: hace falta para hallar su gasto compartido. */
        val heldIds: Set<Long> = emptySet()
    )

    /**
     * Refleja en /groups/{id}/expenses los gastos pendientes etiquetados como
     * compartidos ([MODE:...]): crea, reemplaza (la API no tiene PUT) o borra.
     * Los que fallan se devuelven para que sigan pendientes y se reintenten.
     *
     * El id del gasto compartido solo se guarda en el dispositivo que lo creó. Si falta
     * (reinstalación u otro equipo), se busca con la versión de la transacción que aún
     * tiene el backend; por eso esto corre antes que [pushTransactions].
     */
    private suspend fun pushSharedExpenses(errors: MutableList<String>): SharedPushResult {
        try {
            resolveCreateAttempts()
        } catch (e: Exception) {
            errors.add("Shared expenses: ${e.message}")
            Log.w(TAG, "Failed to check unconfirmed shared expenses", e)
            // Sin comprobarlos, crear de nuevo podría duplicarlos.
            val waiting = transactionDao.getPending()
            return SharedPushResult(
                failedIds = waiting.map { it.id }.toSet(),
                heldIds = waiting.filter { it.remoteId != null }.map { it.id }.toSet()
            )
        }

        val changed = transactionDao.getPending()
        val uploadedIds = changed.filter { it.remoteId != null }.map { it.id }.toSet()

        // Versión anterior de las transacciones que ya eran un gasto compartido.
        val previous: Map<Long, TransactionDto> = if (uploadedIds.isEmpty()) {
            emptyMap()
        } else {
            try {
                val remote = api.listTransactions().associateBy { it.id }
                changed.mapNotNull { entity ->
                    remote[entity.remoteId]
                        ?.takeIf { isSharedExpense(it.type, it.note) }
                        ?.let { entity.id to it }
                }.toMap()
            } catch (e: Exception) {
                errors.add("Shared expenses: ${e.message}")
                Log.w(TAG, "Failed to load previous shared transactions", e)
                return SharedPushResult(failedIds = uploadedIds, heldIds = uploadedIds)
            }
        }

        val pending = changed.filter {
            it.sharedRemoteId != null || it.id in previous ||
                (it.syncStatus == SyncStatus.PENDING && it.isSharedExpense())
        }
        if (pending.isEmpty()) return SharedPushResult()

        val groupId = resolveGroupId()
        val userId = appPreferences.userId.first()
            ?: runCatching { api.me().id }.getOrNull()
        if (groupId == null || userId == null) {
            errors.add("Shared expenses: no shared group or user available yet")
            val ids = pending.map { it.id }.toSet()
            return SharedPushResult(failedIds = ids, heldIds = ids intersect uploadedIds)
        }

        var count = 0
        val failed = mutableSetOf<Long>()
        val held = mutableSetOf<Long>()
        for (entity in pending) {
            val old = previous[entity.id]
            var resolved = false
            try {
                val keep = entity.syncStatus == SyncStatus.PENDING && entity.isSharedExpense()
                var remoteId = entity.sharedRemoteId
                var existing: ExpensePublicDto? = null

                if (remoteId != null || old != null) {
                    val expenses = api.listExpenses(groupId)
                    existing = expenses.firstOrNull { it.id == remoteId }
                    // Sin enlace, o apunta a un gasto que otro dispositivo ya reemplazó.
                    if (existing == null && old != null) {
                        existing = findExpenseOf(old, expenses, userId, entity.id)
                        existing?.let {
                            remoteId = it.id
                            saveSharedRemoteId(entity, it.id)
                        }
                    }
                }
                resolved = true

                // null: borrado, o dejó de ser compartido.
                var request = if (keep) entity.toExpenseDto(userId) else null

                val replacedId = remoteId
                if (replacedId != null) {
                    if (keep) {
                        val ref = existing?.let { SharedDescription.parse(it.description).ref }
                        if (existing != null && existing.matches(entity.toExpenseDto(userId, ref))) continue
                        // El reemplazo hereda la referencia para no perder los pagos ya hechos.
                        request = entity.toExpenseDto(userId, ref ?: replacedId)
                    }
                    deleteSharedExpense(groupId, replacedId)
                    // Si se va a recrear, el id viejo se conserva hasta lograrlo: es su referencia.
                    if (!keep) saveSharedRemoteId(entity, null)
                    count++
                }

                if (request != null) {
                    createSharedExpense(groupId, entity, request)
                    count++
                }
            } catch (e: Exception) {
                failed.add(entity.id)
                if (!resolved && entity.id in uploadedIds) held.add(entity.id)
                errors.add("Shared expense ${entity.id}: ${e.message}")
                Log.w(TAG, "Failed to push shared expense ${entity.id}", e)
            }
        }
        return SharedPushResult(count, failed, held)
    }

    private suspend fun createSharedExpense(groupId: String, entity: TransactionEntity, request: ExpenseCreateDto) {
        val previousIds = api.listExpenses(groupId).filter { it.matches(request) }.map { it.id }
        val attempt = SharedCreateAttempt(entity.id, groupId, request, previousIds).encode()
        appPreferences.addSharedCreateAttempt(attempt)
        val remote = try {
            api.createExpense(groupId, request)
        } catch (e: HttpException) {
            // Un 4xx asegura que no se creó; con otros errores no se sabe.
            if (e.code() in 400..499) appPreferences.removeSharedCreateAttempt(attempt)
            throw e
        }
        saveSharedRemoteId(entity, remote.id)
        appPreferences.removeSharedCreateAttempt(attempt)
    }

    /** Enlaza los gastos que se crearon sin que llegara la respuesta. */
    private suspend fun resolveCreateAttempts() {
        for (value in appPreferences.sharedCreateAttempts.first()) {
            val attempt = SharedCreateAttempt.decode(value)
            val created = api.listExpenses(attempt.groupId).firstOrNull {
                attempt.isResult(it) && transactionDao.getBySharedRemoteId(it.id) == null
            }
            if (created != null) {
                val entity = transactionDao.getTransactionById(attempt.localId)
                // La transacción se borró antes de confirmarse: su gasto sobra.
                if (entity == null) deleteSharedExpense(attempt.groupId, created.id)
                else saveSharedRemoteId(entity, created.id)
            }
            appPreferences.removeSharedCreateAttempt(value)
        }
    }

    /** El gasto compartido propio que corresponde a [old] y no pertenece a otra transacción. */
    private suspend fun findExpenseOf(
        old: TransactionDto,
        expenses: List<ExpensePublicDto>,
        userId: String,
        localId: Long
    ): ExpensePublicDto? {
        val date = isoToMillis(old.date)
        return expenses.firstOrNull { expense ->
            expense.paid_by_user.id == userId && expense.reflects(old.note, date, old.amount) &&
                transactionDao.getBySharedRemoteId(expense.id).let { it == null || it.id == localId }
        }
    }

    /** Si este gasto es el que corresponde a una transacción con estos datos. */
    private fun ExpensePublicDto.reflects(note: String, date: Long, amount: Double): Boolean {
        val (mode, cleanNote) = ExpenseMode.parseFromStoredNote(note)
        return is_shared &&
            category == mode.toApiCategory() &&
            period == millisToPeriod(date) &&
            abs(total_amount - amount) < 0.005 &&
            SharedDescription.parse(description).comment == SharedDescription.parse(cleanNote).comment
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

    private fun TransactionEntity.isSharedExpense(): Boolean = isSharedExpense(type.name, note)

    private fun isSharedExpense(type: String, note: String): Boolean =
        type == TransactionType.EXPENSE.name &&
            ExpenseMode.parseFromStoredNote(note).first != ExpenseMode.PERSONAL

    private suspend fun TransactionEntity.toExpenseDto(userId: String, ref: String? = null): ExpenseCreateDto {
        val (mode, cleanNote) = ExpenseMode.parseFromStoredNote(note)
        val tag = mode.toApiCategory()
        return ExpenseCreateDto(
            description = SharedDescription(
                comment = cleanNote,
                categoryName = categoryId?.let { categoryDao.getCategoryById(it)?.name },
                ref = ref
            ).encode().ifBlank { tag },
            total_amount = amount,
            category = tag,
            paid_by_id = userId,
            period = millisToPeriod(date),
            is_shared = true
        )
    }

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

    private suspend fun pushTransactions(errors: MutableList<String>, shared: SharedPushResult): Int {
        var count = 0
        val pending = transactionDao.getPending()
        Log.d(TAG, "pushTransactions: ${pending.size} pending")
        for (entity in pending) {
            if (entity.id in shared.heldIds) continue
            try {
                when (entity.syncStatus) {
                    SyncStatus.PENDING -> {
                        // Si falló su gasto compartido, sigue pendiente para reintentarlo.
                        val statusAfterPush =
                            if (entity.id in shared.failedIds) SyncStatus.PENDING else SyncStatus.SYNCED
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
                        if (entity.id in shared.failedIds) continue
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

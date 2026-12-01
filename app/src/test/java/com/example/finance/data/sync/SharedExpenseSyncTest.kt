package com.example.finance.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import com.example.finance.data.local.dao.BudgetDao
import com.example.finance.data.local.dao.CategoryDao
import com.example.finance.data.local.dao.TransactionDao
import com.example.finance.data.local.dao.WalletDao
import com.example.finance.data.local.entity.SyncStatus
import com.example.finance.data.local.entity.TransactionEntity
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.data.local.entity.WalletEntity
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.remote.ExpenseCreateDto
import com.example.finance.data.remote.ExpensePublicDto
import com.example.finance.data.remote.FuinKeeperApi
import com.example.finance.data.remote.GroupPublicDto
import com.example.finance.data.remote.TransactionDto
import com.example.finance.data.remote.TransactionUpdateDto
import com.example.finance.data.remote.UserPublicDto
import java.io.IOException
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Editar un gasto compartido lo reemplaza, aunque este dispositivo no tenga su id. */
class SharedExpenseSyncTest {

    private val me = UserPublicDto("me", "Yo", "yo@example.com")
    private val expenses = mutableListOf(expense("old", "Despensa", 100.0))
    private var serverTransaction = TransactionDto(
        "tx", "wallet", null, null, 100.0, "EXPENSE", "[MODE:PERCENTAGES] Despensa",
        "2026-11-15T12:00:00Z", false, "2026-11-15T12:00:00Z", "2026-11-15T12:00:00Z"
    )
    private var local = TransactionEntity(
        id = 1, remoteId = "tx", walletId = 1, amount = 150.0, type = TransactionType.EXPENSE,
        note = "[MODE:PERCENTAGES] Despensa", date = 1794744000000, // 2026-11-15
        syncStatus = SyncStatus.PENDING
    )
    private var failExpenseList = false
    private var created = 0
    private var loseCreateResponse = false
    private var rejectBeforeSaving = false
    private val prefs = MutableStateFlow(
        preferencesOf(
            AppPreferences.KEY_USER_ID to "me",
            AppPreferences.KEY_SELECTED_GROUP_ID to "group"
        )
    )

    @Test
    fun lostResponseDoesNotDuplicateANewExpense() {
        newTransaction()
        loseCreateResponse = true
        sync()
        loseCreateResponse = false
        sync()
        sync()
        assertEquals(listOf("new1"), expenses.map { it.id })
        assertEquals("new1", local.sharedRemoteId)
    }

    @Test
    fun editingAfterALostResponseStillLeavesOneExpense() {
        newTransaction()
        loseCreateResponse = true
        sync()
        loseCreateResponse = false
        local = local.copy(amount = 200.0, syncStatus = SyncStatus.PENDING)
        sync()
        assertEquals(listOf(200.0), expenses.map { it.total_amount })
    }

    @Test
    fun anOlderIdenticalExpenseIsNotTakenAsTheResult() {
        newTransaction()
        expenses.add(expense("older", "Despensa", 150.0))
        rejectBeforeSaving = true
        sync()
        rejectBeforeSaving = false
        sync()
        assertEquals(listOf("older", "new1"), expenses.map { it.id })
        assertEquals("new1", local.sharedRemoteId)
    }

    private fun newTransaction() {
        expenses.clear()
        local = local.copy(remoteId = null)
    }

    @Test
    fun originalWithoutLinkIsFoundAndLinked() {
        synced()
        assertEquals(1L, link("old"))
        assertEquals("old", local.sharedRemoteId)
    }

    @Test
    fun leftoverDuplicateHasNoOriginal() {
        expenses.add(expense("copy", "Despensa", 150.0))
        synced(sharedRemoteId = "copy")
        assertEquals(null, link("old"))
        assertEquals("copy", local.sharedRemoteId)
    }

    @Test
    fun deletingTheFoundOriginalLeavesItsTwin() {
        expenses.add(expense("twin", "Despensa", 100.0))
        synced()
        link("old")
        local = local.copy(syncStatus = SyncStatus.DELETED)
        sync()
        assertEquals(listOf("twin"), expenses.map { it.id })
    }

    private fun synced(sharedRemoteId: String? = null) {
        local = local.copy(amount = 100.0, sharedRemoteId = sharedRemoteId, syncStatus = SyncStatus.SYNCED)
    }

    @Test
    fun editWithoutLinkReplacesTheExistingExpense() {
        sync()
        assertEquals(listOf("new1" to 150.0), expenses.map { it.id to it.total_amount })
        assertEquals("new1", local.sharedRemoteId)
    }

    @Test
    fun staleLinkFromAnotherDeviceIsResolved() {
        local = local.copy(sharedRemoteId = "gone")
        sync()
        assertEquals(listOf("new1"), expenses.map { it.id })
    }

    @Test
    fun becomingPersonalRemovesTheExpense() {
        local = local.copy(note = "Despensa")
        sync()
        assertEquals(emptyList<String>(), expenses.map { it.id })
    }

    @Test
    fun deletingRemovesTheExpense() {
        local = local.copy(syncStatus = SyncStatus.DELETED)
        sync()
        assertEquals(emptyList<String>(), expenses.map { it.id })
    }

    @Test
    fun anotherUsersIdenticalExpenseIsNotTouched() {
        expenses.add(0, expense("theirs", "Despensa", 100.0, UserPublicDto("other", "Otro", "o@example.com")))
        sync()
        assertEquals(listOf("theirs", "new1"), expenses.map { it.id })
    }

    @Test
    fun failedLookupKeepsTheOldVersionForTheRetry() {
        failExpenseList = true
        sync()
        assertEquals(100.0, serverTransaction.amount, 0.0)
        assertEquals(SyncStatus.PENDING, local.syncStatus)

        failExpenseList = false
        sync()
        assertEquals(listOf("new1" to 150.0), expenses.map { it.id to it.total_amount })
        assertEquals(150.0, serverTransaction.amount, 0.0)
    }

    private fun expense(id: String, description: String, amount: Double, payer: UserPublicDto = me) =
        ExpensePublicDto(id, description, amount, "percentages", "2026-11", true, payer, emptyList())

    private fun sync() {
        runBlocking { manager().sync() }
    }

    private fun link(expenseId: String) = runBlocking { manager().linkTransaction("group", expenseId) }

    private fun manager(): SyncManager {
        val store = object : DataStore<Preferences> {
            override val data = prefs
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
                transform(prefs.value).also { prefs.value = it }
        }
        val api = fake<FuinKeeperApi> { name, args ->
            when (name) {
                "listGroups" -> listOf(GroupPublicDto("group", "Casa"))
                "listTransactions" -> listOf(serverTransaction)
                "listExpenses" -> if (failExpenseList) throw IOException("sin red") else expenses.toList()
                "deleteExpense" -> {
                    expenses.removeAll { it.id == args[1] }
                    Unit
                }
                "createExpense" -> {
                    check(!rejectBeforeSaving) { "sin red" }
                    val body = args[1] as ExpenseCreateDto
                    val saved = expense("new${++created}", body.description, body.total_amount)
                    expenses.add(saved)
                    check(!loseCreateResponse) { "respuesta perdida" }
                    saved
                }
                "updateTransaction" -> {
                    val body = args[1] as TransactionUpdateDto
                    serverTransaction = serverTransaction.copy(
                        amount = body.amount ?: serverTransaction.amount,
                        note = body.note ?: serverTransaction.note
                    )
                    serverTransaction
                }
                "deleteTransaction" -> Unit
                else -> throw IOException(name) // El resto de la sincronización no importa aquí.
            }
        }
        val transactions = fake<TransactionDao> { name, args ->
            when (name) {
                "getPending" -> listOf(local).filter { it.syncStatus != SyncStatus.SYNCED }
                "getTransactionById" -> local
                "getAllTransactions" -> flowOf(listOf(local))
                "getBySharedRemoteId" -> local.takeIf { it.sharedRemoteId == args[0] }
                "insertTransaction" -> { local = args[0] as TransactionEntity; 1L }
                "deleteTransaction" -> Unit
                else -> null
            }
        }
        val wallets = fake<WalletDao> { name, _ ->
            when (name) {
                "getWalletById" -> WalletEntity(id = 1, remoteId = "wallet", name = "Efectivo")
                "getPending" -> emptyList<WalletEntity>()
                else -> Unit
            }
        }
        val empty: (String, Array<Any?>) -> Any? = { name, _ -> if (name == "getPending") emptyList<Any>() else null }
        return SyncManager(
            api, fake<CategoryDao>(empty), wallets, transactions, fake<BudgetDao>(empty), AppPreferences(store)
        )
    }

    private inline fun <reified T> fake(noinline answer: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            // El último argumento de una función suspend es su continuación.
            answer(method.name, args.orEmpty().map { it }.toTypedArray())
        } as T
}

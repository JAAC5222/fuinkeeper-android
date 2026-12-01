package com.example.finance.domain.repository

import com.example.finance.domain.model.GroupMonthlyIncome
import com.example.finance.domain.model.ExpensePayment
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.domain.model.SharedExpenses
import com.example.finance.domain.model.SharedExpenseSummary
import com.example.finance.domain.model.SharedSplitMode
import com.example.finance.domain.model.MemberIncomeShare
import com.example.finance.domain.model.ReceivedPayment

interface SharedExpenseRepository {
    /** Devuelve el id de la liquidación creada. */
    suspend fun createSettlement(groupId: String, fromUserId: String, toUserId: String, amount: Double): String
    suspend fun getSettlementsReceivedBy(groupId: String, userId: String): List<ReceivedPayment>
    suspend fun getSummary(groupId: String, mode: SharedSplitMode): SharedExpenseSummary
    suspend fun getSharedExpenses(groupId: String): SharedExpenses
    /** Id local de la transacción que originó un gasto propio, o null si no hay ninguna. */
    suspend fun findOriginalTransaction(groupId: String, expenseId: String): Long?
    /** Sube los cambios pendientes. Devuelve false si algo quedó sin sincronizar. */
    suspend fun syncChanges(): Boolean
    /** Borra un gasto propio que no tiene transacción original. */
    suspend fun deleteExpense(groupId: String, expenseId: String)
    /** Paga lo pendiente de [userId] en un gasto. Devuelve null si ya estaba pagado. */
    suspend fun payExpenseShare(groupId: String, expense: SharedExpenseItem, userId: String): ExpensePayment?
    suspend fun getMonthlyIncomes(groupId: String, period: String): List<GroupMonthlyIncome>
    suspend fun getMonthlyIncomeShares(groupId: String, period: String): List<MemberIncomeShare>
    suspend fun upsertMonthlyIncome(groupId: String, userId: String, period: String, amount: Double)
}


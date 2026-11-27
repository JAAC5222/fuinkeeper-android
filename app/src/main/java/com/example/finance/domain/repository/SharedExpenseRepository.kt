package com.example.finance.domain.repository

import com.example.finance.domain.model.GroupMonthlyIncome
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.domain.model.SharedExpenseSummary
import com.example.finance.domain.model.SharedSplitMode
import com.example.finance.domain.model.MemberIncomeShare
import com.example.finance.domain.model.ReceivedPayment

interface SharedExpenseRepository {
    /** Devuelve el id de la liquidación creada. */
    suspend fun createSettlement(groupId: String, fromUserId: String, toUserId: String, amount: Double): String
    suspend fun getSettlementsReceivedBy(groupId: String, userId: String): List<ReceivedPayment>
    suspend fun getSummary(groupId: String, mode: SharedSplitMode): SharedExpenseSummary
    suspend fun getSharedExpenses(groupId: String): List<SharedExpenseItem>
    suspend fun getMonthlyIncomes(groupId: String, period: String): List<GroupMonthlyIncome>
    suspend fun getMonthlyIncomeShares(groupId: String, period: String): List<MemberIncomeShare>
    suspend fun upsertMonthlyIncome(groupId: String, userId: String, period: String, amount: Double)
}


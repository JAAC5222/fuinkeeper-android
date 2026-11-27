package com.example.finance.domain.model

import com.example.finance.data.local.entity.TransactionType

data class Transaction(
    val id: Long = 0, val remoteId: String? = null, val walletId: Long,
    val categoryId: Long? = null,
    val amount: Double, val type: TransactionType, val note: String = "",
    val date: Long = System.currentTimeMillis(), val toWalletId: Long? = null,
    val walletName: String = "", val categoryName: String = "",
    val categoryColor: String = "#2196F3", val categoryIcon: String = "category",
    val toWalletName: String = ""
)

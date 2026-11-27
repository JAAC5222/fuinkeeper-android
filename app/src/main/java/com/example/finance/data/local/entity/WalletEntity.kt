package com.example.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class WalletType { CASH, CARD, SAVINGS, INVESTMENT }

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteId: String? = null,
    val name: String,
    val type: WalletType = WalletType.CASH,
    val balance: Double = 0.0,
    val currency: String = "USD",
    val colorHex: String = "#4CAF50",
    val iconName: String = "account_balance_wallet",
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

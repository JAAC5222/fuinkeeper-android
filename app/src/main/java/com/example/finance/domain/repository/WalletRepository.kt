package com.example.finance.domain.repository

import com.example.finance.domain.model.Wallet
import kotlinx.coroutines.flow.Flow

interface WalletRepository {
    fun getAllWallets(): Flow<List<Wallet>>
    suspend fun getWalletById(id: Long): Wallet?
    suspend fun upsertWallet(wallet: Wallet): Long
    suspend fun deleteWallet(wallet: Wallet)
    fun getTotalBalance(): Flow<Double>
}

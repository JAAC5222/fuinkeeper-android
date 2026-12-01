package com.example.finance.data.local.dao

import androidx.room.*
import com.example.finance.data.local.entity.SyncStatus
import com.example.finance.data.local.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE syncStatus != 'DELETED' ORDER BY name ASC")
    fun getAllWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getWalletById(id: Long): WalletEntity?

    @Query("SELECT * FROM wallets WHERE remoteId = :remoteId")
    suspend fun getByRemoteId(remoteId: String): WalletEntity?

    @Query("SELECT * FROM wallets WHERE syncStatus != 'SYNCED'")
    suspend fun getPending(): List<WalletEntity>

    // No usar REPLACE: borra la fila y, en cascada, las transacciones de la billetera.
    @Upsert
    suspend fun upsertWallet(wallet: WalletEntity): Long

    @Query("UPDATE wallets SET syncStatus = 'DELETED' WHERE id = :id")
    suspend fun markDeleted(id: Long)

    @Delete
    suspend fun deleteWallet(wallet: WalletEntity)

    /** [amount] positivo es dinero que entra: en una tarjeta de crédito reduce la deuda. */
    @Query("UPDATE wallets SET balance = balance + CASE WHEN type = 'CREDIT' THEN -:amount ELSE :amount END, syncStatus = 'PENDING' WHERE id = :walletId AND syncStatus != 'DELETED'")
    suspend fun addToBalance(walletId: Long, amount: Double)

    @Query("UPDATE wallets SET syncStatus = 'PENDING' WHERE id = :walletId AND syncStatus != 'DELETED'")
    suspend fun markPending(walletId: Long)

    /** Solo marca como sincronizada si el saldo no cambió mientras se subía. */
    @Query("UPDATE wallets SET syncStatus = 'SYNCED' WHERE id = :walletId AND balance = :pushedBalance AND syncStatus = 'PENDING'")
    suspend fun markSynced(walletId: Long, pushedBalance: Double)

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'CREDIT' THEN -balance ELSE balance END), 0.0) FROM wallets WHERE syncStatus != 'DELETED'")
    fun getTotalBalance(): Flow<Double?>

    @Query("DELETE FROM wallets WHERE remoteId IS NOT NULL AND remoteId NOT IN (:remoteIds)")
    suspend fun deleteNotIn(remoteIds: List<String>)
}

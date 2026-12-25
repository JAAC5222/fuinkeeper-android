package com.example.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.example.finance.data.local.entity.BankLinkEntity
import com.example.finance.data.local.entity.MerchantCategoryEntity
import com.example.finance.data.local.entity.PendingMovementEntity
import com.example.finance.data.local.entity.PendingStatus
import com.example.finance.domain.bank.Bank
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingMovementDao {
    @Insert
    suspend fun insert(movement: PendingMovementEntity): Long

    @Query("SELECT * FROM pending_movements WHERE status = 'PENDING' ORDER BY postedAt DESC")
    fun observePending(): Flow<List<PendingMovementEntity>>

    @Query("SELECT COUNT(*) FROM pending_movements WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM pending_movements WHERE id = :id")
    suspend fun getById(id: Long): PendingMovementEntity?

    /** Solo cambia si sigue pendiente: evita confirmar dos veces con un doble toque. */
    @Query("UPDATE pending_movements SET status = :status WHERE id = :id AND status = 'PENDING'")
    suspend fun resolve(id: Long, status: PendingStatus): Int

    /** Incluye las ya resueltas: una notificación descartada no debe volver a aparecer. */
    @Query("SELECT COUNT(*) FROM pending_movements WHERE fingerprint = :fingerprint AND postedAt BETWEEN :from AND :to")
    suspend fun countSimilar(fingerprint: String, from: Long, to: Long): Int

    @Query("DELETE FROM pending_movements WHERE status != 'PENDING' AND postedAt < :before")
    suspend fun deleteResolvedBefore(before: Long)

    @Query("SELECT walletId FROM bank_links WHERE bank = :bank AND last4 = :last4")
    suspend fun getLinkedWallet(bank: Bank, last4: String): Long?

    @Upsert
    suspend fun upsertLink(link: BankLinkEntity)

    @Query("SELECT categoryId FROM merchant_categories WHERE merchantKey = :key AND income = :income")
    suspend fun getMerchantCategory(key: String, income: Boolean): Long?

    @Upsert
    suspend fun upsertMerchantCategory(entry: MerchantCategoryEntity)
}

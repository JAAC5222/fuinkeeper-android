package com.example.finance.data.repository

import com.example.finance.data.local.dao.WalletDao
import com.example.finance.data.local.entity.WalletEntity
import com.example.finance.data.sync.SyncScheduler
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class WalletRepositoryImpl @Inject constructor(
    private val dao: WalletDao,
    private val syncScheduler: SyncScheduler
) : WalletRepository {
    override fun getAllWallets(): Flow<List<Wallet>> = dao.getAllWallets().map { it.map { e -> e.toDomain() } }
    override suspend fun getWalletById(id: Long): Wallet? = dao.getWalletById(id)?.toDomain()
    override suspend fun upsertWallet(wallet: Wallet): Long {
        val remoteId = wallet.remoteId ?: dao.getWalletById(wallet.id)?.remoteId
        val result = dao.upsertWallet(wallet.copy(remoteId = remoteId).toEntity())
        syncScheduler.requestSync()
        return result
    }
    override suspend fun deleteWallet(wallet: Wallet) {
        if (wallet.remoteId != null || dao.getWalletById(wallet.id)?.remoteId != null) {
            dao.markDeleted(wallet.id)
        } else {
            dao.deleteWallet(wallet.toEntity())
        }
        syncScheduler.requestSync()
    }
    override fun getTotalBalance(): Flow<Double> = dao.getTotalBalance().map { it ?: 0.0 }
    private fun WalletEntity.toDomain() = Wallet(id, remoteId, name, type, balance, currency, colorHex, iconName)
    private fun Wallet.toEntity() = WalletEntity(id, remoteId, name, type, balance, currency, colorHex, iconName)
}

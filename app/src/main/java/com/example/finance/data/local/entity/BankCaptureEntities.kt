package com.example.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.finance.domain.bank.Bank
import com.example.finance.domain.bank.BankMovementKind

enum class PendingStatus { PENDING, CONFIRMED, DISMISSED }

/** Movimiento leído de una notificación bancaria que espera confirmación. Solo vive en el teléfono. */
@Entity(tableName = "pending_movements", indices = [Index("status"), Index("fingerprint")])
data class PendingMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bank: Bank,
    val kind: BankMovementKind,
    val amount: Double,
    val merchant: String?,
    val last4: String?,
    val sourceText: String,
    val postedAt: Long,
    /** Banco, tipo, importe, comercio y cuenta: sirve para reconocer la misma notificación repetida. */
    val fingerprint: String,
    val status: PendingStatus = PendingStatus.PENDING
)

/** Billetera a la que corresponde una tarjeta o cuenta (por sus últimos 4 dígitos). */
@Entity(tableName = "bank_links", primaryKeys = ["bank", "last4"])
data class BankLinkEntity(val bank: Bank, val last4: String, val walletId: Long)

/** Categoría que se eligió la última vez para un comercio. */
@Entity(tableName = "merchant_categories", primaryKeys = ["merchantKey", "income"])
data class MerchantCategoryEntity(val merchantKey: String, val income: Boolean, val categoryId: Long)

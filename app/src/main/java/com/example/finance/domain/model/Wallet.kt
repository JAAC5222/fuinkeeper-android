package com.example.finance.domain.model

import com.example.finance.data.local.entity.WalletType

data class Wallet(
    val id: Long = 0, val remoteId: String? = null, val name: String,
    val type: WalletType = WalletType.CASH,
    val balance: Double = 0.0, val currency: String = "USD",
    val colorHex: String = "#4CAF50", val iconName: String = "account_balance_wallet"
) {
    val isCredit: Boolean get() = type == WalletType.CREDIT

    /** Las tarjetas de crédito no tienen saldo que se agote. */
    fun canCover(amount: Double): Boolean = isCredit || amount <= balance + 0.005
}

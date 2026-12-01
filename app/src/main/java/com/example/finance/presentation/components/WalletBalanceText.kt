package com.example.finance.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.finance.R
import com.example.finance.domain.model.Wallet
import com.example.finance.util.formatMoney

/** Saldo de una billetera; en tarjetas de crédito se indica que es deuda. */
@Composable
fun walletBalanceText(wallet: Wallet): String =
    if (wallet.isCredit) {
        stringResource(R.string.wallet_credit_debt, formatMoney(wallet.balance))
    } else {
        formatMoney(wallet.balance)
    }

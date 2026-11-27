package com.example.finance.domain.model

data class ReceivedPayment(
    val settlementId: String,
    val fromUserName: String,
    val amount: Double,
    val createdAt: String
)

package com.example.data.models

import kotlinx.serialization.Serializable

@Serializable
data class SettlementPayment(
    val fromMember: String,
    val toMember: String,
    val amount: Long
)

@Serializable
data class SettlementSummary(
    val totalExpense: Long = 0L,
    val memberPaidMap: Map<String, Long> = emptyMap(),
    val memberTargetMap: Map<String, Long> = emptyMap(),
    val memberBalanceMap: Map<String, Long> = emptyMap(),
    val payments: List<SettlementPayment> = emptyList()
)

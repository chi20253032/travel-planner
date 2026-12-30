package com.example.domain

import com.example.data.models.ExpenseRecord
import com.example.data.models.Member
import com.example.data.models.SettlementPayment
import com.example.data.models.SettlementSummary
import kotlin.math.min

/** Who owes whom, with as few payments as possible. The phone, the computer and the shared page all use this one. */
object Settlement {
    private val SPLIT_ALL_TOKENS = setOf(
        "全員", "all", "everyone", "全部", "전체", "todos", "tous", "alle"
    )

    fun isForEveryone(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.isEmpty() || trimmed.lowercase() in SPLIT_ALL_TOKENS
    }

    /** What one of the family gave another to be even. It is no cost of the trip. */
    const val REPAYMENT = "精算"

    fun isRepayment(expense: ExpenseRecord): Boolean = expense.category.trim() == REPAYMENT

    /** [expenses] without what only went from one purse of the family to another. */
    fun costs(expenses: List<ExpenseRecord>): List<ExpenseRecord> = expenses.filterNot(::isRepayment)

    fun repayment(travelId: Int, payment: SettlementPayment, date: String) = ExpenseRecord(
        travelId = travelId, title = "${payment.fromMember} → ${payment.toMember}", amount = payment.amount,
        paidByMember = payment.fromMember, splitForMembers = payment.toMember, category = REPAYMENT, date = date
    )

    /** Who an expense was for, or nobody when it was for everyone. */
    fun namesOf(text: String): List<String> = if (isForEveryone(text)) emptyList() else names(text)

    private fun names(text: String): List<String> = text.split(',', '、').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun compute(
        expenses: List<ExpenseRecord>,
        members: List<Member>
    ): SettlementSummary {
        if (expenses.isEmpty()) return SettlementSummary()

        val participantNames = linkedSetOf<String>()
        members.forEach { if (it.name.isNotBlank()) participantNames.add(it.name.trim()) }
        expenses.forEach { exp ->
            if (exp.paidByMember.isNotBlank()) participantNames.add(exp.paidByMember.trim())
            if (!isForEveryone(exp.splitForMembers)) {
                names(exp.splitForMembers)
                    .forEach { participantNames.add(it) }
            }
        }
        if (participantNames.isEmpty()) participantNames.add("Member")

        val paidMap = participantNames.associateWith { 0L }.toMutableMap()
        val targetMap = participantNames.associateWith { 0L }.toMutableMap()
        var total = 0L

        expenses.forEach { exp ->
            if (exp.amount <= 0L) return@forEach
            if (!isRepayment(exp)) total += exp.amount
            val payer = exp.paidByMember.trim().ifEmpty { participantNames.first() }
            paidMap[payer] = (paidMap[payer] ?: 0L) + exp.amount

            val splitTargets = if (isForEveryone(exp.splitForMembers)) {
                participantNames.toList()
            } else {
                names(exp.splitForMembers)
                    .ifEmpty { participantNames.toList() }
            }

            val share = exp.amount / splitTargets.size
            val remainder = exp.amount % splitTargets.size
            splitTargets.forEachIndexed { idx, name ->
                val extra = if (idx < remainder) 1L else 0L
                targetMap[name] = (targetMap[name] ?: 0L) + share + extra
            }
        }

        val balanceMap = participantNames.associateWith { name ->
            (paidMap[name] ?: 0L) - (targetMap[name] ?: 0L)
        }

        val debtors = balanceMap.filter { it.value < 0L }
            .map { it.key to (-it.value) }
            .sortedByDescending { it.second }
            .toMutableList()
        val creditors = balanceMap.filter { it.value > 0L }
            .map { it.key to it.value }
            .sortedByDescending { it.second }
            .toMutableList()

        val payments = mutableListOf<SettlementPayment>()
        var dIdx = 0
        var cIdx = 0
        // Someone who owes exactly what another is owed pays them, and both are done.
        debtors.toList().forEach { debtor ->
            val creditor = creditors.firstOrNull { it.second == debtor.second } ?: return@forEach
            payments.add(SettlementPayment(debtor.first, creditor.first, debtor.second))
            debtors.remove(debtor)
            creditors.remove(creditor)
        }
        while (dIdx < debtors.size && cIdx < creditors.size) {
            val (debtorName, debtAmt) = debtors[dIdx]
            val (creditorName, creditAmt) = creditors[cIdx]
            val transfer = min(debtAmt, creditAmt)
            if (transfer > 0L) {
                payments.add(SettlementPayment(debtorName, creditorName, transfer))
            }
            val remDebt = debtAmt - transfer
            val remCredit = creditAmt - transfer
            if (remDebt == 0L) dIdx++ else debtors[dIdx] = debtorName to remDebt
            if (remCredit == 0L) cIdx++ else creditors[cIdx] = creditorName to remCredit
        }

        return SettlementSummary(
            totalExpense = total,
            memberPaidMap = paidMap,
            memberTargetMap = targetMap,
            memberBalanceMap = balanceMap,
            payments = payments
        )
    }
}

package com.samfoundsus.splitbuddy.data

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

data class SplitComputationResult(
    val splits: List<ExpenseSplitEntity>,
    val error: String? = null
)

/**
 * Exact integer minor-unit split and debt-simplification calculator.
 * Never produces penny/yen drift: sum(splits.shareMinor) == amountMinor and sum(balances) == 0.
 */
object SplitCalculator {

    private val HUNDRED = BigDecimal(100)
    private val PRECISION = MathContext(18, RoundingMode.HALF_UP)

    fun computeSplits(
        expenseId: Long,
        amountMinor: Long,
        mode: SplitMode,
        orderedParticipantIds: List<Long>,
        rawInputs: Map<Long, BigDecimal> = emptyMap(),
        currencyCode: String = "INR"
    ): SplitComputationResult {
        val ids = orderedParticipantIds.distinct().sorted()
        if (ids.isEmpty()) {
            return SplitComputationResult(emptyList(), "Include at least one member")
        }
        if (amountMinor <= 0L) {
            return SplitComputationResult(emptyList(), "Enter a valid amount")
        }

        return when (mode) {
            SplitMode.EQUAL -> computeEqual(expenseId, amountMinor, ids)
            SplitMode.EXACT -> computeExact(expenseId, amountMinor, ids, rawInputs, currencyCode)
            SplitMode.PERCENTAGE -> computePercentage(expenseId, amountMinor, ids, rawInputs)
            SplitMode.SHARES -> computeShares(expenseId, amountMinor, ids, rawInputs)
        }
    }

    /**
     * Converts split shares computed in an entry's original currency (e.g. JPY) into the
     * group's base currency (e.g. INR), preserving exact inputValue metadata and guaranteeing
     * sum(shareMinor) == convertedBaseTotalMinor via largest-remainder allocation.
     */
    fun convertSplitsToBase(
        expenseId: Long,
        originalSplits: List<ExpenseSplitEntity>,
        convertedBaseTotalMinor: Long
    ): List<ExpenseSplitEntity> {
        if (originalSplits.isEmpty()) return emptyList()
        val totalOriginal = originalSplits.fold(BigDecimal.ZERO) { acc, s ->
            acc.add(BigDecimal.valueOf(s.shareMinor))
        }
        if (totalOriginal <= BigDecimal.ZERO) {
            return computeEqual(
                expenseId,
                convertedBaseTotalMinor,
                originalSplits.map { it.memberId }
            ).splits.mapIndexed { idx, s ->
                s.copy(inputValue = originalSplits.getOrNull(idx)?.inputValue ?: 0.0)
            }
        }

        val inputValueByMember = originalSplits.associate { it.memberId to it.inputValue }
        val weights = originalSplits.map { it.memberId to BigDecimal.valueOf(it.shareMinor) }
        return allocateLargestRemainder(
            expenseId = expenseId,
            totalMinor = convertedBaseTotalMinor,
            weights = weights,
            denominator = totalOriginal
        ).map { split ->
            split.copy(inputValue = inputValueByMember[split.memberId] ?: split.inputValue)
        }
    }

    private fun computeEqual(
        expenseId: Long,
        amountMinor: Long,
        orderedIds: List<Long>
    ): SplitComputationResult {
        val count = orderedIds.size.toLong()
        val base = amountMinor / count
        val remainder = amountMinor % count
        val splits = orderedIds.mapIndexed { index, memberId ->
            val extra = if (index < remainder) 1L else 0L
            ExpenseSplitEntity(
                expenseId = expenseId,
                memberId = memberId,
                shareMinor = base + extra,
                inputValue = 0.0
            )
        }
        return SplitComputationResult(splits)
    }

    private fun computeExact(
        expenseId: Long,
        amountMinor: Long,
        orderedIds: List<Long>,
        rawInputs: Map<Long, BigDecimal>,
        currencyCode: String
    ): SplitComputationResult {
        val decimals = SupportedCurrencies.byCode(currencyCode).decimals
        val factor = BigDecimal.TEN.pow(decimals)

        val splits = mutableListOf<ExpenseSplitEntity>()
        var sumMinor = 0L

        for (memberId in orderedIds) {
            val major = rawInputs[memberId] ?: BigDecimal.ZERO
            if (major < BigDecimal.ZERO) {
                return SplitComputationResult(emptyList(), "Amounts cannot be negative")
            }
            val memberMinor = major.multiply(factor).setScale(0, RoundingMode.HALF_UP).toLong()
            sumMinor += memberMinor
            splits.add(
                ExpenseSplitEntity(
                    expenseId = expenseId,
                    memberId = memberId,
                    shareMinor = memberMinor,
                    inputValue = major.toDouble()
                )
            )
        }

        val diff = amountMinor - sumMinor
        val error = when {
            diff > 0L -> "Missing ${CurrencyFormatter.formatMinor(diff, currencyCode)} to match total"
            diff < 0L -> "Over total by ${CurrencyFormatter.formatMinor(-diff, currencyCode)}"
            else -> null
        }

        return SplitComputationResult(splits, error)
    }

    private fun computePercentage(
        expenseId: Long,
        amountMinor: Long,
        orderedIds: List<Long>,
        rawInputs: Map<Long, BigDecimal>
    ): SplitComputationResult {
        var totalPercent = BigDecimal.ZERO
        val weights = mutableListOf<Pair<Long, BigDecimal>>()

        for (memberId in orderedIds) {
            val pct = rawInputs[memberId] ?: BigDecimal.ZERO
            if (pct < BigDecimal.ZERO) {
                return SplitComputationResult(emptyList(), "Percentages cannot be negative")
            }
            totalPercent = totalPercent.add(pct)
            weights.add(memberId to pct)
        }

        val diff = HUNDRED.subtract(totalPercent)
        val isExactHundred = diff.abs() <= BigDecimal("0.001")

        val allocated = allocateLargestRemainder(
            expenseId = expenseId,
            totalMinor = amountMinor,
            weights = weights,
            denominator = if (totalPercent > BigDecimal.ZERO) HUNDRED else BigDecimal.ONE
        )

        val error = when {
            !isExactHundred && diff > BigDecimal.ZERO ->
                "${diff.stripTrailingZeros().toPlainString()}% remaining to reach 100%"
            !isExactHundred && diff < BigDecimal.ZERO ->
                "Over 100% by ${diff.abs().stripTrailingZeros().toPlainString()}%"
            else -> null
        }

        return SplitComputationResult(allocated, error)
    }

    private fun computeShares(
        expenseId: Long,
        amountMinor: Long,
        orderedIds: List<Long>,
        rawInputs: Map<Long, BigDecimal>
    ): SplitComputationResult {
        var totalShares = BigDecimal.ZERO
        val weights = mutableListOf<Pair<Long, BigDecimal>>()

        for (memberId in orderedIds) {
            val share = rawInputs[memberId] ?: BigDecimal.ZERO
            if (share < BigDecimal.ZERO) {
                return SplitComputationResult(emptyList(), "Shares cannot be negative")
            }
            totalShares = totalShares.add(share)
            weights.add(memberId to share)
        }

        if (totalShares <= BigDecimal.ZERO) {
            val emptySplits = orderedIds.map {
                ExpenseSplitEntity(expenseId = expenseId, memberId = it, shareMinor = 0L, inputValue = 0.0)
            }
            return SplitComputationResult(emptySplits, "Total shares must be greater than 0")
        }

        val allocated = allocateLargestRemainder(
            expenseId = expenseId,
            totalMinor = amountMinor,
            weights = weights,
            denominator = totalShares
        )
        return SplitComputationResult(allocated, null)
    }

    /**
     * Hamilton / largest-remainder allocation using exact BigDecimal fractions.
     * Guarantees sum(shareMinor) == totalMinor without floating-point drift.
     */
    private fun allocateLargestRemainder(
        expenseId: Long,
        totalMinor: Long,
        weights: List<Pair<Long, BigDecimal>>,
        denominator: BigDecimal
    ): List<ExpenseSplitEntity> {
        val totalBD = BigDecimal.valueOf(totalMinor)
        data class Entry(
            val memberId: Long,
            val inputWeight: BigDecimal,
            val floorMinor: Long,
            val remainder: BigDecimal
        )

        val entries = weights.map { (memberId, weight) ->
            if (weight <= BigDecimal.ZERO || denominator <= BigDecimal.ZERO) {
                Entry(memberId, weight, 0L, BigDecimal.ZERO)
            } else {
                val exact = totalBD.multiply(weight, PRECISION).divide(denominator, PRECISION)
                val floored = exact.setScale(0, RoundingMode.DOWN)
                Entry(memberId, weight, floored.toLong(), exact.subtract(floored))
            }
        }

        val floorSum = entries.sumOf { it.floorMinor }
        var leftover = (totalMinor - floorSum).toInt()

        val boostOrder = entries
            .sortedWith(compareByDescending<Entry> { it.remainder }.thenBy { it.memberId })
            .map { it.memberId }

        val bonusMap = mutableMapOf<Long, Long>()
        var idx = 0
        if (leftover > 0 && boostOrder.isNotEmpty()) {
            while (leftover > 0) {
                val id = boostOrder[idx % boostOrder.size]
                bonusMap[id] = (bonusMap[id] ?: 0L) + 1L
                leftover--
                idx++
            }
        } else if (leftover < 0 && boostOrder.isNotEmpty()) {
            val shrinkOrder = entries
                .sortedWith(compareBy<Entry> { it.remainder }.thenBy { it.memberId })
                .map { it.memberId }
            while (leftover < 0) {
                val id = shrinkOrder[idx % shrinkOrder.size]
                bonusMap[id] = (bonusMap[id] ?: 0L) - 1L
                leftover++
                idx++
            }
        }

        return entries.map { entry ->
            ExpenseSplitEntity(
                expenseId = expenseId,
                memberId = entry.memberId,
                shareMinor = (entry.floorMinor + (bonusMap[entry.memberId] ?: 0L)).coerceAtLeast(0L),
                inputValue = entry.inputWeight.toDouble()
            )
        }
    }

    fun suggestSettlements(balances: List<MemberBalance>): List<SuggestedSettlement> {
        val debtors = mutableListOf<Pair<MemberEntity, Long>>()
        val creditors = mutableListOf<Pair<MemberEntity, Long>>()

        for (b in balances) {
            when {
                b.netBalanceMinor < 0L -> debtors.add(b.member to abs(b.netBalanceMinor))
                b.netBalanceMinor > 0L -> creditors.add(b.member to b.netBalanceMinor)
            }
        }

        val suggestions = mutableListOf<SuggestedSettlement>()

        val matchedDebtors = mutableSetOf<Int>()
        val matchedCreditors = mutableSetOf<Int>()
        for (i in debtors.indices) {
            if (i in matchedDebtors) continue
            val (debtor, debtAmt) = debtors[i]
            val matchIdx = creditors.indices.firstOrNull { j ->
                j !in matchedCreditors && creditors[j].second == debtAmt
            }
            if (matchIdx != null) {
                matchedDebtors.add(i)
                matchedCreditors.add(matchIdx)
                suggestions.add(
                    SuggestedSettlement(
                        fromMember = debtor,
                        toMember = creditors[matchIdx].first,
                        amountMinor = debtAmt
                    )
                )
            }
        }

        val remDebtors = debtors.filterIndexed { i, _ -> i !in matchedDebtors }
            .map { it.first to it.second }
            .toMutableList()
        val remCreditors = creditors.filterIndexed { j, _ -> j !in matchedCreditors }
            .map { it.first to it.second }
            .toMutableList()

        while (remDebtors.isNotEmpty() && remCreditors.isNotEmpty()) {
            remDebtors.sortByDescending { it.second }
            remCreditors.sortByDescending { it.second }

            val (debtor, debtAmt) = remDebtors.removeAt(0)
            val (creditor, credAmt) = remCreditors.removeAt(0)
            val transfer = minOf(debtAmt, credAmt)

            if (transfer > 0L) {
                suggestions.add(
                    SuggestedSettlement(
                        fromMember = debtor,
                        toMember = creditor,
                        amountMinor = transfer
                    )
                )
            }

            if (debtAmt > transfer) remDebtors.add(debtor to (debtAmt - transfer))
            if (credAmt > transfer) remCreditors.add(creditor to (credAmt - transfer))
        }

        return suggestions
    }
}

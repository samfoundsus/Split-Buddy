package com.samfoundsus.splitbuddy.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal

sealed class DeleteMemberResult {
    data object Deleted : DeleteMemberResult()
    data class InUse(val refCount: Int) : DeleteMemberResult()
}

data class BulkDeleteMembersOutcome(
    val deletedMembers: List<MemberEntity>,
    val blockedMembers: List<Pair<MemberEntity, Int>>
)

sealed class ChangeCurrencyResult {
    data object Success : ChangeCurrencyResult()
    data class MissingRate(val fromCode: String, val toCode: String) : ChangeCurrencyResult()
}

class SplitBuddyRepository(private val dao: SplitBuddyDao) {

    fun observeGroupOverviews(): Flow<List<GroupOverview>> {
        return combine(
            dao.observeGroups(),
            dao.observeAllMembers(),
            dao.observeAllExpenses()
        ) { groups, allMembers, allExpenses ->
            val membersByGroup = allMembers.groupBy { it.groupId }
            val expensesByGroup = allExpenses.groupBy { it.groupId }
            groups.map { group ->
                val groupMembers = membersByGroup[group.id].orEmpty()
                val groupExpenses = expensesByGroup[group.id].orEmpty()
                GroupOverview(
                    group = group,
                    memberCount = groupMembers.size,
                    expenseCount = groupExpenses.size,
                    totalSpendMinor = groupExpenses.sumOf { it.amountMinor }
                )
            }
        }
    }

    fun observeGroup(groupId: Long): Flow<GroupEntity?> = dao.observeGroup(groupId)

    fun observeMembers(groupId: Long): Flow<List<MemberEntity>> = dao.observeMembersForGroup(groupId)

    fun observeExpensesWithSplits(groupId: Long): Flow<List<ExpenseWithSplits>> =
        dao.observeExpensesWithSplits(groupId)

    fun observeSettlements(groupId: Long): Flow<List<SettlementEntity>> =
        dao.observeSettlementsForGroup(groupId)

    suspend fun getGroupById(groupId: Long): GroupEntity? = dao.getGroupById(groupId)

    suspend fun getExpenseWithSplits(expenseId: Long): ExpenseWithSplits? =
        dao.getExpenseWithSplits(expenseId)

    suspend fun getGroupSnapshot(groupId: Long): GroupSnapshot? {
        val group = dao.getGroupById(groupId) ?: return null
        return GroupSnapshot(
            group = group,
            members = dao.getMembersForGroupSnapshot(groupId),
            expensesWithSplits = dao.getExpensesWithSplitsSnapshot(groupId),
            settlements = dao.getSettlementsForGroupSnapshot(groupId)
        )
    }

    suspend fun createGroup(
        name: String,
        currencyCode: String,
        categoryKey: String
    ): Long {
        return dao.insertGroup(
            GroupEntity(
                name = name.trim(),
                currencyCode = currencyCode.uppercase(),
                categoryIcon = categoryKey
            )
        )
    }

    suspend fun updateGroupDetails(
        group: GroupEntity,
        newName: String,
        newCategoryKey: String
    ) {
        dao.updateGroup(group.copy(name = newName.trim(), categoryIcon = newCategoryKey))
    }

    suspend fun updateGroup(group: GroupEntity) {
        dao.updateGroup(group.copy(name = group.name.trim()))
    }

    suspend fun resolveExchangeRate(
        fromCode: String,
        toCode: String,
        preferLive: Boolean = true
    ): ResolvedRate? {
        val from = fromCode.uppercase()
        val to = toCode.uppercase()
        if (from == to) return ResolvedRate(1.0, "", isLive = false)

        if (preferLive) {
            when (val live = ExchangeRateService.fetchRates(from)) {
                is FetchRatesResult.Success -> {
                    dao.upsertExchangeRates(live.rates)
                    live.rates.firstOrNull { it.quoteCode == to }?.let {
                        return ResolvedRate(it.rate, it.rateDate, isLive = true)
                    }
                }
                is FetchRatesResult.Error -> Unit
            }
        }

        val cached = dao.getAllExchangeRatesSnapshot()
        return ExchangeRateService.lookupCachedRate(from, to, cached)
    }

    suspend fun changeGroupBaseCurrency(
        group: GroupEntity,
        newName: String,
        newCategoryKey: String,
        newBaseCurrency: String
    ): ChangeCurrencyResult {
        val oldBase = group.currencyCode.uppercase()
        val newBase = newBaseCurrency.uppercase()
        val updatedGroup = group.copy(
            name = newName.trim(),
            categoryIcon = newCategoryKey,
            currencyCode = newBase
        )

        if (oldBase == newBase) {
            dao.updateGroup(updatedGroup)
            return ChangeCurrencyResult.Success
        }

        when (val live = ExchangeRateService.fetchRates(newBase)) {
            is FetchRatesResult.Success -> dao.upsertExchangeRates(live.rates)
            is FetchRatesResult.Error -> Unit
        }
        val cachedRates = dao.getAllExchangeRatesSnapshot()

        val expensesWithSplits = dao.getExpensesWithSplitsSnapshot(group.id)
        val settlements = dao.getSettlementsForGroupSnapshot(group.id)
        val oldToNewRate = ExchangeRateService.lookupCachedRate(oldBase, newBase, cachedRates)?.rate

        val updatedExpenses = mutableListOf<Pair<ExpenseEntity, List<ExpenseSplitEntity>>>()
        for (entry in expensesWithSplits) {
            val expense = entry.expense
            val entryCurrency = expense.currencyCode.ifBlank { oldBase }.uppercase()
            val originalMinor = if (expense.originalAmountMinor > 0L) expense.originalAmountMinor else expense.amountMinor

            val newRate: Double = if (entryCurrency == newBase) {
                1.0
            } else {
                val direct = ExchangeRateService.lookupCachedRate(entryCurrency, newBase, cachedRates)?.rate
                when {
                    direct != null -> direct
                    oldToNewRate != null && expense.exchangeRate > 0.0 -> expense.exchangeRate * oldToNewRate
                    else -> return ChangeCurrencyResult.MissingRate(entryCurrency, newBase)
                }
            }

            val newBaseMinor = CurrencyFormatter.convertMinor(originalMinor, entryCurrency, newBase, newRate)
            val newSplits = SplitCalculator.convertSplitsToBase(
                expenseId = expense.id,
                originalSplits = entry.splits,
                convertedBaseTotalMinor = newBaseMinor
            )

            updatedExpenses.add(
                expense.copy(
                    amountMinor = newBaseMinor,
                    originalAmountMinor = originalMinor,
                    currencyCode = entryCurrency,
                    exchangeRate = newRate
                ) to newSplits
            )
        }

        val updatedSettlements = mutableListOf<SettlementEntity>()
        for (s in settlements) {
            val entryCurrency = s.currencyCode.ifBlank { oldBase }.uppercase()
            val originalMinor = if (s.originalAmountMinor > 0L) s.originalAmountMinor else s.amountMinor

            val newRate: Double = if (entryCurrency == newBase) {
                1.0
            } else {
                val direct = ExchangeRateService.lookupCachedRate(entryCurrency, newBase, cachedRates)?.rate
                when {
                    direct != null -> direct
                    oldToNewRate != null && s.exchangeRate > 0.0 -> s.exchangeRate * oldToNewRate
                    else -> return ChangeCurrencyResult.MissingRate(entryCurrency, newBase)
                }
            }

            val newBaseMinor = CurrencyFormatter.convertMinor(originalMinor, entryCurrency, newBase, newRate)
            updatedSettlements.add(
                s.copy(
                    amountMinor = newBaseMinor,
                    originalAmountMinor = originalMinor,
                    currencyCode = entryCurrency,
                    exchangeRate = newRate
                )
            )
        }

        dao.recalculateGroupCurrency(updatedGroup, updatedExpenses, updatedSettlements)
        return ChangeCurrencyResult.Success
    }

    suspend fun deleteGroup(group: GroupEntity) {
        dao.deleteGroup(group)
    }

    suspend fun deleteGroupsWithSnapshot(groupIds: Collection<Long>): List<GroupSnapshot> {
        val snapshots = groupIds.mapNotNull { getGroupSnapshot(it) }
        if (snapshots.isNotEmpty()) {
            dao.deleteGroupsByIds(snapshots.map { it.group.id })
        }
        return snapshots
    }

    suspend fun restoreGroupSnapshots(snapshots: List<GroupSnapshot>) {
        dao.restoreGroupSnapshots(snapshots)
    }

    suspend fun addMember(groupId: Long, name: String, upiId: String = ""): Long {
        val currentCount = dao.countMembersInGroup(groupId)
        return dao.insertMember(
            MemberEntity(
                groupId = groupId,
                name = name.trim(),
                colorIndex = currentCount % 8,
                upiId = upiId.trim()
            )
        )
    }

    suspend fun updateMember(member: MemberEntity, newName: String, newUpiId: String) {
        dao.updateMember(member.copy(name = newName.trim(), upiId = newUpiId.trim()))
    }

    suspend fun restoreMembers(members: List<MemberEntity>) {
        if (members.isNotEmpty()) dao.insertMembers(members)
    }

    suspend fun deleteMemberSafely(member: MemberEntity): DeleteMemberResult {
        val paidCount = dao.countExpensesPaidBy(member.id)
        val splitCount = dao.countSplitsForMember(member.id)
        val settlementCount = dao.countSettlementsForMember(member.id)
        val totalRefs = maxOf(paidCount, splitCount) + settlementCount
        return if (totalRefs > 0) {
            DeleteMemberResult.InUse(totalRefs)
        } else {
            dao.deleteMember(member)
            DeleteMemberResult.Deleted
        }
    }

    suspend fun deleteMembersSafely(members: List<MemberEntity>): BulkDeleteMembersOutcome {
        val deleted = mutableListOf<MemberEntity>()
        val blocked = mutableListOf<Pair<MemberEntity, Int>>()
        members.forEach { member ->
            val refs = maxOf(dao.countExpensesPaidBy(member.id), dao.countSplitsForMember(member.id)) +
                dao.countSettlementsForMember(member.id)
            if (refs > 0) {
                blocked.add(member to refs)
            } else {
                deleted.add(member)
            }
        }
        if (deleted.isNotEmpty()) {
            dao.deleteMembersByIds(deleted.map { it.id })
        }
        return BulkDeleteMembersOutcome(deleted, blocked)
    }

    suspend fun addExpense(
        groupId: Long,
        title: String,
        baseAmountMinor: Long,
        originalAmountMinor: Long,
        currencyCode: String,
        exchangeRate: Double,
        paidByMemberId: Long,
        splitMode: SplitMode,
        categoryKey: String,
        receiptPath: String?,
        baseSplits: List<ExpenseSplitEntity>,
        dateMillis: Long
    ): Long {
        return dao.insertExpenseWithSplits(
            expense = ExpenseEntity(
                groupId = groupId,
                title = title.trim(),
                amountMinor = baseAmountMinor,
                paidByMemberId = paidByMemberId,
                dateMillis = dateMillis,
                splitMode = splitMode.key,
                originalAmountMinor = originalAmountMinor,
                currencyCode = currencyCode.uppercase(),
                exchangeRate = exchangeRate,
                categoryKey = categoryKey,
                receiptPath = receiptPath
            ),
            splits = baseSplits
        )
    }

    suspend fun updateExpense(
        expense: ExpenseEntity,
        title: String,
        baseAmountMinor: Long,
        originalAmountMinor: Long,
        currencyCode: String,
        exchangeRate: Double,
        paidByMemberId: Long,
        splitMode: SplitMode,
        categoryKey: String,
        receiptPath: String?,
        baseSplits: List<ExpenseSplitEntity>,
        dateMillis: Long
    ) {
        dao.updateExpenseWithSplits(
            expense = expense.copy(
                title = title.trim(),
                amountMinor = baseAmountMinor,
                paidByMemberId = paidByMemberId,
                dateMillis = dateMillis,
                splitMode = splitMode.key,
                originalAmountMinor = originalAmountMinor,
                currencyCode = currencyCode.uppercase(),
                exchangeRate = exchangeRate,
                categoryKey = categoryKey,
                receiptPath = receiptPath
            ),
            splits = baseSplits
        )
    }

    suspend fun deleteExpense(expenseId: Long) {
        dao.deleteExpenseById(expenseId)
    }

    suspend fun deleteExpensesWithSnapshot(expenseIds: Collection<Long>): List<ExpenseWithSplits> {
        val idList = expenseIds.toList()
        if (idList.isEmpty()) return emptyList()
        val snapshot = dao.getExpensesWithSplitsByIds(idList)
        dao.deleteExpensesByIds(idList)
        return snapshot
    }

    suspend fun restoreExpensesWithSplits(entries: List<ExpenseWithSplits>) {
        dao.restoreExpensesWithSplits(entries)
    }

    suspend fun recordSettlement(
        groupId: Long,
        fromMemberId: Long,
        toMemberId: Long,
        baseAmountMinor: Long,
        originalAmountMinor: Long,
        currencyCode: String,
        exchangeRate: Double,
        dateMillis: Long,
        note: String
    ): Long {
        return dao.insertSettlement(
            SettlementEntity(
                groupId = groupId,
                fromMemberId = fromMemberId,
                toMemberId = toMemberId,
                amountMinor = baseAmountMinor,
                dateMillis = dateMillis,
                note = note.trim(),
                originalAmountMinor = originalAmountMinor,
                currencyCode = currencyCode.uppercase(),
                exchangeRate = exchangeRate
            )
        )
    }

    suspend fun deleteSettlement(settlementId: Long) {
        dao.deleteSettlementById(settlementId)
    }

    suspend fun deleteSettlementsWithSnapshot(settlementIds: Collection<Long>): List<SettlementEntity> {
        val idList = settlementIds.toList()
        if (idList.isEmpty()) return emptyList()
        val snapshot = dao.getSettlementsByIds(idList)
        dao.deleteSettlementsByIds(idList)
        return snapshot
    }

    suspend fun restoreSettlements(settlements: List<SettlementEntity>) {
        if (settlements.isNotEmpty()) dao.insertSettlements(settlements)
    }

    suspend fun exportBackupJson(context: Context): String {
        val expenses = dao.getAllExpensesSnapshot()
        val receiptNames = expenses.mapNotNull { it.receiptPath }
        val receiptFiles = ReceiptStorage.readAsBase64Map(context, receiptNames)
        val payload = BackupPayload(
            groups = dao.getAllGroupsSnapshot(),
            members = dao.getAllMembersSnapshot(),
            expenses = expenses,
            expenseSplits = dao.getAllSplitsSnapshot(),
            settlements = dao.getAllSettlementsSnapshot(),
            exchangeRates = dao.getAllExchangeRatesSnapshot(),
            receiptFiles = receiptFiles
        )
        return BackupSerializer.toJson(payload)
    }

    suspend fun restoreFromBackup(context: Context, payload: BackupPayload) {
        ReceiptStorage.writeFromBase64Map(context, payload.receiptFiles)
        dao.replaceAllData(payload)
    }

    companion object {
        fun computeEqualSplits(
            expenseId: Long,
            amountMinor: Long,
            participantIds: List<Long>
        ): List<ExpenseSplitEntity> {
            return SplitCalculator.computeSplits(
                expenseId = expenseId,
                amountMinor = amountMinor,
                mode = SplitMode.EQUAL,
                orderedParticipantIds = participantIds,
                rawInputs = emptyMap()
            ).splits
        }

        fun calculateBalances(
            members: List<MemberEntity>,
            expensesWithSplits: List<ExpenseWithSplits>,
            settlements: List<SettlementEntity> = emptyList()
        ): List<MemberBalance> {
            val paidMap = mutableMapOf<Long, Long>()
            val shareMap = mutableMapOf<Long, Long>()
            val settledOutMap = mutableMapOf<Long, Long>()
            val settledInMap = mutableMapOf<Long, Long>()

            expensesWithSplits.forEach { entry ->
                val payerId = entry.expense.paidByMemberId
                paidMap[payerId] = (paidMap[payerId] ?: 0L) + entry.expense.amountMinor
                entry.splits.forEach { split ->
                    shareMap[split.memberId] = (shareMap[split.memberId] ?: 0L) + split.shareMinor
                }
            }

            settlements.forEach { s ->
                settledOutMap[s.fromMemberId] = (settledOutMap[s.fromMemberId] ?: 0L) + s.amountMinor
                settledInMap[s.toMemberId] = (settledInMap[s.toMemberId] ?: 0L) + s.amountMinor
            }

            return members.map { member ->
                val paid = paidMap[member.id] ?: 0L
                val share = shareMap[member.id] ?: 0L
                val out = settledOutMap[member.id] ?: 0L
                val incoming = settledInMap[member.id] ?: 0L
                MemberBalance(
                    member = member,
                    totalPaidMinor = paid,
                    totalShareMinor = share,
                    settledOutMinor = out,
                    settledInMinor = incoming,
                    netBalanceMinor = paid - share + out - incoming
                )
            }.sortedByDescending { it.netBalanceMinor }
        }

        fun parseDecimal(raw: String): BigDecimal? {
            val cleaned = raw.trim().replace(",", "")
            if (cleaned.isEmpty()) return BigDecimal.ZERO
            return cleaned.toBigDecimalOrNull()
        }
    }
}

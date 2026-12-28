package com.samfoundsus.splitbuddy.ui.group

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.samfoundsus.splitbuddy.data.ChangeCurrencyResult
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.DeleteMemberResult
import com.samfoundsus.splitbuddy.data.ExpenseCategory
import com.samfoundsus.splitbuddy.data.ExpenseUiItem
import com.samfoundsus.splitbuddy.data.ExpenseWithSplits
import com.samfoundsus.splitbuddy.data.GroupEntity
import com.samfoundsus.splitbuddy.data.GroupSnapshot
import com.samfoundsus.splitbuddy.data.MemberBalance
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.ResolvedRate
import com.samfoundsus.splitbuddy.data.SettlementEntity
import com.samfoundsus.splitbuddy.data.SettlementUiItem
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository
import com.samfoundsus.splitbuddy.data.SplitCalculator
import com.samfoundsus.splitbuddy.data.SplitMode
import com.samfoundsus.splitbuddy.data.SuggestedSettlement
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GroupTab(val title: String) {
    Expenses("Expenses"),
    Balances("Balances"),
    Members("Members")
}

data class GroupNotice(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

data class BlockedMembersDialogState(
    val blocked: List<Pair<MemberEntity, Int>>,
    val deletedCount: Int
)

sealed interface GroupUiState {
    data object Loading : GroupUiState
    data object NotFound : GroupUiState
    data class Success(
        val group: GroupEntity,
        val members: List<MemberEntity>,
        val expenses: List<ExpenseUiItem>,
        val balances: List<MemberBalance>,
        val suggestedSettlements: List<SuggestedSettlement>,
        val settlementHistory: List<SettlementUiItem>,
        val totalSpendMinor: Long
    ) : GroupUiState
}

class GroupViewModel(
    private val groupId: Long,
    private val repository: SplitBuddyRepository
) : ViewModel() {

    private val _notices = MutableSharedFlow<GroupNotice>(extraBufferCapacity = 2)
    val notices: SharedFlow<GroupNotice> = _notices.asSharedFlow()

    private val _blockedMembersDialog = MutableStateFlow<BlockedMembersDialogState?>(null)
    val blockedMembersDialog: StateFlow<BlockedMembersDialogState?> = _blockedMembersDialog.asStateFlow()

    private var lastDeletedExpenses: List<ExpenseWithSplits> = emptyList()
    private var lastDeletedSettlements: List<SettlementEntity> = emptyList()
    private var lastDeletedMembers: List<MemberEntity> = emptyList()

    val uiState: StateFlow<GroupUiState> = combine(
        repository.observeGroup(groupId),
        repository.observeMembers(groupId),
        repository.observeExpensesWithSplits(groupId),
        repository.observeSettlements(groupId)
    ) { group, members, expensesWithSplits, settlements ->
        if (group == null) {
            GroupUiState.NotFound
        } else {
            val memberById = members.associateBy { it.id }
            val expenseItems = expensesWithSplits.map { entry ->
                val participantIds = entry.splits.map { it.memberId }
                val count = entry.splits.size.coerceAtLeast(1)
                ExpenseUiItem(
                    expense = entry.expense,
                    paidBy = memberById[entry.expense.paidByMemberId],
                    participantCount = entry.splits.size,
                    perPersonMinor = entry.expense.amountMinor / count,
                    participantIds = participantIds,
                    splitMode = SplitMode.fromKey(entry.expense.splitMode),
                    category = ExpenseCategory.fromKey(entry.expense.categoryKey)
                )
            }
            val balances = SplitBuddyRepository.calculateBalances(
                members = members,
                expensesWithSplits = expensesWithSplits,
                settlements = settlements
            )
            val suggested = SplitCalculator.suggestSettlements(balances)
            val history = settlements.map { s ->
                SettlementUiItem(
                    settlement = s,
                    fromMember = memberById[s.fromMemberId],
                    toMember = memberById[s.toMemberId]
                )
            }
            val totalSpend = expensesWithSplits.sumOf { it.expense.amountMinor }

            GroupUiState.Success(
                group = group,
                members = members,
                expenses = expenseItems,
                balances = balances,
                suggestedSettlements = suggested,
                settlementHistory = history,
                totalSpendMinor = totalSpend
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GroupUiState.Loading
    )

    suspend fun getGroupSnapshot(): GroupSnapshot? = repository.getGroupSnapshot(groupId)

    fun notifyMessage(message: String) {
        _notices.tryEmit(GroupNotice(message))
    }

    fun dismissBlockedMembersDialog() {
        _blockedMembersDialog.value = null
    }

    fun addMember(name: String, upiId: String = "") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addMember(groupId, trimmed, upiId)
        }
    }

    fun updateMember(member: MemberEntity, newName: String, newUpiId: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateMember(member, trimmed, newUpiId)
        }
    }

    fun deleteMember(member: MemberEntity) {
        viewModelScope.launch {
            when (val result = repository.deleteMemberSafely(member)) {
                is DeleteMemberResult.Deleted -> {
                    lastDeletedMembers = listOf(member)
                    _notices.tryEmit(
                        GroupNotice(
                            message = "${member.name} removed",
                            actionLabel = "Undo",
                            onAction = { undoDeleteMembers() }
                        )
                    )
                }
                is DeleteMemberResult.InUse -> {
                    _blockedMembersDialog.value = BlockedMembersDialogState(
                        blocked = listOf(member to result.refCount),
                        deletedCount = 0
                    )
                }
            }
        }
    }

    fun deleteMembersSafely(members: List<MemberEntity>) {
        if (members.isEmpty()) return
        viewModelScope.launch {
            val outcome = repository.deleteMembersSafely(members)
            if (outcome.deletedMembers.isNotEmpty()) {
                lastDeletedMembers = outcome.deletedMembers
                val label = if (outcome.deletedMembers.size == 1) {
                    "Removed ${outcome.deletedMembers.first().name}"
                } else {
                    "Removed ${outcome.deletedMembers.size} members"
                }
                _notices.tryEmit(
                    GroupNotice(
                        message = label,
                        actionLabel = "Undo",
                        onAction = { undoDeleteMembers() }
                    )
                )
            }
            if (outcome.blockedMembers.isNotEmpty()) {
                _blockedMembersDialog.value = BlockedMembersDialogState(
                    blocked = outcome.blockedMembers,
                    deletedCount = outcome.deletedMembers.size
                )
            }
        }
    }

    private fun undoDeleteMembers() {
        val members = lastDeletedMembers
        if (members.isEmpty()) return
        lastDeletedMembers = emptyList()
        viewModelScope.launch {
            repository.restoreMembers(members)
        }
    }

    fun deleteExpensesWithUndo(expenseIds: Collection<Long>) {
        if (expenseIds.isEmpty()) return
        viewModelScope.launch {
            val snapshot = repository.deleteExpensesWithSnapshot(expenseIds)
            if (snapshot.isEmpty()) return@launch
            lastDeletedExpenses = snapshot
            val label = if (snapshot.size == 1) {
                "Deleted \"${snapshot.first().expense.title}\""
            } else {
                "Deleted ${snapshot.size} expenses"
            }
            _notices.tryEmit(
                GroupNotice(
                    message = label,
                    actionLabel = "Undo",
                    onAction = { undoDeleteExpenses() }
                )
            )
        }
    }

    private fun undoDeleteExpenses() {
        val snapshot = lastDeletedExpenses
        if (snapshot.isEmpty()) return
        lastDeletedExpenses = emptyList()
        viewModelScope.launch {
            repository.restoreExpensesWithSplits(snapshot)
        }
    }

    suspend fun resolveExchangeRate(fromCode: String, toCode: String, preferLive: Boolean = true): ResolvedRate? {
        return repository.resolveExchangeRate(fromCode, toCode, preferLive)
    }

    fun recordSettlement(
        fromMemberId: Long,
        toMemberId: Long,
        originalAmountMinor: Long,
        currencyCode: String,
        exchangeRate: Double,
        note: String,
        dateMillis: Long
    ) {
        val current = (uiState.value as? GroupUiState.Success) ?: return
        if (originalAmountMinor <= 0L || fromMemberId == toMemberId || exchangeRate <= 0.0) return

        val baseCurrency = current.group.currencyCode
        val baseAmountMinor = CurrencyFormatter.convertMinor(
            originalMinor = originalAmountMinor,
            fromCurrency = currencyCode,
            toCurrency = baseCurrency,
            rate = exchangeRate
        )
        val fromName = current.members.firstOrNull { it.id == fromMemberId }?.name ?: "Member"
        val toName = current.members.firstOrNull { it.id == toMemberId }?.name ?: "Member"
        viewModelScope.launch {
            repository.recordSettlement(
                groupId = groupId,
                fromMemberId = fromMemberId,
                toMemberId = toMemberId,
                baseAmountMinor = baseAmountMinor,
                originalAmountMinor = originalAmountMinor,
                currencyCode = currencyCode,
                exchangeRate = exchangeRate,
                dateMillis = dateMillis,
                note = note
            )
            _notices.tryEmit(
                GroupNotice(
                    "Recorded ${CurrencyFormatter.formatMinor(originalAmountMinor, currencyCode)} from $fromName to $toName"
                )
            )
        }
    }

    fun undoSettlement(item: SettlementUiItem) {
        deleteSettlementsWithUndo(listOf(item.settlement.id))
    }

    fun deleteSettlementsWithUndo(settlementIds: Collection<Long>) {
        if (settlementIds.isEmpty()) return
        val current = (uiState.value as? GroupUiState.Success)
        viewModelScope.launch {
            val snapshot = repository.deleteSettlementsWithSnapshot(settlementIds)
            if (snapshot.isEmpty()) return@launch
            lastDeletedSettlements = snapshot
            val label = if (snapshot.size == 1) {
                val s = snapshot.first()
                val cur = s.currencyCode.ifBlank { current?.group?.currencyCode ?: "INR" }
                val amt = if (s.originalAmountMinor > 0L) s.originalAmountMinor else s.amountMinor
                "Removed ${CurrencyFormatter.formatMinor(amt, cur)} payment"
            } else {
                "Removed ${snapshot.size} payments"
            }
            _notices.tryEmit(
                GroupNotice(
                    message = label,
                    actionLabel = "Undo",
                    onAction = { undoDeleteSettlements() }
                )
            )
        }
    }

    private fun undoDeleteSettlements() {
        val snapshot = lastDeletedSettlements
        if (snapshot.isEmpty()) return
        lastDeletedSettlements = emptyList()
        viewModelScope.launch {
            repository.restoreSettlements(snapshot)
        }
    }

    fun updateGroup(name: String, currencyCode: String, categoryKey: String) {
        val current = (uiState.value as? GroupUiState.Success)?.group ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            if (currencyCode.equals(current.currencyCode, ignoreCase = true)) {
                repository.updateGroupDetails(current, trimmed, categoryKey)
            } else {
                when (val result = repository.changeGroupBaseCurrency(current, trimmed, categoryKey, currencyCode)) {
                    ChangeCurrencyResult.Success -> {
                        _notices.tryEmit(GroupNotice("Updated base currency to ${currencyCode.uppercase()}"))
                    }
                    is ChangeCurrencyResult.MissingRate -> {
                        _notices.tryEmit(
                            GroupNotice(
                                "No exchange rate available for ${result.fromCode} → ${result.toCode}. Connect online and try again."
                            )
                        )
                    }
                }
            }
        }
    }

    fun deleteGroup(onDeleted: () -> Unit) {
        val current = (uiState.value as? GroupUiState.Success)?.group ?: return
        viewModelScope.launch {
            repository.deleteGroup(current)
            onDeleted()
        }
    }

    companion object {
        fun factory(
            groupId: Long,
            repository: SplitBuddyRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return GroupViewModel(groupId, repository) as T
            }
        }
    }
}

package com.samfoundsus.splitbuddy.ui.expense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.ExpenseCategory
import com.samfoundsus.splitbuddy.data.ExpenseEntity
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository
import com.samfoundsus.splitbuddy.data.SplitCalculator
import com.samfoundsus.splitbuddy.data.SplitComputationResult
import com.samfoundsus.splitbuddy.data.SplitMode
import com.samfoundsus.splitbuddy.data.SupportedCurrencies
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

data class AddEditExpenseUiState(
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    val baseCurrencyCode: String = "INR",
    val entryCurrencyCode: String = "INR",
    val rateInput: String = "1",
    val rateDate: String? = null,
    val isLiveRate: Boolean = false,
    val isCustomRate: Boolean = false,
    val isFetchingRate: Boolean = false,
    val rateError: String? = null,
    val groupName: String = "",
    val members: List<MemberEntity> = emptyList(),
    val amountInput: String = "",
    val titleInput: String = "",
    val paidByMemberId: Long? = null,
    val splitMode: SplitMode = SplitMode.EQUAL,
    val selectedParticipantIds: Set<Long> = emptySet(),
    val exactInputs: Map<Long, String> = emptyMap(),
    val percentInputs: Map<Long, String> = emptyMap(),
    val shareInputs: Map<Long, String> = emptyMap(),
    val dateMillis: Long = System.currentTimeMillis(),
    val categoryKey: String = ExpenseCategory.OTHER.key,
    val receiptPath: String? = null,
    val amountError: String? = null,
    val titleError: String? = null,
    val splitError: String? = null,
    val isSaving: Boolean = false
) {
    val currencyCode: String get() = entryCurrencyCode

    val needsConversion: Boolean
        get() = !entryCurrencyCode.equals(baseCurrencyCode, ignoreCase = true)

    fun parsedExchangeRate(): Double? {
        if (!needsConversion) return 1.0
        return rateInput.trim().replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 && !it.isNaN() }
    }

    fun currentInputsMap(): Map<Long, String> = when (splitMode) {
        SplitMode.EQUAL -> emptyMap()
        SplitMode.EXACT -> exactInputs
        SplitMode.PERCENTAGE -> percentInputs
        SplitMode.SHARES -> shareInputs
    }

    fun previewComputation(): SplitComputationResult? {
        val originalMinor = CurrencyFormatter.parseToMinor(amountInput, entryCurrencyCode) ?: return null
        val orderedIds = selectedParticipantIds.sorted()
        if (orderedIds.isEmpty()) return SplitComputationResult(emptyList(), "Include at least one member")
        val rawMap = currentInputsMap().mapValues { (_, str) ->
            SplitBuddyRepository.parseDecimal(str) ?: BigDecimal.ZERO
        }
        return SplitCalculator.computeSplits(
            expenseId = 0L,
            amountMinor = originalMinor,
            mode = splitMode,
            orderedParticipantIds = orderedIds,
            rawInputs = rawMap,
            currencyCode = entryCurrencyCode
        )
    }

    fun totalPercentage(): BigDecimal {
        return selectedParticipantIds.fold(BigDecimal.ZERO) { acc, id ->
            acc.add(SplitBuddyRepository.parseDecimal(percentInputs[id].orEmpty()) ?: BigDecimal.ZERO)
        }
    }

    fun totalExactMinor(): Long {
        val decimals = SupportedCurrencies.byCode(entryCurrencyCode).decimals
        val factor = BigDecimal.TEN.pow(decimals)
        return selectedParticipantIds.sumOf { id ->
            val major = SplitBuddyRepository.parseDecimal(exactInputs[id].orEmpty()) ?: BigDecimal.ZERO
            major.multiply(factor).setScale(0, RoundingMode.HALF_UP).toLong()
        }
    }

    fun totalShares(): BigDecimal {
        return selectedParticipantIds.fold(BigDecimal.ZERO) { acc, id ->
            acc.add(SplitBuddyRepository.parseDecimal(shareInputs[id].orEmpty()) ?: BigDecimal.ZERO)
        }
    }
}

class AddEditExpenseViewModel(
    private val groupId: Long,
    private val expenseId: Long?,
    private val repository: SplitBuddyRepository
) : ViewModel() {

    private var existingExpense: ExpenseEntity? = null
    private var rateFetchJob: Job? = null

    private val _uiState = MutableStateFlow(AddEditExpenseUiState())
    val uiState: StateFlow<AddEditExpenseUiState> = _uiState.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val group = repository.getGroupById(groupId)
            val members = repository.observeMembers(groupId).first()
            val baseCurrency = group?.currencyCode?.uppercase() ?: "INR"

            val defaultShares = members.associate { it.id to "1" }

            if (expenseId != null && expenseId > 0L) {
                val withSplits = repository.getExpenseWithSplits(expenseId)
                if (withSplits != null) {
                    val exp = withSplits.expense
                    existingExpense = exp
                    val entryCurrency = exp.currencyCode.ifBlank { baseCurrency }.uppercase()
                    val origMinor = if (exp.originalAmountMinor > 0L) exp.originalAmountMinor else exp.amountMinor
                    val savedRate = if (exp.exchangeRate > 0.0) exp.exchangeRate else 1.0
                    val isForeign = !entryCurrency.equals(baseCurrency, ignoreCase = true)

                    val mode = SplitMode.fromKey(exp.splitMode)
                    val selectedIds = withSplits.splits.map { it.memberId }.toSet()

                    val exactMap = mutableMapOf<Long, String>()
                    val pctMap = mutableMapOf<Long, String>()
                    val shareMap = defaultShares.toMutableMap()

                    when (mode) {
                        SplitMode.EXACT -> withSplits.splits.forEach { s ->
                            exactMap[s.memberId] = formatCleanNumber(s.inputValue, s.shareMinor, entryCurrency)
                        }
                        SplitMode.PERCENTAGE -> withSplits.splits.forEach { s ->
                            pctMap[s.memberId] = formatTrimmedDouble(s.inputValue)
                        }
                        SplitMode.SHARES -> withSplits.splits.forEach { s ->
                            shareMap[s.memberId] = if (s.inputValue > 0.0) {
                                formatTrimmedDouble(s.inputValue)
                            } else {
                                "1"
                            }
                        }
                        SplitMode.EQUAL -> Unit
                    }

                    _uiState.value = AddEditExpenseUiState(
                        isLoading = false,
                        isEditing = true,
                        baseCurrencyCode = baseCurrency,
                        entryCurrencyCode = entryCurrency,
                        rateInput = CurrencyFormatter.formatRate(savedRate),
                        rateDate = null,
                        isLiveRate = false,
                        isCustomRate = isForeign,
                        groupName = group?.name.orEmpty(),
                        members = members,
                        amountInput = CurrencyFormatter.minorToEditableString(origMinor, entryCurrency),
                        titleInput = exp.title,
                        paidByMemberId = exp.paidByMemberId,
                        splitMode = mode,
                        selectedParticipantIds = selectedIds,
                        exactInputs = exactMap,
                        percentInputs = pctMap,
                        shareInputs = shareMap,
                        dateMillis = exp.dateMillis,
                        categoryKey = ExpenseCategory.fromKey(exp.categoryKey).key,
                        receiptPath = exp.receiptPath
                    )
                    return@launch
                }
            }

            _uiState.value = AddEditExpenseUiState(
                isLoading = false,
                isEditing = false,
                baseCurrencyCode = baseCurrency,
                entryCurrencyCode = baseCurrency,
                rateInput = "1",
                groupName = group?.name.orEmpty(),
                members = members,
                paidByMemberId = members.firstOrNull()?.id,
                selectedParticipantIds = members.map { it.id }.toSet(),
                shareInputs = defaultShares,
                dateMillis = System.currentTimeMillis()
            )
        }
    }

    fun onEntryCurrencyChanged(newCurrency: String) {
        val code = newCurrency.uppercase()
        val state = _uiState.value
        if (code == state.entryCurrencyCode) return

        val decimals = SupportedCurrencies.byCode(code).decimals
        val refilteredAmount = filterDecimalInput(state.amountInput, decimals, maxIntDigits = 9)

        if (code == state.baseCurrencyCode) {
            rateFetchJob?.cancel()
            _uiState.update {
                it.copy(
                    entryCurrencyCode = code,
                    amountInput = refilteredAmount,
                    rateInput = "1",
                    rateDate = null,
                    isLiveRate = false,
                    isCustomRate = false,
                    isFetchingRate = false,
                    rateError = null,
                    splitError = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                entryCurrencyCode = code,
                amountInput = refilteredAmount,
                rateInput = "",
                rateDate = null,
                isLiveRate = false,
                isCustomRate = false,
                rateError = null,
                splitError = null
            )
        }
        fetchRate(fromCode = code, toCode = state.baseCurrencyCode, preferLive = true)
    }

    fun onRefreshRate() {
        val state = _uiState.value
        if (!state.needsConversion) return
        fetchRate(state.entryCurrencyCode, state.baseCurrencyCode, preferLive = true)
    }

    fun onRateInputChanged(raw: String) {
        val filtered = filterDecimalInput(raw, maxDecimals = 8, maxIntDigits = 9)
        _uiState.update {
            it.copy(
                rateInput = filtered,
                isCustomRate = true,
                isLiveRate = false,
                rateError = null
            )
        }
    }

    private fun fetchRate(fromCode: String, toCode: String, preferLive: Boolean) {
        rateFetchJob?.cancel()
        rateFetchJob = viewModelScope.launch {
            _uiState.update { it.copy(isFetchingRate = true, rateError = null) }
            val resolved = repository.resolveExchangeRate(fromCode, toCode, preferLive = preferLive)
            if (resolved != null) {
                _uiState.update {
                    it.copy(
                        rateInput = CurrencyFormatter.formatRate(resolved.rate),
                        rateDate = resolved.rateDate,
                        isLiveRate = resolved.isLive,
                        isCustomRate = false,
                        isFetchingRate = false,
                        rateError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isFetchingRate = false,
                        rateError = "No rate available offline. Enter one manually to continue."
                    )
                }
            }
        }
    }

    fun onAmountChanged(raw: String) {
        val decimals = SupportedCurrencies.byCode(_uiState.value.entryCurrencyCode).decimals
        val filtered = filterDecimalInput(raw, decimals, maxIntDigits = 9)
        _uiState.update { it.copy(amountInput = filtered, amountError = null, splitError = null) }
    }

    fun onTitleChanged(value: String) {
        _uiState.update { it.copy(titleInput = value.take(60), titleError = null) }
    }

    fun onPayerSelected(memberId: Long) {
        _uiState.update { it.copy(paidByMemberId = memberId) }
    }

    fun onSplitModeChanged(newMode: SplitMode) {
        _uiState.update { state ->
            val nextShares = if (newMode == SplitMode.SHARES && state.shareInputs.isEmpty()) {
                state.members.associate { it.id to "1" }
            } else {
                state.shareInputs
            }
            val nextPct = if (newMode == SplitMode.PERCENTAGE && state.percentInputs.values.all { it.isBlank() }) {
                distributeEqualPercentStrings(state.selectedParticipantIds.sorted())
            } else {
                state.percentInputs
            }
            val nextExact = if (newMode == SplitMode.EXACT && state.exactInputs.values.all { it.isBlank() }) {
                val origMinor = CurrencyFormatter.parseToMinor(state.amountInput, state.entryCurrencyCode)
                if (origMinor != null && state.selectedParticipantIds.isNotEmpty()) {
                    SplitCalculator.computeSplits(
                        expenseId = 0L,
                        amountMinor = origMinor,
                        mode = SplitMode.EQUAL,
                        orderedParticipantIds = state.selectedParticipantIds.sorted()
                    ).splits.associate {
                        it.memberId to CurrencyFormatter.minorToEditableString(it.shareMinor, state.entryCurrencyCode)
                    }
                } else {
                    state.exactInputs
                }
            } else {
                state.exactInputs
            }

            state.copy(
                splitMode = newMode,
                exactInputs = nextExact,
                percentInputs = nextPct,
                shareInputs = nextShares,
                splitError = null
            )
        }
    }

    fun onMemberInputChanged(memberId: Long, raw: String) {
        _uiState.update { state ->
            when (state.splitMode) {
                SplitMode.EXACT -> {
                    val decimals = SupportedCurrencies.byCode(state.entryCurrencyCode).decimals
                    val filtered = filterDecimalInput(raw, decimals, maxIntDigits = 9)
                    state.copy(
                        exactInputs = state.exactInputs + (memberId to filtered),
                        splitError = null
                    )
                }
                SplitMode.PERCENTAGE -> {
                    val filtered = filterDecimalInput(raw, maxDecimals = 2, maxIntDigits = 3)
                    state.copy(
                        percentInputs = state.percentInputs + (memberId to filtered),
                        splitError = null
                    )
                }
                SplitMode.SHARES -> {
                    val filtered = filterDecimalInput(raw, maxDecimals = 2, maxIntDigits = 4)
                    state.copy(
                        shareInputs = state.shareInputs + (memberId to filtered),
                        splitError = null
                    )
                }
                SplitMode.EQUAL -> state
            }
        }
    }

    fun onParticipantToggled(memberId: Long) {
        _uiState.update { state ->
            val updated = state.selectedParticipantIds.toMutableSet()
            if (updated.contains(memberId)) {
                updated.remove(memberId)
            } else {
                updated.add(memberId)
            }
            val updatedShares = if (state.shareInputs[memberId].isNullOrBlank() && memberId in updated) {
                state.shareInputs + (memberId to "1")
            } else {
                state.shareInputs
            }
            state.copy(
                selectedParticipantIds = updated,
                shareInputs = updatedShares,
                splitError = null
            )
        }
    }

    fun onSelectAllParticipants() {
        _uiState.update { state ->
            state.copy(
                selectedParticipantIds = state.members.map { it.id }.toSet(),
                splitError = null
            )
        }
    }

    fun onAutoBalanceCurrentMode() {
        _uiState.update { state ->
            val ordered = state.selectedParticipantIds.sorted()
            if (ordered.isEmpty()) return@update state
            when (state.splitMode) {
                SplitMode.PERCENTAGE -> state.copy(
                    percentInputs = distributeEqualPercentStrings(ordered),
                    splitError = null
                )
                SplitMode.EXACT -> {
                    val origMinor = CurrencyFormatter.parseToMinor(state.amountInput, state.entryCurrencyCode)
                        ?: return@update state
                    val equal = SplitCalculator.computeSplits(0L, origMinor, SplitMode.EQUAL, ordered).splits
                    state.copy(
                        exactInputs = equal.associate {
                            it.memberId to CurrencyFormatter.minorToEditableString(it.shareMinor, state.entryCurrencyCode)
                        },
                        splitError = null
                    )
                }
                SplitMode.SHARES -> state.copy(
                    shareInputs = ordered.associateWith { "1" },
                    splitError = null
                )
                SplitMode.EQUAL -> state
            }
        }
    }

    fun onDateSelected(dateMillis: Long) {
        _uiState.update { it.copy(dateMillis = dateMillis) }
    }

    fun onCategorySelected(category: ExpenseCategory) {
        _uiState.update { it.copy(categoryKey = category.key) }
    }

    fun onReceiptAttached(fileName: String) {
        _uiState.update { it.copy(receiptPath = fileName) }
    }

    fun onReceiptRemoved() {
        _uiState.update { it.copy(receiptPath = null) }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        val originalMinor = CurrencyFormatter.parseToMinor(state.amountInput, state.entryCurrencyCode)
        val trimmedTitle = state.titleInput.trim()

        val amountErr = if (originalMinor == null || originalMinor <= 0L) "Enter a valid amount" else null
        val titleErr = if (trimmedTitle.isEmpty()) "Add a short description" else null
        val payerId = state.paidByMemberId ?: state.members.firstOrNull()?.id

        val exchangeRate = state.parsedExchangeRate()
        val rateErr = if (state.needsConversion && exchangeRate == null) {
            "Enter a valid exchange rate greater than 0"
        } else {
            null
        }

        val splitResult = if (originalMinor != null && originalMinor > 0L) {
            val rawMap = state.currentInputsMap().mapValues { (_, str) ->
                SplitBuddyRepository.parseDecimal(str) ?: BigDecimal.ZERO
            }
            SplitCalculator.computeSplits(
                expenseId = existingExpense?.id ?: 0L,
                amountMinor = originalMinor,
                mode = state.splitMode,
                orderedParticipantIds = state.selectedParticipantIds.sorted(),
                rawInputs = rawMap,
                currencyCode = state.entryCurrencyCode
            )
        } else {
            SplitComputationResult(emptyList(), null)
        }

        val splitErr = splitResult.error
            ?: if (state.selectedParticipantIds.isEmpty()) "Include at least one member" else null

        if (amountErr != null || titleErr != null || rateErr != null || splitErr != null || payerId == null || exchangeRate == null) {
            _uiState.update {
                it.copy(
                    amountError = amountErr,
                    titleError = titleErr,
                    rateError = rateErr,
                    splitError = splitErr
                )
            }
            return
        }

        // Convert total & split shares cleanly into the group's base currency with zero drift
        val baseAmountMinor = CurrencyFormatter.convertMinor(
            originalMinor = originalMinor!!,
            fromCurrency = state.entryCurrencyCode,
            toCurrency = state.baseCurrencyCode,
            rate = exchangeRate
        )
        val baseSplits = if (state.needsConversion) {
            SplitCalculator.convertSplitsToBase(
                expenseId = existingExpense?.id ?: 0L,
                originalSplits = splitResult.splits,
                convertedBaseTotalMinor = baseAmountMinor
            )
        } else {
            splitResult.splits
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val existing = existingExpense
            if (existing != null) {
                repository.updateExpense(
                    expense = existing,
                    title = trimmedTitle,
                    baseAmountMinor = baseAmountMinor,
                    originalAmountMinor = originalMinor,
                    currencyCode = state.entryCurrencyCode,
                    exchangeRate = exchangeRate,
                    paidByMemberId = payerId,
                    splitMode = state.splitMode,
                    categoryKey = state.categoryKey,
                    receiptPath = state.receiptPath,
                    baseSplits = baseSplits,
                    dateMillis = state.dateMillis
                )
            } else {
                repository.addExpense(
                    groupId = groupId,
                    title = trimmedTitle,
                    baseAmountMinor = baseAmountMinor,
                    originalAmountMinor = originalMinor,
                    currencyCode = state.entryCurrencyCode,
                    exchangeRate = exchangeRate,
                    paidByMemberId = payerId,
                    splitMode = state.splitMode,
                    categoryKey = state.categoryKey,
                    receiptPath = state.receiptPath,
                    baseSplits = baseSplits,
                    dateMillis = state.dateMillis
                )
            }
            onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val existing = existingExpense ?: return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.deleteExpense(existing.id)
            onDeleted()
        }
    }

    private fun distributeEqualPercentStrings(orderedIds: List<Long>): Map<Long, String> {
        if (orderedIds.isEmpty()) return emptyMap()
        val totalBps = 10_000L
        val base = totalBps / orderedIds.size
        val rem = totalBps % orderedIds.size
        return orderedIds.mapIndexed { idx, id ->
            val bps = base + if (idx < rem) 1L else 0L
            val bd = BigDecimal.valueOf(bps).divide(BigDecimal(100))
            id to bd.stripTrailingZeros().toPlainString()
        }.toMap()
    }

    private fun formatTrimmedDouble(value: Double): String {
        if (value == 0.0) return "0"
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    private fun formatCleanNumber(inputValue: Double, fallbackMinor: Long, currencyCode: String): String {
        return if (inputValue > 0.0) {
            formatTrimmedDouble(inputValue)
        } else {
            CurrencyFormatter.minorToEditableString(fallbackMinor, currencyCode)
        }
    }

    private fun filterDecimalInput(raw: String, maxDecimals: Int, maxIntDigits: Int): String {
        val builder = StringBuilder()
        var hasDot = false
        var decimalsCount = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (hasDot) {
                        if (decimalsCount < maxDecimals) {
                            builder.append(ch)
                            decimalsCount++
                        }
                    } else if (builder.length < maxIntDigits) {
                        builder.append(ch)
                    }
                }
                ch == '.' && maxDecimals > 0 && !hasDot -> {
                    if (builder.isEmpty()) builder.append('0')
                    builder.append('.')
                    hasDot = true
                }
            }
        }
        return builder.toString()
    }

    companion object {
        fun factory(
            groupId: Long,
            expenseId: Long?,
            repository: SplitBuddyRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AddEditExpenseViewModel(groupId, expenseId, repository) as T
            }
        }
    }
}

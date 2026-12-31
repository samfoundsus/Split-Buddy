package com.samfoundsus.splitbuddy.ui.group

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.ExpenseCategory
import com.samfoundsus.splitbuddy.data.ExpenseUiItem
import com.samfoundsus.splitbuddy.data.SplitMode
import com.samfoundsus.splitbuddy.ui.components.AppIcons
import com.samfoundsus.splitbuddy.ui.components.CompactEmptyState
import com.samfoundsus.splitbuddy.ui.components.ExpenseCategoryBadge
import com.samfoundsus.splitbuddy.ui.components.ExpressiveChip
import com.samfoundsus.splitbuddy.ui.components.GroupedItemPosition
import com.samfoundsus.splitbuddy.ui.components.SpringClickableCard
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ExpenseDateFilter(val label: String) {
    ALL("All dates"),
    TODAY("Today"),
    LAST_7("Last 7 days"),
    LAST_30("Last 30 days"),
    THIS_MONTH("This month")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpensesTab(
    state: GroupUiState.Success,
    selectedExpenseIds: Set<Long>,
    onExpenseClick: (Long) -> Unit,
    onExpenseLongClick: (Long) -> Unit,
    onAddExpenseClick: () -> Unit,
    onAddMemberClick: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMemberId by remember { mutableStateOf<Long?>(null) }
    var filterCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var filterDate by remember { mutableStateOf(ExpenseDateFilter.ALL) }

    var showMemberMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }

    if (state.expenses.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = 32.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            if (state.members.isEmpty()) {
                CompactEmptyState(
                    icon = AppIcons.PersonAdd,
                    message = "Add people to this group before logging expenses.",
                    actionLabel = "Add a member",
                    actionIcon = AppIcons.PersonAdd,
                    actionTestTag = "empty_expenses_add_member_button",
                    onAction = onAddMemberClick
                )
            } else {
                CompactEmptyState(
                    icon = AppIcons.ReceiptLong,
                    message = stringResource(R.string.empty_expenses_body),
                    actionLabel = "Add first expense",
                    actionIcon = AppIcons.Add,
                    actionTestTag = "empty_expenses_add_button",
                    onAction = onAddExpenseClick
                )
            }
        }
        return
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        filterMemberId != null ||
        filterCategory != null ||
        filterDate != ExpenseDateFilter.ALL

    val filteredExpenses = remember(
        state.expenses,
        searchQuery,
        filterMemberId,
        filterCategory,
        filterDate
    ) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        val now = Calendar.getInstance()
        state.expenses.filter { item ->
            val matchesQuery = q.isEmpty() || item.expense.title.lowercase(Locale.getDefault()).contains(q)
            val matchesMember = filterMemberId == null ||
                item.expense.paidByMemberId == filterMemberId ||
                item.participantIds.contains(filterMemberId)
            val matchesCategory = filterCategory == null || item.category == filterCategory
            val matchesDate = matchesDateFilter(item.expense.dateMillis, filterDate, now)
            matchesQuery && matchesMember && matchesCategory && matchesDate
        }
    }

    val selectedMemberName = remember(state.members, filterMemberId) {
        state.members.firstOrNull { it.id == filterMemberId }?.name
    }

    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        item(key = "expense_search_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search expenses") },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        ExpressiveChip(
                            label = selectedMemberName ?: "Member",
                            selected = filterMemberId != null,
                            leadingIcon = AppIcons.Person,
                            onClick = { showMemberMenu = true },
                            testTag = "filter_member_chip"
                        )
                        DropdownMenu(
                            expanded = showMemberMenu,
                            onDismissRequest = { showMemberMenu = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("All members") },
                                onClick = {
                                    filterMemberId = null
                                    showMemberMenu = false
                                }
                            )
                            state.members.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text(member.name) },
                                    onClick = {
                                        filterMemberId = member.id
                                        showMemberMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        ExpressiveChip(
                            label = filterCategory?.label ?: "Category",
                            selected = filterCategory != null,
                            leadingIcon = AppIcons.Category,
                            onClick = { showCategoryMenu = true },
                            testTag = "filter_category_chip"
                        )
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("All categories") },
                                onClick = {
                                    filterCategory = null
                                    showCategoryMenu = false
                                }
                            )
                            ExpenseCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.label) },
                                    onClick = {
                                        filterCategory = cat
                                        showCategoryMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Box {
                        ExpressiveChip(
                            label = if (filterDate == ExpenseDateFilter.ALL) "Date" else filterDate.label,
                            selected = filterDate != ExpenseDateFilter.ALL,
                            leadingIcon = AppIcons.CalendarToday,
                            onClick = { showDateMenu = true },
                            testTag = "filter_date_chip"
                        )
                        DropdownMenu(
                            expanded = showDateMenu,
                            onDismissRequest = { showDateMenu = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            ExpenseDateFilter.entries.forEach { df ->
                                DropdownMenuItem(
                                    text = { Text(df.label) },
                                    onClick = {
                                        filterDate = df
                                        showDateMenu = false
                                    }
                                )
                            }
                        }
                    }

                    if (hasActiveFilters) {
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                filterMemberId = null
                                filterCategory = null
                                filterDate = ExpenseDateFilter.ALL
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Clear")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        if (filteredExpenses.isEmpty()) {
            item(key = "no_filter_matches") {
                CompactEmptyState(
                    icon = AppIcons.SearchOff,
                    message = "No expenses match your filters.",
                    actionLabel = "Clear filters",
                    actionTestTag = "clear_expense_filters_button",
                    onAction = {
                        searchQuery = ""
                        filterMemberId = null
                        filterCategory = null
                        filterDate = ExpenseDateFilter.ALL
                    }
                )
            }
        } else {
            itemsIndexed(
                items = filteredExpenses,
                key = { _, item -> item.expense.id }
            ) { index, item ->
                val isSelected = selectedExpenseIds.contains(item.expense.id)
                val position = GroupedItemPosition.forIndex(index, filteredExpenses.size)
                ExpenseCard(
                    item = item,
                    currencyCode = state.group.currencyCode,
                    position = position,
                    isSelected = isSelected,
                    onClick = { onExpenseClick(item.expense.id) },
                    onLongClick = { onExpenseLongClick(item.expense.id) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = fadeSpec,
                        placementSpec = placementSpec,
                        fadeOutSpec = fadeSpec
                    )
                )
            }
        }
    }
}

private fun matchesDateFilter(dateMillis: Long, filter: ExpenseDateFilter, now: Calendar): Boolean {
    if (filter == ExpenseDateFilter.ALL) return true
    val target = Calendar.getInstance().apply { timeInMillis = dateMillis }
    return when (filter) {
        ExpenseDateFilter.ALL -> true
        ExpenseDateFilter.TODAY ->
            target.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
        ExpenseDateFilter.LAST_7 ->
            dateMillis >= now.timeInMillis - 7L * 24L * 60L * 60L * 1000L
        ExpenseDateFilter.LAST_30 ->
            dateMillis >= now.timeInMillis - 30L * 24L * 60L * 60L * 1000L
        ExpenseDateFilter.THIS_MONTH ->
            target.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                target.get(Calendar.MONTH) == now.get(Calendar.MONTH)
    }
}

@Composable
private fun ExpenseCard(
    item: ExpenseUiItem,
    currencyCode: String,
    position: GroupedItemPosition,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val dateLabel = remember(item.expense.dateMillis) {
        dateFormatter.format(Date(item.expense.dateMillis))
    }

    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }

    SpringClickableCard(
        onClick = onClick,
        onLongClick = onLongClick,
        border = border,
        position = position,
        containerColor = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("expense_card_${item.expense.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    ExpenseCategoryBadge(category = item.category)
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = item.expense.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!item.expense.receiptPath.isNullOrBlank()) {
                        Icon(
                            imageVector = AppIcons.AttachFile,
                            contentDescription = "Has receipt photo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val payerName = item.paidBy?.name ?: "Someone"
                val splitText = if (item.participantCount == 1) {
                    "for 1 person"
                } else {
                    "split ${item.participantCount} ways"
                }
                Text(
                    text = "Paid by $payerName • $splitText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val entryCurrency = item.expense.currencyCode.ifBlank { currencyCode }
                val isForeign = !entryCurrency.equals(currencyCode, ignoreCase = true)
                val metaLine = buildList {
                    add(item.category.label)
                    add(dateLabel)
                    if (isForeign && item.expense.originalAmountMinor > 0L) {
                        add(CurrencyFormatter.formatMinor(item.expense.originalAmountMinor, entryCurrency))
                    }
                }.joinToString(" • ")
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatMinor(item.expense.amountMinor, currencyCode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                val modeCaption = when (item.splitMode) {
                    SplitMode.EQUAL ->
                        "${CurrencyFormatter.formatMinor(item.perPersonMinor, currencyCode)} ea"
                    SplitMode.EXACT -> "exact split"
                    SplitMode.PERCENTAGE -> "% split"
                    SplitMode.SHARES -> "by shares"
                }
                Text(
                    text = modeCaption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

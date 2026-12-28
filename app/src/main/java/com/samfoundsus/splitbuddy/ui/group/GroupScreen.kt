package com.samfoundsus.splitbuddy.ui.group

import com.samfoundsus.splitbuddy.ui.components.AppIcons

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.GroupExporter
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.ui.components.ConfirmDeleteDialog
import com.samfoundsus.splitbuddy.ui.components.ExportSummarySheet
import com.samfoundsus.splitbuddy.ui.components.ExpressivePressInteractionScale
import com.samfoundsus.splitbuddy.ui.components.GroupCategoryBadge
import com.samfoundsus.splitbuddy.ui.components.GroupEditorSheet
import com.samfoundsus.splitbuddy.ui.components.MemberNameDialog
import kotlinx.coroutines.launch

@Composable
fun GroupScreen(
    viewModel: GroupViewModel,
    onBackClick: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onEditExpenseClick: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val blockedDialog by viewModel.blockedMembersDialog.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(GroupTab.Expenses) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showEditGroupSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var showDeleteGroupDialog by remember { mutableStateOf(false) }
    var pendingCurrencyChange by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var memberToEdit by remember { mutableStateOf<MemberEntity?>(null) }
    var memberToDelete by remember { mutableStateOf<MemberEntity?>(null) }

    // Multi-select sets
    var selectedExpenseIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedSettlementIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedMemberIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showConfirmBulkDelete by remember { mutableStateOf(false) }

    val inSelectionMode = selectedExpenseIds.isNotEmpty() ||
        selectedSettlementIds.isNotEmpty() ||
        selectedMemberIds.isNotEmpty()

    fun clearAllSelection() {
        selectedExpenseIds = emptySet()
        selectedSettlementIds = emptySet()
        selectedMemberIds = emptySet()
    }

    // Back exits selection mode first
    BackHandler(enabled = inSelectionMode) {
        clearAllSelection()
    }

    // Clear selection when switching tabs
    LaunchedEffect(selectedTab) {
        clearAllSelection()
    }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            val result = snackbarHostState.showSnackbar(
                message = notice.message,
                actionLabel = notice.actionLabel,
                duration = if (notice.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                notice.onAction?.invoke()
            }
        }
    }

    val fabInteraction = remember { MutableInteractionSource() }
    val fabScale = ExpressivePressInteractionScale(fabInteraction, pressedScale = 0.93f)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            val currentState = uiState as? GroupUiState.Success
            val showFab = !inSelectionMode && currentState != null && when (selectedTab) {
                GroupTab.Expenses -> currentState.expenses.isNotEmpty()
                GroupTab.Balances -> currentState.members.isNotEmpty() && currentState.expenses.isNotEmpty()
                GroupTab.Members -> currentState.members.isNotEmpty()
            }
            AnimatedVisibility(
                visible = showFab,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
            ) {
                val isMembersTab = selectedTab == GroupTab.Members
                ExtendedFloatingActionButton(
                    onClick = {
                        if (isMembersTab) {
                            showAddMemberDialog = true
                        } else if (currentState?.members?.isEmpty() == true) {
                            selectedTab = GroupTab.Members
                            showAddMemberDialog = true
                        } else {
                            onAddExpenseClick()
                        }
                    },
                    interactionSource = fabInteraction,
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 4.dp,
                        pressedElevation = 8.dp
                    ),
                    icon = {
                        Icon(
                            imageVector = if (isMembersTab) AppIcons.PersonAdd else AppIcons.Add,
                            contentDescription = if (isMembersTab) "Add member" else "Add expense",
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    text = {
                        Text(
                            text = if (isMembersTab) "Add member" else "Add expense",
                            style = MaterialTheme.typography.titleSmall
                        )
                    },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(58.dp)
                        .graphicsLayer {
                            scaleX = fabScale
                            scaleY = fabScale
                        }
                        .testTag(if (isMembersTab) "add_member_fab" else "add_expense_fab")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (val state = uiState) {
                GroupUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                GroupUiState.NotFound -> {
                    LaunchedEffect(Unit) { onBackClick() }
                }

                is GroupUiState.Success -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 640.dp)
                    ) {
                        // Top bar (Contextual selection mode OR normal group header)
                        AnimatedContent(
                            targetState = inSelectionMode,
                            transitionSpec = {
                                fadeIn(spring(stiffness = Spring.StiffnessMedium)) togetherWith
                                    fadeOut(spring(stiffness = Spring.StiffnessHigh))
                            },
                            label = "groupTopBar"
                        ) { selectionActive ->
                            if (selectionActive) {
                                val count = when {
                                    selectedExpenseIds.isNotEmpty() -> selectedExpenseIds.size
                                    selectedSettlementIds.isNotEmpty() -> selectedSettlementIds.size
                                    else -> selectedMemberIds.size
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { clearAllSelection() },
                                            modifier = Modifier.testTag("exit_selection_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Close,
                                                contentDescription = "Exit selection"
                                            )
                                        }
                                        Text(
                                            text = "$count selected",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(start = 6.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                when {
                                                    selectedExpenseIds.isNotEmpty() ->
                                                        selectedExpenseIds = state.expenses.map { it.expense.id }.toSet()
                                                    selectedSettlementIds.isNotEmpty() ->
                                                        selectedSettlementIds = state.settlementHistory.map { it.settlement.id }.toSet()
                                                    selectedMemberIds.isNotEmpty() ->
                                                        selectedMemberIds = state.members.map { it.id }.toSet()
                                                }
                                            },
                                            modifier = Modifier.testTag("select_all_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.SelectAll,
                                                contentDescription = "Select all"
                                            )
                                        }
                                        IconButton(
                                            onClick = { showConfirmBulkDelete = true },
                                            modifier = Modifier.testTag("bulk_delete_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.DeleteOutline,
                                                contentDescription = "Delete selected",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = onBackClick,
                                        modifier = Modifier.testTag("group_back_button")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.ArrowBack,
                                            contentDescription = stringResource(R.string.back)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(4.dp))

                                    GroupCategoryBadge(
                                        categoryKey = state.group.categoryIcon,
                                        size = 38.dp
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.group.name,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = state.group.currencyCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }

                                    Box {
                                        IconButton(
                                            onClick = { showOverflowMenu = true },
                                            modifier = Modifier.testTag("group_more_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.MoreVert,
                                                contentDescription = stringResource(R.string.more_options)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showOverflowMenu,
                                            onDismissRequest = { showOverflowMenu = false },
                                            shape = RoundedCornerShape(20.dp)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Export summary") },
                                                leadingIcon = {
                                                    Icon(AppIcons.Share, contentDescription = null)
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showExportSheet = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Edit group") },
                                                leadingIcon = {
                                                    Icon(AppIcons.Edit, contentDescription = null)
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showEditGroupSheet = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "Delete group",
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        AppIcons.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showDeleteGroupDialog = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Hero Total Card
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Total spent",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = CurrencyFormatter.formatMinor(
                                            state.totalSpendMinor,
                                            state.group.currencyCode
                                        ),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${state.members.size} ${if (state.members.size == 1) "member" else "members"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${state.expenses.size} ${if (state.expenses.size == 1) "expense" else "expenses"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        ExpressivePillTabs(
                            selectedTab = selectedTab,
                            onTabSelected = { selectedTab = it },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                                (slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ) { width -> width / 6 * direction } + fadeIn(
                                    spring(stiffness = Spring.StiffnessMedium)
                                )) togetherWith (slideOutHorizontally(
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                ) { width -> -width / 6 * direction } + fadeOut(
                                    spring(stiffness = Spring.StiffnessHigh)
                                ))
                            },
                            modifier = Modifier.weight(1f),
                            label = "groupTabContent"
                        ) { tab ->
                            when (tab) {
                                GroupTab.Expenses -> ExpensesTab(
                                    state = state,
                                    selectedExpenseIds = selectedExpenseIds,
                                    onExpenseClick = { expenseId ->
                                        if (selectedExpenseIds.isNotEmpty()) {
                                            selectedExpenseIds = toggleSetItem(selectedExpenseIds, expenseId)
                                        } else {
                                            onEditExpenseClick(expenseId)
                                        }
                                    },
                                    onExpenseLongClick = { expenseId ->
                                        selectedSettlementIds = emptySet()
                                        selectedMemberIds = emptySet()
                                        selectedExpenseIds = toggleSetItem(selectedExpenseIds, expenseId)
                                    },
                                    onAddExpenseClick = {
                                        if (state.members.isEmpty()) {
                                            selectedTab = GroupTab.Members
                                            showAddMemberDialog = true
                                        } else {
                                            onAddExpenseClick()
                                        }
                                    },
                                    onAddMemberClick = {
                                        selectedTab = GroupTab.Members
                                        showAddMemberDialog = true
                                    }
                                )

                                GroupTab.Balances -> BalancesTab(
                                    state = state,
                                    selectedSettlementIds = selectedSettlementIds,
                                    onSettlementClick = { settlementId ->
                                        if (selectedSettlementIds.isNotEmpty()) {
                                            selectedSettlementIds = toggleSetItem(selectedSettlementIds, settlementId)
                                        }
                                    },
                                    onSettlementLongClick = { settlementId ->
                                        selectedExpenseIds = emptySet()
                                        selectedMemberIds = emptySet()
                                        selectedSettlementIds = toggleSetItem(selectedSettlementIds, settlementId)
                                    },
                                    onEditMemberUpi = { member ->
                                        memberToEdit = member
                                    },
                                    onAddExpenseClick = onAddExpenseClick,
                                    onAddMemberClick = {
                                        selectedTab = GroupTab.Members
                                        showAddMemberDialog = true
                                    },
                                    onResolveRate = viewModel::resolveExchangeRate,
                                    onRecordPayment = viewModel::recordSettlement,
                                    onUndoPayment = viewModel::undoSettlement
                                )

                                GroupTab.Members -> MembersTab(
                                    state = state,
                                    selectedMemberIds = selectedMemberIds,
                                    onMemberClick = { member ->
                                        if (selectedMemberIds.isNotEmpty()) {
                                            selectedMemberIds = toggleSetItem(selectedMemberIds, member.id)
                                        } else {
                                            memberToEdit = member
                                        }
                                    },
                                    onMemberLongClick = { memberId ->
                                        selectedExpenseIds = emptySet()
                                        selectedSettlementIds = emptySet()
                                        selectedMemberIds = toggleSetItem(selectedMemberIds, memberId)
                                    },
                                    onAddMemberClick = { showAddMemberDialog = true },
                                    onEditMemberClick = { memberToEdit = it },
                                    onDeleteMemberClick = { memberToDelete = it }
                                )
                            }
                        }
                    }

                    if (showExportSheet) {
                        ExportSummarySheet(
                            groupName = state.group.name,
                            isExporting = isExporting,
                            onExportPdf = {
                                scope.launch {
                                    isExporting = true
                                    val snapshot = viewModel.getGroupSnapshot()
                                    val ok = snapshot != null && GroupExporter.exportAndSharePdf(context, snapshot)
                                    isExporting = false
                                    showExportSheet = false
                                    if (!ok) viewModel.notifyMessage("Could not export PDF summary")
                                }
                            },
                            onExportCsv = {
                                scope.launch {
                                    isExporting = true
                                    val snapshot = viewModel.getGroupSnapshot()
                                    val ok = snapshot != null && GroupExporter.exportAndShareCsv(context, snapshot)
                                    isExporting = false
                                    showExportSheet = false
                                    if (!ok) viewModel.notifyMessage("Could not export CSV summary")
                                }
                            },
                            onDismiss = { showExportSheet = false }
                        )
                    }

                    if (showConfirmBulkDelete) {
                        val (title, body) = when {
                            selectedExpenseIds.isNotEmpty() -> {
                                val n = selectedExpenseIds.size
                                "Delete $n ${if (n == 1) "expense" else "expenses"}?" to
                                    "Balances will recalculate right away. You can tap Undo afterwards."
                            }
                            selectedSettlementIds.isNotEmpty() -> {
                                val n = selectedSettlementIds.size
                                "Delete $n ${if (n == 1) "payment" else "payments"}?" to
                                    "Balances will recalculate right away. You can tap Undo afterwards."
                            }
                            else -> {
                                val n = selectedMemberIds.size
                                "Remove $n ${if (n == 1) "member" else "members"}?" to
                                    "Anyone linked to an existing expense or payment will be kept and listed for you."
                            }
                        }
                        ConfirmDeleteDialog(
                            title = title,
                            body = body,
                            onDismiss = { showConfirmBulkDelete = false },
                            onConfirm = {
                                showConfirmBulkDelete = false
                                when {
                                    selectedExpenseIds.isNotEmpty() -> {
                                        viewModel.deleteExpensesWithUndo(selectedExpenseIds)
                                    }
                                    selectedSettlementIds.isNotEmpty() -> {
                                        viewModel.deleteSettlementsWithUndo(selectedSettlementIds)
                                    }
                                    selectedMemberIds.isNotEmpty() -> {
                                        val membersToRemove = state.members.filter { selectedMemberIds.contains(it.id) }
                                        viewModel.deleteMembersSafely(membersToRemove)
                                    }
                                }
                                clearAllSelection()
                            }
                        )
                    }

                    if (showEditGroupSheet) {
                        GroupEditorSheet(
                            title = "Edit group",
                            confirmLabel = "Save changes",
                            initialName = state.group.name,
                            initialCurrencyCode = state.group.currencyCode,
                            initialCategoryKey = state.group.categoryIcon,
                            currencyChangeNote = "Changing base currency recalculates balances using latest rates while keeping original amounts intact.",
                            onDismiss = { showEditGroupSheet = false },
                            onConfirm = { name, currencyCode, categoryKey ->
                                showEditGroupSheet = false
                                if (!currencyCode.equals(state.group.currencyCode, ignoreCase = true) &&
                                    (state.expenses.isNotEmpty() || state.settlementHistory.isNotEmpty())
                                ) {
                                    pendingCurrencyChange = Triple(name, currencyCode, categoryKey)
                                } else {
                                    viewModel.updateGroup(name, currencyCode, categoryKey)
                                }
                            }
                        )
                    }

                    pendingCurrencyChange?.let { (newName, newCurrency, newCategory) ->
                        AlertDialog(
                            onDismissRequest = { pendingCurrencyChange = null },
                            shape = RoundedCornerShape(28.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            title = {
                                Text(
                                    text = "Change currency to ${newCurrency.uppercase()}?",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            },
                            text = {
                                Text(
                                    text = "All balances will be recalculated from ${state.group.currencyCode} to ${newCurrency.uppercase()} using the latest available exchange rates. Original entry amounts and currencies will not be overwritten.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingCurrencyChange = null }) {
                                    Text("Cancel")
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        pendingCurrencyChange = null
                                        viewModel.updateGroup(newName, newCurrency, newCategory)
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.testTag("confirm_currency_change_button")
                                ) {
                                    Text("Change & recalculate")
                                }
                            }
                        )
                    }

                    if (showDeleteGroupDialog) {
                        ConfirmDeleteDialog(
                            title = "Delete \"${state.group.name}\"?",
                            body = "This removes all members and expenses in this group from your device.",
                            onDismiss = { showDeleteGroupDialog = false },
                            onConfirm = {
                                showDeleteGroupDialog = false
                                viewModel.deleteGroup(onDeleted = onBackClick)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddMemberDialog) {
        MemberNameDialog(
            title = "Add member",
            confirmLabel = "Add",
            onDismiss = { showAddMemberDialog = false },
            onConfirm = { name, upiId ->
                showAddMemberDialog = false
                viewModel.addMember(name, upiId)
            }
        )
    }

    memberToEdit?.let { member ->
        MemberNameDialog(
            title = "Edit member",
            confirmLabel = "Save",
            initialName = member.name,
            initialUpiId = member.upiId,
            onDismiss = { memberToEdit = null },
            onConfirm = { newName, newUpiId ->
                memberToEdit = null
                viewModel.updateMember(member, newName, newUpiId)
            }
        )
    }

    memberToDelete?.let { member ->
        ConfirmDeleteDialog(
            title = "Remove ${member.name}?",
            body = "Members who are linked to existing expenses or payments cannot be removed until those records are updated or deleted.",
            confirmLabel = "Remove",
            onDismiss = { memberToDelete = null },
            onConfirm = {
                memberToDelete = null
                viewModel.deleteMember(member)
            }
        )
    }

    blockedDialog?.let { blockedState ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBlockedMembersDialog,
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = AppIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = if (blockedState.blocked.size == 1) {
                        "Can't remove ${blockedState.blocked.first().first.name}"
                    } else {
                        "Some members couldn't be removed"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Members linked to an expense, split, or payment must be kept so balances stay accurate. Remove or edit those records first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    blockedState.blocked.forEach { (member, count) ->
                        val word = if (count == 1) "record" else "records"
                        Text(
                            text = "• ${member.name} ($count linked $word)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (blockedState.deletedCount > 0) {
                        Text(
                            text = "${blockedState.deletedCount} unlinked ${if (blockedState.deletedCount == 1) "member was" else "members were"} removed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::dismissBlockedMembersDialog,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("dismiss_blocked_members_button")
                ) {
                    Text("Got it")
                }
            }
        )
    }
}

private fun toggleSetItem(set: Set<Long>, id: Long): Set<Long> =
    if (set.contains(id)) set - id else set + id

@Composable
private fun ExpressivePillTabs(
    selectedTab: GroupTab,
    onTabSelected: (GroupTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = GroupTab.entries
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedTab.ordinal,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "pillTabIndicator"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val selected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onTabSelected(tab) }
                            )
                            .testTag("tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

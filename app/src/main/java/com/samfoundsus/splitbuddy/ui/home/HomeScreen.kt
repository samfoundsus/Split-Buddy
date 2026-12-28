package com.samfoundsus.splitbuddy.ui.home

import com.samfoundsus.splitbuddy.ui.components.AppIcons

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.samfoundsus.splitbuddy.data.BackupParseResult
import com.samfoundsus.splitbuddy.data.BackupPayload
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.GroupOverview
import com.samfoundsus.splitbuddy.ui.components.BackupRestoreSheet
import com.samfoundsus.splitbuddy.ui.components.ConfirmDeleteDialog
import com.samfoundsus.splitbuddy.ui.components.ConfirmRestoreDialog
import com.samfoundsus.splitbuddy.ui.components.EmptyStateIllustrationCard
import com.samfoundsus.splitbuddy.ui.components.ExpressivePressInteractionScale
import com.samfoundsus.splitbuddy.ui.components.GroupCategoryBadge
import com.samfoundsus.splitbuddy.ui.components.GroupEditorSheet
import com.samfoundsus.splitbuddy.ui.components.SpringClickableCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onGroupClick: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupPayload?>(null) }

    // Long-press multi-select state
    var selectedGroupIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showConfirmDeleteGroups by remember { mutableStateOf(false) }
    val inSelectionMode = selectedGroupIds.isNotEmpty()

    BackHandler(enabled = inSelectionMode) {
        selectedGroupIds = emptySet()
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

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.generateBackupJson(context)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open destination file")
                }
            }.onSuccess {
                viewModel.notifyMessage("Backup saved successfully")
            }.onFailure {
                viewModel.notifyMessage("Could not save backup file")
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readResult = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Could not read file")
                }
            }
            readResult.onSuccess { raw ->
                when (val parsed = viewModel.parseBackup(raw)) {
                    is BackupParseResult.Success -> pendingRestore = parsed.payload
                    is BackupParseResult.Error -> viewModel.notifyMessage(parsed.message)
                }
            }.onFailure {
                viewModel.notifyMessage("Could not open backup file")
            }
        }
    }

    val listState = rememberLazyListState()
    val fabExpanded by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40 }
    }

    val fabInteraction = remember { MutableInteractionSource() }
    val fabScale = ExpressivePressInteractionScale(fabInteraction, pressedScale = 0.93f)
    val hasGroups = (uiState as? HomeUiState.Success)?.groups?.isNotEmpty() == true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            AnimatedVisibility(
                visible = hasGroups && !inSelectionMode,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
            ) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateSheet = true },
                    interactionSource = fabInteraction,
                    expanded = fabExpanded,
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 4.dp,
                        pressedElevation = 8.dp
                    ),
                    icon = {
                        Icon(
                            imageVector = AppIcons.Add,
                            contentDescription = stringResource(R.string.new_group),
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.new_group),
                            style = MaterialTheme.typography.titleSmall
                        )
                    },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(60.dp)
                        .graphicsLayer {
                            scaleX = fabScale
                            scaleY = fabScale
                        }
                        .testTag("create_group_fab")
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
                HomeUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is HomeUiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 640.dp),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 18.dp,
                            bottom = 112.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "home_header") {
                            AnimatedContent(
                                targetState = inSelectionMode,
                                transitionSpec = {
                                    fadeIn(spring(stiffness = Spring.StiffnessMedium)) togetherWith
                                        fadeOut(spring(stiffness = Spring.StiffnessHigh))
                                },
                                label = "homeHeader"
                            ) { selectionActive ->
                                if (selectionActive) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(22.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { selectedGroupIds = emptySet() },
                                                modifier = Modifier.testTag("exit_group_selection_button")
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.Close,
                                                    contentDescription = "Exit selection"
                                                )
                                            }
                                            Text(
                                                text = "${selectedGroupIds.size} selected",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 6.dp)
                                            )
                                            IconButton(
                                                onClick = {
                                                    selectedGroupIds = state.groups.map { it.group.id }.toSet()
                                                },
                                                modifier = Modifier.testTag("select_all_groups_button")
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.SelectAll,
                                                    contentDescription = "Select all groups"
                                                )
                                            }
                                            IconButton(
                                                onClick = { showConfirmDeleteGroups = true },
                                                modifier = Modifier.testTag("delete_selected_groups_button")
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.DeleteOutline,
                                                    contentDescription = "Delete selected groups",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    HomeHeader(
                                        onBackupRestoreClick = { showBackupSheet = true }
                                    )
                                }
                            }
                        }

                        if (state.groups.isEmpty()) {
                            item(key = "home_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateIllustrationCard(
                                        drawableRes = R.drawable.img_empty_groups,
                                        title = stringResource(R.string.empty_groups_title),
                                        body = stringResource(R.string.empty_groups_body),
                                        actionLabel = "Create first group",
                                        actionIcon = AppIcons.Add,
                                        actionTestTag = "empty_create_group_button",
                                        onAction = { showCreateSheet = true }
                                    )
                                }
                            }
                        } else {
                            item(key = "home_section_label") {
                                Text(
                                    text = "Your groups",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                )
                            }

                            items(
                                items = state.groups,
                                key = { it.group.id }
                            ) { overview ->
                                val isSelected = selectedGroupIds.contains(overview.group.id)
                                GroupOverviewCard(
                                    overview = overview,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (inSelectionMode) {
                                            selectedGroupIds = if (isSelected) {
                                                selectedGroupIds - overview.group.id
                                            } else {
                                                selectedGroupIds + overview.group.id
                                            }
                                        } else {
                                            onGroupClick(overview.group.id)
                                        }
                                    },
                                    onLongClick = {
                                        selectedGroupIds = if (isSelected) {
                                            selectedGroupIds - overview.group.id
                                        } else {
                                            selectedGroupIds + overview.group.id
                                        }
                                    },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        placementSpec = spring(
                                            dampingRatio = 0.8f,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        fadeOutSpec = spring(stiffness = Spring.StiffnessMedium)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDeleteGroups) {
        val count = selectedGroupIds.size
        ConfirmDeleteDialog(
            title = "Delete $count ${if (count == 1) "group" else "groups"}?",
            body = "All members, expenses, and payments inside will be removed. You can tap Undo afterwards.",
            onDismiss = { showConfirmDeleteGroups = false },
            onConfirm = {
                showConfirmDeleteGroups = false
                viewModel.deleteGroupsWithUndo(selectedGroupIds)
                selectedGroupIds = emptySet()
            }
        )
    }

    if (showCreateSheet) {
        GroupEditorSheet(
            title = "New group",
            confirmLabel = "Create group",
            onDismiss = { showCreateSheet = false },
            onConfirm = { name, currencyCode, categoryKey ->
                showCreateSheet = false
                viewModel.createGroup(
                    name = name,
                    currencyCode = currencyCode,
                    categoryKey = categoryKey,
                    onCreated = { id -> onGroupClick(id) }
                )
            }
        )
    }

    if (showBackupSheet) {
        BackupRestoreSheet(
            hasExistingData = hasGroups,
            onDismiss = { showBackupSheet = false },
            onBackupClick = {
                val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                backupLauncher.launch("split-buddy-backup-$dateStamp.json")
            },
            onRestoreClick = {
                restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        )
    }

    pendingRestore?.let { payload ->
        ConfirmRestoreDialog(
            payload = payload,
            onDismiss = { pendingRestore = null },
            onConfirm = {
                pendingRestore = null
                viewModel.restoreBackup(context, payload)
            }
        )
    }
}

@Composable
private fun HomeHeader(onBackupRestoreClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(
            onClick = onBackupRestoreClick,
            modifier = Modifier.testTag("backup_restore_menu_button")
        ) {
            Icon(
                imageVector = AppIcons.ImportExport,
                contentDescription = "Backup and restore",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun GroupOverviewCard(
    overview: GroupOverview,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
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
        shape = RoundedCornerShape(28.dp),
        containerColor = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("group_card_${overview.group.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                GroupCategoryBadge(
                    categoryKey = overview.group.categoryIcon,
                    size = 54.dp
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = overview.group.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = overview.group.currencyCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${overview.memberCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${overview.expenseCount} ${if (overview.expenseCount == 1) "expense" else "expenses"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatMinor(
                        amountMinor = overview.totalSpendMinor,
                        currencyCode = overview.group.currencyCode
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = AppIcons.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

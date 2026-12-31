package com.samfoundsus.splitbuddy.ui.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.BackupParseResult
import com.samfoundsus.splitbuddy.data.BackupPayload
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.GroupOverview
import com.samfoundsus.splitbuddy.ui.components.AppIcons
import com.samfoundsus.splitbuddy.ui.components.BackupRestoreSheet
import com.samfoundsus.splitbuddy.ui.components.CompactEmptyState
import com.samfoundsus.splitbuddy.ui.components.ConfirmDeleteDialog
import com.samfoundsus.splitbuddy.ui.components.ConfirmRestoreDialog
import com.samfoundsus.splitbuddy.ui.components.ExpressiveIconButton
import com.samfoundsus.splitbuddy.ui.components.ExpressiveLoadingIndicator
import com.samfoundsus.splitbuddy.ui.components.ExpressivePillButton
import com.samfoundsus.splitbuddy.ui.components.ExpressiveWavyProgress
import com.samfoundsus.splitbuddy.ui.components.GroupCategoryBadge
import com.samfoundsus.splitbuddy.ui.components.GroupEditorSheet
import com.samfoundsus.splitbuddy.ui.components.GroupedItemPosition
import com.samfoundsus.splitbuddy.ui.components.CompactTopActionBar
import com.samfoundsus.splitbuddy.ui.components.LocalAnimatedContentScope
import com.samfoundsus.splitbuddy.ui.components.LocalSharedTransitionScope
import com.samfoundsus.splitbuddy.ui.components.ScreenTitleBlock
import com.samfoundsus.splitbuddy.ui.components.SectionHeader
import com.samfoundsus.splitbuddy.ui.components.SpringClickableCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onGroupClick: (Long) -> Unit,
    onSettingsClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val motionScheme = MaterialTheme.motionScheme

    var showCreateSheet by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var isWorkingBackup by remember { mutableStateOf(false) }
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
            isWorkingBackup = true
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
            isWorkingBackup = false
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
    val hasGroups = (uiState as? HomeUiState.Success)?.groups?.isNotEmpty() == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AnimatedContent(
                targetState = inSelectionMode,
                transitionSpec = {
                    fadeIn(motionScheme.defaultEffectsSpec()) togetherWith
                        fadeOut(motionScheme.fastEffectsSpec())
                },
                label = "homeTopBar"
            ) { selectionActive ->
                if (selectionActive) {
                    val groups = (uiState as? HomeUiState.Success)?.groups.orEmpty()
                    TopAppBar(
                        title = {
                            Text(
                                text = "${selectedGroupIds.size} selected",
                                style = MaterialTheme.typography.titleMedium
                            )
                        },
                        navigationIcon = {
                            ExpressiveIconButton(
                                onClick = { selectedGroupIds = emptySet() },
                                icon = AppIcons.Close,
                                contentDescription = "Exit selection",
                                modifier = Modifier.testTag("exit_group_selection_button")
                            )
                        },
                        actions = {
                            ExpressiveIconButton(
                                onClick = { selectedGroupIds = groups.map { it.group.id }.toSet() },
                                icon = AppIcons.SelectAll,
                                contentDescription = "Select all groups",
                                modifier = Modifier.testTag("select_all_groups_button")
                            )
                            ExpressiveIconButton(
                                onClick = { showConfirmDeleteGroups = true },
                                icon = AppIcons.DeleteOutline,
                                contentDescription = "Delete selected groups",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("delete_selected_groups_button")
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    )
                } else {
                    CompactTopActionBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        actions = {
                            ExpressiveIconButton(
                                onClick = { showBackupSheet = true },
                                icon = AppIcons.ImportExport,
                                contentDescription = "Backup and restore",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("backup_restore_menu_button")
                            )
                            ExpressiveIconButton(
                                onClick = onSettingsClick,
                                icon = AppIcons.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("open_settings_button")
                            )
                        }
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = hasGroups && !inSelectionMode,
                enter = fadeIn(motionScheme.defaultEffectsSpec()),
                exit = fadeOut(motionScheme.fastEffectsSpec())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ExpressivePillButton(
                            label = stringResource(R.string.new_group),
                            icon = AppIcons.Add,
                            onClick = { showCreateSheet = true },
                            modifier = Modifier
                                .widthIn(max = 608.dp)
                                .testTag("create_group_fab")
                        )
                    }
                }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                AnimatedVisibility(visible = isWorkingBackup) {
                    ExpressiveWavyProgress(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                when (val state = uiState) {
                    HomeUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ExpressiveLoadingIndicator(size = 40.dp)
                        }
                    }

                    is HomeUiState.Success -> {
                        val groupsSubtitle = when (state.groups.size) {
                            0 -> "0 groups"
                            1 -> "1 group"
                            else -> "${state.groups.size} groups"
                        }
                        if (state.groups.isEmpty()) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (!inSelectionMode) {
                                    ScreenTitleBlock(
                                        title = stringResource(R.string.app_name),
                                        subtitle = groupsSubtitle
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CompactEmptyState(
                                        icon = AppIcons.Groups,
                                        message = stringResource(R.string.empty_groups_body),
                                        actionLabel = stringResource(R.string.new_group),
                                        actionIcon = AppIcons.Add,
                                        actionTestTag = "empty_create_group_button",
                                        onAction = { showCreateSheet = true }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 0.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (!inSelectionMode) {
                                    item(key = "home_title") {
                                        ScreenTitleBlock(
                                            title = stringResource(R.string.app_name),
                                            subtitle = groupsSubtitle,
                                            horizontalPadding = 0.dp
                                        )
                                    }
                                }
                                item(key = "home_section_label") {
                                    SectionHeader("Your groups")
                                }

                                itemsIndexed(
                                    items = state.groups,
                                    key = { _, it -> it.group.id }
                                ) { index, overview ->
                                    val isSelected = selectedGroupIds.contains(overview.group.id)
                                    GroupOverviewCard(
                                        overview = overview,
                                        isSelected = isSelected,
                                        position = GroupedItemPosition.forIndex(index, state.groups.size),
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
                                            fadeInSpec = motionScheme.defaultEffectsSpec(),
                                            placementSpec = motionScheme.defaultSpatialSpec(),
                                            fadeOutSpec = motionScheme.fastEffectsSpec()
                                        )
                                    )
                                }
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
            title = stringResource(R.string.new_group),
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GroupOverviewCard(
    overview: GroupOverview,
    isSelected: Boolean,
    position: GroupedItemPosition,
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

    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedContentScope.current
    val sharedModifier = if (sharedScope != null && animatedScope != null) {
        with(sharedScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "group_hero_${overview.group.id}"),
                animatedVisibilityScope = animatedScope
            )
        }
    } else {
        Modifier
    }

    SpringClickableCard(
        onClick = onClick,
        onLongClick = onLongClick,
        border = border,
        position = position,
        containerColor = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .then(sharedModifier)
            .testTag("group_card_${overview.group.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                GroupCategoryBadge(
                    categoryKey = overview.group.categoryIcon,
                    size = 44.dp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = overview.group.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = overview.group.currencyCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                val expenseWord = if (overview.expenseCount == 1) "expense" else "expenses"
                val memberWord = if (overview.memberCount == 1) "member" else "members"
                Text(
                    text = "${overview.memberCount} $memberWord • ${overview.expenseCount} $expenseWord",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatMinor(
                        amountMinor = overview.totalSpendMinor,
                        currencyCode = overview.group.currencyCode
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

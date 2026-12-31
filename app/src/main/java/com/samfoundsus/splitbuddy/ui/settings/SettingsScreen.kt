package com.samfoundsus.splitbuddy.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samfoundsus.splitbuddy.BuildConfig
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.AppPreferences
import com.samfoundsus.splitbuddy.data.BackupParseResult
import com.samfoundsus.splitbuddy.data.BackupPayload
import com.samfoundsus.splitbuddy.data.BackupSerializer
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository
import com.samfoundsus.splitbuddy.data.UpdateCheckResult
import com.samfoundsus.splitbuddy.data.UpdateChecker
import com.samfoundsus.splitbuddy.ui.components.AppIcons
import com.samfoundsus.splitbuddy.ui.components.BackupRestoreSheet
import com.samfoundsus.splitbuddy.ui.components.ConfirmRestoreDialog
import com.samfoundsus.splitbuddy.ui.components.ExpressiveConnectedSegmentedControl
import com.samfoundsus.splitbuddy.ui.components.ExpressiveIconButton
import com.samfoundsus.splitbuddy.ui.components.ExpressiveLoadingIndicator
import com.samfoundsus.splitbuddy.ui.components.ExpressiveSwitch
import com.samfoundsus.splitbuddy.ui.components.ExpressiveWavyProgress
import com.samfoundsus.splitbuddy.ui.components.GroupedCardRow
import com.samfoundsus.splitbuddy.ui.components.GroupedItemPosition
import com.samfoundsus.splitbuddy.ui.components.SectionHeader
import com.samfoundsus.splitbuddy.ui.theme.ContrastLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    repository: SplitBuddyRepository,
    onBackClick: () -> Unit,
    onOpenLicensesClick: () -> Unit
) {
    val contrastLevel by preferences.contrastLevel.collectAsStateWithLifecycle()
    val autoCheckUpdates by preferences.autoCheckUpdates.collectAsStateWithLifecycle()
    val groups by repository.observeGroupOverviews().collectAsStateWithLifecycle(initialValue = emptyList())

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showBackupSheet by remember { mutableStateOf(false) }
    var isWorkingBackup by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupPayload?>(null) }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    val showUpdatesSection = UpdateChecker.isConfigured()

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isWorkingBackup = true
            runCatching {
                val json = repository.exportBackupJson(context)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open file")
                }
            }.onSuccess {
                snackbarHostState.showSnackbar("Backup saved successfully")
            }.onFailure {
                snackbarHostState.showSnackbar("Could not save backup file")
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
                when (val parsed = BackupSerializer.parseJson(raw)) {
                    is BackupParseResult.Success -> pendingRestore = parsed.payload
                    is BackupParseResult.Error -> snackbarHostState.showSnackbar(parsed.message)
                }
            }.onFailure {
                snackbarHostState.showSnackbar("Could not open backup file")
            }
        }
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    ExpressiveIconButton(
                        onClick = onBackClick,
                        icon = AppIcons.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        modifier = Modifier.testTag("settings_back_button")
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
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

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // Appearance
                    item(key = "section_appearance") {
                        SectionHeader("Appearance")
                    }
                    item(key = "appearance_contrast") {
                        GroupedCardRow(
                            title = "Contrast",
                            subtitle = contrastLevel.subtitle,
                            position = GroupedItemPosition.SINGLE,
                            belowContent = {
                                ExpressiveConnectedSegmentedControl(
                                    items = ContrastLevel.entries,
                                    selectedItem = contrastLevel,
                                    label = { it.label },
                                    itemKey = { it.key },
                                    testTagPrefix = "contrast_segment",
                                    onItemSelected = { preferences.setContrastLevel(it) }
                                )
                            }
                        )
                    }

                    // Data
                    item(key = "spacer_data") { Spacer(modifier = Modifier.height(21.dp)) }
                    item(key = "section_data") {
                        SectionHeader("Data")
                    }
                    item(key = "data_backup") {
                        val groupSummary = when (groups.size) {
                            0 -> "No groups saved yet"
                            1 -> "1 group saved locally"
                            else -> "${groups.size} groups saved locally"
                        }
                        GroupedCardRow(
                            title = "Backup & restore",
                            subtitle = groupSummary,
                            position = GroupedItemPosition.SINGLE,
                            onClick = { showBackupSheet = true },
                            modifier = Modifier.testTag("settings_backup_row")
                        )
                    }

                    // Updates (hidden in local builds when GITHUB_REPO is empty)
                    if (showUpdatesSection) {
                        item(key = "spacer_updates") { Spacer(modifier = Modifier.height(21.dp)) }
                        item(key = "section_updates") {
                            SectionHeader("Updates")
                        }
                        item(key = "updates_check") {
                            val statusSubtitle = when (val result = updateResult) {
                                null -> null
                                UpdateCheckResult.UpToDate -> "You're up to date"
                                is UpdateCheckResult.Available -> "Version ${result.version} is available"
                                UpdateCheckResult.Error -> "Couldn't check for updates"
                            }
                            GroupedCardRow(
                                title = "Check for updates",
                                subtitle = statusSubtitle,
                                position = GroupedItemPosition.FIRST,
                                onClick = {
                                    if (!isCheckingUpdate) {
                                        scope.launch {
                                            isCheckingUpdate = true
                                            val result = UpdateChecker.checkForUpdates()
                                            updateResult = result
                                            preferences.setLastUpdateCheckMillis(System.currentTimeMillis())
                                            isCheckingUpdate = false
                                        }
                                    }
                                },
                                trailing = {
                                    when {
                                        isCheckingUpdate -> ExpressiveLoadingIndicator(size = 28.dp)
                                        updateResult is UpdateCheckResult.Available -> {
                                            val avail = updateResult as UpdateCheckResult.Available
                                            TextButton(
                                                onClick = { openUrl(avail.downloadUrl) },
                                                modifier = Modifier.testTag("update_now_button")
                                            ) {
                                                Text(
                                                    text = "Update",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("check_updates_row")
                            )
                        }
                        item(key = "updates_auto") {
                            GroupedCardRow(
                                title = "Check automatically",
                                subtitle = "Check for new releases daily",
                                highlighted = autoCheckUpdates,
                                position = GroupedItemPosition.LAST,
                                onClick = { preferences.setAutoCheckUpdates(!autoCheckUpdates) },
                                trailing = {
                                    ExpressiveSwitch(
                                        checked = autoCheckUpdates,
                                        onCheckedChange = { preferences.setAutoCheckUpdates(it) },
                                        modifier = Modifier.testTag("auto_update_switch")
                                    )
                                },
                                modifier = Modifier.testTag("auto_update_row")
                            )
                        }
                    }

                    // About
                    item(key = "spacer_about") { Spacer(modifier = Modifier.height(21.dp)) }
                    item(key = "section_about") {
                        SectionHeader("About")
                    }
                    item(key = "about_version") {
                        GroupedCardRow(
                            title = "App version",
                            subtitle = BuildConfig.VERSION_NAME,
                            position = GroupedItemPosition.FIRST
                        )
                    }
                    item(key = "about_build_date") {
                        GroupedCardRow(
                            title = "Build date",
                            subtitle = BuildConfig.BUILD_DATE,
                            position = GroupedItemPosition.MIDDLE
                        )
                    }
                    item(key = "about_licenses") {
                        GroupedCardRow(
                            title = "Open source licenses",
                            position = if (showUpdatesSection) GroupedItemPosition.MIDDLE else GroupedItemPosition.LAST,
                            onClick = onOpenLicensesClick,
                            modifier = Modifier.testTag("open_licenses_row")
                        )
                    }
                    if (showUpdatesSection) {
                        item(key = "about_source") {
                            val repoDisplay = "github.com/${BuildConfig.GITHUB_REPO}"
                            GroupedCardRow(
                                title = "Source code",
                                subtitle = repoDisplay,
                                position = GroupedItemPosition.LAST,
                                onClick = { openUrl("https://$repoDisplay") },
                                modifier = Modifier.testTag("source_code_row")
                            )
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showBackupSheet) {
        BackupRestoreSheet(
            hasExistingData = groups.isNotEmpty(),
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
                scope.launch {
                    isWorkingBackup = true
                    runCatching {
                        repository.restoreFromBackup(context, payload)
                    }.onSuccess {
                        snackbarHostState.showSnackbar("Restored ${payload.summaryText}")
                    }.onFailure {
                        snackbarHostState.showSnackbar("Restore failed. Your existing data was kept safe.")
                    }
                    isWorkingBackup = false
                }
            }
        )
    }
}

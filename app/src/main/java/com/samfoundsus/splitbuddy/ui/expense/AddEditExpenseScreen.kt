package com.samfoundsus.splitbuddy.ui.expense

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.data.CurrencyFormatter
import com.samfoundsus.splitbuddy.data.ExpenseCategory
import com.samfoundsus.splitbuddy.data.MemberEntity
import com.samfoundsus.splitbuddy.data.ReceiptStorage
import com.samfoundsus.splitbuddy.data.SplitMode
import com.samfoundsus.splitbuddy.data.SupportedCurrencies
import com.samfoundsus.splitbuddy.ui.components.AppIcons
import com.samfoundsus.splitbuddy.ui.components.ConfirmDeleteDialog
import com.samfoundsus.splitbuddy.ui.components.ExchangeRateConversionCard
import com.samfoundsus.splitbuddy.ui.components.ExpressiveChip
import com.samfoundsus.splitbuddy.ui.components.ExpressiveConnectedSegmentedControl
import com.samfoundsus.splitbuddy.ui.components.ExpressiveIconButton
import com.samfoundsus.splitbuddy.ui.components.ExpressiveLoadingIndicator
import com.samfoundsus.splitbuddy.ui.components.ExpressivePillButton
import com.samfoundsus.splitbuddy.ui.components.GroupedItemPosition
import com.samfoundsus.splitbuddy.ui.components.MemberAvatar
import com.samfoundsus.splitbuddy.ui.components.ReceiptViewerDialog
import com.samfoundsus.splitbuddy.ui.components.SearchableCurrencyDropdown
import com.samfoundsus.splitbuddy.ui.components.SectionHeader
import com.samfoundsus.splitbuddy.ui.components.expenseCategoryIcon
import com.samfoundsus.splitbuddy.ui.components.rememberGroupedItemShape
import com.samfoundsus.splitbuddy.ui.theme.LocalBalanceColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun AddEditExpenseScreen(
    viewModel: AddEditExpenseViewModel,
    onDone: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReceiptViewer by remember { mutableStateOf(false) }

    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedName = ReceiptStorage.saveFromUri(context, uri)
            if (savedName != null) {
                viewModel.onReceiptAttached(savedName)
            }
        }
    }

    val amountFocusRequester = remember { FocusRequester() }
    val dateFormatter = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }

    LaunchedEffect(state.isLoading, state.isEditing) {
        if (!state.isLoading && !state.isEditing) {
            runCatching { amountFocusRequester.requestFocus() }
        }
    }

    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (state.isEditing) {
                                stringResource(R.string.edit_expense)
                            } else {
                                stringResource(R.string.add_expense)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.groupName.isNotEmpty()) {
                            Text(
                                text = "${state.groupName} • base ${state.baseCurrencyCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    ExpressiveIconButton(
                        onClick = onDone,
                        icon = AppIcons.Close,
                        contentDescription = stringResource(R.string.cancel),
                        modifier = Modifier.testTag("expense_close_button")
                    )
                },
                actions = {
                    if (state.isEditing) {
                        ExpressiveIconButton(
                            onClick = { showDeleteConfirm = true },
                            icon = AppIcons.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("delete_expense_button")
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (!state.isLoading) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ExpressivePillButton(
                            label = if (state.isEditing) "Save changes" else "Save expense",
                            icon = AppIcons.Check,
                            enabled = !state.isSaving && state.members.isNotEmpty(),
                            onClick = { viewModel.save(onSaved = onDone) },
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .testTag("save_expense_button")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                ExpressiveLoadingIndicator(size = 44.dp)
            }
            return@Scaffold
        }

        val currency = SupportedCurrencies.byCode(state.currencyCode)
        val parsedAmountMinor = CurrencyFormatter.parseToMinor(state.amountInput, state.currencyCode)
        val selectedCount = state.selectedParticipantIds.size
        val previewComputation = remember(
            state.amountInput,
            state.currencyCode,
            state.splitMode,
            state.selectedParticipantIds,
            state.exactInputs,
            state.percentInputs,
            state.shareInputs
        ) {
            state.previewComputation()
        }
        val previewSharesById = remember(previewComputation) {
            previewComputation?.splits?.associate { it.memberId to it.shareMinor }.orEmpty()
        }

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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Hero Amount Input
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Amount (${currency.code})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = currency.symbol,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            BasicTextField(
                                value = state.amountInput,
                                onValueChange = viewModel::onAmountChanged,
                                singleLine = true,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                textStyle = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textAlign = TextAlign.Start
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (currency.decimals == 0) {
                                        KeyboardType.Number
                                    } else {
                                        KeyboardType.Decimal
                                    },
                                    imeAction = ImeAction.Next
                                ),
                                decorationBox = { innerTextField ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (state.amountInput.isEmpty()) {
                                            Text(
                                                text = if (currency.decimals == 0) "0" else "0.00",
                                                style = MaterialTheme.typography.displayLarge.copy(
                                                    fontSize = 44.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                                                    alpha = 0.35f
                                                )
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier
                                    .focusRequester(amountFocusRequester)
                                    .testTag("expense_amount_input")
                            )
                        }

                        AnimatedVisibility(
                            visible = parsedAmountMinor != null && selectedCount > 0 && state.splitMode == SplitMode.EQUAL,
                            enter = fadeIn(effectsSpec),
                            exit = fadeOut(effectsSpec)
                        ) {
                            val perPerson = if (parsedAmountMinor != null && selectedCount > 0) {
                                parsedAmountMinor / selectedCount
                            } else {
                                0L
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.padding(top = 12.dp)
                            ) {
                                Text(
                                    text = "${
                                        CurrencyFormatter.formatMinor(
                                            perPerson,
                                            state.currencyCode
                                        )
                                    } per person • equal split",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        state.amountError?.let { err ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Currency selector + live rate conversion card
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SearchableCurrencyDropdown(
                        selectedCurrencyCode = state.entryCurrencyCode,
                        onCurrencySelected = viewModel::onEntryCurrencyChanged,
                        label = "Currency",
                        testTag = "expense_currency_dropdown"
                    )

                    AnimatedVisibility(
                        visible = state.needsConversion,
                        enter = fadeIn(effectsSpec),
                        exit = fadeOut(effectsSpec)
                    ) {
                        ExchangeRateConversionCard(
                            fromCurrencyCode = state.entryCurrencyCode,
                            toCurrencyCode = state.baseCurrencyCode,
                            originalAmountMinor = parsedAmountMinor,
                            rateInput = state.rateInput,
                            rateDate = state.rateDate,
                            isCustomRate = state.isCustomRate,
                            isLiveRate = state.isLiveRate,
                            isFetching = state.isFetchingRate,
                            rateError = state.rateError,
                            onRateChanged = viewModel::onRateInputChanged,
                            onRefreshRate = viewModel::onRefreshRate
                        )
                    }
                }

                // Description + Date
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.titleInput,
                        onValueChange = viewModel::onTitleChanged,
                        label = { Text("What was it for?") },
                        placeholder = { Text("e.g. Dinner, Taxi, Groceries") },
                        singleLine = true,
                        isError = state.titleError != null,
                        supportingText = state.titleError?.let { msg -> { Text(msg) } },
                        shape = RoundedCornerShape(20.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_title_input")
                    )

                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("expense_date_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.CalendarToday,
                                contentDescription = "Select date",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = dateFormatter.format(Date(state.dateMillis)),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Category Chips
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(text = "Category")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpenseCategory.entries.forEach { category ->
                            val selected = state.categoryKey.equals(category.key, ignoreCase = true)
                            ExpressiveChip(
                                label = category.label,
                                selected = selected,
                                leadingIcon = expenseCategoryIcon(category),
                                onClick = { viewModel.onCategorySelected(category) },
                                testTag = "category_chip_${category.key}"
                            )
                        }
                    }
                }

                // Receipt photo section (zero-permission Photo Picker)
                val receiptFile = remember(state.receiptPath) {
                    ReceiptStorage.fileFor(context, state.receiptPath)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(text = "Receipt (optional)")
                    if (receiptFile != null) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = receiptFile,
                                    contentDescription = "Attached receipt",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showReceiptViewer = true }
                                        .testTag("receipt_thumbnail")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Receipt attached",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    TextButton(
                                        onClick = { showReceiptViewer = true },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("View photo")
                                    }
                                }
                                ExpressiveIconButton(
                                    onClick = { viewModel.onReceiptRemoved() },
                                    icon = AppIcons.DeleteOutline,
                                    contentDescription = "Remove receipt",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("remove_receipt_button")
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                receiptPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("attach_receipt_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Attach receipt photo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Paid by section
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(text = "Paid by")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.members.forEach { member ->
                            val selected = state.paidByMemberId == member.id
                            MemberPayerChip(
                                member = member,
                                selected = selected,
                                onClick = { viewModel.onPayerSelected(member.id) }
                            )
                        }
                    }
                }

                // Split Mode Section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(
                            text = "How to split",
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedCount < state.members.size) {
                            TextButton(
                                onClick = viewModel::onSelectAllParticipants,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Include all")
                            }
                        } else if (state.splitMode != SplitMode.EQUAL) {
                            TextButton(
                                onClick = viewModel::onAutoBalanceCurrentMode,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Even out")
                            }
                        }
                    }

                    ExpressiveConnectedSegmentedControl(
                        items = SplitMode.entries,
                        selectedItem = state.splitMode,
                        label = { it.label },
                        onItemSelected = viewModel::onSplitModeChanged,
                        testTagPrefix = "split_mode",
                        itemKey = { it.key.lowercase() },
                        showCheckIcon = false
                    )

                    AnimatedContent(
                        targetState = state.splitMode,
                        transitionSpec = {
                            fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
                        },
                        label = "splitModeEditor"
                    ) { mode ->
                        when (mode) {
                            SplitMode.EQUAL -> {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    state.members.forEach { member ->
                                        val included = state.selectedParticipantIds.contains(member.id)
                                        ExpressiveChip(
                                            label = member.name,
                                            selected = included,
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            onClick = { viewModel.onParticipantToggled(member.id) },
                                            testTag = "split_chip_${member.id}"
                                        )
                                    }
                                }
                            }

                            SplitMode.EXACT, SplitMode.PERCENTAGE, SplitMode.SHARES -> {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    state.members.forEachIndexed { index, member ->
                                        val included = state.selectedParticipantIds.contains(member.id)
                                        val inputVal = state.currentInputsMap()[member.id].orEmpty()
                                        val calculatedMinor = previewSharesById[member.id]
                                        MemberCustomSplitRow(
                                            member = member,
                                            mode = mode,
                                            currencySymbol = currency.symbol,
                                            currencyCode = state.currencyCode,
                                            decimalsAllowed = if (mode == SplitMode.EXACT) {
                                                currency.decimals > 0
                                            } else {
                                                true
                                            },
                                            included = included,
                                            inputValue = inputVal,
                                            previewShareMinor = calculatedMinor,
                                            position = GroupedItemPosition.forIndex(index, state.members.size),
                                            onToggleIncluded = { viewModel.onParticipantToggled(member.id) },
                                            onValueChange = { viewModel.onMemberInputChanged(member.id, it) }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    SplitValidationBanner(
                                        state = state,
                                        parsedAmountMinor = parsedAmountMinor,
                                        errorMessage = previewComputation?.error ?: state.splitError
                                    )
                                }
                            }
                        }
                    }

                    if (state.splitMode == SplitMode.EQUAL && state.splitError != null) {
                        Text(
                            text = state.splitError!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = remember(state.dateMillis) {
            val tz = TimeZone.getDefault()
            state.dateMillis + tz.getOffset(state.dateMillis)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            shape = RoundedCornerShape(28.dp),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val tz = TimeZone.getDefault()
                            val localMillis = utcMillis - tz.getOffset(utcMillis)
                            viewModel.onDateSelected(localMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "Delete expense?",
            body = "This removes \"${state.titleInput.ifBlank { "this expense" }}\" and updates everyone's balances.",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                viewModel.delete(onDeleted = onDone)
            }
        )
    }

    if (showReceiptViewer) {
        val viewerFile = remember(state.receiptPath) {
            ReceiptStorage.fileFor(context, state.receiptPath)
        }
        viewerFile?.let { file ->
            ReceiptViewerDialog(
                file = file,
                onDismiss = { showReceiptViewer = false }
            )
        }
    }
}

@Composable
private fun MemberPayerChip(
    member: MemberEntity,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = if (!selected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("payer_chip_${member.id}"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(if (selected) 16.dp else 12.dp),
            color = bg,
            border = border,
            modifier = Modifier.heightIn(min = 32.dp)
        ) {
            Row(
                modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MemberAvatar(
                    name = member.name,
                    colorIndex = member.colorIndex,
                    size = 22.dp
                )
                Text(
                    text = member.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MemberCustomSplitRow(
    member: MemberEntity,
    mode: SplitMode,
    currencySymbol: String,
    currencyCode: String,
    decimalsAllowed: Boolean,
    included: Boolean,
    inputValue: String,
    previewShareMinor: Long?,
    position: GroupedItemPosition,
    onToggleIncluded: () -> Unit,
    onValueChange: (String) -> Unit
) {
    val shape = rememberGroupedItemShape(position = position)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (included) 1f else 0.58f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = included,
                onCheckedChange = { onToggleIncluded() },
                modifier = Modifier.testTag("toggle_member_${member.id}")
            )

            MemberAvatar(
                name = member.name,
                colorIndex = member.colorIndex,
                size = 38.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        !included -> "Excluded"
                        previewShareMinor != null ->
                            "Share: ${CurrencyFormatter.formatMinor(previewShareMinor, currencyCode)}"
                        else -> "Included"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (included && previewShareMinor != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (included) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .width(106.dp)
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (mode == SplitMode.EXACT) {
                            Text(
                                text = currencySymbol,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }

                        BasicTextField(
                            value = inputValue,
                            onValueChange = onValueChange,
                            singleLine = true,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            textStyle = MaterialTheme.typography.titleSmall.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (decimalsAllowed) {
                                    KeyboardType.Decimal
                                } else {
                                    KeyboardType.Number
                                },
                                imeAction = ImeAction.Next
                            ),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    if (inputValue.isEmpty()) {
                                        Text(
                                            text = "0",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            textAlign = TextAlign.End
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("member_input_${member.id}")
                        )

                        if (mode == SplitMode.PERCENTAGE) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (mode == SplitMode.SHARES) {
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "×",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitValidationBanner(
    state: AddEditExpenseUiState,
    parsedAmountMinor: Long?,
    errorMessage: String?
) {
    val balanceColors = LocalBalanceColors.current
    val isValid = errorMessage == null && parsedAmountMinor != null && state.selectedParticipantIds.isNotEmpty()
    val containerColor = when {
        errorMessage != null -> balanceColors.negativeContainer
        isValid -> balanceColors.positiveContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        errorMessage != null -> balanceColors.negative
        isValid -> balanceColors.positive
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusText = when {
        errorMessage != null -> errorMessage
        state.splitMode == SplitMode.EXACT && parsedAmountMinor != null ->
            "Exact match • ${CurrencyFormatter.formatMinor(state.totalExactMinor(), state.currencyCode)}"
        state.splitMode == SplitMode.PERCENTAGE -> {
            val pct = state.totalPercentage().stripTrailingZeros().toPlainString()
            "Total $pct% of 100%"
        }
        state.splitMode == SplitMode.SHARES -> {
            val shares = state.totalShares().stripTrailingZeros().toPlainString()
            if (shares == "0") "Enter share weights" else "Total $shares shares"
        }
        else -> "Enter expense amount above to preview split"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (errorMessage != null) AppIcons.ErrorOutline else AppIcons.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}

package com.samfoundsus.splitbuddy.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samfoundsus.splitbuddy.R
import com.samfoundsus.splitbuddy.ui.components.AppIcons
import com.samfoundsus.splitbuddy.ui.components.ExpressiveIconButton
import com.samfoundsus.splitbuddy.ui.components.GroupedCardRow
import com.samfoundsus.splitbuddy.ui.components.GroupedItemPosition
import com.samfoundsus.splitbuddy.ui.components.SectionHeader

private data class LicenseNotice(
    val id: String,
    val name: String,
    val license: String,
    val text: String
)

private val fontNotices = listOf(
    LicenseNotice(
        id = "google_sans_flex",
        name = "Google Sans Flex",
        license = "SIL Open Font License 1.1",
        text = "Copyright 2025 The Google Sans Flex Project Authors " +
            "(https://github.com/googlefonts/googlesans-flex).\n\n" +
            "This Font Software is licensed under the SIL Open Font License, Version 1.1. " +
            "Permission is hereby granted, free of charge, to any person obtaining a copy of the Font Software, " +
            "to use, study, copy, merge, embed, modify, redistribute, and sell modified and unmodified copies " +
            "of the Font Software, subject to the conditions of the SIL Open Font License 1.1 " +
            "(https://openfontlicense.org)."
    ),
    LicenseNotice(
        id = "roboto_flex",
        name = "Roboto Flex",
        license = "SIL Open Font License 1.1",
        text = "Copyright 2017 The Roboto Flex Project Authors " +
            "(https://github.com/TypeNetwork/Roboto-Flex).\n\n" +
            "This Font Software is licensed under the SIL Open Font License, Version 1.1. " +
            "Available with FAQ at https://scripts.sil.org/OFL."
    )
)

private val libraryNotices = listOf(
    LicenseNotice(
        id = "androidx",
        name = "AndroidX, Jetpack Compose & Room",
        license = "Apache License 2.0",
        text = "Copyright The Android Open Source Project.\n\n" +
            "Licensed under the Apache License, Version 2.0. You may obtain a copy of the License at " +
            "https://www.apache.org/licenses/LICENSE-2.0."
    ),
    LicenseNotice(
        id = "coil",
        name = "Coil",
        license = "Apache License 2.0",
        text = "Copyright Coil Contributors.\n\n" +
            "Licensed under the Apache License, Version 2.0. " +
            "https://www.apache.org/licenses/LICENSE-2.0."
    ),
    LicenseNotice(
        id = "zxing",
        name = "ZXing",
        license = "Apache License 2.0",
        text = "Copyright ZXing authors.\n\n" +
            "Licensed under the Apache License, Version 2.0. " +
            "https://www.apache.org/licenses/LICENSE-2.0."
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LicensesScreen(
    onBackClick: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var expandedId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = "Open source licenses",
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    ExpressiveIconButton(
                        onClick = onBackClick,
                        icon = AppIcons.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        modifier = Modifier.testTag("licenses_back_button")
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                item(key = "header_fonts") { SectionHeader("Typography") }
                itemsIndexed(
                    items = fontNotices,
                    key = { _, item -> item.id }
                ) { index, notice ->
                    LicenseItemRow(
                        notice = notice,
                        position = GroupedItemPosition.forIndex(index, fontNotices.size),
                        expanded = expandedId == notice.id,
                        onToggle = {
                            expandedId = if (expandedId == notice.id) null else notice.id
                        }
                    )
                }

                item(key = "spacer_libs") { Spacer(modifier = Modifier.height(21.dp)) }
                item(key = "header_libs") { SectionHeader("Libraries") }
                itemsIndexed(
                    items = libraryNotices,
                    key = { _, item -> item.id }
                ) { index, notice ->
                    LicenseItemRow(
                        notice = notice,
                        position = GroupedItemPosition.forIndex(index, libraryNotices.size),
                        expanded = expandedId == notice.id,
                        onToggle = {
                            expandedId = if (expandedId == notice.id) null else notice.id
                        }
                    )
                }

                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenseItemRow(
    notice: LicenseNotice,
    position: GroupedItemPosition,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "licenseChevron"
    )
    GroupedCardRow(
        title = notice.name,
        subtitle = notice.license,
        position = position,
        onClick = onToggle,
        trailing = {
            Icon(
                imageVector = AppIcons.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(rotation)
            )
        },
        belowContent = if (expanded) {
            {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                        expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec())
                ) {
                    Text(
                        text = notice.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier.testTag("license_row_${notice.id}")
    )
}

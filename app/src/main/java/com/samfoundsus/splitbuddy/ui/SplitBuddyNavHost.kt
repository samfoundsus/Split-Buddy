package com.samfoundsus.splitbuddy.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.samfoundsus.splitbuddy.data.AppPreferences
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository
import com.samfoundsus.splitbuddy.data.UpdateCheckResult
import com.samfoundsus.splitbuddy.data.UpdateChecker
import com.samfoundsus.splitbuddy.ui.components.LocalAnimatedContentScope
import com.samfoundsus.splitbuddy.ui.components.LocalSharedTransitionScope
import com.samfoundsus.splitbuddy.ui.expense.AddEditExpenseScreen
import com.samfoundsus.splitbuddy.ui.expense.AddEditExpenseViewModel
import com.samfoundsus.splitbuddy.ui.group.GroupScreen
import com.samfoundsus.splitbuddy.ui.group.GroupViewModel
import com.samfoundsus.splitbuddy.ui.home.HomeScreen
import com.samfoundsus.splitbuddy.ui.home.HomeViewModel
import com.samfoundsus.splitbuddy.ui.settings.LicensesScreen
import com.samfoundsus.splitbuddy.ui.settings.SettingsScreen

object SplitBuddyRoutes {
    const val HOME = "home"
    const val GROUP = "group/{groupId}"
    const val EXPENSE = "group/{groupId}/expense?expenseId={expenseId}"
    const val SETTINGS = "settings"
    const val LICENSES = "licenses"

    fun groupRoute(groupId: Long) = "group/$groupId"
    fun addExpenseRoute(groupId: Long) = "group/$groupId/expense"
    fun editExpenseRoute(groupId: Long, expenseId: Long) = "group/$groupId/expense?expenseId=$expenseId"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SplitBuddyNavHost(
    repository: SplitBuddyRepository,
    preferences: AppPreferences
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val updateSnackbarHostState = remember { SnackbarHostState() }
    val motionScheme = MaterialTheme.motionScheme

    // Silent daily update check on app open (only when configured & enabled)
    LaunchedEffect(Unit) {
        if (!UpdateChecker.isConfigured()) return@LaunchedEffect
        if (!preferences.autoCheckUpdates.value) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val last = preferences.getLastUpdateCheckMillis()
        if (last > 0L && now - last < UpdateChecker.ONE_DAY_MILLIS) return@LaunchedEffect

        val result = UpdateChecker.checkForUpdates()
        preferences.setLastUpdateCheckMillis(now)
        if (result is UpdateCheckResult.Available) {
            val action = updateSnackbarHostState.showSnackbar(
                message = "Update available",
                actionLabel = "Update",
                duration = SnackbarDuration.Long
            )
            if (action == SnackbarResult.ActionPerformed) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.downloadUrl)))
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavHost(
                    navController = navController,
                    startDestination = SplitBuddyRoutes.HOME,
                    enterTransition = {
                        fadeIn(motionScheme.defaultEffectsSpec()) +
                            scaleIn(
                                initialScale = 0.94f,
                                animationSpec = motionScheme.defaultSpatialSpec()
                            )
                    },
                    exitTransition = {
                        fadeOut(motionScheme.fastEffectsSpec()) +
                            scaleOut(
                                targetScale = 0.97f,
                                animationSpec = motionScheme.fastSpatialSpec()
                            )
                    },
                    popEnterTransition = {
                        fadeIn(motionScheme.defaultEffectsSpec()) +
                            scaleIn(
                                initialScale = 0.94f,
                                animationSpec = motionScheme.defaultSpatialSpec()
                            )
                    },
                    popExitTransition = {
                        fadeOut(motionScheme.fastEffectsSpec()) +
                            scaleOut(
                                targetScale = 0.97f,
                                animationSpec = motionScheme.fastSpatialSpec()
                            )
                    }
                ) {
                    composable(SplitBuddyRoutes.HOME) {
                        CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                            val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repository))
                            HomeScreen(
                                viewModel = vm,
                                onGroupClick = { groupId ->
                                    navController.navigate(SplitBuddyRoutes.groupRoute(groupId))
                                },
                                onSettingsClick = {
                                    navController.navigate(SplitBuddyRoutes.SETTINGS)
                                }
                            )
                        }
                    }

                    composable(
                        route = SplitBuddyRoutes.GROUP,
                        arguments = listOf(navArgument("groupId") { type = NavType.LongType })
                    ) { backStackEntry ->
                        val groupId = backStackEntry.arguments?.getLong("groupId") ?: return@composable
                        CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                            val vm: GroupViewModel = viewModel(
                                key = "group_$groupId",
                                factory = GroupViewModel.factory(groupId, repository)
                            )
                            GroupScreen(
                                viewModel = vm,
                                onBackClick = { navController.popBackStack() },
                                onAddExpenseClick = {
                                    navController.navigate(SplitBuddyRoutes.addExpenseRoute(groupId))
                                },
                                onEditExpenseClick = { expenseId ->
                                    navController.navigate(SplitBuddyRoutes.editExpenseRoute(groupId, expenseId))
                                }
                            )
                        }
                    }

                    composable(
                        route = SplitBuddyRoutes.EXPENSE,
                        arguments = listOf(
                            navArgument("groupId") { type = NavType.LongType },
                            navArgument("expenseId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            }
                        )
                    ) { backStackEntry ->
                        val groupId = backStackEntry.arguments?.getLong("groupId") ?: return@composable
                        val rawExpenseId = backStackEntry.arguments?.getLong("expenseId") ?: -1L
                        val expenseId = rawExpenseId.takeIf { it > 0L }
                        CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                            val vm: AddEditExpenseViewModel = viewModel(
                                key = "expense_${groupId}_${rawExpenseId}",
                                factory = AddEditExpenseViewModel.factory(groupId, expenseId, repository)
                            )
                            AddEditExpenseScreen(
                                viewModel = vm,
                                onDone = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(SplitBuddyRoutes.SETTINGS) {
                        CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                            SettingsScreen(
                                preferences = preferences,
                                repository = repository,
                                onBackClick = { navController.popBackStack() },
                                onOpenLicensesClick = {
                                    navController.navigate(SplitBuddyRoutes.LICENSES)
                                }
                            )
                        }
                    }

                    composable(SplitBuddyRoutes.LICENSES) {
                        CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                            LicensesScreen(
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = updateSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
        )
    }
}

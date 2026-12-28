package com.samfoundsus.splitbuddy.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.samfoundsus.splitbuddy.data.SplitBuddyRepository
import com.samfoundsus.splitbuddy.ui.expense.AddEditExpenseScreen
import com.samfoundsus.splitbuddy.ui.expense.AddEditExpenseViewModel
import com.samfoundsus.splitbuddy.ui.group.GroupScreen
import com.samfoundsus.splitbuddy.ui.group.GroupViewModel
import com.samfoundsus.splitbuddy.ui.home.HomeScreen
import com.samfoundsus.splitbuddy.ui.home.HomeViewModel

object SplitBuddyRoutes {
    const val HOME = "home"
    const val GROUP = "group/{groupId}"
    const val EXPENSE = "group/{groupId}/expense?expenseId={expenseId}"

    fun groupRoute(groupId: Long) = "group/$groupId"
    fun addExpenseRoute(groupId: Long) = "group/$groupId/expense"
    fun editExpenseRoute(groupId: Long, expenseId: Long) = "group/$groupId/expense?expenseId=$expenseId"
}

@Composable
fun SplitBuddyNavHost(repository: SplitBuddyRepository) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = SplitBuddyRoutes.HOME,
        enterTransition = {
            slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)
            ) { width -> width / 5 } + fadeIn(spring(stiffness = Spring.StiffnessMedium))
        },
        exitTransition = {
            slideOutHorizontally(
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) { width -> -width / 10 } + fadeOut(spring(stiffness = Spring.StiffnessHigh))
        },
        popEnterTransition = {
            slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)
            ) { width -> -width / 10 } + fadeIn(spring(stiffness = Spring.StiffnessMedium))
        },
        popExitTransition = {
            slideOutHorizontally(
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) { width -> width / 5 } + fadeOut(spring(stiffness = Spring.StiffnessHigh))
        }
    ) {
        composable(SplitBuddyRoutes.HOME) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repository))
            HomeScreen(
                viewModel = vm,
                onGroupClick = { groupId ->
                    navController.navigate(SplitBuddyRoutes.groupRoute(groupId))
                }
            )
        }

        composable(
            route = SplitBuddyRoutes.GROUP,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType })
        ) { backStackEntry ->
            val groupId = backStackEntry.arguments?.getLong("groupId") ?: return@composable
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

        composable(
            route = SplitBuddyRoutes.EXPENSE,
            arguments = listOf(
                navArgument("groupId") { type = NavType.LongType },
                navArgument("expenseId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            ),
            enterTransition = {
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium)
                ) { height -> height / 5 } + fadeIn(spring(stiffness = Spring.StiffnessMedium))
            },
            popExitTransition = {
                slideOutVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                ) { height -> height / 5 } + fadeOut(spring(stiffness = Spring.StiffnessHigh))
            }
        ) { backStackEntry ->
            val groupId = backStackEntry.arguments?.getLong("groupId") ?: return@composable
            val rawExpenseId = backStackEntry.arguments?.getLong("expenseId") ?: -1L
            val expenseId = rawExpenseId.takeIf { it > 0L }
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
}

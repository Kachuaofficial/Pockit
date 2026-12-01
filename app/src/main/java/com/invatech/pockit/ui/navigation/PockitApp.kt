package com.invatech.pockit.ui.navigation

/*
 * Main Compose navigation graph after access checks.
 * Shares ViewModels, binds account preferences, scopes ad resources and consumes one-shot external navigation requests.
 */

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.invatech.pockit.ui.budget.BudgetScreen
import com.invatech.pockit.ui.common.ads.LocalScreenAdSlots
import com.invatech.pockit.ui.common.ads.rememberScreenAdSlots
import com.invatech.pockit.ui.common.motion.LocalNavAnimatedVisibilityScope
import com.invatech.pockit.ui.common.motion.LocalSharedTransitionScope
import com.invatech.pockit.ui.common.motion.M3NavMotion
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.finance.GoalsScreen
import com.invatech.pockit.ui.finance.OnboardingScreen
import com.invatech.pockit.ui.finance.PlannerScreen
import com.invatech.pockit.ui.finance.UpiReviewScreen
import com.invatech.pockit.ui.friends.FriendsScreen
import com.invatech.pockit.ui.friends.FriendsViewModel
import com.invatech.pockit.ui.home.AllTransactionsScreen
import com.invatech.pockit.ui.home.HomeScreen
import com.invatech.pockit.ui.home.HomeViewModel
import com.invatech.pockit.ui.notification.NotificationViewModel
import com.invatech.pockit.ui.notification.NotificationsScreen
import com.invatech.pockit.ui.profile.ProfileScreen
import com.invatech.pockit.ui.space.SpaceScreen
import com.invatech.pockit.ui.space.SpaceViewModel
import com.invatech.pockit.ui.space.addexpense.AddExpenseScreen
import com.invatech.pockit.ui.space.detail.SpaceDetailScreen
import com.invatech.pockit.ui.debt.DebtViewModel
import com.invatech.pockit.ui.debt.DebtDashboardScreen
import com.invatech.pockit.ui.debt.AddLoanScreen
import com.invatech.pockit.ui.debt.LoanDetailScreen
import com.invatech.pockit.ui.debt.EmiCalendarScreen

/**
 * Builds the authenticated navigation graph and shared state owners. External route/quick-add
 * requests are acknowledged after consumption so recomposition does not repeatedly navigate.
 * Destination-scoped ad slots are released with their screen lifecycle.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PockitApp(
    initialRoute: String? = null,
    openAddExpense: Boolean = false,
    onRouteHandled: () -> Unit = {},
    onAddExpenseHandled: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val online = com.invatech.pockit.ui.common.rememberOnline()
    val offlineSync by com.invatech.pockit.data.offline.OfflineSyncManager.state.collectAsState()
    val animations by MotionSettings.enabled.collectAsState()
    val onboardingPrefs = remember { context.getSharedPreferences("pockit_onboarding", 0) }
    var onboarded by rememberSaveable {
        mutableStateOf(
            onboardingPrefs.getBoolean(
                "liquid_v2", false
            )
        )
    }
    if (!onboarded) {
        OnboardingScreen {
            onboardingPrefs.edit().putBoolean("liquid_v2", true).apply(); onboarded = true
        }
        return
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    var accountName by remember(uid) {
        mutableStateOf(
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.displayName ?: "there"
        )
    }
    DisposableEffect(uid) {
        val profileListener =
            if (uid.isNotBlank()) com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("users").document(uid).addSnapshotListener { snapshot, _ ->
                    snapshot?.getString("name")?.takeIf { it.isNotBlank() }
                        ?.let { accountName = it }
                } else null
        val listener =
            if (uid.isNotBlank()) com.invatech.pockit.data.repository.AccountPreferences.bind(
                context, uid
            ) else null
        onDispose { listener?.remove(); profileListener?.remove() }
    }
    val homeViewModel: HomeViewModel = viewModel(key = "home_$uid")
    val spaceViewModel: SpaceViewModel = viewModel(key = "space_$uid")
    val friendsViewModel: FriendsViewModel = viewModel(key = "friends_$uid")
    val notificationViewModel: NotificationViewModel = viewModel(key = "notifications_$uid")
    val debtViewModel: DebtViewModel = viewModel(key = "debt_$uid")
    val unreadNotificationCount by notificationViewModel.unreadCount.collectAsState()
    val spaces by spaceViewModel.spaces.collectAsState()
    val friends by friendsViewModel.friendsWithBalances.collectAsState()
    val pendingSettlements = remember(spaces, friends) {
        spaces.sumOf { space ->
            space.expenses.count { it.isSettlement && !it.isConfirmed }
        } + friends.sumOf { it.pendingSettlements.size }
    }
    val smartSettlements = remember(spaces, friends, uid) {
        com.invatech.pockit.ui.space.util.CrossSpaceSettlementCalculator.calculate(uid, friends, spaces)
    }
    val socialNetPaise = remember(spaces, friends, uid) {
        val friendNet = friends.sumOf { com.invatech.pockit.domain.Money.legacyPaise(it.netBalance) }
        val spaceNet = spaces.sumOf { space ->
            com.invatech.pockit.domain.Money.legacyPaise(
                com.invatech.pockit.ui.space.util.BalanceCalculator.netBalances(space)[uid] ?: 0.0
            )
        }
        friendNet + spaceNet
    }
    val socialPayablesPaise = remember(spaces, friends, uid) {
        val friendDue = friends.filter { it.netBalance < 0 }.sumOf { com.invatech.pockit.domain.Money.legacyPaise(-it.netBalance) }
        val spaceDue = spaces.sumOf { space ->
            val net = com.invatech.pockit.ui.space.util.BalanceCalculator.netBalances(space)[uid] ?: 0.0
            if (net < 0) com.invatech.pockit.domain.Money.legacyPaise(-net) else 0L
        }
        friendDue + spaceDue
    }

    // Handle deep link or notification intent route
    LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank()) {
            val safeRoute = when {
                initialRoute in setOf(
                    "home",
                    "groups",
                    "friends",
                    "space",
                    "profile",
                    "notifications",
                    "all_transactions",
                    "insights",
                    "perks",
                    "advanced_reports",
                    "budgets",
                    "upi_review",
                    "goals",
                    "planner",
                    "money_tools",
                    "wealth",
                    "debt",
                    "debt_calendar"
                ) -> initialRoute

                Regex("space_detail/[A-Za-z0-9_-]+").matches(initialRoute) -> initialRoute
                else -> "home"
            }
            navController.navigate(safeRoute) {
                launchSingleTop = true
            }
            onRouteHandled()
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            com.invatech.pockit.ui.common.OfflineStatusCard(online, offlineSync) {
                navController.navigate("perks") { launchSingleTop = true }
            }
        }, bottomBar = {
            if (currentRoute in bottomBarScreens.map { it.route }) PockitBottomBar(
                currentRoute = currentRoute, onNavigate = { screen ->
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                })
        }) { innerPadding ->
        SharedTransitionLayout {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides this
            ) {
                val offlineRoutes = setOf("home", "all_transactions", "insights", "advanced_reports", "planner", "budgets", "perks", "debt", "debt_add", "debt_calendar", "debt_detail/{loanId}", "debt_edit/{loanId}")
                if (!online && currentRoute != null && currentRoute !in offlineRoutes) {
                    androidx.compose.foundation.layout.Box(Modifier.padding(innerPadding)) {
                        com.invatech.pockit.ui.common.OfflineFeatureScreen {
                            navController.navigate("home") { popUpTo("home"); launchSingleTop = true }
                        }
                    }
                } else NavHost(
                    navController = navController,
                    startDestination = Screen.Home.route,
                    modifier = Modifier.padding(innerPadding),
                    enterTransition = { M3NavMotion.enter(animations) },
                    exitTransition = { M3NavMotion.exit(animations) },
                    popEnterTransition = { M3NavMotion.popEnter(animations) },
                    popExitTransition = { M3NavMotion.popExit(animations) }) {
                    composable(Screen.Home.route) {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            HomeScreen(
                                homeViewModel = homeViewModel,
                                userId = uid,
                                userName = accountName,
                                unreadNotificationCount = unreadNotificationCount,
                                settlementPendingCount = pendingSettlements,
                                openAddSheetOnLaunch = openAddExpense,
                                onAddSheetLaunched = onAddExpenseHandled,
                                onNotificationClick = {
                                    navController.navigate("notifications")
                                },
                                onViewAllTransactions = {
                                    navController.navigate("all_transactions")
                                },
                                onSettings = { navController.navigate("profile") },
                                onCoinShopClick = { navController.navigate("perks") },
                                onReports = { navController.navigate("insights") },
                                onFriends = { navController.navigate("friends") },
                                onSpaces = { navController.navigate("space") },
                                onGoals = { navController.navigate("goals") },
                                onReview = { navController.navigate("upi_review") },
                                onPlanner = { navController.navigate("planner") },
                                onSettlements = { navController.navigate("groups") },
                                onMoneyTools = { navController.navigate("money_tools") },
                                onNavigateToBudgets = {
                                    navController.navigate("budgets")
                                })
                        }
                    }
                    composable("notifications") {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            NotificationsScreen(
                                viewModel = notificationViewModel,
                                onBack = { navController.popBackStack() },
                                onNavigateToSpace = { spaceId ->
                                    navController.navigate("space_detail/$spaceId")
                                })
                        }
                    }
                    composable("all_transactions") {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            AllTransactionsScreen(
                                homeViewModel = homeViewModel,
                                onBack = { navController.popBackStack() })
                        }
                    }
                    composable("upi_review") {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            UpiReviewScreen(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("insights") {
                        CompositionLocalProvider(LocalScreenAdSlots provides rememberScreenAdSlots()) {
                        com.invatech.pockit.ui.home.InsightsScreen(
                            homeViewModel = homeViewModel,
                            onBack = { navController.popBackStack() },
                            onBudgets = { navController.navigate("budgets") },
                            onTransactions = { navController.navigate("all_transactions") },
                            onAdvanced = { navController.navigate("advanced_reports") })
                        }
                    }
                    composable("perks") {
                        com.invatech.pockit.ui.commerce.PerksScreen(onBack={navController.popBackStack()})
                    }
                    composable("advanced_reports") {
                        CompositionLocalProvider(LocalScreenAdSlots provides rememberScreenAdSlots()) {
                        com.invatech.pockit.ui.commerce.AdvancedReportsScreen(homeViewModel,
                            onBack={navController.popBackStack()},onPerks={navController.navigate("perks")})
                        }
                    }
                    composable("goals") {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            GoalsScreen(onBack = { navController.popBackStack() })
                        }
                    }
                    composable("planner") {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            val wallet by homeViewModel.uiState.collectAsState()
                            PlannerScreen(
                                wallet.balancePaise, onBack = { navController.popBackStack() })
                        }
                    }
                    composable("budgets") {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            BudgetScreen(
                                onBack = { navController.popBackStack() })
                        }
                    }
                    composable("money_tools") {
                        MoneyToolsScreen(
                            onBack = { navController.popBackStack() },
                            onAccounts = { navController.navigate("wealth") },
                            onDebt = { navController.navigate("debt") },
                            onGoals = { navController.navigate("goals") },
                            onBudgets = { navController.navigate("budgets") },
                            onPlanner = { navController.navigate("planner") }
                        )
                    }
                    composable("wealth") {
                        com.invatech.pockit.ui.wealth.WealthScreen(
                            socialNetPaise = socialNetPaise,
                            socialPayablesPaise = socialPayablesPaise,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.Groups.route) {
                        GroupsHubScreen(
                            friendCount = friends.size,
                            spaceCount = spaces.size,
                            pendingSettlements = pendingSettlements,
                            smartSettlements = smartSettlements,
                            onFriends = { navController.navigate("friends") },
                            onSpaces = { navController.navigate("space") }
                        )
                    }
                    composable(Screen.Friends.route) {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            FriendsScreen(friendsVm = friendsViewModel)
                        }
                    }
                    composable(Screen.Space.route) {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            SpaceScreen(
                                viewModel = spaceViewModel, onOpenSpace = { spaceId ->
                                    navController.navigate("space_detail/$spaceId")
                                })
                        }
                    }
                    composable(Screen.Debt.route) {
                        DebtDashboardScreen(
                            viewModel = debtViewModel,
                            onAddLoan = { navController.navigate("debt_add") },
                            onOpenLoan = { navController.navigate("debt_detail/$it") },
                            onOpenCalendar = { navController.navigate("debt_calendar") }
                        )
                    }
                    composable("debt_add") {
                        AddLoanScreen(debtViewModel, onBack = { navController.popBackStack() })
                    }
                    composable("debt_calendar") {
                        EmiCalendarScreen(debtViewModel, onBack = { navController.popBackStack() }, onOpenLoan = { navController.navigate("debt_detail/$it") })
                    }
                    composable("debt_detail/{loanId}") { entry ->
                        val loanId = entry.arguments?.getString("loanId") ?: return@composable
                        LoanDetailScreen(debtViewModel, loanId, onBack = { navController.popBackStack() }, onEdit = { navController.navigate("debt_edit/${it.id}") })
                    }
                    composable("debt_edit/{loanId}") { entry ->
                        val loanId = entry.arguments?.getString("loanId") ?: return@composable
                        val loan by debtViewModel.loan(loanId).collectAsState(initial = null)
                        loan?.let { AddLoanScreen(debtViewModel, onBack = { navController.popBackStack() }, editLoan = it) }
                    }
                    composable("space_detail/{spaceId}") { backStackEntry ->
                        val spaceId =
                            backStackEntry.arguments?.getString("spaceId") ?: return@composable
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            SpaceDetailScreen(
                                spaceId = spaceId,
                                viewModel = spaceViewModel,
                                onBack = { navController.popBackStack() },
                                onAddExpense = {
                                    navController.navigate("space_detail/$spaceId/add_expense")
                                })
                        }
                    }
                    composable("space_detail/{spaceId}/add_expense") { backStackEntry ->
                        val spaceId =
                            backStackEntry.arguments?.getString("spaceId") ?: return@composable
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            AddExpenseScreen(
                                spaceId = spaceId,
                                viewModel = spaceViewModel,
                                onBack = { navController.popBackStack() })
                        }
                    }
                    composable(Screen.Profile.route) {
                        CompositionLocalProvider(
                            LocalNavAnimatedVisibilityScope provides this@composable,
                            LocalScreenAdSlots provides rememberScreenAdSlots()
                        ) {
                            androidx.activity.compose.BackHandler(enabled = navController.previousBackStackEntry != null) {
                                navController.popBackStack()
                            }
                            ProfileScreen(
                                onPerks = { navController.navigate("perks") },
                                onSignOut = onSignOut, onNavigateToBudgets = {
                                    navController.navigate("budgets")
                                })
                        }
                    }
                }
            }
        }
    }
}

package com.invatech.pockit.ui.navigation

/*
 * Main Compose navigation graph after access checks.
 * Shares ViewModels, binds account preferences, scopes ad resources and consumes one-shot external navigation requests.
 */

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.invatech.pockit.ui.home.ExperienceScreen
import com.invatech.pockit.ui.home.GamificationViewModel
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
    playIntroAfterLogin: Boolean = false,
    onLoginIntroStarted: () -> Unit = {},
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
    LaunchedEffect(uid) { com.invatech.pockit.data.billing.ProSubscriptionManager.initialize(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(uid, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                com.invatech.pockit.data.billing.ProSubscriptionManager.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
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
    val gamificationViewModel: GamificationViewModel = viewModel(key = "gamification_$uid")
    val spaceViewModel: SpaceViewModel = viewModel(key = "space_$uid")
    val friendsViewModel: FriendsViewModel = viewModel(key = "friends_$uid")
    val notificationViewModel: NotificationViewModel = viewModel(key = "notifications_$uid")
    val debtViewModel: DebtViewModel = viewModel(key = "debt_$uid")
    val billsViewModel: com.invatech.pockit.ui.bills.BillsViewModel = viewModel(key = "bills_$uid")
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

    val socialReceivablesPaise = remember(spaces, friends, uid) {
        val friendDue = friends.filter { it.netBalance > 0 }.sumOf { com.invatech.pockit.domain.Money.legacyPaise(it.netBalance) }
        val spaceDue = spaces.sumOf { space ->
            val net = com.invatech.pockit.ui.space.util.BalanceCalculator.netBalances(space)[uid] ?: 0.0
            if (net > 0) com.invatech.pockit.domain.Money.legacyPaise(net) else 0L
        }
        friendDue + spaceDue
    }

    // Widget / notification "quick add" opens the full-page Add Expense flow over Home.
    LaunchedEffect(openAddExpense) {
        if (openAddExpense) {
            navController.navigate("transaction/new/expense") { launchSingleTop = true }
            onAddExpenseHandled()
        }
    }

    // Handle deep link or notification intent route
    // Feature discovery: visiting a screen marks its feature as explored so Momo stops suggesting it.
    LaunchedEffect(currentRoute) {
        com.invatech.pockit.data.coach.CoachStore.markExplored(context, com.invatech.pockit.domain.coach.AppFeature.forRoute(currentRoute).map { it.id })
    }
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
                    "spin",
                    "themes",
                    "advanced_reports",
                    "budgets",
                    "upi_review",
                    "goals",
                    "planner",
                    "money_tools",
                    "wealth",
                    "debt",
                    "debt_calendar",
                    "bills",
                    "coach",
                    com.invatech.pockit.glance.WIDGET_UNLOCK_ROUTE
                ) -> initialRoute

                initialRoute == "transaction/new/income" || initialRoute == "transaction/new/expense" -> initialRoute

                Regex("space_detail/[A-Za-z0-9_-]+").matches(initialRoute) -> initialRoute
                else -> "home"
            }
            navController.navigate(safeRoute) {
                launchSingleTop = true
            }
            onRouteHandled()
        }
    }

    // Back on the Home root (nothing left to pop) asks for a second press before leaving the app.
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    DoubleBackToExit(
        enabled = currentRoute == Screen.Home.route && navController.previousBackStackEntry == null,
        snackbarHostState = snackbarHostState
    )

    // Momo's animated intro: first open, every fresh login, or a replay from Profile.
    // A widget/notification deep link defers the automatic first-open intro.
    val introStore = remember { com.invatech.pockit.data.intro.MomoIntroStore(context) }
    val openedExternally = remember { !initialRoute.isNullOrBlank() || openAddExpense }
    var showIntro by rememberSaveable {
        mutableStateOf(playIntroAfterLogin || com.invatech.pockit.data.intro.MomoIntroPolicy.shouldShow(introStore.seenVersion, openedExternally))
    }
    // Login replays the existing animated Momo hello even when this intro version was seen.
    // The auth signal can arrive after this composable's first frame, so it cannot be an
    // initializer-only decision in rememberSaveable.
    LaunchedEffect(playIntroAfterLogin) {
        if (playIntroAfterLogin) showIntro = true
    }

    Scaffold(
        modifier = if (showIntro) Modifier.clearAndSetSemantics {} else Modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = {
            androidx.compose.material3.SnackbarHost(snackbarHostState) { data ->
                androidx.compose.material3.Snackbar(
                    snackbarData = data,
                    shape = com.invatech.pockit.ui.theme.PockitRadius.pillShape,
                    containerColor = com.invatech.pockit.ui.theme.PockitColors.hero,
                    contentColor = com.invatech.pockit.ui.theme.PockitColors.onHero
                )
            }
        },
        topBar = {
            com.invatech.pockit.ui.common.OfflineStatusCard(online, offlineSync) {
                navController.navigate("perks") { launchSingleTop = true }
            }
        }, bottomBar = {
            Column {
                if (!showIntro && shouldShowBannerOnRoute(currentRoute)) {
                    com.invatech.pockit.ui.common.ads.PockitBannerAd(
                        modifier = Modifier.fillMaxWidth(),
                        placementKey = "screen.banner.${currentRoute.orEmpty()}"
                    )
                }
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
            }
        }) { innerPadding ->
        SharedTransitionLayout {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides this,
                com.invatech.pockit.ui.intro.LocalMomoIntroActive provides showIntro
            ) {
                if (!online && currentRoute != null) {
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
                            val billsState by billsViewModel.uiState.collectAsState()
                            HomeScreen(
                                homeViewModel = homeViewModel,
                                billsState = billsState,
                                onBills = { navController.navigate("bills") { launchSingleTop = true } },
                                gamificationViewModel = gamificationViewModel,
                                userId = uid,
                                userName = accountName,
                                unreadNotificationCount = unreadNotificationCount,
                                settlementPendingCount = pendingSettlements,
                                onAddExpense = { navController.navigate("transaction/new/expense") { launchSingleTop = true } },
                                onAddIncome = { navController.navigate("transaction/new/income") { launchSingleTop = true } },
                                onEditTransaction = { id -> navController.navigate("transaction/edit/$id") { launchSingleTop = true } },
                                onNotificationClick = {
                                    navController.navigate("notifications")
                                },
                                onViewAllTransactions = {
                                    navController.navigate("all_transactions")
                                },
                                onSettings = { navController.navigate("profile") },
                                onCoinShopClick = { navController.navigate("perks") },
                                onExperienceClick = { navController.navigate("experience") { launchSingleTop = true } },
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
                                },
                                onOpenCoach = { navController.navigate("coach") { launchSingleTop = true } },
                                onCoachAction = { action -> navController.navigate(coachRoute(action)) { launchSingleTop = true } },
                                onOpenFeature = { route -> navController.navigate(route) { launchSingleTop = true } })
                        }
                    }
                    composable("coach") {
                        com.invatech.pockit.ui.coach.CoachScreen(
                            onBack = { navController.popBackStack() },
                            onAction = { action -> navController.navigate(coachRoute(action)) { launchSingleTop = true } },
                            coach = androidx.lifecycle.viewmodel.compose.viewModel(key = "coach_$uid")
                        )
                    }
                    composable("experience") {
                        ExperienceScreen(
                            onBack = { navController.popBackStack() },
                            onLogExpense = { navController.navigate("transaction/new/expense") },
                            onSaveToGoal = { navController.navigate("goals") },
                            gamificationViewModel = gamificationViewModel
                        )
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
                                onBack = { navController.popBackStack() },
                                onEditTransaction = { id -> navController.navigate("transaction/edit/$id") { launchSingleTop = true } })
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
                        com.invatech.pockit.ui.commerce.PerksScreen(
                            onBack = { navController.popBackStack() },
                            onOpenSpin = { navController.navigate("spin") { launchSingleTop = true } },
                            onOpenThemes = { navController.navigate("themes") { launchSingleTop = true } }
                        )
                    }
                    composable(com.invatech.pockit.glance.WIDGET_UNLOCK_ROUTE) {
                        com.invatech.pockit.ui.commerce.PerksScreen(
                            onBack = { navController.popBackStack() },
                            onOpenSpin = { navController.navigate("spin") { launchSingleTop = true } },
                            onOpenThemes = { navController.navigate("themes") { launchSingleTop = true } },
                            focusWidget = true
                        )
                    }
                    composable("spin") {
                        com.invatech.pockit.ui.commerce.SpinWheelScreen(onBack = { navController.popBackStack() })
                    }
                    composable("themes") {
                        com.invatech.pockit.ui.commerce.ThemesScreen(onBack = { navController.popBackStack() })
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
                    composable(Screen.MoneyTools.route) {
                        val wallet by homeViewModel.uiState.collectAsState()
                        val debtState by debtViewModel.uiState.collectAsState()
                        val billsState by billsViewModel.uiState.collectAsState()
                        MoneyToolsScreen(
                            bills = billsState,
                            onBills = { navController.navigate("bills") { launchSingleTop = true } },
                            balancePaise = wallet.balancePaise,
                            transactions = wallet.transactions,
                            debt = debtState,
                            socialNetPaise = socialNetPaise,
                            socialPayablesPaise = socialPayablesPaise,
                            onAccounts = { navController.navigate("wealth") },
                            onDebt = { navController.navigate("debt") },
                            onGoals = { navController.navigate("goals") },
                            onBudgets = { navController.navigate("budgets") },
                            onPlanner = { navController.navigate("planner") },
                            onInsights = { navController.navigate("insights") },
                            onReports = { navController.navigate("advanced_reports") }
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
                            receivablePaise = socialReceivablesPaise,
                            payablePaise = socialPayablesPaise,
                            friends = friends,
                            spaces = spaces,
                            userId = uid,
                            pendingSettlements = pendingSettlements,
                            smartSettlements = smartSettlements,
                            onFriends = { navController.navigate("friends") },
                            onSpaces = { navController.navigate("space") },
                            onOpenSpace = { id -> navController.navigate("space_detail/$id") { launchSingleTop = true } }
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
                            FriendsScreen(friendsVm = friendsViewModel, onBack = { navController.popBackStack() })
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
                                viewModel = spaceViewModel,
                                onOpenSpace = { spaceId ->
                                    navController.navigate("space_detail/$spaceId") { launchSingleTop = true }
                                },
                                onBack = { navController.popBackStack() })
                        }
                    }
                    composable(Screen.Debt.route) {
                        DebtDashboardScreen(
                            viewModel = debtViewModel,
                            onAddLoan = { navController.navigate("debt_add") },
                            onOpenLoan = { navController.navigate("debt_detail/$it") },
                            onOpenCalendar = { navController.navigate("debt_calendar") },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("bills") {
                        com.invatech.pockit.ui.bills.BillsScreen(
                            viewModel = billsViewModel,
                            onBack = { navController.popBackStack() },
                            onAdd = { navController.navigate("bills/new") { launchSingleTop = true } },
                            onEdit = { id -> navController.navigate("bills/edit/$id") { launchSingleTop = true } }
                        )
                    }
                    composable("bills/new") {
                        com.invatech.pockit.ui.bills.BillFormScreen(billsViewModel, existing = null, onBack = { navController.popBackStack() })
                    }
                    composable("bills/edit/{billId}") { entry ->
                        val billId = entry.arguments?.getString("billId") ?: return@composable
                        val billsState by billsViewModel.uiState.collectAsState()
                        // Hold the first loaded copy so the form keeps its data while a delete completes.
                        var bill by remember(billId) { mutableStateOf<com.invatech.pockit.data.local.entity.SubscriptionEntity?>(null) }
                        if (bill == null) bill = (billsState.bills + billsState.paused).firstOrNull { it.id == billId }?.entity
                        val current = bill
                        if (current != null) com.invatech.pockit.ui.bills.BillFormScreen(billsViewModel, existing = current, onBack = { navController.popBackStack() })
                        else if (!billsState.loading) LaunchedEffect(billId) { navController.popBackStack() }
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
                                    navController.navigate("space_detail/$spaceId/add_expense") { launchSingleTop = true }
                                },
                                onOpenMember = { memberId ->
                                    navController.navigate("space_detail/$spaceId/member/$memberId") { launchSingleTop = true }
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
                    composable("space_detail/{spaceId}/member/{memberId}") { entry ->
                        val spaceId = entry.arguments?.getString("spaceId") ?: return@composable
                        val memberId = entry.arguments?.getString("memberId") ?: return@composable
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                            com.invatech.pockit.ui.space.detail.GroupMemberDetailScreen(
                                spaceId = spaceId,
                                memberId = memberId,
                                viewModel = spaceViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                    composable(
                        "transaction/new/{type}",
                        enterTransition = { M3NavMotion.formEnter(animations) },
                        popExitTransition = { M3NavMotion.formExit(animations) }
                    ) { entry ->
                        val type = if (entry.arguments?.getString("type") == "income") {
                            com.invatech.pockit.ui.home.model.WalletTransactionType.INCOME
                        } else com.invatech.pockit.ui.home.model.WalletTransactionType.EXPENSE
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                            com.invatech.pockit.ui.home.TransactionFormScreen(
                                homeViewModel = homeViewModel,
                                initialType = type,
                                onBack = { navController.popBackStack() },
                                groups = spaces.filter { !it.isHousehold }.map {
                                    com.invatech.pockit.ui.home.SplitGroupOption(it.id, it.name, it.emoji)
                                },
                                onSplitWithGroup = { spaceId ->
                                    navController.popBackStack()
                                    navController.navigate("space_detail/$spaceId/add_expense") { launchSingleTop = true }
                                }
                            )
                        }
                    }
                    composable(
                        "transaction/edit/{transactionId}",
                        enterTransition = { M3NavMotion.formEnter(animations) },
                        popExitTransition = { M3NavMotion.formExit(animations) }
                    ) { entry ->
                        val id = entry.arguments?.getString("transactionId") ?: return@composable
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                            com.invatech.pockit.ui.home.TransactionFormScreen(
                                homeViewModel = homeViewModel,
                                initialType = com.invatech.pockit.ui.home.model.WalletTransactionType.EXPENSE,
                                editTransactionId = id,
                                onBack = { navController.popBackStack() }
                            )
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
                                onThemes = { navController.navigate("themes") },
                                onMeetMomo = { showIntro = true },
                                onSignOut = onSignOut, onNavigateToBudgets = {
                                    navController.navigate("budgets")
                                })
                        }
                    }
                }
            }
        }
    }

    // Drawn after the Scaffold, so it stacks on top inside MainActivity's Crossfade box.
    com.invatech.pockit.ui.common.mascot.MomoSaveCelebrationHost(suppressed = showIntro)
    // Occasional Pockit Pro pop-up on Home (frequency rules in ProPaywallPolicy).
    com.invatech.pockit.ui.commerce.ProPaywallHost(
        onHome = currentRoute == Screen.Home.route,
        suppressed = showIntro,
        openedExternally = openedExternally
    )
    // Full-screen Momo moment for big wins (Pro purchase, theme unlock); auto-dismisses.
    com.invatech.pockit.ui.common.mascot.MomoMomentHost(suppressed = showIntro)
    if (showIntro) com.invatech.pockit.ui.intro.MomoIntro(
        onStarted = { introStore.markSeen(); onLoginIntroStarted() },
        onFinished = { showIntro = false }
    )
}

/** Persistent banner coverage for browsing screens; entry and purchase flows stay free of banners. */
private fun shouldShowBannerOnRoute(route: String?): Boolean = route in setOf(
    "home", "coach", "experience", "notifications", "all_transactions", "insights",
    "spin", "themes", "advanced_reports", "goals", "planner", "budgets", "money_tools", "wealth",
    "groups", "friends", "space", "debt", "debt_calendar", "debt_detail/{loanId}",
    "space_detail/{spaceId}", "space_detail/{spaceId}/member/{memberId}", "profile"
)

/** Destination for a Smart Coach tip button. */
private fun coachRoute(action: com.invatech.pockit.domain.coach.CoachAction): String = when (action) {
    com.invatech.pockit.domain.coach.CoachAction.BUDGETS -> "budgets"
    com.invatech.pockit.domain.coach.CoachAction.DEBT -> Screen.Debt.route
    com.invatech.pockit.domain.coach.CoachAction.GOALS -> "goals"
    com.invatech.pockit.domain.coach.CoachAction.FRIENDS -> Screen.Friends.route
    com.invatech.pockit.domain.coach.CoachAction.TRANSACTIONS -> "all_transactions"
    com.invatech.pockit.domain.coach.CoachAction.ADD_EXPENSE -> "transaction/new/expense"
    com.invatech.pockit.domain.coach.CoachAction.INSIGHTS -> "insights"
}

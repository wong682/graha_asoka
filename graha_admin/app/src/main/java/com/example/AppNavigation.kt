package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.notifications.NotificationPermissionPrompt
import com.example.core.designsystem.GrahaGreenDark
import com.example.core.designsystem.GrahaGreenSoft
import com.example.feature.auth.AdminSignInScreen
import com.example.feature.auth.PasswordRecoveryScreen
import com.example.feature.booking.BookingScreen
import com.example.feature.catalog.CatalogScreen
import com.example.feature.content.ContentCmsScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.expenses.ExpensesScreen
import com.example.feature.more.MoreMenuScreen
import com.example.feature.orders.OrdersScreen
import com.example.feature.receipts.ReceiptsScreen
import com.example.feature.reports.ReportsScreen
import com.example.feature.settings.SettingsScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

sealed class GrahaRoute(val route: String) {
    data object Home : GrahaRoute("home")
    data object Booking : GrahaRoute("booking")
    data object Orders : GrahaRoute("orders")
    data object Receipts : GrahaRoute("receipts")
    data object More : GrahaRoute("more")
    data object Catalog : GrahaRoute("catalog")
    data object Expenses : GrahaRoute("expenses")
    data object Reports : GrahaRoute("reports")
    data object ContentCms : GrahaRoute("content_cms")
    data object Settings : GrahaRoute("settings")
}

private data class BottomNavTab(
    val route: GrahaRoute,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomNavTab(GrahaRoute.Home, "Home", Icons.Outlined.Home, Icons.Filled.Home, "nav_home"),
    BottomNavTab(GrahaRoute.Booking, "Booking", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth, "nav_booking"),
    BottomNavTab(GrahaRoute.Orders, "Order", Icons.Outlined.RestaurantMenu, Icons.Filled.RestaurantMenu, "nav_orders"),
    BottomNavTab(GrahaRoute.Receipts, "Nota", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong, "nav_receipts"),
    BottomNavTab(GrahaRoute.More, "Lainnya", Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz, "nav_more")
)

@Composable
fun GrahaAdminRoot(viewModel: GrahaAdminViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val problem by viewModel.liveProblem.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.session.isSignedIn, lifecycle) {
        if (state.session.isSignedIn) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { viewModel.refreshLive(); delay(15_000) }
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (!state.session.isSignedIn) {
        var showPasswordRecovery by remember { mutableStateOf(false) }
        var recoveryInitialEmail by remember { mutableStateOf("") }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (showPasswordRecovery) {
                    PasswordRecoveryScreen(
                        initialEmail = recoveryInitialEmail.ifBlank { state.session.rememberedEmail },
                        emailPlaceholder = viewModel.authEmailPlaceholder,
                        isMockAuthMode = viewModel.isMockAuthMode,
                        isProviderAvailable = viewModel.authProviderAvailable,
                        simulatedOtpNotice = viewModel.authSimulatedOtpNotice,
                        onRequestReset = viewModel::requestPasswordReset,
                        onVerifyOtp = viewModel::verifyResetOtp,
                        onResetPassword = viewModel::resetPassword,
                        onBackToLogin = { showPasswordRecovery = false }
                    )
                } else {
                    AdminSignInScreen(
                        rememberedEmail = state.session.rememberedEmail,
                        emailPlaceholder = viewModel.authEmailPlaceholder,
                        isMockAuthMode = viewModel.isMockAuthMode,
                        isProviderAvailable = viewModel.authProviderAvailable,
                        providerLabel = viewModel.authProviderLabel,
                        providerDescription = viewModel.authProviderDescription,
                        onSignIn = viewModel::signIn,
                        onForgotPassword = { prefilled ->
                            recoveryInitialEmail = prefilled
                            showPasswordRecovery = true
                        },
                        onForgetRememberedEmail = viewModel::forgetRememberedEmail
                    )
                }
            }
        }
        return
    }

    if (problem == null) NotificationPermissionPrompt(onRefresh = viewModel::refreshDiagnostics)

    // A failed data read is not an empty dashboard. Block all mutations until a real refresh succeeds.
    if (problem != null) {
        AlertDialog(onDismissRequest = {}, title = { Text("Data belum tersinkron") },
            text = { Text(problem ?: "Muat ulang data dari Supabase.") },
            confirmButton = { TextButton(onClick = viewModel::refreshExpirySweep) { Text("Muat ulang") } },
            dismissButton = { TextButton(onClick = viewModel::signOut) { Text("Keluar") } })
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: GrahaRoute.Home.route
    val showMainChrome = currentRoute in bottomTabs.map { it.route.route }

    fun navigateTab(route: GrahaRoute) {
        navController.navigate(route.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showMainChrome) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route.route
                        val badgeCount = when (tab.route) {
                            GrahaRoute.Booking -> state.dashboard.pendingBookingsCount
                            GrahaRoute.Orders -> state.dashboard.waitingOrdersCount
                            else -> 0
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            icon = {
                                BadgedBox(badge = { if (badgeCount > 0) Badge { Text("$badgeCount") } }) {
                                    Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            // Use WindowInsets.safeDrawing on sub-screens and rail mode so gesture bars never clip bottom items.
            val scaffoldInsets = if (!useRail && showMainChrome) WindowInsets.statusBars else WindowInsets.safeDrawing

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = scaffoldInsets,
                topBar = {
                    if(state.testMode) Surface(color=MaterialTheme.colorScheme.tertiaryContainer) {
                        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal=12.dp,vertical=4.dp)) {
                            Text("MODE PENGUJIAN • data admin baru dummy",modifier=Modifier.weight(1f),style=MaterialTheme.typography.labelMedium)
                            TextButton(onClick={viewModel.setTestMode(false)}) { Text("Matikan") }
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && showMainChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route.route
                                val badgeCount = when (tab.route) {
                                    GrahaRoute.Booking -> state.dashboard.pendingBookingsCount
                                    GrahaRoute.Orders -> state.dashboard.waitingOrdersCount
                                    else -> 0
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        BadgedBox(badge = { if (badgeCount > 0) Badge { Text("$badgeCount") } }) {
                                            Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = GrahaGreenDark,
                                        selectedTextColor = GrahaGreenDark,
                                        indicatorColor = GrahaGreenSoft,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = GrahaRoute.Home.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                ) {
                    composable(GrahaRoute.Home.route) {
                        DashboardScreen(
                            state = state,
                            onRefresh = viewModel::refreshExpirySweep,
                            onOpenBookings = { navigateTab(GrahaRoute.Booking) },
                            onOpenOrders = { navigateTab(GrahaRoute.Orders) },
                            onOpenReceipts = { navigateTab(GrahaRoute.Receipts) },
                            onOpenReports = { navController.navigate(GrahaRoute.Reports.route) },
                            onApproveBooking = viewModel::approveBooking,
                            onSimulateOrderDing = { viewModel.testOrderDing() }
                        )
                    }
                    composable(GrahaRoute.Booking.route) {
                        BookingScreen(
                            state = state,
                            onSelectDayOffset = viewModel::setScheduleDayOffset,
                            onRefresh = viewModel::refreshExpirySweep,
                            onCreateWalkIn = viewModel::createWalkIn,
                            onAddBlock = viewModel::addBlock,
                            onRemoveBlock = viewModel::removeBlock,
                            onApprove = viewModel::approveBooking,
                            onReject = viewModel::rejectBooking,
                            onCancel = viewModel::cancelBooking,
                            onReschedule = viewModel::rescheduleBooking,
                            onStartSession = viewModel::startSession,
                            onEndSession = viewModel::endSession,
                            onExtendSession = viewModel::extendSession,
                            onMarkNoShow = viewModel::markNoShow,
                            onConfirmPayment = viewModel::confirmBookingPayment
                        )
                    }
                    composable(GrahaRoute.Orders.route) {
                        OrdersScreen(
                            state = state,
                            onTransition = viewModel::transitionOrder,
                            onCancelItem = viewModel::cancelOrderItem,
                            onConfirmPayment = viewModel::confirmOrderPayment,
                            onSimulateIncomingOrder = { viewModel.testOrderDing() }
                        )
                    }
                    composable(GrahaRoute.Receipts.route) {
                        ReceiptsScreen(
                            state = state,
                            onSaveManual = viewModel::saveManualReceipt,
                            onDeleteManual = viewModel::deleteManualReceipt,
                            onCorrectAuto = viewModel::correctAutoReceipt
                        )
                    }
                    composable(GrahaRoute.More.route) {
                        MoreMenuScreen(
                            state = state,
                            onOpenCatalog = { navController.navigate(GrahaRoute.Catalog.route) },
                            onOpenExpenses = { navController.navigate(GrahaRoute.Expenses.route) },
                            onOpenReports = { navController.navigate(GrahaRoute.Reports.route) },
                            onOpenContentCms = { navController.navigate(GrahaRoute.ContentCms.route) },
                            onOpenSettings = { navController.navigate(GrahaRoute.Settings.route) },
                            onSignOut = viewModel::signOut
                        )
                    }
                    composable(GrahaRoute.Catalog.route) {
                        CatalogScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveProduct = viewModel::saveProduct,
                            onToggleAvailability = viewModel::toggleProductAvailability,
                            onDeleteProduct = viewModel::deleteProduct
                        )
                    }
                    composable(GrahaRoute.Expenses.route) {
                        ExpensesScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSave = viewModel::saveExpense,
                            onDelete = viewModel::deleteExpense
                        )
                    }
                    composable(GrahaRoute.Reports.route) {
                        ReportsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            viewModel = viewModel,
                            onOpenBooking = { navigateTab(GrahaRoute.Booking) },
                            onOpenOrders = { navigateTab(GrahaRoute.Orders) },
                            onOpenReceipts = { navigateTab(GrahaRoute.Receipts) },
                            onOpenExpenses = { navController.navigate(GrahaRoute.Expenses.route) },
                            onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    }
                    composable(GrahaRoute.ContentCms.route) {
                        ContentCmsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveWebsite = viewModel::updateWebsiteSettings,
                            onSaveEvent = viewModel::saveEvent,
                            onDeleteEvent = viewModel::deleteEvent,
                            onSaveService = viewModel::saveRacketService,
                            onDeleteService = viewModel::deleteRacketService
                        )
                    }
                    composable(GrahaRoute.Settings.route) {
                        SettingsScreen(
                            state = state,
                            isMockAuthMode = viewModel.isMockAuthMode,
                            onBack = { navController.popBackStack() },
                            onUpdateAdminProfile = viewModel::updateAdminProfile,
                            onUpdateEmail = viewModel::updateAdminEmail,
                            onUpdatePassword = viewModel::updateAdminPassword,
                            onUpdateBusinessSettings = viewModel::updateBusinessSettings,
                            onUpdateNotifPrefs = viewModel::updateNotificationPrefs,
                            onTestDing = { viewModel.testOrderDing() },
                            onTestBooking = viewModel::testBookingNotification,
                            onRefreshDiagnostics = viewModel::refreshDiagnostics,
                            onIssueRecoveryToken = viewModel::issueRecoveryToken,
                            onClearRecoveryToken = viewModel::clearRecoveryToken,
                            onResetDemoData = viewModel::resetDemoData,
                            onSignOut = viewModel::signOut,
                            onTestModeChange = viewModel::setTestMode,
                            onIssueWebTestCode = viewModel::issueWebTestCode
                        )
                    }
                }
            }
        }
    }
}

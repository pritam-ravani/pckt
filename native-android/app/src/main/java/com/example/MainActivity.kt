package com.example

import com.example.ui.KoshUiState
import com.example.ui.MainViewModel
import com.example.ui.TransactionFilter
import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.db.TransactionEntity
import com.example.service.SmsInboxScanner
import com.example.service.TransactionNotificationListenerService
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import com.example.data.prefs.ThemeMode
import com.example.ui.components.GlassAmbientBackground
import com.example.ui.screens.AddManualTransactionSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DuplicatesScreen
import com.example.ui.screens.QuickPasteScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionDetailSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.GlassBorderDark
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.KoshTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.BiometricHelper

object KoshRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_TRANSACTIONS = "transactions"
    const val ROUTE_ANALYTICS = "analytics"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_QUICK_PASTE = "quick_paste"
    const val ROUTE_DUPLICATES = "duplicates"
    const val ROUTE_CATEGORIES = "categories"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    NavTab(KoshRoutes.ROUTE_DASHBOARD, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab(KoshRoutes.ROUTE_TRANSACTIONS, "Activity", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavTab(KoshRoutes.ROUTE_ANALYTICS, "Trends", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    NavTab(KoshRoutes.ROUTE_SETTINGS, "More", Icons.Rounded.Settings, Icons.Outlined.Settings)
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val filter by viewModel.filter.collectAsStateWithLifecycle()

            KoshTheme(themeMode = uiState.prefs.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!uiState.isUnlocked) {
                        LockScreen(
                            onUnlockClick = {
                                if (BiometricHelper.canAuthenticate(this)) {
                                    BiometricHelper.authenticate(
                                        activity = this,
                                        onSuccess = { viewModel.setUnlocked(true) },
                                        onError = { viewModel.showMessage(it) }
                                    )
                                } else {
                                    viewModel.setUnlocked(true)
                                }
                            }
                        )
                    } else {
                        KoshMainScaffold(
                            activity = this,
                            viewModel = viewModel,
                            uiState = uiState,
                            filter = filter
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockScreen(onUnlockClick: () -> Unit) {
    LaunchedEffect(Unit) { onUnlockClick() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Fingerprint,
            contentDescription = "Locked",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Kosh is Locked",
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = SpaceGroteskFontFamily)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Unlock with biometrics or device PIN to view your finances.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onUnlockClick, modifier = Modifier.testTag("unlock_app_button")) {
            Text("Unlock")
        }
    }
}

@Composable
private fun KoshMainScaffold(
    activity: FragmentActivity,
    viewModel: MainViewModel,
    uiState: KoshUiState,
    filter: TransactionFilter
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: KoshRoutes.ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }

    var hasSmsPermission by remember { mutableStateOf(SmsInboxScanner.hasReadSmsPermission(context)) }
    var isNotifListenerGranted by remember {
        mutableStateOf(TransactionNotificationListenerService.isListenerPermissionGranted(context))
    }
    var showAddManual by remember { mutableStateOf(false) }
    var selectedTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted
        if (granted) {
            viewModel.syncSmsInbox(context)
        } else {
            viewModel.showMessage("SMS permission denied. Use Quick Paste or Notification Capture anytime.")
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setBudgetAlerts(true)
        } else {
            viewModel.showMessage("Notification permission denied — budget alerts disabled.")
            viewModel.setBudgetAlerts(false)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportJsonToUri(context, uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importJsonFromUri(context, uri)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCsvToUri(context, uri)
    }

    // Trigger non-blocking background SMS sync AFTER UI is rendered if already permitted
    LaunchedEffect(Unit) {
        hasSmsPermission = SmsInboxScanner.hasReadSmsPermission(context)
        isNotifListenerGranted = TransactionNotificationListenerService.isListenerPermissionGranted(context)
        if (hasSmsPermission && uiState.transactions.isEmpty() && !uiState.syncProgress.isScanning) {
            viewModel.syncSmsInbox(context)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    val showTopLevelNav = currentRoute in bottomTabs.map { it.route }
    val filteredTxs = remember(uiState.transactions, filter, uiState.categoriesById) {
        viewModel.filteredTransactions(uiState, filter)
    }

    val useDark = when (uiState.prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    GlassAmbientBackground(useDark = useDark) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showTopLevelNav && !useRail) {
                        NavigationBar(
                            containerColor = if (useDark) Color(0xCC111A18) else Color(0xDEFFFFFF),
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .border(
                                    width = 0.75.dp,
                                    color = if (useDark) GlassBorderDark else GlassBorderLight
                                )
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(KoshRoutes.ROUTE_DASHBOARD) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab.route == KoshRoutes.ROUTE_SETTINGS && uiState.duplicatePairs.isNotEmpty()) {
                                                Badge { Text("${uiState.duplicatePairs.size}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(KoshRoutes.ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = KoshRoutes.ROUTE_DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        composable(KoshRoutes.ROUTE_DASHBOARD) {
                            DashboardScreen(
                                uiState = uiState,
                                hasSmsPermission = hasSmsPermission,
                                onRequestSmsPermission = { smsPermissionLauncher.launch(Manifest.permission.READ_SMS) },
                                onDismissOnboarding = { viewModel.dismissSmsOnboarding() },
                                onSyncSms = {
                                    if (hasSmsPermission) viewModel.syncSmsInbox(context)
                                    else smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                                },
                                onOpenQuickPaste = { navController.navigate(KoshRoutes.ROUTE_QUICK_PASTE) },
                                onOpenAddManual = { showAddManual = true },
                                onOpenDuplicates = { navController.navigate(KoshRoutes.ROUTE_DUPLICATES) },
                                onOpenAllTransactions = {
                                    navController.navigate(KoshRoutes.ROUTE_TRANSACTIONS) {
                                        popUpTo(KoshRoutes.ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onOpenTrends = {
                                    navController.navigate(KoshRoutes.ROUTE_ANALYTICS) {
                                        popUpTo(KoshRoutes.ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onSelectMonth = viewModel::setSelectedMonth,
                                onStepMonth = viewModel::stepSelectedMonth,
                                onTransactionClick = { selectedTx = it }
                            )
                        }

                        composable(KoshRoutes.ROUTE_TRANSACTIONS) {
                            TransactionsScreen(
                                uiState = uiState,
                                filter = filter,
                                filteredTransactions = filteredTxs,
                                onUpdateFilter = viewModel::updateFilter,
                                onResetFilter = viewModel::resetFilter,
                                onTransactionClick = { selectedTx = it },
                                onAssignCategory = viewModel::assignCategoryAndRemember,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onAddManual = { showAddManual = true }
                            )
                        }

                        composable(KoshRoutes.ROUTE_ANALYTICS) {
                            AnalyticsScreen(uiState = uiState)
                        }

                        composable(KoshRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                uiState = uiState,
                                hasSmsPermission = hasSmsPermission,
                                isNotifListenerGranted = isNotifListenerGranted,
                                onRequestSmsPermission = { smsPermissionLauncher.launch(Manifest.permission.READ_SMS) },
                                onSyncSms = { days -> viewModel.syncSmsInbox(context, days) },
                                onSetScanDays = viewModel::setDefaultScanDays,
                                onOpenQuickPaste = { navController.navigate(KoshRoutes.ROUTE_QUICK_PASTE) },
                                onOpenDuplicates = { navController.navigate(KoshRoutes.ROUTE_DUPLICATES) },
                                onOpenCategories = { navController.navigate(KoshRoutes.ROUTE_CATEGORIES) },
                                onOpenNotifListenerSettings = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                    }.onFailure {
                                        viewModel.showMessage("Open Android Settings → Notification Access to enable Kosh.")
                                    }
                                },
                                onToggleNotifListener = viewModel::setNotificationListenerEnabled,
                                onToggleBudgetAlerts = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.setBudgetAlerts(enabled)
                                    }
                                },
                                onToggleBiometricLock = { enabled ->
                                    if (enabled && !BiometricHelper.canAuthenticate(activity)) {
                                        viewModel.showMessage("Set up a fingerprint or screen lock on this device first.")
                                    } else {
                                        viewModel.setBiometricLock(enabled)
                                    }
                                },
                                onSetThemeMode = viewModel::setThemeMode,
                                onExportJson = { exportJsonLauncher.launch("kosh_backup.json") },
                                onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                onExportCsv = { exportCsvLauncher.launch("kosh_transactions.csv") },
                                onClearAllData = viewModel::clearAllData
                            )
                        }

                        composable(KoshRoutes.ROUTE_QUICK_PASTE) {
                            QuickPasteScreen(
                                onBack = { navController.popBackStack() },
                                onImport = viewModel::importPastedMessages
                            )
                        }

                        composable(KoshRoutes.ROUTE_DUPLICATES) {
                            DuplicatesScreen(
                                pairs = uiState.duplicatePairs,
                                onBack = { navController.popBackStack() },
                                onKeepOne = viewModel::resolveDuplicateKeepOne,
                                onKeepBoth = viewModel::resolveDuplicateKeepBoth,
                                onAutoMerge = viewModel::resolveDuplicateAutoMerge,
                                onAutoMergeAll = viewModel::autoMergeAllDuplicates
                            )
                        }

                        composable(KoshRoutes.ROUTE_CATEGORIES) {
                            CategoriesScreen(
                                categories = uiState.categories,
                                merchantRules = uiState.merchantRules,
                                onBack = { navController.popBackStack() },
                                onAddCategory = viewModel::addCustomCategory,
                                onDeleteCategory = viewModel::deleteCategory
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showAddManual) {
        AddManualTransactionSheet(
            categories = uiState.categories,
            onDismiss = { showAddManual = false },
            onSave = viewModel::addManualTransaction
        )
    }

    selectedTx?.let { tx ->
        val allDebits = remember(uiState.transactions) {
            uiState.transactions.filter { it.type == "DEBIT" && !it.isTransfer }
        }
        TransactionDetailSheet(
            transaction = tx,
            categories = uiState.categories,
            allDebits = allDebits,
            onDismiss = { selectedTx = null },
            onSave = viewModel::updateTransaction,
            onDelete = viewModel::deleteTransaction,
            onLinkRefund = viewModel::linkRefund
        )
    }
}

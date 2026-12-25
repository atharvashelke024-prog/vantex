package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.findActivity
import com.example.auth.performSignOut
import com.example.data.AppPreferences
import com.example.data.BiometricAuthHelper
import com.example.data.BrokerSourceType
import com.example.data.TradeVaultRepository
import com.example.model.Trade
import com.example.ui.components.BiometricLockScreen
import com.example.ui.components.DateTimeRangeSheet
import com.example.ui.components.ShareAppSheet
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TradeVaultTheme
import com.example.viewmodel.TradeVaultViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD("dashboard", "Overview", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    JOURNAL("journal", "Journal", Icons.Rounded.Book, Icons.Outlined.Book),
    ANALYTICS("analytics", "Analytics", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
}

@Composable
fun TradeVaultRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context.applicationContext) }
    val scope = rememberCoroutineScope()

    val themeMode by prefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
    val biometricEnabled by prefs.biometricLockEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val shareLink by prefs.shareLinkFlow.collectAsStateWithLifecycle(initialValue = AppPreferences.DEFAULT_SHARE_LINK)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isVaultLocked by remember { mutableStateOf(false) }
    var lockError by remember { mutableStateOf<String?>(null) }
    var initialLockChecked by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Lock vault when app starts with biometrics enabled or returns from background
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(biometricEnabled, currentUser) {
        if (currentUser != null && biometricEnabled && !initialLockChecked) {
            isVaultLocked = true
            initialLockChecked = true
        }
    }

    DisposableEffect(lifecycleOwner, biometricEnabled, currentUser) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && biometricEnabled && currentUser != null) {
                isVaultLocked = true
                lockError = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val triggerBiometricPrompt: () -> Unit = {
        val activity = context.findActivity() as? FragmentActivity
        if (activity != null) {
            lockError = null
            BiometricAuthHelper.authenticate(
                activity = activity,
                onSuccess = {
                    isVaultLocked = false
                    lockError = null
                },
                onError = { msg ->
                    lockError = msg
                },
            )
        } else {
            lockError = "Biometric prompt requires an active window."
        }
    }

    LaunchedEffect(isVaultLocked, currentUser) {
        if (isVaultLocked && currentUser != null) {
            triggerBiometricPrompt()
        }
    }

    TradeVaultTheme(themeMode = themeMode) {
        val user = currentUser
        when {
            user == null -> {
                AuthScreen(onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    if (biometricEnabled) {
                        isVaultLocked = false
                        initialLockChecked = true
                    }
                })
            }
            isVaultLocked -> {
                BiometricLockScreen(
                    errorMessage = lockError,
                    onUnlockClick = triggerBiometricPrompt,
                    onDisableAndUnlock = {
                        scope.launch { prefs.setBiometricLockEnabled(false) }
                        isVaultLocked = false
                        lockError = null
                    },
                )
            }
            else -> {
                val uid = user.uid
                key(uid) {
                    TradeVaultAuthenticatedHost(
                        currentUserId = uid,
                        userDisplayName = user.displayName,
                        userEmail = user.email,
                        themeMode = themeMode,
                        biometricEnabled = biometricEnabled,
                        shareLink = shareLink,
                        onChangeTheme = { mode -> scope.launch { prefs.setThemeMode(mode) } },
                        onToggleBiometric = { enabled ->
                            scope.launch {
                                prefs.setBiometricLockEnabled(enabled)
                                if (enabled) isVaultLocked = false
                            }
                        },
                        onSaveShareLink = { link -> scope.launch { prefs.setShareLink(link) } },
                        onLockNow = {
                            isVaultLocked = true
                            lockError = null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TradeVaultAuthenticatedHost(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    themeMode: ThemeMode,
    biometricEnabled: Boolean,
    shareLink: String,
    onChangeTheme: (ThemeMode) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSaveShareLink: (String) -> Unit,
    onLockNow: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TradeVaultViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                TradeVaultViewModel(
                    repository = TradeVaultRepository(db),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                )
            }
        },
    )

    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val tradesUiState by viewModel.tradesState.collectAsStateWithLifecycle()
    val rangeTrades by viewModel.rangeTrades.collectAsStateWithLifecycle()
    val analytics by viewModel.analyticsSnapshot.collectAsStateWithLifecycle()
    val filteredJournal by viewModel.filteredJournalTrades.collectAsStateWithLifecycle()
    val timeRange by viewModel.timeRange.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val breakdownSort by viewModel.breakdownSort.collectAsStateWithLifecycle()
    val customTags by viewModel.customTagsState.collectAsStateWithLifecycle()
    val psychologyOptions by viewModel.allPsychologyOptions.collectAsStateWithLifecycle()
    val setupOptions by viewModel.allSetupOptions.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var showSettings by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showAddEditSheet by remember { mutableStateOf(false) }
    var showAddDataHub by remember { mutableStateOf(false) }
    var activeImportSource by remember { mutableStateOf<BrokerSourceType?>(null) }
    var editingTrade by remember { mutableStateOf<Trade?>(null) }
    var showRangeSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val allTrades = (tradesUiState as? UiState.Success)?.data ?: emptyList()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (!showSettings) {
                    FloatingActionButton(
                        onClick = { showAddDataHub = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("add_trade_fab"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Log new trade", modifier = Modifier.size(26.dp))
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = !showSettings && currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    showSettings = false
                                    currentTab = dest
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.weight(0.5f))
                        AppDestination.entries.forEach { dest ->
                            val selected = !showSettings && currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    showSettings = false
                                    currentTab = dest
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier.widthIn(max = 840.dp).fillMaxSize()

                    when {
                        tradesUiState is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        tradesUiState is UiState.Error -> {
                            val err = (tradesUiState as UiState.Error).message
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Cloud Sync Issue: $err",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        showSettings -> {
                            SettingsScreen(
                                userEmail = userEmail,
                                profile = profile,
                                allTrades = allTrades,
                                customTags = customTags,
                                themeMode = themeMode,
                                biometricEnabled = biometricEnabled,
                                onChangeTheme = onChangeTheme,
                                onToggleBiometric = onToggleBiometric,
                                onUpdateProfile = viewModel::updateProfile,
                                onAddCustomTag = viewModel::addCustomTag,
                                onDeleteCustomTag = viewModel::deleteCustomTag,
                                onOpenBrokerImport = { showAddDataHub = true },
                                onOpenShareApp = { showShareSheet = true },
                                onBackClick = { showSettings = false },
                                onMessage = viewModel::emitMessage,
                                onSignOut = {
                                    performSignOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                    )
                                },
                                modifier = contentModifier,
                            )
                        }
                        else -> {
                            when (currentTab) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    displayName = profile.displayName,
                                    currency = profile.currencyEnum,
                                    timeRange = timeRange,
                                    analytics = analytics,
                                    recentTrades = rangeTrades,
                                    themeMode = themeMode,
                                    biometricEnabled = biometricEnabled,
                                    onSelectPreset = viewModel::selectPresetRange,
                                    onOpenCustomRange = { showRangeSheet = true },
                                    onToggleTheme = {
                                        val next = if (themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                                        onChangeTheme(next)
                                    },
                                    onLockNow = onLockNow,
                                    onAddTradeClick = {
                                        showAddDataHub = true
                                    },
                                    onImportClick = {
                                        showAddDataHub = true
                                    },
                                    onTradeClick = {
                                        editingTrade = it
                                        showAddEditSheet = true
                                    },
                                    onViewAllJournal = { currentTab = AppDestination.JOURNAL },
                                    onOpenAnalytics = { currentTab = AppDestination.ANALYTICS },
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier,
                                )

                                AppDestination.JOURNAL -> JournalScreen(
                                    currency = profile.currencyEnum,
                                    timeRange = timeRange,
                                    filters = filters,
                                    analytics = analytics,
                                    trades = filteredJournal,
                                    psychologyOptions = psychologyOptions,
                                    setupOptions = setupOptions,
                                    onSearchChange = viewModel::updateSearch,
                                    onSelectMarket = viewModel::selectMarketFilter,
                                    onSelectOutcome = viewModel::selectOutcomeFilter,
                                    onSelectPsychology = viewModel::selectPsychologyFilter,
                                    onSelectSetup = viewModel::selectSetupFilter,
                                    onSelectSort = viewModel::selectSortOption,
                                    onToggleGroupView = viewModel::toggleGroupView,
                                    onClearFilters = viewModel::clearFilters,
                                    onOpenRangePicker = { showRangeSheet = true },
                                    onTradeClick = {
                                        editingTrade = it
                                        showAddEditSheet = true
                                    },
                                    onAddTradeClick = {
                                        showAddDataHub = true
                                    },
                                    onImportClick = {
                                        showAddDataHub = true
                                    },
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier,
                                )

                                AppDestination.ANALYTICS -> AnalyticsScreen(
                                    currency = profile.currencyEnum,
                                    timeRange = timeRange,
                                    analytics = analytics,
                                    breakdownSort = breakdownSort,
                                    onSelectPreset = viewModel::selectPresetRange,
                                    onOpenCustomRange = { showRangeSheet = true },
                                    onSelectBreakdownSort = viewModel::selectBreakdownSort,
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showAddEditSheet) {
            AddEditTradeSheet(
                existingTrade = editingTrade,
                defaultCurrency = profile.currencyEnum,
                psychologyOptions = psychologyOptions,
                setupOptions = setupOptions,
                isSaving = isSaving,
                onAddCustomTag = viewModel::addCustomTag,
                onSave = { trade, existingId ->
                    viewModel.saveTrade(trade, existingId) {
                        showAddEditSheet = false
                        editingTrade = null
                    }
                },
                onDelete = { tradeId ->
                    viewModel.deleteTrade(tradeId) {
                        showAddEditSheet = false
                        editingTrade = null
                    }
                },
                onDismiss = {
                    showAddEditSheet = false
                    editingTrade = null
                },
            )
        }

        if (showAddDataHub) {
            AddDataHubSheet(
                onManualEntry = {
                    showAddDataHub = false
                    editingTrade = null
                    showAddEditSheet = true
                },
                onSelectBrokerSource = { source ->
                    showAddDataHub = false
                    activeImportSource = source
                },
                onDismiss = { showAddDataHub = false },
            )
        }

        activeImportSource?.let { source ->
            BrokerImportSheet(
                sourceType = source,
                existingTrades = allTrades,
                defaultCurrency = profile.currencyEnum,
                psychologyOptions = psychologyOptions,
                setupOptions = setupOptions,
                isSaving = isSaving,
                onImportConfirmed = { tradesToImport ->
                    viewModel.importTrades(tradesToImport) {
                        activeImportSource = null
                    }
                },
                onBackToHub = {
                    activeImportSource = null
                    showAddDataHub = true
                },
                onDismiss = { activeImportSource = null },
            )
        }

        if (showShareSheet) {
            ShareAppSheet(
                appLink = shareLink,
                onSaveLink = onSaveShareLink,
                onMessage = viewModel::emitMessage,
                onDismiss = { showShareSheet = false },
            )
        }

        if (showRangeSheet) {
            DateTimeRangeSheet(
                currentRange = timeRange,
                allTrades = allTrades,
                onApplyPreset = viewModel::selectPresetRange,
                onApplyCustomRange = viewModel::setCustomRange,
                onDismiss = { showRangeSheet = false },
            )
        }
    }
}

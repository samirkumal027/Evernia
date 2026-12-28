package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.app.PreferencesManager
import com.example.app.UserPrefs
import com.example.app.attemptAutoSignIn
import com.example.app.configureAppCheck
import com.example.app.isAuthorizedAdmin
import com.example.app.localizedStrings
import com.example.app.signOutUser
import com.example.data.AlarmRinger
import com.example.data.DepartmentInfo
import com.example.data.EverniaRepository
import com.example.data.KumalAiRepository
import com.example.data.ToolInfo
import com.example.ui.screens.AllDepartmentsScreen
import com.example.ui.screens.CommunityFeedTool
import com.example.ui.screens.DepartmentDetailScreen
import com.example.ui.screens.EverniaSplashScreen
import com.example.ui.screens.EverniaWelcomeAuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.KumalChatScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.PortalsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.ToolRunnerScreen
import com.example.ui.screens.WakeUpAlarmGuardDialog
import com.example.ui.theme.EverniaWorldTheme
import com.example.ui.viewmodel.EverniaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModel, or Firebase call
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge rendering
        enableEdgeToEdge()

        // Ensure ringing alarms wake the screen and show Math Mission over lock screen
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        if (intent?.getBooleanExtra("alarm_ringing", false) == true) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        // STEP 3: Schedule automatic daily newspaper sync and catch up immediately if stale
        com.example.data.DailyNewspaperScheduler.scheduleDaily4Am(this)
        com.example.data.DailyNewspaperScheduler.enqueueCatchUpIfStale(this)

        setContent {
            EverniaWorldRoot()
        }
    }
}

private enum class MainTab(
    val id: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home),
    CHAT("chat", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    DEPTS("depts", Icons.Filled.GridView, Icons.Outlined.GridView),
    MARKET("market", Icons.Filled.Storefront, Icons.Outlined.Storefront),
    COMMUNITY("community", Icons.Filled.Forum, Icons.Outlined.Forum),
}

@Composable
private fun rememberIsOnline(context: Context): Boolean {
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    fun checkNow(): Boolean {
        val network = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    var isOnline by remember { mutableStateOf(checkNow()) }
    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }

            override fun onLost(network: Network) {
                isOnline = checkNow()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                isOnline = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
    return isOnline
}

@Composable
private fun EverniaWorldRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsManager = remember(context) { PreferencesManager(context.applicationContext) }
    val prefs by prefsManager.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())
    val strings = remember(prefs.language) { localizedStrings(prefs.language) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope,
        )
    }

    EverniaWorldTheme(
        themeMode = prefs.themeMode,
        accentKey = prefs.accentKey,
        fontKey = prefs.fontKey,
        fontScaleKey = prefs.fontScaleKey,
        languageCode = prefs.language,
        isRtl = com.example.app.AppLanguage.fromCode(prefs.language).isRtl,
        reducedMotion = prefs.reducedMotion,
    ) {
        when {
            showSplash -> {
                EverniaSplashScreen(
                    strings = strings,
                    onFinished = { showSplash = false },
                )
            }
            currentUser == null && !prefs.guestMode -> {
                EverniaWelcomeAuthScreen(
                    strings = strings,
                    claimedUsernames = prefs.claimedUsernames,
                    onGoogleSuccess = {
                        currentUser = Firebase.auth.currentUser
                        scope.launch { prefsManager.clearGuestSession() }
                    },
                    onGuestContinue = { name, photoUri ->
                        scope.launch { prefsManager.setGuestSession(name, photoUri) }
                    },
                )
            }
            else -> {
                val uid = currentUser?.uid
                val isGuest = currentUser == null && prefs.guestMode
                val scopeKey = uid ?: "guest_session"
                val displayName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: prefs.guestName
                val photoUrl = currentUser?.photoUrl?.toString().orEmpty().ifBlank { prefs.guestPhotoUri }
                val isAdmin = isAuthorizedAdmin(currentUser?.email, currentUser?.isEmailVerified == true)

                key(scopeKey) {
                    val vm: EverniaViewModel = viewModel(
                        key = scopeKey,
                        factory = viewModelFactory {
                            initializer {
                                EverniaViewModel(
                                    repository = EverniaRepository(context.applicationContext),
                                    aiRepository = KumalAiRepository(),
                                    prefsManager = prefsManager,
                                    signedInUid = uid,
                                    userEmail = currentUser?.email,
                                    isEmailVerified = currentUser?.isEmailVerified == true,
                                    userDisplayName = displayName,
                                    userPhotoUrl = photoUrl,
                                    isAdmin = isAdmin,
                                )
                            }
                        },
                    )
                    EverniaWorkspaceShell(
                        viewModel = vm,
                        prefsManager = prefsManager,
                        isGuest = isGuest,
                        onGoogleUpgradeSuccess = {
                            currentUser = Firebase.auth.currentUser
                            scope.launch { prefsManager.clearGuestSession() }
                        },
                        onSignOut = {
                            if (isGuest) {
                                scope.launch { prefsManager.clearGuestSession() }
                            } else {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = {
                                        currentUser = null
                                        scope.launch { prefsManager.clearGuestSession() }
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EverniaWorkspaceShell(
    viewModel: EverniaViewModel,
    prefsManager: PreferencesManager,
    isGuest: Boolean,
    onGoogleUpgradeSuccess: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val isOnline = rememberIsOnline(context)
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val activeDisplayName by viewModel.activeDisplayName.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { localizedStrings(prefs.language) }
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val ringingAlarm by AlarmRinger.activeAlarm.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var showAccount by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var selectedDept by remember { mutableStateOf<DepartmentInfo?>(null) }
    var selectedTool by remember { mutableStateOf<ToolInfo?>(null) }
    var pendingChatPrompt by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBanner()
        }
    }

    val openTool: (ToolInfo) -> Unit = { tool ->
        viewModel.recordRecentTool(tool.id)
        viewModel.resetToolAi()
        showSearch = false
        showAccount = false
        when (tool.mode) {
            "chat" -> {
                selectedTool = null
                selectedDept = null
                activeTab = MainTab.CHAT
            }
            "market" -> {
                selectedTool = null
                selectedDept = null
                activeTab = MainTab.MARKET
            }
            "community" -> {
                selectedTool = null
                selectedDept = null
                activeTab = MainTab.COMMUNITY
            }
            else -> {
                selectedTool = tool
            }
        }
    }

    val openChatWithPrompt: (String?) -> Unit = { prompt ->
        showSearch = false
        showAccount = false
        selectedTool = null
        selectedDept = null
        pendingChatPrompt = prompt
        activeTab = MainTab.CHAT
    }

    // Back handling for nested sub-screens
    BackHandler(enabled = showAccount || selectedTool != null || selectedDept != null || showSearch || activeTab != MainTab.HOME) {
        when {
            showAccount -> showAccount = false
            selectedTool != null -> selectedTool = null
            selectedDept != null -> selectedDept = null
            showSearch -> showSearch = false
            activeTab != MainTab.HOME -> activeTab = MainTab.HOME
        }
    }

    val tabLabel: (MainTab) -> String = { tab ->
        when (tab) {
            MainTab.HOME -> strings.navHome
            MainTab.CHAT -> strings.navChat
            MainTab.DEPTS -> strings.navTools
            MainTab.MARKET -> strings.navMarket
            MainTab.COMMUNITY -> strings.navCommunity
        }
    }

    val hasOverlay = showAccount || selectedTool != null || selectedDept != null || showSearch

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !hasOverlay) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab),
                                    )
                                },
                                label = { Text(tabLabel(tab), maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.id}"),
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
                if (useRail && !hasOverlay) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(Modifier.weight(1f))
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab),
                                    )
                                },
                                label = { Text(tabLabel(tab)) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    ringingAlarm?.let { active ->
                        WakeUpAlarmGuardDialog(
                            alarm = active,
                            onStop = { AlarmRinger.stop(context) },
                            onSmartSnooze = { mins -> AlarmRinger.smartSnooze(context, overrideMinutes = mins) },
                        )
                    }

                    if (!isOnline) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth().testTag("offline_status_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = "Offline",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = strings.offlineBanner,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when {
                            showAccount -> {
                                PortalsScreen(
                                    viewModel = viewModel,
                                    strings = strings,
                                    isGuest = isGuest,
                                    onGoogleSuccess = onGoogleUpgradeSuccess,
                                    onSignOut = onSignOut,
                                    onBack = { showAccount = false },
                                )
                            }
                            selectedTool != null -> {
                                ToolRunnerScreen(
                                    tool = selectedTool!!,
                                    viewModel = viewModel,
                                    strings = strings,
                                    isGuest = isGuest,
                                    onBack = { selectedTool = null },
                                    onOpenChat = openChatWithPrompt,
                                )
                            }
                            selectedDept != null -> {
                                DepartmentDetailScreen(
                                    department = selectedDept!!,
                                    viewModel = viewModel,
                                    strings = strings,
                                    onBack = { selectedDept = null },
                                    onOpenTool = openTool,
                                )
                            }
                            showSearch -> {
                                SearchScreen(
                                    viewModel = viewModel,
                                    onBack = { showSearch = false },
                                    onOpenTool = openTool,
                                    onOpenDepartment = { dept ->
                                        showSearch = false
                                        selectedDept = dept
                                    },
                                    onAskKumal = openChatWithPrompt,
                                )
                            }
                            activeTab == MainTab.HOME -> {
                                HomeDashboardScreen(
                                    viewModel = viewModel,
                                    strings = strings,
                                    displayName = if (isGuest) prefs.guestName else activeDisplayName.ifBlank { viewModel.userDisplayName },
                                    photoUrl = if (isGuest) prefs.guestPhotoUri else viewModel.userPhotoUrl,
                                    isGuest = isGuest,
                                    onOpenChat = openChatWithPrompt,
                                    onOpenSearch = { showSearch = true },
                                    onOpenDepartment = { selectedDept = it },
                                    onOpenTool = openTool,
                                    onOpenProfile = { showAccount = true },
                                    onOpenAllDepartments = { activeTab = MainTab.DEPTS },
                                )
                            }
                            activeTab == MainTab.CHAT -> {
                                KumalChatScreen(
                                    viewModel = viewModel,
                                    strings = strings,
                                    initialPrompt = pendingChatPrompt,
                                    onInitialPromptConsumed = { pendingChatPrompt = null },
                                    isGuest = isGuest,
                                )
                            }
                            activeTab == MainTab.DEPTS -> {
                                AllDepartmentsScreen(
                                    viewModel = viewModel,
                                    strings = strings,
                                    onSelectDepartment = { selectedDept = it },
                                    onSelectTool = openTool,
                                )
                            }
                            activeTab == MainTab.MARKET -> {
                                MarketplaceScreen(
                                    viewModel = viewModel,
                                    strings = strings,
                                    isGuest = isGuest,
                                )
                            }
                            activeTab == MainTab.COMMUNITY -> {
                                CommunityFeedTool(
                                    viewModel = viewModel,
                                    isGuest = isGuest,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

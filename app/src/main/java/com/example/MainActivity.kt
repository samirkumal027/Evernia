package com.example

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.CompositionLocalProvider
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
import com.example.app.APPCHECK_DEBUG_TOKEN_EXTRA
import com.example.app.LocalIsCheckingNetwork
import com.example.app.LocalIsOnline
import com.example.app.LocalRetryNetwork
import com.example.app.OfflineBannerBar
import com.example.app.PreferencesManager
import com.example.app.UserPrefs
import com.example.app.attemptAutoSignIn
import com.example.app.configureAppCheck
import com.example.app.createNetworkCallback
import com.example.app.isAuthorizedAdmin
import com.example.app.isNetworkConnected
import com.example.app.localizedStrings
import com.example.app.probeInternetReachable
import com.example.app.signOutUser
import com.example.data.AlarmRinger
import com.example.data.DepartmentInfo
import com.example.data.EverniaCatalog
import com.example.data.EverniaRepository
import com.example.data.KumalAiRepository
import com.example.data.ToolInfo
import com.example.ui.components.FloatingMusicDiscOverlay
import com.example.ui.screens.AllDepartmentsScreen
import com.example.ui.screens.CommunityFeedTool
import com.example.ui.screens.DepartmentDetailScreen
import com.example.ui.screens.EverniaProfileSetupScreen
import com.example.ui.screens.EverniaSplashScreen
import com.example.ui.screens.EverniaWelcomeAuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.KumalChatScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.PortalsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.ToolRunnerScreen
import com.example.ui.screens.WakeUpAlarmGuardDialog
import com.example.ui.theme.EverniaMotion
import com.example.ui.theme.EverniaWorldTheme
import com.example.ui.theme.everniaPopScale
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra(APPCHECK_DEBUG_TOKEN_EXTRA)) {
            configureAppCheck(this, intent)
        }
        if (intent.getBooleanExtra("alarm_ringing", false)) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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

private enum class RootStage { SPLASH, AUTH, PROFILE_SETUP, WORKSPACE }

private sealed interface ShellDestination {
    val isOverlay: Boolean get() = false
    data class Tab(val tab: MainTab) : ShellDestination
    data object Account : ShellDestination { override val isOverlay = true }
    data class Tool(val tool: ToolInfo) : ShellDestination { override val isOverlay = true }
    data class Dept(val department: DepartmentInfo) : ShellDestination { override val isOverlay = true }
    data object Search : ShellDestination { override val isOverlay = true }
}

private data class NetworkUiState(
    val isOnline: Boolean,
    val isChecking: Boolean,
    val retry: () -> Unit,
)

@Composable
private fun rememberNetworkState(context: Context): NetworkUiState {
    val scope = rememberCoroutineScope()
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    var isOnline by remember { mutableStateOf(isNetworkConnected(context)) }
    var isChecking by remember { mutableStateOf(false) }

    val retry: () -> Unit = remember(context, scope) {
        {
            if (!isChecking) {
                scope.launch {
                    isChecking = true
                    isOnline = probeInternetReachable(context)
                    isChecking = false
                }
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(cm, lifecycleOwner) {
        val recheckOnline: () -> Unit = {
            val fast = isNetworkConnected(context)
            isOnline = fast
            if (fast) {
                scope.launch {
                    isOnline = probeInternetReachable(context)
                }
            }
        }
        val callback = createNetworkCallback(
            onChanged = { connected ->
                isOnline = connected
                if (connected) {
                    scope.launch {
                        isOnline = probeInternetReachable(context)
                    }
                }
            },
            recheck = { isNetworkConnected(context) },
        )
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                recheckOnline()
            }
        }
        if (cm != null) {
            runCatching { cm.registerDefaultNetworkCallback(callback) }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (cm != null) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }
    return NetworkUiState(isOnline = isOnline, isChecking = isChecking, retry = retry)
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
        val stage = when {
            showSplash -> RootStage.SPLASH
            currentUser == null && !prefs.guestMode -> RootStage.AUTH
            currentUser != null && currentUser!!.uid !in prefs.completedProfileUids -> RootStage.PROFILE_SETUP
            else -> RootStage.WORKSPACE
        }
        AnimatedContent(
            targetState = stage,
            transitionSpec = { EverniaMotion.rootCrossfade(reducedMotion = prefs.reducedMotion) },
            label = "evernia_root_stage",
        ) { targetStage ->
            when (targetStage) {
                RootStage.SPLASH -> {
                    EverniaSplashScreen(
                        strings = strings,
                        onFinished = { showSplash = false },
                    )
                }
                RootStage.AUTH -> {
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
                RootStage.PROFILE_SETUP -> {
                    val user = currentUser ?: return@AnimatedContent
                var savingProfile by remember(user.uid) { mutableStateOf(false) }
                var profileError by remember(user.uid) { mutableStateOf<String?>(null) }
                EverniaProfileSetupScreen(
                    initialRealName = user.displayName.orEmpty(),
                    initialEmail = user.email.orEmpty(),
                    initialPhotoUrl = user.photoUrl?.toString().orEmpty(),
                    claimedUsernames = prefs.claimedUsernames,
                    isSaving = savingProfile,
                    externalError = profileError,
                    onComplete = { realName, username, dob ->
                        savingProfile = true
                        profileError = null
                        scope.launch {
                            val repo = EverniaRepository(context.applicationContext)
                            runCatching {
                                repo.ensureUserProfile(
                                    displayName = username,
                                    email = user.email.orEmpty(),
                                    photoUrl = user.photoUrl?.toString().orEmpty(),
                                )
                                repo.claimUniqueUsername(username)
                            }
                            prefsManager.saveCompletedUserProfile(
                                uid = user.uid,
                                realName = realName,
                                username = username,
                                dob = dob,
                            )
                            savingProfile = false
                        }
                    },
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                currentUser = null
                                scope.launch { prefsManager.clearGuestSession() }
                            },
                        )
                    },
                )
                }
                RootStage.WORKSPACE -> {
                val uid = currentUser?.uid
                val isGuest = currentUser == null && prefs.guestMode
                val scopeKey = uid ?: "guest_session"
                val displayName = when {
                    isGuest -> prefs.guestName
                    prefs.userHandle.isNotBlank() -> prefs.userHandle
                    !currentUser?.displayName.isNullOrBlank() -> currentUser!!.displayName!!
                    else -> prefs.userRealName
                }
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
    val networkState = rememberNetworkState(context)
    val isOnline = networkState.isOnline
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val activeDisplayName by viewModel.activeDisplayName.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { localizedStrings(prefs.language) }
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val ringingAlarm by AlarmRinger.activeAlarm.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val seenNotifIds = remember { mutableSetOf<String>() }
    var notifPrimed by remember { mutableStateOf(false) }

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

    LaunchedEffect(notificationsState) {
        val success = notificationsState as? com.example.data.UiState.Success ?: return@LaunchedEffect
        val items = success.data
        if (!notifPrimed) {
            items.forEach { seenNotifIds.add(it.id) }
            notifPrimed = true
            return@LaunchedEffect
        }
        items.filter { !it.read && it.id.isNotBlank() && seenNotifIds.add(it.id) }
            .forEach { notif ->
                com.example.data.CommunityAlertHelper.postAlert(context, notif)
                viewModel.showBanner(notif.message)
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

    val currentDestination: ShellDestination = when {
        showAccount -> ShellDestination.Account
        selectedTool != null -> ShellDestination.Tool(selectedTool!!)
        selectedDept != null -> ShellDestination.Dept(selectedDept!!)
        showSearch -> ShellDestination.Search
        else -> ShellDestination.Tab(activeTab)
    }

    CompositionLocalProvider(
        LocalIsOnline provides isOnline,
        LocalIsCheckingNetwork provides networkState.isChecking,
        LocalRetryNetwork provides networkState.retry,
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(
                    visible = !useRail && !hasOverlay,
                    enter = slideInVertically(
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        initialOffsetY = { it },
                    ) + fadeIn(tween(180)),
                    exit = slideOutVertically(
                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                        targetOffsetY = { it },
                    ) + fadeOut(tween(140)),
                ) {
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
                                        modifier = Modifier.everniaPopScale(selected, activeScale = 1.18f),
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
                AnimatedVisibility(
                    visible = useRail && !hasOverlay,
                    enter = slideInHorizontally(
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        initialOffsetX = { -it },
                    ) + fadeIn(tween(180)),
                    exit = slideOutHorizontally(
                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                        targetOffsetX = { -it },
                    ) + fadeOut(tween(140)),
                ) {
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
                                        modifier = Modifier.everniaPopScale(selected, activeScale = 1.18f),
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

                    AnimatedVisibility(
                        visible = !isOnline,
                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
                    ) {
                        OfflineBannerBar(
                            message = "${strings.offlineBanner} Turn on Wi-Fi or mobile data.",
                            isChecking = networkState.isChecking,
                            onRetry = networkState.retry,
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        AnimatedContent(
                            targetState = currentDestination,
                            contentKey = { dest ->
                                when (dest) {
                                    is ShellDestination.Tab -> "tab_${dest.tab.id}"
                                    is ShellDestination.Account -> "overlay_account"
                                    is ShellDestination.Tool -> "overlay_tool_${dest.tool.id}"
                                    is ShellDestination.Dept -> "overlay_dept_${dest.department.id}"
                                    is ShellDestination.Search -> "overlay_search"
                                }
                            },
                            transitionSpec = {
                                val reduced = prefs.reducedMotion
                                when {
                                    targetState is ShellDestination.Search || initialState is ShellDestination.Search ->
                                        EverniaMotion.modalOverlayFadeSlide(reducedMotion = reduced)
                                    targetState is ShellDestination.Tab && initialState is ShellDestination.Tab -> {
                                        val forward = (targetState as ShellDestination.Tab).tab.ordinal >= (initialState as ShellDestination.Tab).tab.ordinal
                                        EverniaMotion.screenOpenTransform(forward = forward, reducedMotion = reduced)
                                    }
                                    targetState.isOverlay && !initialState.isOverlay ->
                                        EverniaMotion.overlayTransition(enteringOverlay = true, reducedMotion = reduced)
                                    !targetState.isOverlay && initialState.isOverlay ->
                                        EverniaMotion.overlayTransition(enteringOverlay = false, reducedMotion = reduced)
                                    targetState is ShellDestination.Tool && initialState is ShellDestination.Dept ->
                                        EverniaMotion.overlayTransition(enteringOverlay = true, reducedMotion = reduced)
                                    targetState is ShellDestination.Dept && initialState is ShellDestination.Tool ->
                                        EverniaMotion.overlayTransition(enteringOverlay = false, reducedMotion = reduced)
                                    else ->
                                        EverniaMotion.overlayTransition(enteringOverlay = true, reducedMotion = reduced)
                                }
                            },
                            label = "evernia_shell_destination",
                            modifier = Modifier.fillMaxSize(),
                        ) { dest ->
                            when (dest) {
                                ShellDestination.Account -> {
                                    PortalsScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        isGuest = isGuest,
                                        onGoogleSuccess = onGoogleUpgradeSuccess,
                                        onSignOut = onSignOut,
                                        onBack = { showAccount = false },
                                    )
                                }
                                is ShellDestination.Tool -> {
                                    ToolRunnerScreen(
                                        tool = dest.tool,
                                        viewModel = viewModel,
                                        strings = strings,
                                        isGuest = isGuest,
                                        onBack = { selectedTool = null },
                                        onOpenChat = openChatWithPrompt,
                                    )
                                }
                                is ShellDestination.Dept -> {
                                    DepartmentDetailScreen(
                                        department = dest.department,
                                        viewModel = viewModel,
                                        strings = strings,
                                        onBack = { selectedDept = null },
                                        onOpenTool = openTool,
                                    )
                                }
                                ShellDestination.Search -> {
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
                                is ShellDestination.Tab -> when (dest.tab) {
                                    MainTab.HOME -> {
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
                                    MainTab.CHAT -> {
                                        KumalChatScreen(
                                            viewModel = viewModel,
                                            strings = strings,
                                            initialPrompt = pendingChatPrompt,
                                            onInitialPromptConsumed = { pendingChatPrompt = null },
                                            isGuest = isGuest,
                                        )
                                    }
                                    MainTab.DEPTS -> {
                                        AllDepartmentsScreen(
                                            viewModel = viewModel,
                                            strings = strings,
                                            onSelectDepartment = { selectedDept = it },
                                            onSelectTool = openTool,
                                        )
                                    }
                                    MainTab.MARKET -> {
                                        MarketplaceScreen(
                                            viewModel = viewModel,
                                            strings = strings,
                                            isGuest = isGuest,
                                        )
                                    }
                                    MainTab.COMMUNITY -> {
                                        CommunityFeedTool(
                                            viewModel = viewModel,
                                            isGuest = isGuest,
                                        )
                                    }
                                }
                            }
                        }

                        val musicStudioTool = remember {
                            EverniaCatalog.departments.asSequence()
                                .flatMap { it.tools.asSequence() }
                                .firstOrNull { it.mode == "music_studio" }
                                ?: ToolInfo(
                                    "music_studio",
                                    "Music Studio",
                                    "Search & play music, save offline, device songs & originals.",
                                    "everyday_tools",
                                    "music_studio",
                                )
                        }
                        FloatingMusicDiscOverlay(
                            visible = selectedTool?.mode != "music_studio",
                            onOpenMusicStudio = { openTool(musicStudioTool) },
                        )
                    }
                }
            }
        }
    }
    }
}

package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ads.AdManager
import com.example.ads.VipBannerAd
import com.example.data.AiThemeService
import com.example.data.BuiltInThemes
import com.example.data.NetworkMonitor
import com.example.data.PartnerAppHelper
import com.example.data.PreferencesStore
import com.example.data.RoyaleRepository
import com.example.data.SoundManager
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.data.signOutGoogle
import com.example.notifications.RoyaleNotificationHelper
import com.example.ui.components.OfflineGateOverlay
import com.example.ui.components.ThemeArenaBackground
import com.example.ui.components.VictoryHonorDialog
import com.example.ui.components.VipSplashScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.PlayScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.theme.DGRoyaleTheme
import com.example.viewmodel.RoyaleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private enum class RoyaleTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    PLAY("Play", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_play"),
    STUDIO("AI Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio"),
    FRIENDS("Friends", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_friends"),
    RANKS("Ranks", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_ranks"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    private var pendingRoomCode = mutableStateOf<String?>(null)
    private var pendingTargetTab = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Initialize Google AdMob SDK & Notification Channels
        AdManager.initialize(this)
        RoyaleNotificationHelper.ensureChannels(this)
        extractNotificationExtras(intent)

        // STEP 3: Enable edge-to-edge display
        enableEdgeToEdge()

        setContent {
            DGRoyaleTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot(
                        pendingRoomCode = pendingRoomCode.value,
                        pendingTargetTab = pendingTargetTab.value,
                        onExtrasConsumed = {
                            pendingRoomCode.value = null
                            pendingTargetTab.value = null
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationExtras(intent)
    }

    private fun extractNotificationExtras(intent: Intent?) {
        val code = intent?.getStringExtra(RoyaleNotificationHelper.EXTRA_ROOM_CODE)
        val tab = intent?.getStringExtra(RoyaleNotificationHelper.EXTRA_TARGET_TAB)
        if (!code.isNullOrBlank()) pendingRoomCode.value = code
        if (!tab.isNullOrBlank()) pendingTargetTab.value = tab
    }
}

@Composable
private fun AppRoot(
    pendingRoomCode: String? = null,
    pendingTargetTab: String? = null,
    onExtrasConsumed: () -> Unit = {},
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    var showSplash by remember { mutableStateOf(true) }
    val isOnline by remember(context) { NetworkMonitor.observeOnline(context) }
        .collectAsStateWithLifecycle(initialValue = NetworkMonitor.isCurrentlyOnline(context))
    var manualOnlineCheck by remember { mutableStateOf(true) }

    if (showSplash) {
        VipSplashScreen(onFinished = { showSplash = false })
        return
    }

    if (!isOnline || !manualOnlineCheck) {
        OfflineGateOverlay(
            onRetry = {
                manualOnlineCheck = NetworkMonitor.isCurrentlyOnline(context)
            }
        )
        return
    }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedRoyaleApp(
                currentUserId = user.uid,
                pendingRoomCode = pendingRoomCode,
                pendingTargetTab = pendingTargetTab,
                onExtrasConsumed = onExtrasConsumed
            )
        }
    }
}

@Composable
private fun AuthenticatedRoyaleApp(
    currentUserId: String,
    pendingRoomCode: String?,
    pendingTargetTab: String?,
    onExtrasConsumed: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RoyaleViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RoyaleViewModel(
                    repository = RoyaleRepository(db),
                    aiThemeService = AiThemeService(),
                    preferencesStore = PreferencesStore(app),
                    soundManager = SoundManager(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val musicEnabled by viewModel.musicEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    val activeThemeId by viewModel.activeThemeId.collectAsStateWithLifecycle()
    val localPhotoUri by viewModel.localPhotoUri.collectAsStateWithLifecycle()
    val partnerBonusClaimed by viewModel.partnerBonusClaimed.collectAsStateWithLifecycle()
    val smartAlertsEnabled by viewModel.smartAlertsEnabled.collectAsStateWithLifecycle()
    val aiAlertPreviewState by viewModel.aiAlertPreviewState.collectAsStateWithLifecycle()
    val victoryEvent by viewModel.victoryEvent.collectAsStateWithLifecycle()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val savedThemesState by viewModel.savedThemesState.collectAsStateWithLifecycle()
    val communityThemesState by viewModel.communityThemesState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val friendRequestsState by viewModel.friendRequestsState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val blockedState by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val waitingRoomsState by viewModel.waitingRoomsState.collectAsStateWithLifecycle()
    val myActiveRoomsState by viewModel.myActiveRoomsState.collectAsStateWithLifecycle()

    val localGame by viewModel.localGame.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val roomChat by viewModel.roomChat.collectAsStateWithLifecycle()
    val isChatMuted by viewModel.isChatMuted.collectAsStateWithLifecycle()
    val onlineBusy by viewModel.onlineBusy.collectAsStateWithLifecycle()
    val aiStudioState by viewModel.aiStudioState.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val usernameCheckMessage by viewModel.usernameCheckMessage.collectAsStateWithLifecycle()
    val deleteStatus by viewModel.deleteStatus.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()

    var partnerInstalled by remember { mutableStateOf(PartnerAppHelper.isInstalled(context)) }

    // Manage royal music & partner app install check on lifecycle resume/pause
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.resumeMusicIfEnabled()
                    partnerInstalled = PartnerAppHelper.isInstalled(context)
                    if (partnerInstalled) {
                        viewModel.checkAndClaimPartnerAppBonus(context)
                    }
                    AdManager.preloadInterstitial(context)
                    AdManager.preloadRewarded(context)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.pauseMusic()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.pauseMusic()
        }
    }

    val savedThemesList = (savedThemesState as? UiState.Success)?.data.orEmpty()
    val activeTheme = remember(activeThemeId, savedThemesList) {
        BuiltInThemes.findById(activeThemeId)
            ?: savedThemesList.firstOrNull { it.id == activeThemeId }
            ?: BuiltInThemes.defaultTheme
    }

    var currentTab by remember { mutableStateOf(RoyaleTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.attachLiveNotificationMonitor(context)
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(pendingRoomCode, pendingTargetTab) {
        if (!pendingRoomCode.isNullOrBlank()) {
            viewModel.joinRoomByCode(pendingRoomCode)
            currentTab = RoyaleTab.PLAY
            onExtrasConsumed()
        } else if (!pendingTargetTab.isNullOrBlank()) {
            RoyaleTab.entries.firstOrNull { it.name == pendingTargetTab }?.let { currentTab = it }
            onExtrasConsumed()
        }
    }

    DGRoyaleTheme(darkTheme = darkMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        Column {
                            VipBannerAd(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                RoyaleTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            // Timed interstitial on natural tab breaks only if not inside a friend/private room
                                            val inPrivateRoom = activeRoom?.visibility == "private"
                                            if (tab == RoyaleTab.RANKS || tab == RoyaleTab.STUDIO) {
                                                AdManager.maybeShowTimedInterstitial(context, isFriendOrPrivateMatch = inPrivateRoom)
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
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
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            RoyaleTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    ThemeArenaBackground(
                        config = activeTheme.config,
                        modifier = Modifier.weight(1f).fillMaxSize()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (currentTab) {
                                    RoyaleTab.HOME -> HomeScreen(
                                        profileState = profileState,
                                        matchesState = matchesState,
                                        leaderboardState = leaderboardState,
                                        notificationsState = notificationsState,
                                        activeTheme = activeTheme,
                                        localPhotoUri = localPhotoUri,
                                        partnerBonusClaimed = partnerBonusClaimed,
                                        partnerInstalled = partnerInstalled,
                                        onClaimPartnerBonus = { viewModel.checkAndClaimPartnerAppBonus(context) },
                                        onWatchBonusAd = {
                                            AdManager.showRewardedAd(
                                                context = context,
                                                onRewardEarned = { viewModel.claimRewardedBonusPoints(15L) },
                                                onUnavailable = { viewModel.emitToast(it) }
                                            )
                                        },
                                        onPlayQuick = { playType ->
                                            viewModel.configureGame(localGame.mode, playType, localGame.difficulty)
                                            currentTab = RoyaleTab.PLAY
                                        },
                                        onOpenStudio = { currentTab = RoyaleTab.STUDIO },
                                        onOpenFriends = { currentTab = RoyaleTab.FRIENDS },
                                        onOpenLeaderboard = { currentTab = RoyaleTab.RANKS },
                                        onOpenProfile = { currentTab = RoyaleTab.PROFILE },
                                        onApplyTheme = { viewModel.applyTheme(it.id, it.name) },
                                        onJoinInviteRoom = { code ->
                                            viewModel.joinRoomByCode(code)
                                            currentTab = RoyaleTab.PLAY
                                        },
                                        onMarkNotificationRead = viewModel::markNotificationRead
                                    )
                                    RoyaleTab.PLAY -> PlayScreen(
                                        currentUserId = currentUserId,
                                        localGame = localGame,
                                        activeRoom = activeRoom,
                                        roomChat = roomChat,
                                        waitingRoomsState = waitingRoomsState,
                                        myActiveRoomsState = myActiveRoomsState,
                                        activeTheme = activeTheme,
                                        soundEnabled = soundEnabled,
                                        musicEnabled = musicEnabled,
                                        isChatMuted = isChatMuted,
                                        onlineBusy = onlineBusy,
                                        onToggleSound = viewModel::toggleSound,
                                        onToggleMusic = viewModel::toggleMusic,
                                        onToggleChatMute = viewModel::toggleSessionChatMute,
                                        onConfigureGame = viewModel::configureGame,
                                        onLocalCellClick = viewModel::playLocalCell,
                                        onRestartLocal = viewModel::restartLocalGame,
                                        onReviveLocal = {
                                            AdManager.showRewardedAd(
                                                context = context,
                                                onRewardEarned = { viewModel.reviveLocalGame() },
                                                onUnavailable = { viewModel.emitToast(it) }
                                            )
                                        },
                                        onQuickMatch = viewModel::quickMatch,
                                        onCreatePrivateRoom = viewModel::createPrivateRoom,
                                        onJoinRoomByCode = viewModel::joinRoomByCode,
                                        onJoinExistingRoom = viewModel::joinExistingRoom,
                                        onOnlineCellClick = viewModel::playOnlineCell,
                                        onRequestRematch = viewModel::requestRematch,
                                        onCreateRematchRoom = viewModel::createRematchRoom,
                                        onAbandonRoom = viewModel::abandonActiveRoom,
                                        onLeaveRoomView = viewModel::leaveRoomView,
                                        onSendChat = viewModel::sendChat,
                                        onReportPlayer = viewModel::reportPlayer,
                                        onBlockPlayer = viewModel::blockPlayer,
                                        onToast = viewModel::emitToast
                                    )
                                    RoyaleTab.STUDIO -> ThemeStudioScreen(
                                        activeTheme = activeTheme,
                                        savedThemesState = savedThemesState,
                                        communityThemesState = communityThemesState,
                                        studioState = aiStudioState,
                                        onGenerateTheme = viewModel::generateAiTheme,
                                        onDismissDraft = viewModel::dismissStudioDraft,
                                        onSaveDraft = viewModel::saveAndApplyDraft,
                                        onApplyBuiltInOrSaved = { viewModel.applyTheme(it.id, it.name) },
                                        onRenameTheme = viewModel::renameTheme,
                                        onDuplicateTheme = viewModel::duplicateTheme,
                                        onDeleteTheme = viewModel::deleteTheme,
                                        onPublishTheme = viewModel::publishThemeToCommunity,
                                        onImportShared = viewModel::importSharedTheme,
                                        onLikeShared = viewModel::likeSharedTheme,
                                        onResetDefault = viewModel::resetToDefaultTheme,
                                        onToast = viewModel::emitToast
                                    )
                                    RoyaleTab.FRIENDS -> FriendsScreen(
                                        currentUserId = currentUserId,
                                        friendsState = friendsState,
                                        requestsState = friendRequestsState,
                                        blockedState = blockedState,
                                        searchResults = searchResults,
                                        isSearching = isSearching,
                                        leaderboardProfiles = (leaderboardState as? UiState.Success)?.data.orEmpty(),
                                        activeMode = localGame.mode,
                                        onSearch = viewModel::searchPlayers,
                                        onSendRequest = viewModel::sendFriendRequest,
                                        onRespondRequest = viewModel::respondFriendRequest,
                                        onRemoveFriend = viewModel::removeFriend,
                                        onInviteFriend = { uid, name, mode ->
                                            viewModel.inviteFriend(uid, name, mode)
                                            currentTab = RoyaleTab.PLAY
                                        },
                                        onBlockPlayer = viewModel::blockPlayer,
                                        onUnblockPlayer = viewModel::unblockPlayer
                                    )
                                    RoyaleTab.RANKS -> LeaderboardScreen(
                                        currentUserId = currentUserId,
                                        leaderboardState = leaderboardState,
                                        friendsState = friendsState,
                                        onWatchBonusAd = {
                                            AdManager.showRewardedAd(
                                                context = context,
                                                onRewardEarned = { viewModel.claimRewardedBonusPoints(15L) },
                                                onUnavailable = { viewModel.emitToast(it) }
                                            )
                                        }
                                    )
                                    RoyaleTab.PROFILE -> ProfileSettingsScreen(
                                        profileState = profileState,
                                        settingsState = settingsState,
                                        matchesState = matchesState,
                                        savedThemesCount = savedThemesList.size,
                                        friendsCount = (friendsState as? UiState.Success)?.data?.size ?: 0,
                                        activeTheme = activeTheme,
                                        darkMode = darkMode,
                                        soundEnabled = soundEnabled,
                                        musicEnabled = musicEnabled,
                                        hapticsEnabled = hapticsEnabled,
                                        smartAlertsEnabled = smartAlertsEnabled,
                                        aiAlertPreviewState = aiAlertPreviewState,
                                        localPhotoUri = localPhotoUri,
                                        partnerBonusClaimed = partnerBonusClaimed,
                                        partnerInstalled = partnerInstalled,
                                        onClaimPartnerBonus = { viewModel.checkAndClaimPartnerAppBonus(context) },
                                        usernameCheckMessage = usernameCheckMessage,
                                        deleteStatus = deleteStatus,
                                        isDeletingAccount = isDeletingAccount,
                                        onToggleDarkMode = viewModel::toggleDarkMode,
                                        onToggleSound = viewModel::toggleSound,
                                        onToggleMusic = viewModel::toggleMusic,
                                        onToggleHaptics = viewModel::toggleHaptics,
                                        onToggleMuteChatDefault = viewModel::toggleChatMuteByDefault,
                                        onToggleNotifications = viewModel::toggleNotifications,
                                        onToggleSmartAlerts = { enabled -> viewModel.toggleSmartAlerts(context, enabled) },
                                        onPreviewAiAlert = { kind -> viewModel.previewAiNotificationNow(context, kind) },
                                        onClearAiAlertPreview = viewModel::clearAiAlertPreview,
                                        onPickLocalPhoto = viewModel::setLocalPhotoUri,
                                        onCheckUsername = viewModel::checkUsernameAvailability,
                                        onClearUsernameCheck = viewModel::clearUsernameCheck,
                                        onSaveProfile = viewModel::saveProfile,
                                        onOpenThemeStudio = { currentTab = RoyaleTab.STUDIO },
                                        onSignOut = {
                                            viewModel.leaveRoomView()
                                            signOutGoogle(credentialManager, scope)
                                        },
                                        onDeleteAccount = { reason ->
                                            viewModel.deleteAccount(context, reason) {
                                                signOutGoogle(credentialManager, scope)
                                            }
                                        },
                                        onToast = viewModel::emitToast
                                    )
                                }
                            }
                            if (useRail) {
                                VipBannerAd(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }

        // Celebratory Royal Victory Honor Dialog with 2× Rewarded Ad option
        victoryEvent?.let { event ->
            VictoryHonorDialog(
                opponentName = event.opponentName,
                modeLabel = event.modeLabel,
                basePoints = event.basePoints,
                alreadyDoubled = event.alreadyDoubled,
                onWatchDoubleAd = {
                    AdManager.showRewardedAd(
                        context = context,
                        onRewardEarned = { viewModel.claimDoubleVictoryReward() },
                        onUnavailable = { viewModel.emitToast(it) }
                    )
                },
                onRematch = {
                    viewModel.dismissVictoryDialog()
                    if (!event.isOnline) {
                        AdManager.maybeShowTimedInterstitial(context, isFriendOrPrivateMatch = event.isFriendOrPrivate) {
                            viewModel.restartLocalGame()
                        }
                    } else {
                        AdManager.maybeShowTimedInterstitial(context, isFriendOrPrivateMatch = event.isFriendOrPrivate) {
                            viewModel.requestRematch()
                        }
                    }
                },
                onDismiss = {
                    viewModel.dismissVictoryDialog()
                    AdManager.maybeShowTimedInterstitial(context, isFriendOrPrivateMatch = event.isFriendOrPrivate)
                }
            )
        }
    }
}

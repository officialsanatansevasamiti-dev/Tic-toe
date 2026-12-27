package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiDifficulty
import com.example.data.AiThemeService
import com.example.data.AppNotification
import com.example.data.BlockedUser
import com.example.data.BuiltInThemes
import com.example.data.ChatMessage
import com.example.data.FriendRequest
import com.example.data.Friendship
import com.example.data.GameEngine
import com.example.data.GameMode
import com.example.data.GameRoom
import com.example.data.GeneratedThemeDraft
import com.example.data.MatchRecord
import com.example.data.MatchResult
import com.example.data.PlayType
import com.example.data.PlayerProfile
import com.example.data.PreferencesStore
import com.example.data.RoyaleRepository
import com.example.data.SavedTheme
import com.example.data.SharedTheme
import com.example.data.SoundManager
import com.example.data.ThemeConfig
import com.example.data.UiState
import com.example.data.UserPrivateSettings
import com.example.data.friendlyFirestoreMessage
import com.example.data.reauthenticateWithGoogle
import com.example.notifications.AiAlertBundle
import com.example.notifications.AiAlertKind
import com.example.notifications.AiNotificationService
import com.example.notifications.RoyaleNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "RoyaleViewModel"
private const val STOP_TIMEOUT_MS = 5000L

data class LocalGameState(
    val mode: GameMode = GameMode.CLASSIC_3X3,
    val playType: PlayType = PlayType.COMPUTER,
    val difficulty: AiDifficulty = AiDifficulty.MEDIUM,
    val board: List<String> = GameEngine.emptyBoard(GameMode.CLASSIC_3X3),
    val macroBoard: List<String> = GameEngine.emptyMacroBoard(),
    val activeSubBoard: Int = -1,
    val turn: String = "X",
    val winner: String = "",
    val winningLine: List<Int> = emptyList(),
    val moveCount: Int = 0,
    val isAiThinking: Boolean = false,
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0,
    val resultRecorded: Boolean = false,
    val playerTwoName: String = "Player 2",
    val lastSafeBoard: List<String>? = null,
    val lastSafeMacro: List<String>? = null,
    val lastSafeActiveSub: Int = -1,
    val lastSafeMoveCount: Int = 0,
    val reviveUsed: Boolean = false
)

data class VictoryHonorEvent(
    val opponentName: String,
    val modeLabel: String,
    val basePoints: Int,
    val isOnline: Boolean,
    val isFriendOrPrivate: Boolean,
    val alreadyDoubled: Boolean = false
)

sealed interface AiStudioState {
    data object Idle : AiStudioState
    data class Generating(val charsReceived: Int, val isEditing: Boolean) : AiStudioState
    data class PreviewReady(val draft: GeneratedThemeDraft, val isEditDraft: Boolean) : AiStudioState
    data class Error(val message: String) : AiStudioState
}

sealed interface AiAlertPreviewState {
    data object Idle : AiAlertPreviewState
    data object Generating : AiAlertPreviewState
    data class Ready(val bundle: AiAlertBundle, val postedToTray: Boolean) : AiAlertPreviewState
    data class Error(val message: String) : AiAlertPreviewState
}

class RoyaleViewModel(
    private val repository: RoyaleRepository,
    private val aiThemeService: AiThemeService,
    private val preferencesStore: PreferencesStore,
    private val soundManager: SoundManager,
    val currentUserId: String,
    private val aiNotificationService: AiNotificationService = AiNotificationService()
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    // --- AUTH-SCOPED FIRESTORE STREAMS ---
    val profileState: StateFlow<UiState<PlayerProfile?>> =
        repository.observeMyProfile(currentUserId).toUiStateFlow("Failed to load profile")

    val settingsState: StateFlow<UiState<UserPrivateSettings?>> =
        repository.observeMySettings(currentUserId).toUiStateFlow("Failed to load settings")

    val matchesState: StateFlow<UiState<List<MatchRecord>>> =
        repository.observeMyMatches(currentUserId).toUiStateFlow("Failed to load matches")

    val savedThemesState: StateFlow<UiState<List<SavedTheme>>> =
        repository.observeSavedThemes(currentUserId).toUiStateFlow("Failed to load themes")

    val communityThemesState: StateFlow<UiState<List<SharedTheme>>> =
        repository.observeCommunityThemes(currentUserId).toUiStateFlow("Failed to load community gallery")

    val leaderboardState: StateFlow<UiState<List<PlayerProfile>>> =
        repository.observePublicLeaderboard(currentUserId).toUiStateFlow("Failed to load rankings")

    val friendRequestsState: StateFlow<UiState<List<FriendRequest>>> =
        repository.observeFriendRequests(currentUserId).toUiStateFlow("Failed to load friend requests")

    val friendsState: StateFlow<UiState<List<Friendship>>> =
        repository.observeFriends(currentUserId).toUiStateFlow("Failed to load friends")

    val blockedUsersState: StateFlow<UiState<List<BlockedUser>>> =
        repository.observeBlockedUsers(currentUserId).toUiStateFlow("Failed to load blocked users")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("Failed to load notifications")

    val waitingRoomsState: StateFlow<UiState<List<GameRoom>>> =
        repository.observePublicWaitingRooms(currentUserId).toUiStateFlow("Failed to load open rooms")

    val myActiveRoomsState: StateFlow<UiState<List<GameRoom>>> =
        repository.observeMyActiveRooms(currentUserId).toUiStateFlow("Failed to load active rooms")

    // --- LOCAL APPEARANCE & PREFERENCES ---
    val darkMode: StateFlow<Boolean> = preferencesStore.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val soundEnabled: StateFlow<Boolean> = preferencesStore.soundEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val musicEnabled: StateFlow<Boolean> = preferencesStore.musicEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val hapticsEnabled: StateFlow<Boolean> = preferencesStore.hapticsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val activeThemeId: StateFlow<String> = preferencesStore.activeThemeIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BuiltInThemes.defaultTheme.id)

    val localPhotoUri: StateFlow<String?> = preferencesStore.localPhotoUriFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val partnerBonusClaimed: StateFlow<Boolean> = preferencesStore.partnerBonusClaimedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val smartAlertsEnabled: StateFlow<Boolean> = preferencesStore.smartAlertsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    private val _aiAlertPreviewState = MutableStateFlow<AiAlertPreviewState>(AiAlertPreviewState.Idle)
    val aiAlertPreviewState: StateFlow<AiAlertPreviewState> = _aiAlertPreviewState.asStateFlow()

    private val _victoryEvent = MutableStateFlow<VictoryHonorEvent?>(null)
    val victoryEvent: StateFlow<VictoryHonorEvent?> = _victoryEvent.asStateFlow()

    // --- GAME & ONLINE ROOM STATE ---
    private val _localGame = MutableStateFlow(LocalGameState())
    val localGame: StateFlow<LocalGameState> = _localGame.asStateFlow()

    private val _activeRoom = MutableStateFlow<GameRoom?>(null)
    val activeRoom: StateFlow<GameRoom?> = _activeRoom.asStateFlow()

    private val _roomChat = MutableStateFlow<List<ChatMessage>>(emptyList())
    val roomChat: StateFlow<List<ChatMessage>> = _roomChat.asStateFlow()

    private val _isChatMuted = MutableStateFlow(false)
    val isChatMuted: StateFlow<Boolean> = _isChatMuted.asStateFlow()

    private val _onlineBusy = MutableStateFlow(false)
    val onlineBusy: StateFlow<Boolean> = _onlineBusy.asStateFlow()

    private val _aiStudioState = MutableStateFlow<AiStudioState>(AiStudioState.Idle)
    val aiStudioState: StateFlow<AiStudioState> = _aiStudioState.asStateFlow()

    private val _searchResults = MutableStateFlow<List<PlayerProfile>>(emptyList())
    val searchResults: StateFlow<List<PlayerProfile>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _usernameCheckMessage = MutableStateFlow<String?>(null)
    val usernameCheckMessage: StateFlow<String?> = _usernameCheckMessage.asStateFlow()

    private val _deleteStatus = MutableStateFlow<String?>(null)
    val deleteStatus: StateFlow<String?> = _deleteStatus.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private var roomJob: Job? = null
    private var chatJob: Job? = null
    private var aiMoveJob: Job? = null
    private val recordedRoomIds = mutableSetOf<String>()
    private var notificationsInitialized = false
    private var notificationMonitorAttached = false
    private val seenNotificationIds = mutableSetOf<String>()
    private var lastObservedRank: Int = 0
    private val lastFriendPlayingState = mutableMapOf<String, String>()

    init {
        Firebase.auth.currentUser?.let { user ->
            viewModelScope.launch {
                repository.ensureUserInitialized(user).onFailure { err ->
                    Log.w(TAG, "Profile init failed", err)
                }
            }
        }
        viewModelScope.launch {
            soundEnabled.collect { soundManager.enabled = it }
        }
        viewModelScope.launch {
            musicEnabled.collect { soundManager.musicEnabled = it }
        }
        viewModelScope.launch {
            profileState.collect { st ->
                val p = (st as? UiState.Success)?.data
                if (p != null && p.username.isNotBlank()) {
                    preferencesStore.setLastUsername(p.username)
                }
            }
        }
    }

    /**
     * Monitors live leaderboard ranks, friends entering matches, and incoming invites.
     * Fires real Android notifications (respecting user toggle & cooldowns).
     */
    fun attachLiveNotificationMonitor(appContext: Context) {
        if (notificationMonitorAttached) return
        notificationMonitorAttached = true
        val ctx = appContext.applicationContext
        if (smartAlertsEnabled.value) {
            RoyaleNotificationHelper.scheduleSmartReminders(ctx)
        }

        // 1. Live incoming invite / friend request / rematch alerts
        viewModelScope.launch {
            notificationsState.collect { st ->
                val list = (st as? UiState.Success)?.data ?: return@collect
                if (!notificationsInitialized) {
                    notificationsInitialized = true
                    seenNotificationIds.addAll(list.map { it.id })
                    return@collect
                }
                val fresh = list.filter { !it.readFlag && it.id !in seenNotificationIds }
                seenNotificationIds.addAll(list.map { it.id })
                if (!smartAlertsEnabled.value) return@collect
                fresh.forEach { n ->
                    RoyaleNotificationHelper.showRichNotification(
                        context = ctx,
                        channelId = RoyaleNotificationHelper.CHANNEL_LIVE_ALERTS,
                        title = n.title,
                        body = n.body,
                        roomCode = n.roomCode,
                        targetTab = if (!n.roomCode.isNullOrBlank()) "PLAY" else "HOME"
                    )
                }
            }
        }

        // 2. Live leaderboard rank drop & climb alerts + friend playing live alerts
        viewModelScope.launch {
            leaderboardState.collect { st ->
                val leaders = (st as? UiState.Success)?.data ?: return@collect
                val myIdx = leaders.indexOfFirst { it.ownerId == currentUserId }
                if (myIdx >= 0) {
                    val currentRank = myIdx + 1
                    val previousRank = lastObservedRank
                    lastObservedRank = currentRank
                    preferencesStore.setLastKnownRank(currentRank)

                    if (previousRank in 1 until currentRank && smartAlertsEnabled.value) {
                        val overtaker = leaders.getOrNull(myIdx - 1)
                        val gapPts = if (overtaker != null) (overtaker.points - leaders[myIdx].points).coerceAtLeast(1) else 0
                        val overtakerId = overtaker?.ownerId ?: "rival"
                        val overtakerName = overtaker?.username ?: "A rival"
                        if (RoyaleNotificationHelper.shouldNotifyRankDrop(ctx, currentRank, overtakerId)) {
                            val detail = "$overtakerName passed you (#$previousRank -> #$currentRank, $gapPts pts ahead)!"
                            emitToast("Rank Alert: $detail")
                            launch {
                                val aiRes = aiNotificationService.generateUniqueAlert(
                                    context = ctx,
                                    kind = AiAlertKind.RANK_DROP,
                                    username = currentUsername(),
                                    extraContext = detail,
                                    generateImage = true
                                )
                                aiRes.onSuccess { bundle ->
                                    RoyaleNotificationHelper.showRichNotification(
                                        context = ctx,
                                        channelId = RoyaleNotificationHelper.CHANNEL_LIVE_ALERTS,
                                        title = bundle.content.title,
                                        body = bundle.content.body,
                                        imageBitmap = bundle.bitmap,
                                        targetTab = "RANKS"
                                    )
                                }
                            }
                        }
                    } else if (previousRank > currentRank && previousRank > 0) {
                        emitToast("You climbed from #$previousRank to #$currentRank!")
                    }
                }

                // Check friends starting a live match
                val friends = (friendsState.value as? UiState.Success)?.data.orEmpty()
                val friendUids = friends.map { it.friendUidFor(currentUserId) }.toSet()
                if (smartAlertsEnabled.value && friendUids.isNotEmpty()) {
                    leaders.filter { it.ownerId in friendUids }.forEach { fp ->
                        val prevState = lastFriendPlayingState[fp.ownerId]
                        lastFriendPlayingState[fp.ownerId] = fp.statusState
                        if (prevState != null && prevState != "playing" && fp.statusState == "playing") {
                            if (RoyaleNotificationHelper.shouldNotifyFriendPlaying(ctx, fp.ownerId)) {
                                RoyaleNotificationHelper.showRichNotification(
                                    context = ctx,
                                    channelId = RoyaleNotificationHelper.CHANNEL_LIVE_ALERTS,
                                    title = "${fp.username} is playing live!",
                                    body = "Jump into DG Tic Tac Toe Royale and challenge ${fp.username} right now!",
                                    targetTab = "FRIENDS"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun toggleSmartAlerts(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setSmartAlertsEnabled(enabled)
            repository.updateSettings(notificationsEnabled = enabled)
            if (enabled) {
                RoyaleNotificationHelper.scheduleSmartReminders(context)
                emitToast("Smart AI alerts enabled (max 5/day, quiet 10 PM–8 AM).")
            } else {
                RoyaleNotificationHelper.cancelSmartReminders(context)
                emitToast("Smart AI alerts paused.")
            }
        }
    }

    fun previewAiNotificationNow(context: Context, kind: AiAlertKind = AiAlertKind.DAILY_REMINDER) {
        _aiAlertPreviewState.value = AiAlertPreviewState.Generating
        viewModelScope.launch {
            val rankNote = if (lastObservedRank > 0) "Current rank: #$lastObservedRank on Rewards Leaderboard." else ""
            val result = aiNotificationService.generateUniqueAlert(
                context = context,
                kind = kind,
                username = currentUsername(),
                extraContext = rankNote,
                generateImage = true
            )
            result.onSuccess { bundle ->
                val posted = RoyaleNotificationHelper.showRichNotification(
                    context = context,
                    channelId = RoyaleNotificationHelper.CHANNEL_REMINDERS,
                    title = bundle.content.title,
                    body = bundle.content.body,
                    imageBitmap = bundle.bitmap,
                    targetTab = if (kind == AiAlertKind.RANK_DROP) "RANKS" else "HOME"
                )
                _aiAlertPreviewState.value = AiAlertPreviewState.Ready(bundle, posted)
            }.onFailure { err ->
                _aiAlertPreviewState.value = AiAlertPreviewState.Error(
                    err.localizedMessage ?: "Failed to generate AI notification."
                )
            }
        }
    }

    fun clearAiAlertPreview() {
        _aiAlertPreviewState.value = AiAlertPreviewState.Idle
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(fsErr ?: error, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    fun currentProfile(): PlayerProfile? =
        (profileState.value as? UiState.Success)?.data

    fun currentUsername(): String =
        currentProfile()?.username?.ifBlank { "Player" }
            ?: Firebase.auth.currentUser?.displayName
            ?: "Player"

    fun resolveActiveTheme(): SavedTheme {
        val targetId = activeThemeId.value
        BuiltInThemes.findById(targetId)?.let { return it }
        val saved = (savedThemesState.value as? UiState.Success)?.data.orEmpty()
        saved.firstOrNull { it.id == targetId }?.let { return it }
        return BuiltInThemes.defaultTheme
    }

    private fun activeSoundProfile(): String = resolveActiveTheme().config.soundProfile

    fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    // --- PREFERENCES ---
    fun toggleDarkMode(dark: Boolean) {
        viewModelScope.launch {
            preferencesStore.setDarkMode(dark)
            repository.updateSettings(appearanceMode = if (dark) "DARK" else "LIGHT")
        }
    }

    fun toggleSound(enabled: Boolean) {
        soundManager.enabled = enabled
        viewModelScope.launch {
            preferencesStore.setSoundEnabled(enabled)
            repository.updateSettings(soundEnabled = enabled)
        }
    }

    fun toggleMusic(enabled: Boolean) {
        soundManager.musicEnabled = enabled
        viewModelScope.launch {
            preferencesStore.setMusicEnabled(enabled)
        }
    }

    fun pauseMusic() {
        soundManager.stopBackgroundMusic()
    }

    fun resumeMusicIfEnabled() {
        if (musicEnabled.value) soundManager.startBackgroundMusic()
    }

    fun toggleHaptics(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setHapticsEnabled(enabled)
            repository.updateSettings(hapticsEnabled = enabled)
        }
    }

    fun toggleChatMuteByDefault(muted: Boolean) {
        _isChatMuted.value = muted
        viewModelScope.launch {
            repository.updateSettings(muteChatByDefault = muted)
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(notificationsEnabled = enabled)
        }
    }

    fun toggleSessionChatMute() {
        _isChatMuted.value = !_isChatMuted.value
    }

    fun setLocalPhotoUri(uri: String?) {
        viewModelScope.launch {
            preferencesStore.setLocalPhotoUri(uri)
            emitToast("Profile picture updated on this device.")
        }
    }

    fun applyTheme(themeId: String, name: String? = null) {
        viewModelScope.launch {
            preferencesStore.setActiveThemeId(themeId)
            repository.updateSettings(activeThemeId = themeId)
            name?.let { emitToast("Applied theme: $it") }
        }
    }

    fun resetToDefaultTheme() {
        applyTheme(BuiltInThemes.defaultTheme.id, BuiltInThemes.defaultTheme.name)
    }

    // --- LOCAL & AI GAME ENGINE ---
    fun configureGame(mode: GameMode, playType: PlayType, difficulty: AiDifficulty) {
        aiMoveJob?.cancel()
        if (playType != PlayType.ONLINE) leaveRoomView()
        _localGame.value = LocalGameState(
            mode = mode,
            playType = playType,
            difficulty = difficulty,
            board = GameEngine.emptyBoard(mode),
            macroBoard = GameEngine.emptyMacroBoard(),
            activeSubBoard = -1,
            turn = "X",
            winner = "",
            winningLine = emptyList(),
            moveCount = 0
        )
    }

    fun restartLocalGame() {
        aiMoveJob?.cancel()
        _victoryEvent.value = null
        _localGame.update { cur ->
            cur.copy(
                board = GameEngine.emptyBoard(cur.mode),
                macroBoard = GameEngine.emptyMacroBoard(),
                activeSubBoard = -1,
                turn = "X",
                winner = "",
                winningLine = emptyList(),
                moveCount = 0,
                isAiThinking = false,
                resultRecorded = false,
                lastSafeBoard = null,
                lastSafeMacro = null,
                lastSafeActiveSub = -1,
                lastSafeMoveCount = 0,
                reviveUsed = false
            )
        }
    }

    /**
     * Revives the player after a Rewarded Ad by restoring the exact board right before their last move.
     */
    fun reviveLocalGame() {
        val state = _localGame.value
        val prevBoard = state.lastSafeBoard ?: return
        aiMoveJob?.cancel()
        soundManager.playRevive()
        _victoryEvent.value = null
        _localGame.update { cur ->
            cur.copy(
                board = prevBoard,
                macroBoard = cur.lastSafeMacro ?: GameEngine.emptyMacroBoard(),
                activeSubBoard = cur.lastSafeActiveSub,
                moveCount = cur.lastSafeMoveCount,
                turn = "X",
                winner = "",
                winningLine = emptyList(),
                isAiThinking = false,
                resultRecorded = false,
                reviveUsed = true
            )
        }
        emitToast("Revived! Make your winning move!")
    }

    fun playLocalCell(index: Int) {
        val state = _localGame.value
        if (state.winner.isNotEmpty() || state.isAiThinking) return
        if (!GameEngine.isMoveValid(state.mode, state.board, state.macroBoard, state.activeSubBoard, index)) return

        val symbol = state.turn
        val outcome = GameEngine.applyMove(state.mode, state.board, state.macroBoard, state.activeSubBoard, index, symbol)
        soundManager.playMove(symbol == "X", activeSoundProfile())
        val nextTurn = if (symbol == "X") "O" else "X"
        val winner = outcome.evaluation.winner

        _localGame.update { cur ->
            cur.copy(
                board = outcome.board,
                macroBoard = outcome.macroBoard,
                activeSubBoard = outcome.activeSubBoard,
                turn = nextTurn,
                winner = winner,
                winningLine = outcome.evaluation.winningLine,
                moveCount = cur.moveCount + 1,
                xWins = cur.xWins + if (winner == "X") 1 else 0,
                oWins = cur.oWins + if (winner == "O") 1 else 0,
                draws = cur.draws + if (winner == "DRAW") 1 else 0,
                lastSafeBoard = if (symbol == "X") state.board else cur.lastSafeBoard,
                lastSafeMacro = if (symbol == "X") state.macroBoard else cur.lastSafeMacro,
                lastSafeActiveSub = if (symbol == "X") state.activeSubBoard else cur.lastSafeActiveSub,
                lastSafeMoveCount = if (symbol == "X") state.moveCount else cur.lastSafeMoveCount
            )
        }

        if (winner.isNotEmpty()) {
            onLocalGameFinished(winner, state.moveCount + 1)
            return
        }

        // Trigger real algorithmic AI move if playing vs Computer
        if (state.playType == PlayType.COMPUTER && nextTurn == "O") {
            _localGame.update { it.copy(isAiThinking = true) }
            aiMoveJob = viewModelScope.launch {
                delay(280L)
                val snap = _localGame.value
                val aiMove = GameEngine.chooseAiMove(
                    mode = snap.mode,
                    board = snap.board,
                    macroBoard = snap.macroBoard,
                    activeSubBoard = snap.activeSubBoard,
                    aiSymbol = "O",
                    difficulty = snap.difficulty
                )
                if (aiMove >= 0) {
                    val aiOutcome = GameEngine.applyMove(
                        snap.mode, snap.board, snap.macroBoard, snap.activeSubBoard, aiMove, "O"
                    )
                    soundManager.playMove(false, activeSoundProfile())
                    val aiWinner = aiOutcome.evaluation.winner
                    _localGame.update { cur ->
                        cur.copy(
                            board = aiOutcome.board,
                            macroBoard = aiOutcome.macroBoard,
                            activeSubBoard = aiOutcome.activeSubBoard,
                            turn = "X",
                            winner = aiWinner,
                            winningLine = aiOutcome.evaluation.winningLine,
                            moveCount = cur.moveCount + 1,
                            isAiThinking = false,
                            xWins = cur.xWins + if (aiWinner == "X") 1 else 0,
                            oWins = cur.oWins + if (aiWinner == "O") 1 else 0,
                            draws = cur.draws + if (aiWinner == "DRAW") 1 else 0
                        )
                    }
                    if (aiWinner.isNotEmpty()) {
                        onLocalGameFinished(aiWinner, snap.moveCount + 1)
                    }
                } else {
                    _localGame.update { it.copy(isAiThinking = false) }
                }
            }
        }
    }

    private fun onLocalGameFinished(winner: String, moves: Int) {
        val state = _localGame.value
        if (winner == "DRAW") soundManager.playDraw() else soundManager.playWin(activeSoundProfile())
        if (state.resultRecorded) return
        _localGame.update { it.copy(resultRecorded = true) }

        val matchResult = when (winner) {
            "X" -> MatchResult.WIN
            "O" -> MatchResult.LOSS
            else -> MatchResult.DRAW
        }
        val opponent = if (state.playType == PlayType.COMPUTER) {
            "${state.difficulty.label} AI"
        } else {
            state.playerTwoName
        }
        val basePoints = when (matchResult) {
            MatchResult.WIN -> if (state.playType == PlayType.COMPUTER) state.difficulty.pointsOnWin else 5
            MatchResult.DRAW -> 6
            MatchResult.LOSS -> 0
        }
        if (matchResult == MatchResult.WIN) {
            _victoryEvent.value = VictoryHonorEvent(
                opponentName = opponent,
                modeLabel = state.mode.label,
                basePoints = basePoints,
                isOnline = false,
                isFriendOrPrivate = state.playType == PlayType.LOCAL
            )
        }
        viewModelScope.launch {
            repository.recordMatchResult(
                opponentName = opponent,
                mode = state.mode,
                playType = state.playType,
                difficulty = if (state.playType == PlayType.COMPUTER) state.difficulty else null,
                result = matchResult,
                playerSymbol = "X",
                movesCount = moves
            )
        }
    }

    fun dismissVictoryDialog() {
        _victoryEvent.value = null
    }

    fun claimDoubleVictoryReward() {
        val event = _victoryEvent.value ?: return
        if (event.alreadyDoubled || event.basePoints <= 0) return
        val extra = event.basePoints.toLong()
        _victoryEvent.value = event.copy(alreadyDoubled = true)
        viewModelScope.launch {
            repository.grantBonusPoints(extra)
                .onSuccess { total ->
                    soundManager.playBonus()
                    emitToast("2× Bonus Claimed! +$extra VIP Rewards (Total: $total)")
                }
                .onFailure {
                    _victoryEvent.value = event
                    emitToast(friendlyFirestoreMessage(it, "Could not apply 2× reward."))
                }
        }
    }

    fun claimRewardedBonusPoints(amount: Long = 15L) {
        viewModelScope.launch {
            repository.grantBonusPoints(amount)
                .onSuccess { total ->
                    soundManager.playBonus()
                    emitToast("+$amount VIP Rewards earned! Total: $total")
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not claim bonus rewards.")) }
        }
    }

    fun checkAndClaimPartnerAppBonus(context: Context) {
        if (partnerBonusClaimed.value) return
        if (!com.example.data.PartnerAppHelper.isInstalled(context)) return
        viewModelScope.launch {
            preferencesStore.setPartnerBonusClaimed(true)
            repository.grantBonusPoints(com.example.data.PartnerAppHelper.PARTNER_REWARD_POINTS)
                .onSuccess {
                    soundManager.playVictoryFanfare()
                    emitToast("DG Snakes detected! +${com.example.data.PartnerAppHelper.PARTNER_REWARD_POINTS} VIP Rewards unlocked!")
                }
                .onFailure {
                    preferencesStore.setPartnerBonusClaimed(false)
                }
        }
    }

    // --- ONLINE MULTIPLAYER ---
    fun quickMatch(mode: GameMode) {
        _onlineBusy.value = true
        viewModelScope.launch {
            repository.findOrCreateQuickMatch(mode, currentUsername())
                .onSuccess { room ->
                    attachRoom(room)
                    emitToast(if (room.status == "waiting") "Room ${room.roomCode} created — waiting for opponent" else "Joined match ${room.roomCode}!")
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not start quick match.")) }
            _onlineBusy.value = false
        }
    }

    fun createPrivateRoom(mode: GameMode) {
        _onlineBusy.value = true
        viewModelScope.launch {
            repository.createRoom(mode, currentUsername(), "private")
                .onSuccess { room ->
                    attachRoom(room)
                    emitToast("Private room ready! Code: ${room.roomCode}")
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not create private room.")) }
            _onlineBusy.value = false
        }
    }

    fun joinRoomByCode(code: String) {
        _onlineBusy.value = true
        viewModelScope.launch {
            repository.joinRoomByCode(code, currentUsername())
                .onSuccess { room ->
                    attachRoom(room)
                    emitToast("Joined room ${room.roomCode}!")
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Unable to join room.")) }
            _onlineBusy.value = false
        }
    }

    fun joinExistingRoom(roomId: String) {
        _onlineBusy.value = true
        viewModelScope.launch {
            repository.joinRoom(roomId, currentUsername())
                .onSuccess { room ->
                    attachRoom(room)
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Unable to join room.")) }
            _onlineBusy.value = false
        }
    }

    fun attachRoom(room: GameRoom) {
        roomJob?.cancel()
        chatJob?.cancel()
        _activeRoom.value = room
        _localGame.update { it.copy(playType = PlayType.ONLINE, mode = GameMode.fromRaw(room.mode)) }

        roomJob = viewModelScope.launch {
            repository.observeRoom(room.id, currentUserId)
                .catch { err ->
                    val fsErr = generateSequence(err) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && err is CancellationException) throw err
                    emitToast(friendlyFirestoreMessage(fsErr ?: err, "Room connection interrupted."))
                }
                .collect { updated ->
                    if (updated != null) {
                        val prevWinner = _activeRoom.value?.winner.orEmpty()
                        _activeRoom.value = updated
                        if (updated.status == "finished" && prevWinner.isEmpty() && updated.winner.isNotEmpty()) {
                            handleOnlineMatchFinished(updated)
                        }
                    }
                }
        }

        chatJob = viewModelScope.launch {
            repository.observeRoomChat(room.id, currentUserId)
                .catch { err ->
                    val fsErr = generateSequence(err) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && err is CancellationException) throw err
                }
                .collect { messages ->
                    _roomChat.value = messages
                }
        }
    }

    fun leaveRoomView() {
        roomJob?.cancel()
        chatJob?.cancel()
        _activeRoom.value = null
        _roomChat.value = emptyList()
    }

    fun abandonActiveRoom() {
        val room = _activeRoom.value ?: return
        viewModelScope.launch {
            repository.abandonRoom(room)
                .onSuccess {
                    emitToast("Left match room ${room.roomCode}.")
                    leaveRoomView()
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not leave room.")) }
        }
    }

    fun playOnlineCell(cellIndex: Int) {
        val room = _activeRoom.value ?: return
        if (room.status != "playing") return
        val mySymbol = room.mySymbol(currentUserId)
        if (room.turn != mySymbol) {
            emitToast("Waiting for opponent's move.")
            return
        }
        viewModelScope.launch {
            soundManager.playMove(mySymbol == "X", activeSoundProfile())
            repository.submitOnlineMove(room, cellIndex)
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Move rejected.")) }
        }
    }

    fun requestRematch() {
        val room = _activeRoom.value ?: return
        viewModelScope.launch {
            repository.requestRematch(room, currentUsername())
                .onSuccess { emitToast("Rematch request sent!") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not request rematch.")) }
        }
    }

    fun createRematchRoom() {
        val room = _activeRoom.value ?: return
        val mode = GameMode.fromRaw(room.mode)
        viewModelScope.launch {
            repository.createRoom(mode, currentUsername(), "private")
                .onSuccess { newRoom ->
                    room.opponentUidFor(currentUserId)?.let { oppUid ->
                        repository.inviteFriendToRoom(oppUid, currentUsername(), newRoom)
                    }
                    attachRoom(newRoom)
                    emitToast("New rematch room ready: ${newRoom.roomCode}")
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not start rematch room.")) }
        }
    }

    private fun handleOnlineMatchFinished(room: GameRoom) {
        if (room.id in recordedRoomIds) return
        recordedRoomIds.add(room.id)
        val mySymbol = room.mySymbol(currentUserId)
        val res = when (room.winner) {
            "DRAW" -> MatchResult.DRAW
            mySymbol -> MatchResult.WIN
            else -> MatchResult.LOSS
        }
        if (res == MatchResult.DRAW) soundManager.playDraw() else soundManager.playWin(activeSoundProfile())
        val oppName = room.opponentNameFor(currentUserId)
        if (res == MatchResult.WIN) {
            _victoryEvent.value = VictoryHonorEvent(
                opponentName = oppName,
                modeLabel = GameMode.fromRaw(room.mode).label,
                basePoints = 30,
                isOnline = true,
                isFriendOrPrivate = room.visibility == "private"
            )
        }
        viewModelScope.launch {
            repository.recordMatchResult(
                opponentName = oppName,
                opponentUid = room.opponentUidFor(currentUserId),
                mode = GameMode.fromRaw(room.mode),
                playType = PlayType.ONLINE,
                result = res,
                playerSymbol = mySymbol,
                movesCount = room.moveCount.toInt(),
                roomId = room.id
            )
        }
    }

    fun sendChat(text: String, type: String = "text") {
        val room = _activeRoom.value ?: return
        viewModelScope.launch {
            repository.sendChatMessage(room, currentUsername(), text, type)
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Message could not be sent.")) }
        }
    }

    fun inviteFriend(friendUid: String, friendName: String, mode: GameMode) {
        viewModelScope.launch {
            val room = _activeRoom.value?.takeIf { it.status == "waiting" }
                ?: repository.createRoom(mode, currentUsername(), "private").getOrNull()
            if (room == null) {
                emitToast("Could not create invite room.")
                return@launch
            }
            repository.inviteFriendToRoom(friendUid, currentUsername(), room)
                .onSuccess {
                    attachRoom(room)
                    emitToast("Invited $friendName — Room ${room.roomCode}")
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not send invite.")) }
        }
    }

    // --- AI THEME STUDIO (GEMINI VIA FIREBASE AI LOGIC) ---
    fun generateAiTheme(prompt: String, baseThemeToEdit: SavedTheme? = null) {
        if (prompt.isBlank()) {
            emitToast("Describe your dream theme first.")
            return
        }
        _aiStudioState.value = AiStudioState.Generating(charsReceived = 0, isEditing = baseThemeToEdit != null)
        viewModelScope.launch {
            aiThemeService.generateTheme(
                prompt = prompt,
                baseTheme = baseThemeToEdit,
                onProgress = { chars ->
                    _aiStudioState.value = AiStudioState.Generating(chars, baseThemeToEdit != null)
                }
            ).onSuccess { draft ->
                _aiStudioState.value = AiStudioState.PreviewReady(draft, baseThemeToEdit != null)
                soundManager.playClick()
            }.onFailure { err ->
                _aiStudioState.value = AiStudioState.Error(err.message ?: "Generation failed.")
            }
        }
    }

    fun dismissStudioDraft() {
        _aiStudioState.value = AiStudioState.Idle
    }

    fun saveAndApplyDraft(draft: GeneratedThemeDraft, applyNow: Boolean = true) {
        viewModelScope.launch {
            repository.saveTheme(
                name = draft.name,
                description = draft.description,
                prompt = draft.prompt,
                source = "gemini",
                config = draft.config
            ).onSuccess { themeId ->
                if (applyNow) applyTheme(themeId, draft.name)
                else emitToast("Saved \"${draft.name}\" to My Themes!")
                _aiStudioState.value = AiStudioState.Idle
            }.onFailure { emitToast(friendlyFirestoreMessage(it, "Failed to save theme.")) }
        }
    }

    fun renameTheme(themeId: String, newName: String) {
        viewModelScope.launch {
            repository.renameTheme(themeId, newName)
                .onSuccess { emitToast("Theme renamed.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not rename theme.")) }
        }
    }

    fun duplicateTheme(theme: SavedTheme) {
        viewModelScope.launch {
            repository.saveTheme(
                name = "${theme.name} Copy".take(50),
                description = theme.description,
                prompt = theme.prompt,
                source = if (theme.source == "builtin") "custom" else theme.source,
                config = theme.config
            ).onSuccess { emitToast("Duplicated \"${theme.name}\".") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not duplicate theme.")) }
        }
    }

    fun deleteTheme(themeId: String) {
        viewModelScope.launch {
            repository.deleteTheme(themeId)
                .onSuccess {
                    if (activeThemeId.value == themeId) resetToDefaultTheme()
                    emitToast("Theme deleted.")
                }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not delete theme.")) }
        }
    }

    fun publishThemeToCommunity(theme: SavedTheme) {
        viewModelScope.launch {
            repository.shareThemeToCommunity(theme, currentUsername())
                .onSuccess { code -> emitToast("Published to Community! Share code: $code") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not share theme.")) }
        }
    }

    fun importSharedTheme(shared: SharedTheme, applyNow: Boolean) {
        viewModelScope.launch {
            repository.saveTheme(
                name = shared.name,
                description = shared.description,
                prompt = "Community theme by ${shared.authorName}",
                source = "community",
                config = shared.config
            ).onSuccess { id ->
                if (applyNow) applyTheme(id, shared.name)
                else emitToast("Saved \"${shared.name}\" from Community.")
            }.onFailure { emitToast(friendlyFirestoreMessage(it, "Could not import theme.")) }
        }
    }

    fun likeSharedTheme(themeId: String) {
        viewModelScope.launch {
            repository.likeSharedTheme(themeId)
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not like theme.")) }
        }
    }

    // --- FRIENDS, SEARCH, BLOCK, REPORT ---
    fun searchPlayers(query: String) {
        _isSearching.value = true
        viewModelScope.launch {
            repository.searchPublicPlayers(query)
                .onSuccess { _searchResults.value = it }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Search failed.")) }
            _isSearching.value = false
        }
    }

    fun sendFriendRequest(target: PlayerProfile) {
        viewModelScope.launch {
            repository.sendFriendRequest(target, currentUsername())
                .onSuccess { emitToast("Friend request sent to ${target.username}.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not send request.")) }
        }
    }

    fun respondFriendRequest(request: FriendRequest, accept: Boolean) {
        viewModelScope.launch {
            repository.respondFriendRequest(request, accept)
                .onSuccess { emitToast(if (accept) "You are now friends!" else "Request declined.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not update request.")) }
        }
    }

    fun removeFriend(friendshipId: String) {
        viewModelScope.launch {
            repository.removeFriend(friendshipId)
                .onSuccess { emitToast("Friend removed.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not remove friend.")) }
        }
    }

    fun blockPlayer(uid: String, username: String) {
        viewModelScope.launch {
            repository.blockUser(uid, username)
                .onSuccess { emitToast("Blocked $username.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not block player.")) }
        }
    }

    fun unblockPlayer(uid: String) {
        viewModelScope.launch {
            repository.unblockUser(uid)
                .onSuccess { emitToast("Player unblocked.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not unblock player.")) }
        }
    }

    fun reportPlayer(reportedUid: String, reason: String, roomId: String? = null) {
        viewModelScope.launch {
            repository.reportPlayer(reportedUid, reason, roomId)
                .onSuccess { emitToast("Report submitted for review.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not submit report.")) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    // --- PROFILE & ACCOUNT DELETION ---
    fun checkUsernameAvailability(username: String) {
        viewModelScope.launch {
            repository.checkUsernameAvailable(username, currentUserId)
                .onSuccess { available ->
                    _usernameCheckMessage.value = if (available) "Username is available!" else "That username is already taken."
                }
                .onFailure {
                    _usernameCheckMessage.value = it.localizedMessage ?: "Unable to verify username."
                }
        }
    }

    fun clearUsernameCheck() {
        _usernameCheckMessage.value = null
    }

    fun saveProfile(username: String, isPublic: Boolean) {
        viewModelScope.launch {
            repository.updateProfile(username, if (isPublic) "public" else "private", activeThemeId.value)
                .onSuccess { emitToast("Profile saved.") }
                .onFailure { emitToast(friendlyFirestoreMessage(it, "Could not save profile.")) }
        }
    }

    fun deleteAccount(context: Context, reason: String, onDeleted: () -> Unit) {
        _isDeletingAccount.value = true
        _deleteStatus.value = "Re-authenticating securely with Google..."
        viewModelScope.launch {
            val reauth = reauthenticateWithGoogle(context)
            if (reauth.isFailure) {
                _deleteStatus.value = "Re-authentication cancelled or failed. Deletion aborted."
                _isDeletingAccount.value = false
                return@launch
            }
            _deleteStatus.value = "Removing profile, matches, friends, themes & account..."
            repository.deleteAccountAndData(reason)
                .onSuccess {
                    _deleteStatus.value = null
                    _isDeletingAccount.value = false
                    emitToast("Your account and associated data have been permanently deleted.")
                    onDeleted()
                }
                .onFailure { err ->
                    _deleteStatus.value = friendlyFirestoreMessage(err, "Account deletion failed. Please try again.")
                    _isDeletingAccount.value = false
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        roomJob?.cancel()
        chatJob?.cancel()
        aiMoveJob?.cancel()
        soundManager.stopBackgroundMusic()
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ads.AdManager
import com.example.ads.VipNativeAdCard
import com.example.data.AiDifficulty
import com.example.data.ChatMessage
import com.example.data.GameEngine
import com.example.data.GameMode
import com.example.data.GameRoom
import com.example.data.PlayType
import com.example.data.SavedTheme
import com.example.data.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.RoyaleGameBoard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.LocalGameState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_MESSAGES = listOf("Good luck!", "Nice move!", "GG!", "Rematch?", "Well played!")
private val QUICK_EMOJIS = listOf("🔥", "👑", "😎", "👏", "🤝", "⚡")

@Composable
fun PlayScreen(
    currentUserId: String,
    localGame: LocalGameState,
    activeRoom: GameRoom?,
    roomChat: List<ChatMessage>,
    waitingRoomsState: UiState<List<GameRoom>>,
    myActiveRoomsState: UiState<List<GameRoom>>,
    activeTheme: SavedTheme,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    isChatMuted: Boolean,
    onlineBusy: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleChatMute: () -> Unit,
    onConfigureGame: (GameMode, PlayType, AiDifficulty) -> Unit,
    onLocalCellClick: (Int) -> Unit,
    onRestartLocal: () -> Unit,
    onReviveLocal: () -> Unit,
    onQuickMatch: (GameMode) -> Unit,
    onCreatePrivateRoom: (GameMode) -> Unit,
    onJoinRoomByCode: (String) -> Unit,
    onJoinExistingRoom: (String) -> Unit,
    onOnlineCellClick: (Int) -> Unit,
    onRequestRematch: () -> Unit,
    onCreateRematchRoom: () -> Unit,
    onAbandonRoom: () -> Unit,
    onLeaveRoomView: () -> Unit,
    onSendChat: (String, String) -> Unit,
    onReportPlayer: (String, String, String?) -> Unit,
    onBlockPlayer: (String, String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    if (activeRoom != null) {
        OnlineArenaView(
            currentUserId = currentUserId,
            room = activeRoom,
            chatMessages = roomChat,
            theme = activeTheme,
            soundEnabled = soundEnabled,
            musicEnabled = musicEnabled,
            isChatMuted = isChatMuted,
            onToggleSound = onToggleSound,
            onToggleMusic = onToggleMusic,
            onToggleChatMute = onToggleChatMute,
            onCellClick = onOnlineCellClick,
            onRequestRematch = onRequestRematch,
            onCreateRematchRoom = onCreateRematchRoom,
            onAbandonRoom = onAbandonRoom,
            onBack = onLeaveRoomView,
            onSendChat = onSendChat,
            onReportPlayer = onReportPlayer,
            onBlockPlayer = onBlockPlayer,
            onToast = onToast
        )
        return
    }

    var selectedTab by remember(localGame.playType) { mutableStateOf(localGame.playType) }
    var roomCodeInput by remember { mutableStateOf("") }
    var showBoard by remember { mutableStateOf(false) }

    if (showBoard && selectedTab != PlayType.ONLINE) {
        BackHandler { showBoard = false }
        LocalArenaView(
            state = localGame,
            theme = activeTheme,
            soundEnabled = soundEnabled,
            musicEnabled = musicEnabled,
            onToggleSound = onToggleSound,
            onToggleMusic = onToggleMusic,
            onCellClick = onLocalCellClick,
            onRestart = {
                if (localGame.playType == PlayType.COMPUTER) {
                    AdManager.maybeShowTimedInterstitial(context, isFriendOrPrivateMatch = false) {
                        onRestartLocal()
                    }
                } else {
                    onRestartLocal()
                }
            },
            onRevive = onReviveLocal,
            onBack = { showBoard = false }
        )
        return
    }

    val waitingRooms = (waitingRoomsState as? UiState.Success)?.data.orEmpty()
        .filter { it.hostUid != currentUserId }
    val myRooms = (myActiveRoomsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(title = "Play Arena", subtitle = "Choose board rules & opponent type")
        }

        // Game Mode Selector (3x3, 4x4, Ultimate)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GameMode.entries) { mode ->
                    FilterChip(
                        selected = localGame.mode == mode,
                        onClick = { onConfigureGame(mode, selectedTab, localGame.difficulty) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("mode_${mode.name.lowercase()}")
                    )
                }
            }
        }

        // Play Type Selector (Computer, Local 2P, Online)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedTab == type,
                        onClick = {
                            selectedTab = type
                            onConfigureGame(localGame.mode, type, localGame.difficulty)
                        },
                        label = { Text(type.label, maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag("type_${type.name.lowercase()}")
                    )
                }
            }
        }

        when (selectedTab) {
            PlayType.COMPUTER -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.SmartToy, contentDescription = "Computer AI", tint = MaterialTheme.colorScheme.primary)
                                Text("Select AI Difficulty", style = MaterialTheme.typography.titleMedium)
                            }
                            AiDifficulty.entries.forEach { diff ->
                                val selected = localGame.difficulty == diff
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onConfigureGame(localGame.mode, PlayType.COMPUTER, diff) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(diff.label, style = MaterialTheme.typography.titleMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                            Text(diff.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusPill(text = "+${diff.pointsOnWin} pts", color = RoyalGold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    AdManager.maybeShowTimedInterstitial(context, isFriendOrPrivateMatch = false) {
                                        onConfigureGame(localGame.mode, PlayType.COMPUTER, localGame.difficulty)
                                        showBoard = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("start_computer_match")
                            ) {
                                Text("Start ${localGame.mode.shortLabel} vs ${localGame.difficulty.label} AI")
                            }
                        }
                    }
                }
            }
            PlayType.LOCAL -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Local Two-Player", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Pass-and-play on the same device using ${localGame.mode.label} rules. Player 1 plays X and Player 2 plays O.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    onConfigureGame(localGame.mode, PlayType.LOCAL, localGame.difficulty)
                                    showBoard = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("start_local_match")
                            ) {
                                Text("Launch Local Match")
                            }
                        }
                    }
                }
            }
            PlayType.ONLINE -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Wifi, contentDescription = "Real-time multiplayer", tint = EmeraldWin)
                                Text("Real-Time Online Multiplayer", style = MaterialTheme.typography.titleLarge)
                            }
                            Text(
                                "Backed by live Cloud Firestore synchronization. Zero bots or fake players.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        AdManager.maybeShowTimedInterstitial(context, isFriendOrPrivateMatch = false) {
                                            onQuickMatch(localGame.mode)
                                        }
                                    },
                                    enabled = !onlineBusy,
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("quick_match_button")
                                ) {
                                    if (onlineBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    else Text("Quick Match")
                                }
                                OutlinedButton(
                                    onClick = { onCreatePrivateRoom(localGame.mode) },
                                    enabled = !onlineBusy,
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("private_room_button")
                                ) {
                                    Text("Private Room")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { roomCodeInput = it.uppercase().take(6) },
                                    label = { Text("Room Code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("room_code_input")
                                )
                                Button(
                                    onClick = { onJoinRoomByCode(roomCodeInput) },
                                    enabled = !onlineBusy && roomCodeInput.length == 6,
                                    modifier = Modifier.height(54.dp).testTag("join_room_button")
                                ) {
                                    Text("Join")
                                }
                            }
                        }
                    }
                }

                if (myRooms.isNotEmpty()) {
                    item {
                        SectionHeader(title = "Your Active Rooms", subtitle = "Tap to reconnect")
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            myRooms.forEach { room ->
                                GlassCard(
                                    onClick = { onJoinExistingRoom(room.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Room ${room.roomCode} • ${GameMode.fromRaw(room.mode).shortLabel}", style = MaterialTheme.typography.titleMedium)
                                            Text("Status: ${room.status.uppercase()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusPill(text = "Resume", color = EmeraldWin)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(title = "Open Public Lobbies", subtitle = "Real players waiting right now")
                    Spacer(Modifier.height(6.dp))
                    if (waitingRooms.isEmpty()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No open lobbies right now. Tap Quick Match to open one for another player to join!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            waitingRooms.forEach { room ->
                                GlassCard(
                                    onClick = { onJoinExistingRoom(room.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("${room.hostName} • ${GameMode.fromRaw(room.mode).shortLabel}", style = MaterialTheme.typography.titleMedium)
                                            Text("Code: ${room.roomCode}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Button(onClick = { onJoinExistingRoom(room.id) }) {
                                            Text("Join")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            VipNativeAdCard()
        }
    }
}

@Composable
private fun LocalArenaView(
    state: LocalGameState,
    theme: SavedTheme,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onCellClick: (Int) -> Unit,
    onRestart: () -> Unit,
    onRevive: () -> Unit,
    onBack: () -> Unit
) {
    val xColor = parseHexColor(theme.config.xHex)
    val oColor = parseHexColor(theme.config.oHex)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("arena_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Play menu")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.mode.label, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (state.playType == PlayType.COMPUTER) "vs ${state.difficulty.label} AI" else "Local 2-Player",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(
                        onClick = { onToggleMusic(!musicEnabled) },
                        modifier = Modifier.testTag("toggle_music_button")
                    ) {
                        Icon(
                            if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                            contentDescription = if (musicEnabled) "Mute music" else "Enable music"
                        )
                    }
                    IconButton(onClick = { onToggleSound(!soundEnabled) }) {
                        Icon(
                            if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (soundEnabled) "Mute sound" else "Unmute sound"
                        )
                    }
                }
            }
        }

        // Scoreboard
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ScoreBlock("PLAYER X", state.xWins, xColor)
                    ScoreBlock("DRAWS", state.draws, RoyalGold)
                    ScoreBlock(if (state.playType == PlayType.COMPUTER) "AI (O)" else "PLAYER O", state.oWins, oColor)
                }
            }
        }

        // Turn / Result Banner
        item {
            val statusText = when {
                state.winner == "X" -> "Player X Wins!"
                state.winner == "O" -> if (state.playType == PlayType.COMPUTER) "${state.difficulty.label} AI Wins!" else "Player O Wins!"
                state.winner == "DRAW" -> "It's a Draw!"
                state.isAiThinking -> "AI is calculating best move..."
                state.mode == GameMode.ULTIMATE && state.activeSubBoard in 0..8 ->
                    "${state.turn}'s Turn • Sub-board #${state.activeSubBoard + 1}"
                else -> "${state.turn}'s Turn"
            }
            StatusPill(
                text = statusText,
                color = when {
                    state.winner == "X" -> xColor
                    state.winner == "O" -> oColor
                    state.winner == "DRAW" -> RoyalGold
                    state.turn == "X" -> xColor
                    else -> oColor
                }
            )
        }

        // Dynamic Game Board
        item {
            RoyaleGameBoard(
                mode = state.mode,
                board = state.board,
                macroBoard = state.macroBoard,
                activeSubBoard = state.activeSubBoard,
                winningLine = state.winningLine,
                winner = state.winner,
                themeConfig = theme.config,
                enabled = !state.isAiThinking && state.winner.isEmpty(),
                onCellClick = onCellClick,
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
            )
        }

        // Revive option (Rewarded Ad) when losing to Computer AI
        if (state.playType == PlayType.COMPUTER && state.winner == "O" && !state.reviveUsed && state.lastSafeBoard != null) {
            item {
                Button(
                    onClick = onRevive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = Color(0xFF1A1100)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .height(52.dp)
                        .testTag("revive_ad_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Watch ad to revive", modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Revive • Watch Ad to Undo AI Move", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Controls
        item {
            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRestart,
                    modifier = Modifier.weight(1f).height(50.dp).testTag("restart_match_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Restart", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.winner.isNotEmpty()) "Rematch" else "Restart")
                }
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Text("Change Mode")
                }
            }
        }
    }
}

@Composable
private fun OnlineArenaView(
    currentUserId: String,
    room: GameRoom,
    chatMessages: List<ChatMessage>,
    theme: SavedTheme,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    isChatMuted: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleChatMute: () -> Unit,
    onCellClick: (Int) -> Unit,
    onRequestRematch: () -> Unit,
    onCreateRematchRoom: () -> Unit,
    onAbandonRoom: () -> Unit,
    onBack: () -> Unit,
    onSendChat: (String, String) -> Unit,
    onReportPlayer: (String, String, String?) -> Unit,
    onBlockPlayer: (String, String) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val mode = GameMode.fromRaw(room.mode)
    val mySymbol = room.mySymbol(currentUserId)
    val isMyTurn = room.status == "playing" && room.turn == mySymbol
    val opponentUid = room.opponentUidFor(currentUserId)
    val opponentName = room.opponentNameFor(currentUserId)
    var chatExpanded by remember { mutableStateOf(true) }
    var chatInput by remember { mutableStateOf("") }
    var showShareDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }

    val xColor = parseHexColor(theme.config.xHex)
    val oColor = parseHexColor(theme.config.oHex)
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Room ${room.roomCode}", style = MaterialTheme.typography.titleLarge)
                    Text("${mode.label} • You are $mySymbol", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = { showShareDialog = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Share room code")
                    }
                    IconButton(
                        onClick = { onToggleMusic(!musicEnabled) },
                        modifier = Modifier.testTag("online_toggle_music_button")
                    ) {
                        Icon(
                            if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                            contentDescription = if (musicEnabled) "Mute music" else "Enable music"
                        )
                    }
                    IconButton(onClick = { onToggleSound(!soundEnabled) }) {
                        Icon(if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Toggle sound")
                    }
                }
            }
        }

        // Room status strip
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (room.status == "waiting") "Waiting for opponent..." else "vs $opponentName",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val desc = when (room.status) {
                            "waiting" -> "Share code ${room.roomCode} to invite a friend"
                            "playing" -> if (isMyTurn) "Your turn ($mySymbol)" else "Waiting for $opponentName..."
                            "finished" -> when (room.winner) {
                                "DRAW" -> "Match ended in a Draw"
                                mySymbol -> "Victory! You won!"
                                else -> "Defeat. Better luck next rematch!"
                            }
                            "abandoned" -> "Match ended (player disconnected or left)"
                            else -> room.status
                        }
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        copyToClipboard(context, "Room Code", room.roomCode)
                        onToast("Copied room code ${room.roomCode}")
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy room code")
                    }
                }
            }
        }

        // Board
        item {
            RoyaleGameBoard(
                mode = mode,
                board = room.board,
                macroBoard = room.macroBoard ?: GameEngine.emptyMacroBoard(),
                activeSubBoard = (room.activeSubBoard ?: -1L).toInt(),
                winningLine = room.winningLine.map { it.toInt() },
                winner = room.winner,
                themeConfig = theme.config,
                enabled = isMyTurn,
                onCellClick = onCellClick,
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth()
            )
        }

        // Match Action Buttons
        item {
            Row(modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (room.status == "finished") {
                    if (room.rematchBy.size >= 2) {
                        Button(onClick = onCreateRematchRoom, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Start Rematch Room")
                        }
                    } else {
                        Button(onClick = onRequestRematch, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text(if (currentUserId in room.rematchBy) "Rematch Sent" else "Request Rematch")
                        }
                    }
                } else if (room.status == "waiting" || room.status == "playing") {
                    OutlinedButton(onClick = onAbandonRoom, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Leave Match")
                    }
                }
                if (!opponentUid.isNullOrBlank()) {
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Default.Flag, contentDescription = "Report opponent", tint = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = { onBlockPlayer(opponentUid, opponentName) }) {
                        Icon(Icons.Default.Block, contentDescription = "Block opponent")
                    }
                }
            }
        }

        // Real-Time In-Game Chat Panel
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Chat, contentDescription = "Match chat", tint = MaterialTheme.colorScheme.primary)
                        Text("Live Match Chat", style = MaterialTheme.typography.titleMedium)
                    }
                    Row {
                        TextButton(onClick = onToggleChatMute) {
                            Text(if (isChatMuted) "Unmute" else "Mute")
                        }
                        IconButton(onClick = { chatExpanded = !chatExpanded }) {
                            Icon(Icons.Default.Close, contentDescription = if (chatExpanded) "Collapse chat" else "Expand chat")
                        }
                    }
                }

                AnimatedVisibility(visible = chatExpanded && !isChatMuted) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (chatMessages.isEmpty()) {
                            Text(
                                "Send a quick greeting! Only players in room ${room.roomCode} can read these messages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                chatMessages.takeLast(12).forEach { msg ->
                                    val mine = msg.senderUid == currentUserId
                                    val ts = msg.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "now"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                                Text(
                                                    "${if (mine) "You" else msg.senderName} • $ts • ${msg.deliveryStatus}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Quick messages
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(QUICK_EMOJIS) { emoji ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onSendChat(emoji, "emoji") }
                                ) {
                                    Text(emoji, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                                }
                            }
                            items(QUICK_MESSAGES) { q ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onSendChat(q, "quick") }
                                ) {
                                    Text(q, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = chatInput,
                                onValueChange = { chatInput = it.take(300) },
                                placeholder = { Text("Message opponent...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("chat_input")
                            )
                            IconButton(
                                onClick = {
                                    if (chatInput.isNotBlank()) {
                                        onSendChat(chatInput, "text")
                                        chatInput = ""
                                    }
                                },
                                modifier = Modifier.testTag("chat_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send chat message", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareDialog) {
        ShareDialog(
            title = "Join my DG Tic Tac Toe Royale Match",
            message = "Challenge me to ${mode.label} on DG Tic Tac Toe Royale!\nRoom Code: ${room.roomCode}",
            context = context,
            onCopied = { onToast("Invite copied!") },
            onDismiss = { showShareDialog = false }
        )
    }

    if (showReportDialog && !opponentUid.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report $opponentName") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it.take(300) },
                    label = { Text("Reason (e.g. spam, harassment)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onReportPlayer(opponentUid, reportReason.ifBlank { "Inappropriate behavior" }, room.id)
                    reportReason = ""
                    showReportDialog = false
                }) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScoreBlock(label: String, value: Int, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
    }
}

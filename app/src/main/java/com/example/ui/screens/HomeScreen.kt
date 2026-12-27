package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppNotification
import com.example.data.BuiltInThemes
import com.example.data.GameMode
import com.example.data.MatchRecord
import com.example.data.PlayType
import com.example.data.PlayerProfile
import com.example.data.SavedTheme
import com.example.data.UiState
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.ads.VipNativeAdCard
import com.example.ui.components.AvatarBadge
import com.example.ui.components.DrawableBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.PartnerAppCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemePreviewMiniBoard
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.data.AchievementsEvaluator
import com.example.notifications.RoyaleNotificationHelper
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.parseHexColor

@Composable
fun HomeScreen(
    profileState: UiState<PlayerProfile?>,
    matchesState: UiState<List<MatchRecord>>,
    leaderboardState: UiState<List<PlayerProfile>>,
    notificationsState: UiState<List<AppNotification>>,
    activeTheme: SavedTheme,
    localPhotoUri: String?,
    partnerBonusClaimed: Boolean,
    partnerInstalled: Boolean,
    onClaimPartnerBonus: () -> Unit,
    onWatchBonusAd: () -> Unit,
    onPlayQuick: (PlayType) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenProfile: () -> Unit,
    onApplyTheme: (SavedTheme) -> Unit,
    onJoinInviteRoom: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val leaders = (leaderboardState as? UiState.Success)?.data.orEmpty().take(3)
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = notifications.count { !it.readFlag }
    val achievements = remember(profile, matches) {
        AchievementsEvaluator.evaluate(profile, matches, savedThemesCount = 0, friendsCount = 0)
    }
    val unlockedCount = achievements.count { it.unlocked }
    var notifGranted by remember {
        mutableStateOf(RoyaleNotificationHelper.hasNotificationPermission(context))
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }
    var showNotifications by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand Header + Notifications
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.dg_vip_logo),
                        contentDescription = "DG Tic Tac Toe Royale logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, RoyalGold, RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = "Ð₲ DEVELOPERS • VIP",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoyalGold
                        )
                        Text(
                            text = "DG Tic Tac Toe Royale",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { showNotifications = true },
                    modifier = Modifier.testTag("notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge { Text(unreadCount.coerceAtMost(9).toString()) }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications"
                        )
                    }
                }
            }
        }

        // Player Summary Card
        item {
            GlassCard(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarBadge(
                        name = profile?.username ?: "Player",
                        photoModel = localPhotoUri ?: profile?.photoUrl,
                        size = 52.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = profile?.username ?: "Loading...",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill(text = "LVL ${profile?.level ?: 1}", color = RoyalGold)
                        }
                        Text(
                            text = "ID: ${profile?.playerCode ?: "------"} • ${profile?.points ?: 0} pts • ${profile?.winRatePercent ?: 0}% win rate",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Smart Alerts Permission Banner (Android 13+ only when not yet granted)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Rank & Invite Alerts", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                            Text(
                                "Get friend invites, rank-drop warnings & fresh daily AI art (max 5/day).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("home_enable_notifications_button")
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }
        }

        // Quick Achievements Progress Preview
        item {
            GlassCard(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = "Achievements", tint = RoyalGold, modifier = Modifier.size(28.dp))
                        Column {
                            Text("Achievements & Privacy", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$unlockedCount / ${achievements.size} badges • Tap for Profile, Privacy & Delete Account",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(text = "Open", color = RoyalGold)
                }
            }
        }

        // Hero Banner + Play Now CTA
        item {
            DrawableBanner(
                resId = R.drawable.img_hero_arena,
                contentDescription = "Play DG Tic Tac Toe Royale arena",
                overlayAlpha = 0.6f,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(text = "THEME: ${activeTheme.name.uppercase()}", color = parseHexColor(activeTheme.config.primaryHex))
                    Text(
                        text = "PLAY YOUR STYLE.\nCREATE YOUR WORLD.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onPlayQuick(PlayType.COMPUTER) },
                            modifier = Modifier.testTag("home_play_now_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Play Now", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play Now")
                        }
                        OutlinedButton(
                            onClick = onOpenStudio,
                            modifier = Modifier.testTag("home_open_studio_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "AI Studio", tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Studio", color = Color.White)
                        }
                    }
                }
            }
        }

        // Quick Play Grid
        item {
            SectionHeader(title = "Jump Into a Match", subtitle = "Choose your battle mode")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = "Play Computer",
                        subtitle = "5 AI difficulties",
                        icon = Icons.Default.SmartToy,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onPlayQuick(PlayType.COMPUTER) },
                        modifier = Modifier.weight(1f).testTag("quick_computer")
                    )
                    QuickActionTile(
                        title = "Online Match",
                        subtitle = "Live players & chat",
                        icon = Icons.Default.Public,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = { onPlayQuick(PlayType.ONLINE) },
                        modifier = Modifier.weight(1f).testTag("quick_online")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = "Play Friends",
                        subtitle = "Private room invites",
                        icon = Icons.Default.Groups,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenFriends,
                        modifier = Modifier.weight(1f).testTag("quick_friends")
                    )
                    QuickActionTile(
                        title = "AI Theme Studio",
                        subtitle = "Powered by Gemini",
                        icon = Icons.Default.AutoAwesome,
                        accent = EmeraldWin,
                        onClick = onOpenStudio,
                        modifier = Modifier.weight(1f).testTag("quick_studio")
                    )
                }
            }
        }

        // VIP Partner App Cross-Promo (sankes.games.dg -> +50 Rewards on install)
        item {
            PartnerAppCard(
                bonusClaimed = partnerBonusClaimed,
                isInstalled = partnerInstalled,
                onClaimCheck = onClaimPartnerBonus
            )
        }

        // Native Advanced Ad neatly integrated between sections
        item {
            VipNativeAdCard()
        }

        // Featured Themes Carousel
        item {
            SectionHeader(
                title = "Featured Themes",
                subtitle = "Tap any theme to equip instantly",
                trailing = {
                    TextButton(onClick = onOpenStudio) { Text("All 15+") }
                }
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(BuiltInThemes.all.take(8), key = { it.id }) { theme ->
                    val isSelected = theme.id == activeTheme.id
                    Box(
                        modifier = Modifier
                            .width(142.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { onApplyTheme(theme) }
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemePreviewMiniBoard(
                                config = theme.config,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = theme.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isSelected) "Equipped" else "Tap to apply",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Bonus Reward Ad Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Earn Extra VIP Rewards", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                        Text("Watch a quick video to claim +15 bonus pts for the leaderboard!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onWatchBonusAd, modifier = Modifier.testTag("home_bonus_ad_button")) {
                        Text("+15 PTS")
                    }
                }
            }
        }

        // Leaderboard Preview
        item {
            SectionHeader(
                title = "Rewards Leaderboard",
                subtitle = "Highest rewards rank #1 live",
                trailing = {
                    TextButton(onClick = onOpenLeaderboard) { Text("View All") }
                }
            )
            Spacer(Modifier.height(8.dp))
            if (leaders.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.EmojiEvents,
                    title = "No ranked players yet",
                    subtitle = "Play matches to climb to the top of DG Tic Tac Toe Royale!",
                    actionLabel = "Start a Match",
                    onAction = { onPlayQuick(PlayType.COMPUTER) }
                )
            } else {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        leaders.forEachIndexed { idx, player ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (idx == 0) RoyalGold else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(28.dp)
                                )
                                AvatarBadge(name = player.username, photoModel = player.photoUrl, size = 34.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(player.username, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${player.wins} wins • Lvl ${player.level}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(text = "${player.points} pts", color = RoyalGold)
                            }
                        }
                    }
                }
            }
        }

        // Recent Matches
        item {
            SectionHeader(title = "Recent Matches", subtitle = "Your latest arena results")
            Spacer(Modifier.height(8.dp))
            if (matches.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.PlayArrow,
                    title = "Your match log is empty",
                    subtitle = "Finish your first game vs AI, Local 2P, or Online to start tracking history."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    matches.take(5).forEach { match ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("vs ${match.opponentName}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${GameMode.fromRaw(match.mode).label} • ${match.playType} • ${match.movesCount} moves",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val color = when (match.result) {
                                    "WIN" -> EmeraldWin
                                    "LOSS" -> MaterialTheme.colorScheme.error
                                    else -> RoyalGold
                                }
                                val ptsPrefix = if (match.pointsDelta >= 0) "+" else ""
                                StatusPill(text = "${match.result} $ptsPrefix${match.pointsDelta}", color = color)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("Notifications") },
            text = {
                if (notifications.isEmpty()) {
                    Text("You're all caught up! Friend requests, match invites, and rematch alerts appear here.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        notifications.take(10).forEach { n ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    onMarkNotificationRead(n.id)
                                    if (!n.roomCode.isNullOrBlank()) {
                                        onJoinInviteRoom(n.roomCode)
                                        showNotifications = false
                                    }
                                }
                            ) {
                                Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = if (!n.readFlag) FontWeight.Bold else FontWeight.Normal)
                                Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!n.roomCode.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    StatusPill(text = "Tap to join: ${n.roomCode}", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent)))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

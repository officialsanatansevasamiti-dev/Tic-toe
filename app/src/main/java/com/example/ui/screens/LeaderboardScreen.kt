package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Friendship
import com.example.data.PlayerProfile
import com.example.data.UiState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ads.VipNativeAdCard
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.RoyalGold

private enum class RankFilter(val label: String) {
    GLOBAL("Global"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    FRIENDS("Friends")
}

@Composable
fun LeaderboardScreen(
    currentUserId: String,
    leaderboardState: UiState<List<PlayerProfile>>,
    friendsState: UiState<List<Friendship>>,
    onWatchBonusAd: () -> Unit
) {
    var filter by remember { mutableStateOf(RankFilter.GLOBAL) }
    val allPlayers = (leaderboardState as? UiState.Success)?.data.orEmpty()
    val friendUids = (friendsState as? UiState.Success)?.data.orEmpty()
        .map { it.friendUidFor(currentUserId) }.toSet() + currentUserId

    val nowMs = System.currentTimeMillis()
    val filtered = remember(allPlayers, filter, friendUids) {
        when (filter) {
            RankFilter.GLOBAL -> allPlayers
            RankFilter.WEEKLY -> allPlayers.filter { p ->
                val ts = p.lastActiveAt?.toDate()?.time ?: nowMs
                nowMs - ts <= 7L * 24 * 60 * 60 * 1000
            }
            RankFilter.MONTHLY -> allPlayers.filter { p ->
                val ts = p.lastActiveAt?.toDate()?.time ?: nowMs
                nowMs - ts <= 30L * 24 * 60 * 60 * 1000
            }
            RankFilter.FRIENDS -> allPlayers.filter { it.ownerId in friendUids }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.6f)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.dg_vip_logo),
                            contentDescription = "VIP Royale leaderboard logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(74.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(2.dp, RoyalGold, RoundedCornerShape(18.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(text = "HIGHEST REWARDS = #1", color = RoyalGold)
                            Spacer(Modifier.height(4.dp))
                            Text("VIP Rewards Rankings", style = MaterialTheme.typography.headlineSmall, color = RoyalGold)
                            Text(
                                "Win matches & double rewards (2× Ad) to take the crown!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onWatchBonusAd,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = Color(0xFF1A1100)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Watch Ad • +15 Bonus Rewards", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RankFilter.entries) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) }
                    )
                }
            }
        }

        // Native Advanced Ad nicely integrated inside leaderboard
        item {
            VipNativeAdCard()
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.EmojiEvents,
                    title = "No players in this ranking yet",
                    subtitle = "Play matches to earn VIP Rewards and claim #1!"
                )
            }
        } else {
            if (filtered.size >= 3) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PodiumTile(rank = 2, player = filtered[1], accent = Color(0xFFC0C9DB), modifier = Modifier.weight(1f))
                        PodiumTile(rank = 1, player = filtered[0], accent = RoyalGold, isChampion = true, modifier = Modifier.weight(1.15f))
                        PodiumTile(rank = 3, player = filtered[2], accent = Color(0xFFD99252), modifier = Modifier.weight(1f))
                    }
                }
            }
            itemsIndexed(filtered, key = { _, p -> p.ownerId }) { index, player ->
                val isMe = player.ownerId == currentUserId
                val rankColor = when (index) {
                    0 -> RoyalGold
                    1 -> MaterialTheme.colorScheme.primary
                    2 -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "#${index + 1}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = rankColor,
                            modifier = Modifier.width(38.dp)
                        )
                        AvatarBadge(name = player.username, photoModel = player.photoUrl, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    player.username + if (isMe) " (You)" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusPill(text = "LVL ${player.level}", color = EmeraldWin)
                            }
                            Text(
                                "${player.wins}W • ${player.losses}L • ${player.draws}D • Streak ${player.winStreak}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${player.points}", style = MaterialTheme.typography.titleLarge, color = RoyalGold, fontWeight = FontWeight.Bold)
                            Text("REWARDS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumTile(
    rank: Int,
    player: PlayerProfile,
    accent: Color,
    isChampion: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.24f), Color(0xFF14111D))))
            .border(if (isChampion) 2.dp else 1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(vertical = if (isChampion) 16.dp else 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (isChampion) "👑 #1" else "#$rank",
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            fontWeight = FontWeight.ExtraBold
        )
        AvatarBadge(name = player.username, photoModel = player.photoUrl, size = if (isChampion) 52.dp else 42.dp)
        Text(
            text = player.username,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${player.points} pts",
            style = MaterialTheme.typography.titleMedium,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

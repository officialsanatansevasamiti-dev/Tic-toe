package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ads.VipNativeAdCard
import com.example.data.BlockedUser
import com.example.data.FriendRequest
import com.example.data.Friendship
import com.example.data.GameMode
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.StatusPill
import com.example.ui.components.shareText
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.RoyalGold

@Composable
fun FriendsScreen(
    currentUserId: String,
    friendsState: UiState<List<Friendship>>,
    requestsState: UiState<List<FriendRequest>>,
    blockedState: UiState<List<BlockedUser>>,
    searchResults: List<PlayerProfile>,
    isSearching: Boolean,
    leaderboardProfiles: List<PlayerProfile>,
    activeMode: GameMode,
    onSearch: (String) -> Unit,
    onSendRequest: (PlayerProfile) -> Unit,
    onRespondRequest: (FriendRequest, Boolean) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onInviteFriend: (String, String, GameMode) -> Unit,
    onBlockPlayer: (String, String) -> Unit,
    onUnblockPlayer: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onSearch("")
    }

    val friends = (friendsState as? UiState.Success)?.data.orEmpty()
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
    val incoming = requests.filter { it.toUid == currentUserId && it.status == "pending" }
    val outgoing = requests.filter { it.fromUid == currentUserId && it.status == "pending" }
    val blocked = (blockedState as? UiState.Success)?.data.orEmpty()
    val friendUids = friends.map { it.friendUidFor(currentUserId) }.toSet()
    val blockedUids = blocked.map { it.blockedUid }.toSet()
    val statusByUid = leaderboardProfiles.associateBy { it.ownerId }

    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(title = "Friends & Social", subtitle = "Challenge real players & send live match invites")
        }

        // External Friend Invite Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Invite a Real Friend", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                        Text(
                            "Share DG Tic Tac Toe Royale on WhatsApp or any app to play live without timed ads!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            shareText(
                                context,
                                "Play DG Tic Tac Toe Royale with me!",
                                "Challenge me live in DG Tic Tac Toe Royale (Classic 3x3, 4x4 & Ultimate 9x9)!\nDownload: https://play.google.com/store/apps/details?id=games.tictactoe.dg"
                            )
                        },
                        modifier = Modifier.testTag("invite_external_friend_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share invite", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Invite")
                    }
                }
            }
        }

        // Search box
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search username or Player ID") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    modifier = Modifier.weight(1f).testTag("friend_search_input")
                )
                Button(
                    onClick = { onSearch(query) },
                    modifier = Modifier.height(54.dp).testTag("friend_search_button")
                ) {
                    if (isSearching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Find")
                }
            }
        }

        // Incoming Friend Requests
        if (incoming.isNotEmpty()) {
            item {
                SectionHeader(title = "Incoming Requests (${incoming.size})")
            }
            items(incoming, key = { it.id }) { req ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AvatarBadge(name = req.fromUsername, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.fromUsername, style = MaterialTheme.typography.titleMedium)
                            Text("Wants to be friends", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRespondRequest(req, true) }) {
                            Icon(Icons.Default.Check, contentDescription = "Accept request", tint = EmeraldWin)
                        }
                        IconButton(onClick = { onRespondRequest(req, false) }) {
                            Icon(Icons.Default.Close, contentDescription = "Decline request", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Accepted Friends
        item {
            SectionHeader(title = "Your Friends (${friends.size})")
        }
        if (friends.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Groups,
                    title = "No friends added yet",
                    subtitle = "Search for players below and send a friend request to challenge them anytime!"
                )
            }
        } else {
            items(friends, key = { it.id }) { f ->
                val fUid = f.friendUidFor(currentUserId)
                val fName = f.friendNameFor(currentUserId)
                val profile = statusByUid[fUid]
                val statusText = profile?.statusState?.uppercase() ?: "OFFLINE"
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AvatarBadge(name = fName, photoModel = profile?.photoUrl, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = statusText,
                                    color = when (statusText) {
                                        "PLAYING" -> RoyalGold
                                        "ONLINE" -> EmeraldWin
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                profile?.let { Text("${it.points} pts", style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                        Button(
                            onClick = { onInviteFriend(fUid, fName, activeMode) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.SportsEsports, contentDescription = "Invite", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                        IconButton(onClick = { onRemoveFriend(f.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove friend", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Native Ad Card between Friends and Discover
        item {
            VipNativeAdCard()
        }

        // Player Discovery Results
        item {
            SectionHeader(title = "Discover Players", subtitle = "Public DG Tic Tac Toe Royale profiles")
        }
        val discover = searchResults.filter { it.ownerId !in friendUids && it.ownerId !in blockedUids }
        if (discover.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No additional public players found right now. Ask friends to sign in so they appear here!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(discover, key = { it.ownerId }) { p ->
                val alreadySent = outgoing.any { it.toUid == p.ownerId }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AvatarBadge(name = p.username, photoModel = p.photoUrl, size = 42.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.username, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("ID: ${p.playerCode} • ${p.wins}W • ${p.points} pts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (alreadySent) {
                            StatusPill(text = "Pending", color = MaterialTheme.colorScheme.secondary)
                        } else {
                            OutlinedButton(
                                onClick = { onSendRequest(p) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = "Add friend", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                        IconButton(onClick = { onBlockPlayer(p.ownerId, p.username) }) {
                            Icon(Icons.Default.Block, contentDescription = "Block user", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Blocked Users
        if (blocked.isNotEmpty()) {
            item { SectionHeader(title = "Blocked Users (${blocked.size})") }
            items(blocked, key = { it.blockedUid }) { b ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(b.blockedUsername, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { onUnblockPlayer(b.blockedUid) }, modifier = Modifier.height(48.dp)) {
                            Text("Unblock")
                        }
                    }
                }
            }
        }
    }
}

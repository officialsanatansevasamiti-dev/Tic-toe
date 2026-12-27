package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AchievementsEvaluator
import com.example.data.GameMode
import com.example.data.MatchRecord
import com.example.data.PlayerProfile
import com.example.data.SavedTheme
import com.example.data.UiState
import com.example.data.UserPrivateSettings
import com.example.notifications.AiAlertKind
import com.example.notifications.RoyaleNotificationHelper
import com.example.ui.components.AvatarBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.LegalDocDialog
import com.example.ui.components.LegalDocuments
import com.example.ui.components.PartnerAppCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.RoyalGold
import com.example.viewmodel.AiAlertPreviewState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    profileState: UiState<PlayerProfile?>,
    settingsState: UiState<UserPrivateSettings?>,
    matchesState: UiState<List<MatchRecord>>,
    savedThemesCount: Int,
    friendsCount: Int,
    activeTheme: SavedTheme,
    darkMode: Boolean,
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    hapticsEnabled: Boolean,
    smartAlertsEnabled: Boolean,
    aiAlertPreviewState: AiAlertPreviewState,
    localPhotoUri: String?,
    partnerBonusClaimed: Boolean,
    partnerInstalled: Boolean,
    onClaimPartnerBonus: () -> Unit,
    usernameCheckMessage: String?,
    deleteStatus: String?,
    isDeletingAccount: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleMuteChatDefault: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleSmartAlerts: (Boolean) -> Unit,
    onPreviewAiAlert: (AiAlertKind) -> Unit,
    onClearAiAlertPreview: () -> Unit,
    onPickLocalPhoto: (String?) -> Unit,
    onCheckUsername: (String) -> Unit,
    onClearUsernameCheck: () -> Unit,
    onSaveProfile: (String, Boolean) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val settings = (settingsState as? UiState.Success)?.data
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val achievements = remember(profile, matches, savedThemesCount, friendsCount) {
        AchievementsEvaluator.evaluate(profile, matches, savedThemesCount, friendsCount)
    }
    val unlockedCount = achievements.count { it.unlocked }
    var notifPermissionGranted by remember {
        mutableStateOf(RoyaleNotificationHelper.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
        if (granted) {
            onToggleSmartAlerts(true)
            onToast("Notifications enabled! Up to 5 smart AI alerts/day.")
        } else {
            onToast("Notification permission denied. Enable it in Android Settings anytime.")
        }
    }
    var showEditDialog by remember { mutableStateOf(false) }
    var editUsername by remember { mutableStateOf(profile?.username ?: "") }
    var editPublic by remember { mutableStateOf(profile?.profileVisibility != "private") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteReason by remember { mutableStateOf("") }
    var activeLegal by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var sharePayload by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onPickLocalPhoto(it.toString()) }
    }

    val createdDate = remember(profile?.createdAt) {
        profile?.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(it)
        } ?: "Today"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        AvatarBadge(
                            name = profile?.username ?: "Player",
                            photoModel = localPhotoUri ?: profile?.photoUrl,
                            size = 66.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile?.username ?: "Player", style = MaterialTheme.typography.headlineMedium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("ID: ${profile?.playerCode ?: "------"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                IconButton(
                                    onClick = {
                                        profile?.playerCode?.let {
                                            copyToClipboard(context, "Player ID", it)
                                            onToast("Copied Player ID $it")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Player ID", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text("Joined $createdDate • Favorite: ${activeTheme.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        ProfileStat("Matches", "${profile?.totalMatches ?: 0}")
                        ProfileStat("Wins", "${profile?.wins ?: 0}", EmeraldWin)
                        ProfileStat("Losses", "${profile?.losses ?: 0}")
                        ProfileStat("Win %", "${profile?.winRatePercent ?: 0}%", RoyalGold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                editUsername = profile?.username ?: ""
                                editPublic = profile?.profileVisibility != "private"
                                onClearUsernameCheck()
                                showEditDialog = true
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit profile", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Profile")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = "Change photo", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photo")
                        }
                    }
                    Text(
                        "Picked photos stay on this device. Cross-device avatar uploads require Firebase Storage.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Top Quick Access: Privacy Policy & Delete Account (always visible without scrolling!)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        activeLegal = Triple("Privacy Policy", LegalDocuments.privacyPolicy, LegalDocuments.PRIVACY_URL)
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("top_privacy_policy_button")
                ) {
                    Icon(Icons.Default.PrivacyTip, contentDescription = "Privacy Policy", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Privacy Policy", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("top_delete_account_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete Account", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Account", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Achievements Showcase (Real Firestore Data)
        item {
            SectionHeader(
                title = "Achievements",
                subtitle = "$unlockedCount / ${achievements.size} badges unlocked"
            )
            Spacer(Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = RoyalGold.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    achievements.forEach { badge ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = badge.title,
                                tint = if (badge.unlocked) RoyalGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        badge.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (badge.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        if (badge.unlocked) "UNLOCKED" else badge.progressLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (badge.unlocked) EmeraldWin else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    badge.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LinearProgressIndicator(
                                    progress = { badge.progressFraction },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                                    color = if (badge.unlocked) RoyalGold else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full Recent Play History
        if (matches.isNotEmpty()) {
            item {
                SectionHeader(title = "Recent Play History", subtitle = "Latest ${matches.take(10).size} completed matches")
                Spacer(Modifier.height(8.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        matches.take(10).forEach { match ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("vs ${match.opponentName}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${GameMode.fromRaw(match.mode).label} • ${match.playType} • ${match.movesCount} moves",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val resColor = when (match.result) {
                                    "WIN" -> EmeraldWin
                                    "LOSS" -> MaterialTheme.colorScheme.error
                                    else -> RoyalGold
                                }
                                val ptsPrefix = if (match.pointsDelta >= 0) "+" else ""
                                StatusPill(text = "${match.result} $ptsPrefix${match.pointsDelta}", color = resColor)
                            }
                        }
                    }
                }
            }
        }

        // Smart AI Alerts & Daily Non-Repeating Artwork Card
        item {
            val sentToday = RoyaleNotificationHelper.getTodaySentCount(context)
            SectionHeader(
                title = "Smart AI Alerts",
                subtitle = "$sentToday / ${RoyaleNotificationHelper.DAILY_CAP} sent today • Quiet hours 10 PM–8 AM"
            )
            Spacer(Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsToggleRow(
                        title = "Daily AI Play & Rank Alerts",
                        subtitle = "Unique Gemini messages + fresh artwork, rank drops & live friend invites",
                        checked = smartAlertsEnabled && notifPermissionGranted,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !RoyaleNotificationHelper.hasNotificationPermission(context)) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleSmartAlerts(enable)
                            }
                        },
                        leadingIcon = {
                            Icon(Icons.Default.NotificationsActive, contentDescription = "Smart alerts", tint = RoyalGold)
                        },
                        modifier = Modifier.testTag("smart_alerts_switch")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onPreviewAiAlert(AiAlertKind.DAILY_REMINDER) },
                            enabled = aiAlertPreviewState !is AiAlertPreviewState.Generating,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("preview_ai_alert_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Preview AI alert", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test AI Alert", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPreviewAiAlert(AiAlertKind.RANK_DROP) },
                            enabled = aiAlertPreviewState !is AiAlertPreviewState.Generating,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("preview_rank_alert_button")
                        ) {
                            Text("Test Rank Alert", maxLines = 1)
                        }
                    }

                    when (aiAlertPreviewState) {
                        is AiAlertPreviewState.Idle -> Unit
                        is AiAlertPreviewState.Generating -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    "Creating unique message & 16:9 artwork via Gemini AI (up to 60s)...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is AiAlertPreviewState.Error -> {
                            Text(
                                "Error: ${aiAlertPreviewState.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is AiAlertPreviewState.Ready -> {
                            val bundle = aiAlertPreviewState.bundle
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = if (aiAlertPreviewState.postedToTray) "POSTED TO NOTIFICATION TRAY" else "PREVIEW READY",
                                    color = EmeraldWin
                                )
                                Text(bundle.content.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(bundle.content.body, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Art style: ${bundle.content.styleTag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalGold
                                )
                                if (bundle.bitmap != null) {
                                    Image(
                                        bitmap = bundle.bitmap.asImageBitmap(),
                                        contentDescription = "AI generated notification banner",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, RoyalGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                    )
                                } else if (!bundle.imageError.isNullOrBlank()) {
                                    Text(
                                        "Image note: ${bundle.imageError}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                TextButton(onClick = onClearAiAlertPreview) {
                                    Text("Clear Preview")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Account Settings
        item {
            SectionHeader(title = "Account Settings", subtitle = "Independent app mode & game preferences")
            Spacer(Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsToggleRow(
                        title = if (darkMode) "Dark Mode" else "Light Mode",
                        subtitle = "App appearance (independent of in-game theme)",
                        checked = darkMode,
                        onCheckedChange = onToggleDarkMode,
                        leadingIcon = {
                            Icon(if (darkMode) Icons.Default.DarkMode else Icons.Default.LightMode, contentDescription = "Appearance mode")
                        },
                        modifier = Modifier.testTag("appearance_mode_switch")
                    )
                    HorizontalDivider()
                    SettingsToggleRow(
                        title = "Sound Effects",
                        subtitle = "Theme-matched synth chimes",
                        checked = soundEnabled,
                        onCheckedChange = onToggleSound
                    )
                    HorizontalDivider()
                    SettingsToggleRow(
                        title = "Royal Background Music",
                        subtitle = "Ambient looping royal soundtrack",
                        checked = musicEnabled,
                        onCheckedChange = onToggleMusic,
                        leadingIcon = {
                            Icon(
                                if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                                contentDescription = "Background music"
                            )
                        },
                        modifier = Modifier.testTag("royal_music_switch")
                    )
                    HorizontalDivider()
                    SettingsToggleRow(
                        title = "Haptic Feedback",
                        subtitle = "Tactile response on moves",
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics
                    )
                    HorizontalDivider()
                    SettingsToggleRow(
                        title = "Mute Match Chat by Default",
                        subtitle = "Hide incoming messages until unmuted",
                        checked = settings?.muteChatByDefault ?: false,
                        onCheckedChange = onToggleMuteChatDefault
                    )
                    HorizontalDivider()
                    SettingsToggleRow(
                        title = "Notifications",
                        subtitle = "Friend requests & game invites",
                        checked = settings?.notificationsEnabled ?: true,
                        onCheckedChange = onToggleNotifications
                    )
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenThemeStudio)
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Manage Themes", style = MaterialTheme.typography.titleMedium)
                            Text("Current: ${activeTheme.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(text = "Open Studio", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Partner App Cross-Promotion Card (+50 VIP Rewards)
        item {
            PartnerAppCard(
                bonusClaimed = partnerBonusClaimed,
                isInstalled = partnerInstalled,
                onClaimCheck = onClaimPartnerBonus
            )
        }

        // Share Center
        item {
            SectionHeader(title = "Share Center", subtitle = "Share your profile, theme, or the app")
            Spacer(Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            sharePayload = "My DG Tic Tac Toe Royale Profile" to
                                "Add me on DG Tic Tac Toe Royale!\nUsername: ${profile?.username ?: "Player"}\nPlayer ID: ${profile?.playerCode ?: "------"}\nPoints: ${profile?.points ?: 0} • Wins: ${profile?.wins ?: 0}"
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share profile", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Profile")
                    }
                    OutlinedButton(
                        onClick = {
                            sharePayload = "Play DG Tic Tac Toe Royale" to
                                "Check out DG Tic Tac Toe Royale by Ð₲ Developers! Play Classic 3×3, 4×4, Ultimate 9×9 & create themes with Gemini AI."
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share app", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share App")
                    }
                }
            }
        }

        // Legal Pages
        item {
            SectionHeader(title = "Legal & Support", subtitle = "GitHub Pages site ready in /docs-legal/")
            Spacer(Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    LegalRow("Privacy Policy") {
                        activeLegal = Triple("Privacy Policy", LegalDocuments.privacyPolicy, LegalDocuments.PRIVACY_URL)
                    }
                    HorizontalDivider()
                    LegalRow("Terms & Conditions") {
                        activeLegal = Triple("Terms & Conditions", LegalDocuments.terms, LegalDocuments.TERMS_URL)
                    }
                    HorizontalDivider()
                    LegalRow("Community Guidelines") {
                        activeLegal = Triple("Community Guidelines", LegalDocuments.communityGuidelines, LegalDocuments.GUIDELINES_URL)
                    }
                    HorizontalDivider()
                    LegalRow("Account Deletion Information") {
                        activeLegal = Triple("Account Deletion Information", LegalDocuments.deleteAccountInfo, LegalDocuments.DELETE_ACCOUNT_URL)
                    }
                    HorizontalDivider()
                    LegalRow("Contact Us") {
                        activeLegal = Triple("Contact Us", LegalDocuments.contactUs, LegalDocuments.CONTACT_URL)
                    }
                }
            }
        }

        // Logout & Delete Account
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("delete_account_button")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = "Delete account", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete Account Permanently")
                    }
                    if (!deleteStatus.isNullOrBlank()) {
                        Text(deleteStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Gaming Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editUsername,
                        onValueChange = {
                            editUsername = it.take(28)
                            onClearUsernameCheck()
                        },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { onCheckUsername(editUsername) }) {
                        Text("Check Availability")
                    }
                    if (!usernameCheckMessage.isNullOrBlank()) {
                        Text(usernameCheckMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Public Profile", style = MaterialTheme.typography.titleMedium)
                            Text("Visible on leaderboard & friend search", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = editPublic, onCheckedChange = { editPublic = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveProfile(editUsername, editPublic)
                    showEditDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteDialog = false },
            title = { Text("Delete Account Permanently?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This will permanently delete your profile, private settings, match history, saved and shared themes, friend connections, notifications, and Firebase Auth account. You will be asked to re-authenticate with Google.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = deleteReason,
                        onValueChange = { deleteReason = it.take(300) },
                        label = { Text("Optional reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteAccount(deleteReason)
                        showDeleteDialog = false
                    }
                ) {
                    if (isDeletingAccount) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Confirm & Re-Auth")
                }
            },
            dismissButton = {
                TextButton(enabled = !isDeletingAccount, onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    activeLegal?.let { (title, body, url) ->
        LegalDocDialog(
            title = title,
            body = body,
            liveUrl = url,
            context = context,
            onDismiss = { activeLegal = null }
        )
    }

    sharePayload?.let { (title, msg) ->
        ShareDialog(
            title = title,
            message = msg,
            context = context,
            onCopied = { onToast("Copied to clipboard!") },
            onDismiss = { sharePayload = null }
        )
    }
}

@Composable
private fun ProfileStat(label: String, value: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leadingIcon?.invoke()
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LegalRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Default.Description, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    }
}

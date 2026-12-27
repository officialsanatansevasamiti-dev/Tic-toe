package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val baseMod = modifier
        .clip(shape)
        .border(1.dp, borderColor, shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    Card(
        modifier = baseMod,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun DrawableBanner(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    overlayAlpha: Float = 0.55f,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
    ) {
        AsyncImage(
            model = resId,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = overlayAlpha * 0.65f),
                            Color.Black.copy(alpha = overlayAlpha)
                        )
                    )
                )
        )
        content()
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AvatarBadge(
    name: String,
    photoModel: Any? = null,
    size: Dp = 44.dp,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f))))
            .border(1.5.dp, accent.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (photoModel != null && photoModel.toString().isNotBlank()) {
            AsyncImage(
                model = photoModel,
                contentDescription = "$name avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

fun shareText(context: Context, title: String, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, title))
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cb.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun ShareDialog(
    title: String,
    message: String,
    context: Context,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(message, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, title, message)
                            onCopied()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    Button(
                        onClick = { shareText(context, title, message) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun LegalDocDialog(
    title: String,
    body: String,
    liveUrl: String? = null,
    context: Context? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close dialog")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        },
        dismissButton = if (!liveUrl.isNullOrBlank() && context != null) {
            {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(liveUrl)))
                    }
                }) {
                    Text("Open Web Link")
                }
            }
        } else null,
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("I Understand")
            }
        }
    )
}

object LegalDocuments {
    const val GITHUB_PAGES_BASE = "https://YOUR-GITHUB-USERNAME.github.io/dg-tic-tac-toe-legal"
    const val PRIVACY_URL = "$GITHUB_PAGES_BASE/privacy-policy/"
    const val TERMS_URL = "$GITHUB_PAGES_BASE/terms/"
    const val GUIDELINES_URL = "$GITHUB_PAGES_BASE/community-guidelines/"
    const val DELETE_ACCOUNT_URL = "$GITHUB_PAGES_BASE/delete-account/"
    const val CONTACT_URL = "$GITHUB_PAGES_BASE/contact/"

    val privacyPolicy = """
        DG Tic Tac Toe Royale — Privacy Policy
        Developed by Ð₲ Developers • Package: games.tictactoe.dg

        Last Updated: December 27, 2026

        1. Information We Collect
        • Google Sign-In Account Data: User ID, display name, profile photo URL (if provided), and email address (isolated privately to your account document).
        • Gaming Profile, Achievements & History: Username, Player ID code, total matches, wins, losses, draws, win streak, VIP Rewards, rank, achievements, online status, and match history.
        • Multiplayer & Chat Data: Room state, moves, live match chat (restricted to participants), friend invites, blocked players, and moderation reports.
        • AI Features (Firebase AI Logic): Theme Studio prompts and non-repeating smart notification message/image prompts are processed via Google Gemini & Imagen models protected by Firebase App Check.
        • Advertising (Google AdMob): Banner, Native, Interstitial (3-minute natural-break cap, never in friend/private matches), and Rewarded video ads use the Google Mobile Ads SDK subject to Google's privacy policy.
        • Notifications (Optional): With Android 13+ permission, polite daily AI alerts (max 5/day, quiet 10 PM–8 AM), live friend invites, and leaderboard rank-drop alerts may be delivered locally.
        • Partner App Check: Android package visibility checks only whether partner app sankes.games.dg is installed to unlock a one-time +50 VIP Rewards bonus.

        2. Service Providers & Security
        We do NOT sell your personal data. Data is secured by zero-trust Cloud Firestore rules, PII isolation, App Check attestation, and Google Sign-In re-authentication before deletion.

        3. Account Deletion
        Open Profile → tap the Delete Account shortcut (or scroll to Danger Zone → Delete Account Permanently) to wipe your account and Firestore records.

        Web URL (update username after GitHub Pages deploy): $PRIVACY_URL
    """.trimIndent()

    val terms = """
        DG Tic Tac Toe Royale — Terms & Conditions
        Developed by Ð₲ Developers • Package: games.tictactoe.dg

        1. Acceptance of Terms
        By using DG Tic Tac Toe Royale, you agree to these Terms & Conditions and our Community Guidelines.

        2. Online-Only Play & Fair Play
        DG Tic Tac Toe Royale requires an active internet connection for real-time leaderboards, multiplayer, AI features, and cloud backups. Cheating or tampering is strictly prohibited.

        3. AI Features & Ads
        AI Theme Studio and AI notification artwork depend on Firebase AI Logic availability and quotas. Non-intrusive labeled ads help support the free experience; private/friend rooms never trigger timed interstitials.

        4. Real-Time Chat & Conduct
        Chat is restricted to match participants. Abusive language, harassment, or spam may be reported and blocked.

        5. Account Termination
        You may permanently delete your account at any time from the Profile tab.

        Web URL: $TERMS_URL
    """.trimIndent()

    val communityGuidelines = """
        Community Guidelines — DG Tic Tac Toe Royale

        • Play Respectfully: Congratulate opponents and avoid spamming chat or rematch requests.
        • Safe Usernames & Themes: Keep usernames and shared theme names family-friendly.
        • Zero Harassment: Report or block players who send abusive or inappropriate messages.
        • Protect Privacy: Never share phone numbers, passwords, or private addresses in match chat.

        Web URL: $GUIDELINES_URL
    """.trimIndent()

    val deleteAccountInfo = """
        Account Deletion Information — games.tictactoe.dg

        How to permanently delete your account in-app:
        1. Open the Profile tab.
        2. Tap the red "Delete Account" quick button at the top (or scroll to the bottom and tap "Delete Account Permanently").
        3. Optionally add a reason and confirm.
        4. Complete Google Sign-In re-authentication to verify ownership.

        What is deleted:
        • Private account settings & email record (/users/{uid})
        • Public gaming profile, stats & leaderboard entry (/profiles/{uid})
        • Match history, saved themes, and published community themes
        • Friend requests, friendships, blocked list, and notifications
        • Firebase Authentication account record

        Web URL: $DELETE_ACCOUNT_URL
    """.trimIndent()

    val contactUs = """
        Contact Ð₲ Developers

        App: DG Tic Tac Toe Royale (games.tictactoe.dg)
        Tagline: PLAY YOUR STYLE. CREATE YOUR WORLD.

        • Report conduct/chat issues directly inside any online match room using the Flag button.
        • For privacy or deletion assistance, deploy the /docs-legal/ folder to GitHub Pages and update your public support email in contact/index.html.

        Web URL: $CONTACT_URL
    """.trimIndent()
}

package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.PartnerAppHelper
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val DeepRoyalObsidian = Color(0xFF07050A)
private val DeepRoyalBlueBg = Color(0xFF0C1233)
private val VipCrimson = Color(0xFFD62839)
private val VipGoldLight = Color(0xFFFFE58F)

/**
 * Grand VIP Royale animated splash screen featuring the user's PNG logo and progress loader.
 */
@Composable
fun VipSplashScreen(
    onFinished: () -> Unit
) {
    var progress by remember { mutableStateOf(0f) }
    val smoothProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "splash_progress"
    )
    var statusText by remember { mutableStateOf("Entering Royal Arena...") }

    val infinite = rememberInfiniteTransition(label = "vip_splash")
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val shimmerPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "shimmer"
    )

    LaunchedEffect(Unit) {
        delay(250)
        progress = 0.28f
        statusText = "Connecting to Royale Servers..."
        delay(480)
        progress = 0.62f
        statusText = "Loading VIP Themes & Audio..."
        delay(480)
        progress = 0.90f
        statusText = "Polishing the Golden Crown..."
        delay(420)
        progress = 1f
        statusText = "Welcome, Champion!"
        delay(320)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2B1C06), DeepRoyalBlueBg, DeepRoyalObsidian),
                    radius = 1200f
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Animated royal gold particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 0 until 24) {
                val angle = (i / 24.0) * 2.0 * PI + shimmerPhase * 0.6
                val r = (0.28f + (i % 4) * 0.09f) * minOf(w, h)
                val cx = w / 2f + (cos(angle) * r).toFloat()
                val cy = h / 2f + (sin(angle) * r).toFloat()
                val alpha = 0.25f + 0.35f * sin(shimmerPhase * 2 * PI + i).toFloat().coerceAtLeast(0f)
                drawCircle(
                    color = if (i % 3 == 0) Color(0xFF00E5FF).copy(alpha = alpha) else RoyalGold.copy(alpha = alpha),
                    radius = (3f + (i % 3) * 2f),
                    center = Offset(cx, cy)
                )
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            StatusPill(text = "★ VIP ROYALE EDITION ★", color = RoyalGold)

            Box(
                modifier = Modifier
                    .size(216.dp)
                    .scale(pulse),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(216.dp)
                        .clip(RoundedCornerShape(42.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(RoyalGold.copy(alpha = 0.45f), Color.Transparent)
                            )
                        )
                )
                Image(
                    painter = painterResource(R.drawable.dg_vip_logo),
                    contentDescription = "DG Tic Tac Toe Royale VIP Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(196.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .border(
                            width = 3.dp,
                            brush = Brush.linearGradient(listOf(VipGoldLight, RoyalGold, VipCrimson, RoyalGold)),
                            shape = RoundedCornerShape(36.dp)
                        )
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "DG TIC TAC TOE ROYALE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VipGoldLight,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "PLAY YOUR STYLE • CREATE YOUR WORLD",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFD6E0FF),
                    letterSpacing = 1.6.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(6.dp))

            // Glowing VIP loading bar
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, RoyalGold.copy(alpha = 0.4f), RoundedCornerShape(50))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(smoothProgress.coerceIn(0.04f, 1f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF00E5FF), RoyalGold, VipGoldLight))
                            )
                    )
                }
                Text(
                    text = "$statusText  ${(smoothProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = RoyalGold.copy(alpha = 0.92f)
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Developed by Ð₲ Developers",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * Full-screen Online-Only gate shown whenever the device loses active internet connectivity.
 */
@Composable
fun OfflineGateOverlay(
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(DeepRoyalObsidian, Color(0xFF1A0A0E), DeepRoyalObsidian))
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .border(1.5.dp, RoyalGold.copy(alpha = 0.55f), RoundedCornerShape(26.dp)),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF15121C)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(VipCrimson.copy(alpha = 0.18f))
                        .border(1.5.dp, VipCrimson.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiOff,
                        contentDescription = "No internet connection",
                        tint = Color(0xFFFF6B81),
                        modifier = Modifier.size(36.dp)
                    )
                }
                Text(
                    text = "Internet Required",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VipGoldLight,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "DG Tic Tac Toe Royale is an online-only arena for live rankings, cloud rewards, and multiplayer matches. Please turn on Wi-Fi or mobile data to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD5DDF5),
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = Color(0xFF1B1200)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("offline_retry_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Retry connection", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Check Connection", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Celebratory Royal Victory Honor modal with animated confetti, trophy emblem, and 2x Reward Ad CTA.
 */
@Composable
fun VictoryHonorDialog(
    opponentName: String,
    modeLabel: String,
    basePoints: Int,
    alreadyDoubled: Boolean,
    onWatchDoubleAd: () -> Unit,
    onRematch: () -> Unit,
    onDismiss: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "victory_fx")
    val burst by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "confetti"
    )
    val crownScale by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "crown"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .border(
                        2.dp,
                        Brush.linearGradient(listOf(VipGoldLight, RoyalGold, VipCrimson, RoyalGold)),
                        RoundedCornerShape(28.dp)
                    ),
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF14101D)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Animated fireworks/confetti canvas behind dialog content
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val palette = listOf(RoyalGold, Color(0xFF00E5FF), VipCrimson, EmeraldWin, VipGoldLight)
                        for (i in 0 until 26) {
                            val angle = (i / 26.0) * 2.0 * PI
                            val dist = (0.15f + burst * 0.45f) * size.width
                            val cx = size.width / 2f + (cos(angle) * dist).toFloat()
                            val cy = size.height * 0.25f + (sin(angle) * dist * 0.7f).toFloat() + burst * 60f
                            val fade = (1f - burst).coerceIn(0f, 1f)
                            drawCircle(
                                color = palette[i % palette.size].copy(alpha = fade * 0.75f),
                                radius = 5f + (i % 3) * 2f,
                                center = Offset(cx, cy)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatusPill(text = "★ ROYAL HONOR ★", color = RoyalGold)

                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .scale(crownScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(listOf(RoyalGold.copy(alpha = 0.55f), Color.Transparent))
                                )
                                .border(2.dp, RoyalGold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Victory Trophy",
                                tint = VipGoldLight,
                                modifier = Modifier.size(46.dp)
                            )
                        }

                        Text(
                            text = "GRAND VICTORY!",
                            style = MaterialTheme.typography.headlineLarge,
                            color = VipGoldLight,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "You conquered $opponentName in $modeLabel!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFDCE5FF),
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = RoyalGold.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, RoyalGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("VIP REWARDS EARNED", style = MaterialTheme.typography.labelSmall, color = RoyalGold)
                                val displayPts = if (alreadyDoubled) basePoints * 2 else basePoints
                                Text(
                                    text = "+$displayPts PTS",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = if (alreadyDoubled) EmeraldWin else VipGoldLight,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (alreadyDoubled) {
                                    Text("2× Royal Bonus Applied!", style = MaterialTheme.typography.labelMedium, color = EmeraldWin)
                                }
                            }
                        }

                        if (!alreadyDoubled && basePoints > 0) {
                            Button(
                                onClick = onWatchDoubleAd,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RoyalGold,
                                    contentColor = Color(0xFF1E1300)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("double_reward_ad_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Watch Ad", modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Watch Ad • 2× Rewards (+$basePoints)", fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRematch,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Rematch", color = VipGoldLight)
                            }
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Continue", color = Color(0xFFD5DDF5))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cross-promotion card for DG Snakes Game (sankes.games.dg) with genuine install detection & bonus.
 */
@Composable
fun PartnerAppCard(
    bonusClaimed: Boolean,
    isInstalled: Boolean,
    onClaimCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(
                1.5.dp,
                Brush.linearGradient(listOf(RoyalGold, VipCrimson, Color(0xFF00E5FF))),
                RoundedCornerShape(22.dp)
            ),
        color = Color(0xFF17121E)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(RoyalGold.copy(alpha = 0.14f), Color.Transparent))
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(RoyalGold.copy(alpha = 0.2f))
                        .border(1.dp, RoyalGold.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (bonusClaimed) Icons.Default.CheckCircle else Icons.Default.CardGiftcard,
                        contentDescription = "Partner game reward",
                        tint = if (bonusClaimed) EmeraldWin else RoyalGold,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = PartnerAppHelper.PARTNER_TITLE,
                            style = MaterialTheme.typography.titleMedium,
                            color = VipGoldLight,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = if (bonusClaimed) "CLAIMED" else "+${PartnerAppHelper.PARTNER_REWARD_POINTS} PTS",
                            color = if (bonusClaimed) EmeraldWin else RoyalGold
                        )
                    }
                    Text(
                        text = when {
                            bonusClaimed -> "Reward claimed! Thanks for supporting Ð₲ Developers."
                            isInstalled -> "App detected! Tap Claim to unlock +${PartnerAppHelper.PARTNER_REWARD_POINTS} VIP Rewards."
                            else -> "Install our sister game on Google Play & earn +${PartnerAppHelper.PARTNER_REWARD_POINTS} VIP Rewards automatically!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5DDF5)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (isInstalled && !bonusClaimed) {
                            onClaimCheck()
                        } else {
                            PartnerAppHelper.openOrInstall(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (bonusClaimed) EmeraldWin else RoyalGold,
                        contentColor = Color(0xFF161002)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("partner_app_button")
                ) {
                    Icon(
                        imageVector = if (isInstalled) Icons.Default.Star else Icons.Default.Download,
                        contentDescription = "Partner app action",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isInstalled && !bonusClaimed -> "Claim +${PartnerAppHelper.PARTNER_REWARD_POINTS} Rewards"
                            isInstalled -> "Open DG Snakes"
                            else -> "Install & Get +${PartnerAppHelper.PARTNER_REWARD_POINTS}"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

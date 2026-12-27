package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.RoyalGold
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

private const val TAG = "RoyaleAdManager"

object AdConfig {
    const val APP_ID = "ca-app-pub-5402925418465544~1187172000"
    const val BANNER_UNIT_ID = "ca-app-pub-5402925418465544/9105548293"
    const val INTERSTITIAL_UNIT_ID = "ca-app-pub-5402925418465544/8874090336"
    const val NATIVE_UNIT_ID = "ca-app-pub-5402925418465544/6247926990"
    const val REWARDED_UNIT_ID = "ca-app-pub-5402925418465544/7792466623"

    // Timed fullscreen interstitial cadence during AI / public online match transitions
    // Never interrupts real friend / private matches or active moves (AdMob policy compliant).
    const val INTERSTITIAL_COOLDOWN_MS = 180_000L // 3 minutes
}

object AdManager {
    @Volatile
    private var initialized = false
    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var isInterstitialLoading = false
    private var isRewardedLoading = false
    private var lastInterstitialShownAt = 0L

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val appCtx = context.applicationContext
        try {
            MobileAds.initialize(appCtx) {
                Log.d(TAG, "Google Mobile Ads initialized.")
                preloadInterstitial(appCtx)
                preloadRewarded(appCtx)
            }
            // Start timer from launch so first interstitial appears naturally after cooldown
            lastInterstitialShownAt = System.currentTimeMillis()
        } catch (e: Exception) {
            Log.e(TAG, "MobileAds initialization error", e)
        }
    }

    fun preloadInterstitial(context: Context) {
        if (interstitialAd != null || isInterstitialLoading) return
        isInterstitialLoading = true
        val appCtx = context.applicationContext
        InterstitialAd.load(
            appCtx,
            AdConfig.INTERSTITIAL_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isInterstitialLoading = false
                    Log.d(TAG, "Interstitial loaded.")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isInterstitialLoading = false
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                }
            }
        )
    }

    fun preloadRewarded(context: Context) {
        if (rewardedAd != null || isRewardedLoading) return
        isRewardedLoading = true
        val appCtx = context.applicationContext
        RewardedAd.load(
            appCtx,
            AdConfig.REWARDED_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    isRewardedLoading = false
                    Log.d(TAG, "Rewarded ad loaded.")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    isRewardedLoading = false
                    Log.w(TAG, "Rewarded failed to load: ${error.message}")
                }
            }
        )
    }

    /**
     * Shows a fullscreen interstitial at a natural match/screen break if cooldown has passed.
     * Strictly skips real friend/private matches to honor user preference and AdMob policy.
     */
    fun maybeShowTimedInterstitial(
        context: Context,
        isFriendOrPrivateMatch: Boolean,
        forceCheck: Boolean = false,
        onContinue: () -> Unit = {}
    ) {
        if (isFriendOrPrivateMatch) {
            onContinue()
            return
        }
        val activity = context.findHostActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onContinue()
            return
        }
        val now = System.currentTimeMillis()
        val elapsed = now - lastInterstitialShownAt
        if (!forceCheck && elapsed < AdConfig.INTERSTITIAL_COOLDOWN_MS) {
            preloadInterstitial(activity)
            onContinue()
            return
        }
        val ad = interstitialAd
        if (ad == null) {
            preloadInterstitial(activity)
            onContinue()
            return
        }
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                lastInterstitialShownAt = System.currentTimeMillis()
                preloadInterstitial(activity)
                onContinue()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${adError.message}")
                preloadInterstitial(activity)
                onContinue()
            }

            override fun onAdShowedFullScreenContent() {
                lastInterstitialShownAt = System.currentTimeMillis()
            }
        }
        ad.show(activity)
    }

    fun isRewardedReady(): Boolean = rewardedAd != null

    fun showRewardedAd(
        context: Context,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        val activity = context.findHostActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onUnavailable("Ad screen unavailable right now.")
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            preloadRewarded(activity)
            onUnavailable("Rewarded video is loading. Please try again in a few seconds.")
            return
        }
        rewardedAd = null
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadRewarded(activity)
                if (earned) {
                    onRewardEarned()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                preloadRewarded(activity)
                onUnavailable("Unable to play reward video right now.")
            }
        }
        ad.show(activity) {
            earned = true
        }
    }
}

private fun Context.findHostActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Policy-compliant VIP Banner Ad container that hides cleanly when unloaded.
 */
@Composable
fun VipBannerAd(
    modifier: Modifier = Modifier
) {
    var isLoaded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isLoaded) {
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .border(1.dp, RoyalGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(vertical = 4.dp, horizontal = 6.dp)
                } else {
                    Modifier
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(visible = isLoaded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SPONSORED",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = RoyalGold.copy(alpha = 0.85f),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "AD",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLoaded) 52.dp else 1.dp),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    AdView(ctx).apply {
                        setAdSize(AdSize.BANNER)
                        adUnitId = AdConfig.BANNER_UNIT_ID
                        adListener = object : AdListener() {
                            override fun onAdLoaded() {
                                isLoaded = true
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                isLoaded = false
                            }
                        }
                        loadAd(AdRequest.Builder().build())
                    }
                }
            )
        }
    }
}

/**
 * Policy-compliant Native Advanced Ad styled as a luxury VIP Royale card.
 * Clearly labeled with an "Ad" badge and proper NativeAdView asset bindings.
 */
@Composable
fun VipNativeAdCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nativeAd by remember { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(context) {
        val loader = AdLoader.Builder(context, AdConfig.NATIVE_UNIT_ID)
            .forNativeAd { loaded ->
                nativeAd?.destroy()
                nativeAd = loaded
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "Native ad failed: ${error.message}")
                }
            })
            .withNativeAdOptions(NativeAdOptions.Builder().build())
            .build()
        loader.loadAd(AdRequest.Builder().build())

        onDispose {
            nativeAd?.destroy()
            nativeAd = null
        }
    }

    val ad = nativeAd ?: return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                1.dp,
                Brush.linearGradient(listOf(RoyalGold.copy(alpha = 0.55f), Color(0xFF4C6FFF).copy(alpha = 0.35f))),
                RoundedCornerShape(18.dp)
            ),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            factory = { ctx ->
                NativeAdView(ctx).apply {
                    val root = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }

                    val header = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    val iconView = ImageView(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(120, 120).apply {
                            marginEnd = 24
                        }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }

                    val textCol = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }

                    val badge = TextView(ctx).apply {
                        text = "Ad • Sponsored"
                        textSize = 10f
                        setTextColor(android.graphics.Color.parseColor("#FFC857"))
                    }

                    val headline = TextView(ctx).apply {
                        textSize = 15f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        setTextColor(android.graphics.Color.WHITE)
                        maxLines = 1
                    }

                    val body = TextView(ctx).apply {
                        textSize = 12f
                        setTextColor(android.graphics.Color.parseColor("#B8C4E0"))
                        maxLines = 2
                    }

                    textCol.addView(badge)
                    textCol.addView(headline)
                    textCol.addView(body)

                    header.addView(iconView)
                    header.addView(textCol)
                    root.addView(header)

                    val cta = Button(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = 18
                        }
                        textSize = 13f
                        setBackgroundColor(android.graphics.Color.parseColor("#D4AF37"))
                        setTextColor(android.graphics.Color.parseColor("#161002"))
                        isAllCaps = false
                    }
                    root.addView(cta)

                    addView(root)
                    this.iconView = iconView
                    this.headlineView = headline
                    this.bodyView = body
                    this.callToActionView = cta
                }
            },
            update = { view ->
                (view.headlineView as? TextView)?.text = ad.headline
                (view.bodyView as? TextView)?.apply {
                    text = ad.body
                    visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
                }
                (view.iconView as? ImageView)?.apply {
                    val drawable = ad.icon?.drawable
                    if (drawable != null) {
                        setImageDrawable(drawable)
                        visibility = View.VISIBLE
                    } else {
                        visibility = View.GONE
                    }
                }
                (view.callToActionView as? Button)?.apply {
                    text = ad.callToAction ?: "Learn More"
                    visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
                }
                view.setNativeAd(ad)
            }
        )
    }
}

package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

object PartnerAppHelper {
    const val PARTNER_PACKAGE = "sankes.games.dg"
    const val PARTNER_TITLE = "DG Snakes Game"
    const val PARTNER_PLAY_STORE_URL =
        "https://play.google.com/store/apps/details?id=sankes.games.dg&pcampaignid=web_share"
    const val PARTNER_REWARD_POINTS = 50L

    fun isInstalled(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(PARTNER_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(PARTNER_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openOrInstall(context: Context) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(PARTNER_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return
        }
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PARTNER_PACKAGE")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
        } catch (_: Exception) {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(PARTNER_PLAY_STORE_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }
    }
}

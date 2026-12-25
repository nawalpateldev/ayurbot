package com.example.core.navigation

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

const val SELLERS_APP_PACKAGE = "in.ayurbot.sellers"

fun openAyurbotSellersApp(context: Context): Boolean {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(SELLERS_APP_PACKAGE)
    if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(launchIntent)
            return true
        }
    }
    val playIntent = Intent(
        Intent.ACTION_VIEW,
        "market://details?id=$SELLERS_APP_PACKAGE".toUri()
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val webIntent = Intent(
        Intent.ACTION_VIEW,
        "https://play.google.com/store/apps/details?id=$SELLERS_APP_PACKAGE".toUri()
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(playIntent)
        true
    }.getOrElse {
        runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }
}

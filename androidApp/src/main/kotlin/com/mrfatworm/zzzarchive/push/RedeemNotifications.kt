/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package com.mrfatworm.zzzarchive.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mrfatworm.zzzarchive.MainActivity
import com.mrfatworm.zzzarchive.R
import ui.navigation.PendingNavigation

/**
 * The channel id the Asset repo's workflow puts on every redeem-code message, and the manifest's
 * default channel, so a message shown by the system while the app is closed lands here too.
 */
const val REDEEM_CODES_CHANNEL_ID = "redeem_codes"

fun createRedeemCodesChannel(context: Context) {
    val channel =
        NotificationChannel(
            REDEEM_CODES_CHANNEL_ID,
            context.getString(R.string.redeem_codes_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.redeem_codes_channel_description) }
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

/** Opens the redeem-code tab, the same way the system-shown notification's extras do. */
fun redeemCodesIntent(context: Context): PendingIntent {
    val intent =
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(PendingNavigation.SCREEN_KEY, PendingNavigation.SCREEN_REDEEM_CODES)
    return PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

/** Only for messages that arrive while the app is in front; the system shows the rest itself. */
fun showRedeemCodesNotification(
    context: Context,
    title: String?,
    body: String?
) {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return
    val notification =
        NotificationCompat
            .Builder(context, REDEEM_CODES_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(redeemCodesIntent(context))
            .setAutoCancel(true)
            .build()
    try {
        manager.notify(REDEEM_CODES_CHANNEL_ID.hashCode(), notification)
    } catch (_: SecurityException) {
        // Permission revoked between the check and the call.
    }
}

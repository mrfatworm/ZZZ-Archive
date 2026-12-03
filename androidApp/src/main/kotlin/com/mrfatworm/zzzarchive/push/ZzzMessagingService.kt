/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package com.mrfatworm.zzzarchive.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import feature.redeem.domain.RedeemNotificationUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class ZzzMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val redeemNotificationUseCase: RedeemNotificationUseCase by inject()

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        showRedeemCodesNotification(this, notification.title, notification.body)
    }

    /**
     * A new token may not carry the old topic, so subscribe again.
     *
     * Deprecated since firebase-messaging 25.1.0 in favour of `onRegistered`, which is keyed to the
     * Firebase installation ID and needs the `firebase_messaging_installation_id_enabled` manifest
     * flag. That moves the app onto a different registration model, so it is a migration of its own
     * to verify on a device, not part of a dependency bump; until then the token path stays.
     */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        scope.launch { redeemNotificationUseCase.resubscribe() }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

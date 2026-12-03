/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package com.mrfatworm.zzzarchive.push

import com.google.firebase.messaging.FirebaseMessaging
import feature.redeem.notification.PushTopicClient

class AndroidPushTopicClient : PushTopicClient {
    override fun subscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    ) {
        FirebaseMessaging.getInstance().subscribeToTopic(topic).addOnCompleteListener { onResult(it.isSuccessful) }
    }

    override fun unsubscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    ) {
        FirebaseMessaging.getInstance().unsubscribeFromTopic(topic).addOnCompleteListener { onResult(it.isSuccessful) }
    }
}

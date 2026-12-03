/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.push

import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * A platform's push channel. Each app shell supplies its own to Koin (Firebase Messaging on
 * Android and iOS), so composeApp itself never depends on Firebase. Callbacks rather than
 * suspend functions, so the iOS shell can implement it in Swift.
 */
interface PushTopicClient {
    fun subscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    )

    fun unsubscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    )
}

/** Desktop has no push channel: it polls instead (see [feature.redeem.domain.RedeemCodeWatcher]), so topics are a no-op. */
class NoOpPushTopicClient : PushTopicClient {
    override fun subscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    ) = onResult(true)

    override fun unsubscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    ) = onResult(true)
}

suspend fun PushTopicClient.awaitSubscribe(topic: String): Boolean =
    suspendCancellableCoroutine { continuation -> subscribe(topic) { continuation.resume(it) } }

suspend fun PushTopicClient.awaitUnsubscribe(topic: String): Boolean =
    suspendCancellableCoroutine { continuation -> unsubscribe(topic) { continuation.resume(it) } }

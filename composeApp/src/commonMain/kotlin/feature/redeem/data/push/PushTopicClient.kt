/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.push

import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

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

/**
 * How long to wait for a topic change. On a network that cannot reach it, Firebase keeps retrying
 * without ever reporting back, so without a limit the caller would wait forever.
 */
val PUSH_TOPIC_TIMEOUT = 15.seconds

/** False when the subscribe failed or did not finish in [PUSH_TOPIC_TIMEOUT]; it may still land later. */
suspend fun PushTopicClient.awaitSubscribe(topic: String): Boolean = awaitResult { subscribe(topic, it) }

/** False when the unsubscribe failed or did not finish in [PUSH_TOPIC_TIMEOUT]; it may still land later. */
suspend fun PushTopicClient.awaitUnsubscribe(topic: String): Boolean = awaitResult { unsubscribe(topic, it) }

private suspend fun awaitResult(change: (onResult: (Boolean) -> Unit) -> Unit): Boolean =
    withTimeoutOrNull(PUSH_TOPIC_TIMEOUT) {
        suspendCancellableCoroutine { continuation -> change { continuation.resume(it) } }
    } ?: false

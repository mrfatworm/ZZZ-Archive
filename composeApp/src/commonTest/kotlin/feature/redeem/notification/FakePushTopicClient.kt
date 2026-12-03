/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.notification

class FakePushTopicClient : PushTopicClient {
    val subscribedTopics = mutableSetOf<String>()
    var isError = false

    /** Calls made, in order, as "subscribe:<topic>" / "unsubscribe:<topic>". */
    val calls = mutableListOf<String>()

    /** While true, results wait for [releaseResults], the way a slow network would. */
    var holdResults = false
    private val pending = mutableListOf<() -> Unit>()

    override fun subscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    ) {
        calls += "subscribe:$topic"
        respond(onResult) { subscribedTopics += topic }
    }

    override fun unsubscribe(
        topic: String,
        onResult: (Boolean) -> Unit
    ) {
        calls += "unsubscribe:$topic"
        respond(onResult) { subscribedTopics -= topic }
    }

    fun releaseResults() {
        val ready = pending.toList()
        pending.clear()
        ready.forEach { it() }
    }

    private fun respond(
        onResult: (Boolean) -> Unit,
        apply: () -> Unit
    ) {
        val finish = {
            if (!isError) apply()
            onResult(!isError)
        }
        if (holdResults) pending += finish else finish()
    }
}

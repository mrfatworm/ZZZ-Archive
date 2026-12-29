/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package network

import io.ktor.client.HttpClientEngineContainer
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.utils.io.InternalAPI
import java.util.ServiceLoader
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopHttpEngineTest {
    /**
     * A Ktor client built without an engine, which is how Sketch builds its own, takes the first
     * engine the classpath offers, and the order of a packaged app's classpath differs per OS. A
     * second engine is therefore a crash waiting for one platform: Ktor's Java engine needs
     * `java.net.http`, which the packaged runtime does not carry.
     */
    @OptIn(InternalAPI::class)
    @Test
    fun okHttpIsTheOnlyEngineOnTheClasspath() {
        val engines = ServiceLoader.load(HttpClientEngineContainer::class.java).map { it.factory }

        assertEquals(listOf<HttpClientEngineFactory<*>>(OkHttp), engines)
    }
}

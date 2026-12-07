/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException

/**
 * The asset JSON is edited by hand and served to every installed version at once, so a field
 * added for a new release must not stop an older one from reading the file.
 */
class ZzzHttpImplTest {
    private fun httpReturning(body: String) = ZzzHttpImpl(
        MockEngine {
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
    )

    @Test
    fun `Agents list with unknown fields still decodes`() = runTest {
        val http = httpReturning("""{"schema":2,"agents":[{"id":7,"name":"Anby","new_field":"x"}]}""")
        assertEquals(listOf(7), http.requestAgentsList().agents.map { it.id })
    }

    @Test
    fun `Cover images with unknown fields still decode`() = runTest {
        val http =
            httpReturning(
                """{"cover_images":[{"id":5,"artwork_url":"a","artwork_name":"b","artwork_description":"c",""" +
                    """"author_url":"d","author_name":"e","new_field":[1]}]}"""
            )
        assertEquals(listOf(5), http.requestCoverImage().coverImages.map { it.id })
    }

    @Test
    fun `Banner with unknown fields still decodes`() = runTest {
        val http =
            httpReturning(
                """{"banner_id":9,"title":"t","url":"u","url_desc":"ud","route":"r","route_desc":"rd",""" +
                    """"level":"l","ignorable":true,"new_field":{"a":1}}"""
            )
        assertEquals(9, http.requestBanner("en").id)
    }

    @Test
    fun `Cover image without its credits still decodes`() = runTest {
        val http = httpReturning("""{"cover_images":[{"id":5}]}""")
        val image = http.requestCoverImage().coverImages.single()
        assertEquals(5, image.id)
        assertEquals("", image.authorName)
    }

    @Test
    fun `Banner with only an id and a title still decodes`() = runTest {
        val banner = httpReturning("""{"banner_id":9,"title":"t"}""").requestBanner("en")
        assertEquals(9, banner.id)
        assertEquals("", banner.url)
        assertEquals(true, banner.ignorable)
    }

    @Test
    fun `Malformed JSON still fails`() = runTest {
        val http = httpReturning("""{"agents":""")
        assertFailsWith<SerializationException> { http.requestAgentsList() }
    }
}

/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package network

import com.mrfatworm.zzzarchive.ZzzConfig
import feature.agent.data.database.stubAgentsListItemEntity
import feature.agent.data.mapper.toAgentListItem
import feature.agent.data.mapper.toAgentsListItemEntity
import feature.agent.model.AgentListItemResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AssetUrlTest {
    /** The R2 folder or jsDelivr branch of this build's variant, whichever `zzz.assetHost` selects. */
    private val repoUrl = if (ZzzConfig.IS_LIVE) {
        Regex("""https://([a-z0-9.-]+/Live|cdn\.jsdelivr\.net/gh/mrfatworm/ZZZ-Archive-Asset@main)""")
    } else {
        Regex("""https://([a-z0-9.-]+/Dev|cdn\.jsdelivr\.net/gh/mrfatworm/ZZZ-Archive-Asset@dev)""")
    }

    @Test
    fun `Asset url points at the asset folder of this variant`() {
        val url = assetUrl("Banner/1.webp")
        assertTrue(Regex(repoUrl.pattern + """/Asset/Banner/1\.webp""").matches(url), url)
    }

    @Test
    fun `Api url points at the api folder beside it`() {
        assertEquals(ZzzConfig.ASSET_URL.removeSuffix("/Asset") + "/Api", ZzzConfig.API_URL)
    }

    @Test
    fun `Agent profile image is built through assetUrl`() {
        val entity = AgentListItemResponse(id = 3).toAgentsListItemEntity()
        assertEquals(assetUrl("Agent/Profile/3.webp"), entity.imageUrl)
    }

    @Test
    fun `Agent cached under another host is shown from the current one`() {
        val cached = stubAgentsListItemEntity.copy(imageUrl = "https://old.example.com/3.webp")
        assertEquals(assetUrl("Agent/Profile/3.webp"), cached.toAgentListItem().imageUrl)
    }
}

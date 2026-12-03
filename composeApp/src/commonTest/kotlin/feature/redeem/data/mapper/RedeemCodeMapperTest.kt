/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.mapper

import feature.hoyolab.model.ServersList
import feature.redeem.model.RedeemCodeResponse
import feature.redeem.model.RedeemCodeType
import feature.redeem.model.RedeemReward
import feature.redeem.model.RedeemRewardItem
import feature.redeem.model.RedeemRewardResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class RedeemCodeMapperTest {
    @Test
    fun `Map a limited code with an offset date plus server and rewards`() {
        val entity =
            RedeemCodeResponse(
                code = " 3bringer1202 ",
                type = "limited",
                rewards = listOf(RedeemRewardResponse("polychrome", 120), RedeemRewardResponse("mystery_item", 1)),
                servers = listOf("asia", "moon"),
                expiresAt = "2026-12-02T23:59:00+08:00",
                addedAt = "2026-12-01T20:00:00+08:00"
            ).toRedeemCodeEntity()!!
        assertEquals("3BRINGER1202", entity.code)
        assertEquals(Instant.parse("2026-12-02T15:59:00Z").toEpochMilliseconds(), entity.expiresAtEpochMillis)

        val code = entity.toRedeemCode(isRedeemed = true)
        assertEquals(RedeemCodeType.Limited, code.type)
        assertEquals(listOf(RedeemReward(RedeemRewardItem.Polychrome, 120)), code.rewards)
        assertEquals(listOf(ServersList.ASIA), code.servers)
        assertEquals(true, code.isRedeemed)
    }

    @Test
    fun `A code with an expiry is limited even when typed permanent`() {
        val entity =
            RedeemCodeResponse(
                code = "ZZZ123",
                type = "permanent",
                expiresAt = "2026-12-31T23:59:00+08:00",
                addedAt = "2026-12-01T00:00:00Z"
            ).toRedeemCodeEntity()!!
        assertEquals(RedeemCodeType.Limited.id, entity.type)
    }

    @Test
    fun `A code outside letters and digits is rejected`() {
        assertNull(RedeemCodeResponse(code = "ZZZ?x=1", addedAt = "2026-12-01T00:00:00Z").toRedeemCodeEntity())
    }

    @Test
    fun `A malformed expiry is rejected rather than treated as permanent`() {
        assertNull(
            RedeemCodeResponse(code = "ZZZ123", expiresAt = "12/2 23:59", addedAt = "2026-12-01T00:00:00Z")
                .toRedeemCodeEntity()
        )
    }
}

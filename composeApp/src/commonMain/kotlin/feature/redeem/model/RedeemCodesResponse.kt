/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `Api/RedeemCodes.json` in the asset repo, hand-maintained whenever a new code is announced. */
@Serializable
data class RedeemCodesResponse(
    @SerialName("redeem_codes")
    val redeemCodes: List<RedeemCodeResponse>
)

@Serializable
data class RedeemCodeResponse(
    @SerialName("code")
    val code: String,
    /** `permanent` or `limited`; a code with [expiresAt] is limited whatever this says. */
    @SerialName("type")
    val type: String = RedeemCodeType.Permanent.id,
    @SerialName("rewards")
    val rewards: List<RedeemRewardResponse> = emptyList(),
    /** [feature.hoyolab.model.ServersList] names, lower case (`asia`, `tw_hk_mo`); empty means every server. */
    @SerialName("servers")
    val servers: List<String> = emptyList(),
    /** ISO 8601 with an offset, e.g. `2026-12-02T23:59:00+08:00`. */
    @SerialName("expires_at")
    val expiresAt: String? = null,
    @SerialName("added_at")
    val addedAt: String
)

@Serializable
data class RedeemRewardResponse(
    @SerialName("id")
    val id: String,
    @SerialName("count")
    val count: Int
)

val stubRedeemCodesResponse =
    RedeemCodesResponse(
        listOf(
            RedeemCodeResponse(
                code = "ZZZFOREVER",
                type = "permanent",
                rewards = listOf(RedeemRewardResponse("polychrome", 60)),
                addedAt = "2026-11-01T10:00:00+08:00"
            ),
            RedeemCodeResponse(
                code = "3BRINGER1202",
                type = "limited",
                rewards = listOf(RedeemRewardResponse("polychrome", 120)),
                servers = listOf("asia"),
                expiresAt = "2026-12-02T23:59:00+08:00",
                addedAt = "2026-12-01T20:00:00+08:00"
            )
        )
    )

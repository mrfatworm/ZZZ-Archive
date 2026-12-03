/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class RedeemCodeEntity(
    @PrimaryKey(autoGenerate = false) val code: String,
    val type: String,
    /** JSON of `List<RedeemRewardResponse>`, kept as text so the table needs no TypeConverter. */
    val rewards: String,
    /** JSON of the server names, see [feature.redeem.model.RedeemCodeResponse.servers]. */
    val servers: String,
    val expiresAtEpochMillis: Long?,
    val addedAtEpochMillis: Long
)

val stubPermanentRedeemCodeEntity =
    RedeemCodeEntity(
        code = "ZZZFOREVER",
        type = "permanent",
        rewards = """[{"id":"polychrome","count":60}]""",
        servers = "[]",
        expiresAtEpochMillis = null,
        // 2026-11-01T02:00:00Z
        addedAtEpochMillis = 1_793_498_400_000L
    )

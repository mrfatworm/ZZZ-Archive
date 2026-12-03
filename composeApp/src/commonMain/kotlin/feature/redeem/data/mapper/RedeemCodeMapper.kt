/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.mapper

import feature.hoyolab.model.ServersList
import feature.redeem.data.database.RedeemCodeEntity
import feature.redeem.model.RedeemCode
import feature.redeem.model.RedeemCodeResponse
import feature.redeem.model.RedeemCodeType
import feature.redeem.model.RedeemReward
import feature.redeem.model.RedeemRewardItem
import feature.redeem.model.RedeemRewardResponse
import feature.redeem.model.isValidRedeemCode
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

/**
 * Null when the entry cannot be trusted (a malformed code or date), so one typo in the
 * hand-written JSON drops that entry instead of failing the whole list.
 */
@OptIn(ExperimentalTime::class)
fun RedeemCodeResponse.toRedeemCodeEntity(): RedeemCodeEntity? {
    val normalizedCode = code.trim().uppercase()
    if (!isValidRedeemCode(normalizedCode)) return null
    val addedAtInstant = runCatching { Instant.parse(addedAt) }.getOrNull() ?: return null
    val expiresAtInstant = expiresAt?.let { value -> runCatching { Instant.parse(value) }.getOrNull() ?: return null }
    val codeType =
        if (expiresAtInstant != null || type == RedeemCodeType.Limited.id) {
            RedeemCodeType.Limited
        } else {
            RedeemCodeType.Permanent
        }
    return RedeemCodeEntity(
        code = normalizedCode,
        type = codeType.id,
        rewards = json.encodeToString(rewards),
        servers = json.encodeToString(servers),
        expiresAtEpochMillis = expiresAtInstant?.toEpochMilliseconds(),
        addedAtEpochMillis = addedAtInstant.toEpochMilliseconds()
    )
}

@OptIn(ExperimentalTime::class)
fun RedeemCodeEntity.toRedeemCode(isRedeemed: Boolean): RedeemCode = RedeemCode(
    code = code,
    type = RedeemCodeType.entries.find { it.id == type } ?: RedeemCodeType.Permanent,
    rewards =
        runCatching { json.decodeFromString<List<RedeemRewardResponse>>(rewards) }
            .getOrDefault(emptyList())
            .mapNotNull { reward ->
                RedeemRewardItem.fromId(reward.id)?.let { RedeemReward(it, reward.count) }
            },
    servers =
        runCatching { json.decodeFromString<List<String>>(servers) }
            .getOrDefault(emptyList())
            .mapNotNull { name ->
                ServersList.entries.find { it != ServersList.None && it.name.equals(name, ignoreCase = true) }
            },
    expiresAt = expiresAtEpochMillis?.let { Instant.fromEpochMilliseconds(it) },
    addedAt = Instant.fromEpochMilliseconds(addedAtEpochMillis),
    isRedeemed = isRedeemed
)

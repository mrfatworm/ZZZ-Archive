/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.model

import feature.hoyolab.model.ServersList
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import org.jetbrains.compose.resources.StringResource
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.reward_bangboo_algorithm_module
import zzzarchive.composeapp.generated.resources.reward_dennies
import zzzarchive.composeapp.generated.resources.reward_official_investigator_log
import zzzarchive.composeapp.generated.resources.reward_polychrome
import zzzarchive.composeapp.generated.resources.reward_senior_investigator_log
import zzzarchive.composeapp.generated.resources.reward_w_engine_energy_module
import zzzarchive.composeapp.generated.resources.reward_w_engine_power_supply

@OptIn(ExperimentalTime::class)
data class RedeemCode(
    val code: String,
    val type: RedeemCodeType,
    val rewards: List<RedeemReward>,
    /** Empty means the code works on every server. */
    val servers: List<ServersList>,
    val expiresAt: Instant?,
    val addedAt: Instant,
    val isRedeemed: Boolean = false
)

enum class RedeemCodeType(val id: String) {
    Permanent("permanent"),
    Limited("limited")
}

data class RedeemReward(val item: RedeemRewardItem, val count: Int)

/**
 * Rewards the app can name. An id outside this list is dropped rather than shown raw. Keep in sync
 * with the `redeem-codes` skill in the ZZZ-Archive-Asset repo (its table and its validator).
 */
enum class RedeemRewardItem(val id: String, val nameRes: StringResource) {
    Polychrome("polychrome", Res.string.reward_polychrome),
    Dennies("dennies", Res.string.reward_dennies),
    OfficialInvestigatorLog("official_investigator_log", Res.string.reward_official_investigator_log),
    SeniorInvestigatorLog("senior_investigator_log", Res.string.reward_senior_investigator_log),
    WEnginePowerSupply("w_engine_power_supply", Res.string.reward_w_engine_power_supply),
    WEngineEnergyModule("w_engine_energy_module", Res.string.reward_w_engine_energy_module),
    BangbooAlgorithmModule("bangboo_algorithm_module", Res.string.reward_bangboo_algorithm_module);

    companion object {
        fun fromId(id: String): RedeemRewardItem? = entries.find { it.id == id }
    }
}

/** Only letters and digits, so a code can be dropped into a URL as-is. */
private val redeemCodePattern = Regex("^[A-Z0-9]{4,32}$")

fun isValidRedeemCode(code: String): Boolean = redeemCodePattern.matches(code)

/**
 * The official redemption page, which fills the code in for the user. Built here from the code
 * alone so that nothing in the asset repo (or, later, a push payload) can point the app at
 * another site.
 */
fun redemptionUrl(code: String): String = "https://zenless.hoyoverse.com/redemption?code=$code"

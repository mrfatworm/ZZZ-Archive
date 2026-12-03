/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeRedeemCodesDao(initial: List<RedeemCodeEntity> = listOf(stubPermanentRedeemCodeEntity)) : RedeemCodesDao {
    val redeemCodes = MutableStateFlow(initial)

    override suspend fun setRedeemCodes(redeemCodes: List<RedeemCodeEntity>) {
        val incoming = redeemCodes.associateBy { it.code }
        this.redeemCodes.value =
            this.redeemCodes.value.filterNot { it.code in incoming } + redeemCodes
    }

    override fun getRedeemCodes(): Flow<List<RedeemCodeEntity>> = redeemCodes

    override suspend fun deleteRedeemCodesExcept(codes: List<String>) {
        redeemCodes.value = redeemCodes.value.filter { it.code in codes }
    }
}

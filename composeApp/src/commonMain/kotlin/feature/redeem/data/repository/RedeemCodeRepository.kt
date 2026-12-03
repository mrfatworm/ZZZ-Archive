/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.repository

import feature.redeem.data.database.RedeemCodeEntity
import kotlinx.coroutines.flow.Flow

interface RedeemCodeRepository {
    fun getRedeemCodes(): Flow<List<RedeemCodeEntity>>

    suspend fun requestAndUpdateRedeemCodesDB(): Result<Unit>
}

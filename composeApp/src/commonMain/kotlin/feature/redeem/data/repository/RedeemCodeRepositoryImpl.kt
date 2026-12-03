/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.repository

import feature.redeem.data.database.RedeemCodeEntity
import feature.redeem.data.database.RedeemCodesDao
import feature.redeem.data.mapper.toRedeemCodeEntity
import kotlinx.coroutines.flow.Flow
import network.ZzzHttp

class RedeemCodeRepositoryImpl(private val httpClient: ZzzHttp, private val database: RedeemCodesDao) :
    RedeemCodeRepository {
    override fun getRedeemCodes(): Flow<List<RedeemCodeEntity>> = database.getRedeemCodes()

    override suspend fun requestAndUpdateRedeemCodesDB(): Result<Unit> = try {
        val entities = httpClient.requestRedeemCodes().redeemCodes.mapNotNull { it.toRedeemCodeEntity() }
        // Write first, prune second: the table never passes through an empty state, so the
        // list on screen does not flash empty during a refresh.
        database.setRedeemCodes(entities)
        database.deleteRedeemCodesExcept(entities.map { it.code })
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

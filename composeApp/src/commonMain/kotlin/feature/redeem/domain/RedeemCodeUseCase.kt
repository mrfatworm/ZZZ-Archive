/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.domain

import feature.redeem.data.mapper.toRedeemCode
import feature.redeem.data.repository.RedeemCodeRepository
import feature.redeem.model.RedeemCode
import feature.redeem.model.RedeemCodeType
import feature.setting.data.PreferencesRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalTime::class)
class RedeemCodeUseCase(
    private val repository: RedeemCodeRepository,
    private val preferencesRepository: PreferencesRepository,
    private val now: () -> Instant = { Clock.System.now() }
) {
    /**
     * Expired codes are left out here rather than deleted from the JSON, so the asset repo never
     * has to be touched just because a code ran out.
     *
     * One list: codes still to redeem first, and among them the limited ones, soonest to expire
     * first, so the code most likely to be missed sits at the top.
     */
    fun invoke(): Flow<List<RedeemCode>> = combine(
        repository.getRedeemCodes(),
        preferencesRepository.getRedeemedCodes()
    ) { entities, redeemedCodes ->
        val currentTime = now()
        entities
            .map { it.toRedeemCode(isRedeemed = it.code in redeemedCodes) }
            .filter { it.expiresAt == null || it.expiresAt > currentTime }
            .sortedWith(
                compareBy<RedeemCode> { it.isRedeemed }
                    .thenBy { it.type != RedeemCodeType.Limited }
                    .thenBy(nullsLast()) { it.expiresAt }
                    .thenByDescending { it.addedAt }
            )
    }

    suspend fun updateRedeemCodes(): Result<Unit> = repository.requestAndUpdateRedeemCodesDB()

    /**
     * Codes on the list that have not been announced yet, marking them announced. The first call
     * only records what is there, so a fresh install does not announce the whole list at once.
     */
    suspend fun takeUnannouncedCodes(): List<RedeemCode> {
        val codes = invoke().first()
        val announced = preferencesRepository.getAnnouncedRedeemCodes().first()
        preferencesRepository.setAnnouncedRedeemCodes(announced.orEmpty() + codes.map { it.code })
        if (announced == null) return emptyList()
        return codes.filter { it.code !in announced && !it.isRedeemed }
    }

    suspend fun setRedeemed(
        code: String,
        isRedeemed: Boolean
    ) = preferencesRepository.setCodeRedeemed(code, isRedeemed)
}

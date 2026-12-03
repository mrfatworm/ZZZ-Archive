/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.notification

import feature.redeem.domain.RedeemCodeUseCase
import feature.redeem.model.RedeemCode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/**
 * Desktop's stand-in for push: while the app runs, re-fetch the list on an interval and emit the
 * codes it has not announced before. The bookkeeping runs even with notifications off, so turning
 * them on later does not announce every code already on the list.
 */
class RedeemCodeWatcher(
    private val redeemCodeUseCase: RedeemCodeUseCase,
    private val redeemNotificationUseCase: RedeemNotificationUseCase
) {
    fun newCodes(interval: Duration = 30.minutes): Flow<List<RedeemCode>> = flow {
        while (true) {
            // Only compare against a list that was just fetched: after a failed fetch the cache
            // may be empty (a fresh install offline), and recording that as the baseline would
            // announce every code on the list once a later fetch succeeds.
            if (redeemCodeUseCase.updateRedeemCodes().isSuccess) {
                val fresh = redeemCodeUseCase.takeUnannouncedCodes()
                if (fresh.isNotEmpty() && redeemNotificationUseCase.isEnabled().first()) emit(fresh)
            }
            delay(interval)
        }
    }
}

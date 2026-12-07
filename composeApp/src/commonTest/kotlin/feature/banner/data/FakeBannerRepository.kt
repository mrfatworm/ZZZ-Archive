/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.banner.data

import kotlinx.coroutines.CompletableDeferred

class FakeBannerRepository : BannerRepository {
    private var isError = false

    fun setError(isError: Boolean) {
        this.isError = isError
    }

    /** When set, the request does not return until it is completed: a slow network. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getBanner(languageCode: String): Result<BannerResponse> {
        gate?.await()
        return response()
    }

    private fun response(): Result<BannerResponse> = if (isError) {
        Result.failure(Exception())
    } else {
        Result.success(stubBannerResponse)
    }
}

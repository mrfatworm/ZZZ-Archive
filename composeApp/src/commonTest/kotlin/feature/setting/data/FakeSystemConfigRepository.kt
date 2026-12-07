/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.setting.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FakeSystemConfigRepository : SystemConfigRepository {
    private var bannerIgnoreId = 1

    override fun getBannerIgnoreId(): Flow<Int> = flow {
        emit(bannerIgnoreId)
    }

    override suspend fun setBannerIgnoreId(value: Int) {
        bannerIgnoreId = value
    }
}

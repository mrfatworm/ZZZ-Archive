/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.setting.data

import kotlinx.coroutines.flow.Flow

interface SystemConfigRepository {
    fun getBannerIgnoreId(): Flow<Int>

    suspend fun setBannerIgnoreId(value: Int)
}

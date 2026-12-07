/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.setting.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SystemConfigRepositoryImpl(private val dataStore: DataStore<Preferences>) : SystemConfigRepository {
    companion object {
        const val DEFAULT_BANNER_IGNORE_ID = 0
    }

    private val bannerIgnoreId = intPreferencesKey("banner_ignore_id")

    override fun getBannerIgnoreId(): Flow<Int> = dataStore.data.map {
        it[bannerIgnoreId] ?: DEFAULT_BANNER_IGNORE_ID
    }

    override suspend fun setBannerIgnoreId(value: Int) {
        dataStore.edit { it[bannerIgnoreId] = value }
    }
}

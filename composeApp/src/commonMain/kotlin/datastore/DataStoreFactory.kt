/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.internal.SynchronizedObject
import kotlinx.coroutines.internal.synchronized
import okio.Path.Companion.toPath

expect class DataStoreFactory {
    fun getPreferenceDataStore(): DataStore<Preferences>
}

internal const val DATA_STORE_PREF_FILE_NAME = "zzz.preferences_pb"
private lateinit var dataStore: DataStore<Preferences>

@OptIn(InternalCoroutinesApi::class)
private val lock = SynchronizedObject()

/**
 * Gets the one DataStore of the app, creating it if necessary: a second instance on the same file
 * would make DataStore throw.
 *
 * Everything lives in this single file. There used to be a second factory method for a separate
 * "config" store, but it went through this same singleton, which hands back whichever store was
 * created first. The preferences store is read at startup, before anything asks for the config
 * one, so the banner's ignore id was written to `zzz.preferences_pb` too. A `zzz.configs_pb` left
 * on a device is not read.
 */
@OptIn(InternalCoroutinesApi::class)
fun createDataStore(producePath: () -> String): DataStore<Preferences> = synchronized(lock) {
    if (::dataStore.isInitialized) {
        dataStore
    } else {
        PreferenceDataStoreFactory
            .createWithPath(produceFile = { producePath().toPath() })
            .also { dataStore = it }
    }
}

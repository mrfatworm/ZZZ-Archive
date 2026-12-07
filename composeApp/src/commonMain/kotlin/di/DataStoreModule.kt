package di

import datastore.DataStoreFactory
import org.koin.dsl.module

val dataStoreModule = module {
    single { get<DataStoreFactory>().getPreferenceDataStore() }
}

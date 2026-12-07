/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.presentation

import MainDispatcherTest
import feature.hoyolab.data.credential.FakeHoYoLabCredentialStore
import feature.hoyolab.data.database.FakeHoYoLabAccountDao
import feature.hoyolab.data.database.stubHoYoLabAccountEntity
import feature.hoyolab.data.repository.FakeHoYoLabAgentRepository
import feature.hoyolab.domain.HoYoLabAgentUseCase
import feature.hoyolab.model.HoYoLabLoadFailure
import feature.hoyolab.model.stubMyAgentsList
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeLanguageUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class MyAgentsListViewModelTest : MainDispatcherTest() {
    private val agentRepository = FakeHoYoLabAgentRepository()
    private val credentialStore = FakeHoYoLabCredentialStore()
    private val accountDao = FakeHoYoLabAccountDao()
    private val hoYoLabAgentUseCase =
        HoYoLabAgentUseCase(
            repository = agentRepository,
            accountDao = accountDao,
            preferencesRepository = FakePreferenceRepository(stubHoYoLabAccountEntity.uid),
            credentialStore = credentialStore,
            languageUseCase = FakeLanguageUseCase()
        )

    @Test
    fun `Init data success`() {
        val state = MyAgentsListViewModel(hoYoLabAgentUseCase).uiState.value
        assertEquals(stubMyAgentsList, state.agentsList)
        assertFalse(state.isLoading)
        assertNull(state.loadFailure)
    }

    @Test
    fun `GIVEN Request fails WHEN Init THEN the failure is shown`() {
        agentRepository.setError(true)
        val state = MyAgentsListViewModel(hoYoLabAgentUseCase).uiState.value
        assertEquals(HoYoLabLoadFailure.Retryable, state.loadFailure)
        assertFalse(state.isLoading)
        assertEquals(emptyList(), state.agentsList)
    }

    @Test
    fun `GIVEN Load failed WHEN Retry succeeds THEN the list replaces the failure`() {
        agentRepository.setError(true)
        val viewModel = MyAgentsListViewModel(hoYoLabAgentUseCase)

        agentRepository.setError(false)
        viewModel.onAction(MyAgentsListAction.Retry)

        val state = viewModel.uiState.value
        assertNull(state.loadFailure)
        assertEquals(stubMyAgentsList, state.agentsList)
    }

    @Test
    fun `GIVEN Credential is gone WHEN Init THEN relinking is asked for instead of a retry`() = runTest {
        credentialStore.delete(stubHoYoLabAccountEntity.uid)
        val state = MyAgentsListViewModel(hoYoLabAgentUseCase).uiState.value
        assertEquals(HoYoLabLoadFailure.RelinkRequired, state.loadFailure)
    }

    @Test
    fun `GIVEN Account row is gone WHEN Init THEN loading ends with relinking asked for`() = runTest {
        accountDao.deleteAccount(stubHoYoLabAccountEntity.uid)
        val state = MyAgentsListViewModel(hoYoLabAgentUseCase).uiState.value
        assertFalse(state.isLoading)
        assertEquals(HoYoLabLoadFailure.RelinkRequired, state.loadFailure)
    }
}

/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package root

import MainDispatcherTest
import feature.redeem.data.push.FakePushTopicClient
import feature.redeem.domain.RedeemNotificationUseCase
import feature.redeem.model.RedeemMessage
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeLanguageUseCase
import feature.setting.domain.ThemeUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first

class MainContainerViewModelTest : MainDispatcherTest() {
    // The ViewModel starts out dark, so the stored preference has to be light for the assertion
    // below to prove that `onStart` actually observed it.
    private val preferencesRepository = FakePreferenceRepository(isDarkTheme = false)
    private val themeUseCase = ThemeUseCase(preferencesRepository)
    private val pushClient = FakePushTopicClient()
    private val viewModel =
        MainContainerViewModel(
            themeUseCase,
            RedeemNotificationUseCase(preferencesRepository, pushClient, FakeLanguageUseCase(), isLive = false)
        )

    @Test
    fun `Init Data Success`() = runViewModelTest {
        val isDark = viewModel.isDark.first()
        assertFalse(isDark)
    }

    @Test
    fun `Set Dark Theme`() = runViewModelTest {
        viewModel.setIsDarkTheme(true)
        assertTrue(preferencesRepository.getIsDarkTheme().first())
    }

    @Test
    fun `Launch syncs the redeem-code push topic`() = runViewModelTest {
        // Turned on earlier, but the subscribe never went through (e.g. offline).
        preferencesRepository.redeemNotificationEnabled.value = true
        MainContainerViewModel(
            themeUseCase,
            RedeemNotificationUseCase(preferencesRepository, pushClient, FakeLanguageUseCase(), isLive = false)
        )
        assertEquals(setOf("redeem_codes_en_dev"), pushClient.subscribedTopics)
    }

    @Test
    fun `First launch offers notifications and accepting turns them on`() = runViewModelTest {
        assertTrue(viewModel.isNotificationPromptVisible.first { it })
        viewModel.closeNotificationPrompt()
        viewModel.enableNotification()
        assertFalse(viewModel.isNotificationPromptVisible.first { !it })
        assertEquals(setOf("redeem_codes_en_dev"), pushClient.subscribedTopics)
        assertEquals(RedeemMessage.NotificationOn, viewModel.notificationMessage.value)

        viewModel.consumeNotificationMessage()
        assertNull(viewModel.notificationMessage.value)
    }

    @Test
    fun `Declining the offer subscribes to nothing and is remembered`() = runViewModelTest {
        assertTrue(viewModel.isNotificationPromptVisible.first { it })
        viewModel.closeNotificationPrompt()
        assertFalse(viewModel.isNotificationPromptVisible.first { !it })
        assertTrue(preferencesRepository.redeemNotificationAsked.value)
        assertTrue(pushClient.calls.isEmpty())
    }

    @Test
    fun `Accepting without a connection reports the failure`() = runViewModelTest {
        pushClient.isError = true
        viewModel.enableNotification()
        assertEquals(RedeemMessage.NotificationFailed, viewModel.notificationMessage.value)
        assertFalse(preferencesRepository.redeemNotificationEnabled.value)
    }
}

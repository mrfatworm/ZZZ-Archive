/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package feature.redeem.presentation

import MainDispatcherTest
import feature.feedback.data.FakeGoogleDocRepository
import feature.redeem.data.database.FakeRedeemCodesDao
import feature.redeem.data.push.FakePushTopicClient
import feature.redeem.data.push.PUSH_TOPIC_TIMEOUT
import feature.redeem.data.repository.RedeemCodeRepositoryImpl
import feature.redeem.domain.RedeemCodeUseCase
import feature.redeem.domain.RedeemNotificationUseCase
import feature.redeem.domain.ReportRedeemCodeUseCase
import feature.redeem.model.RedeemMessage
import feature.redeem.model.ReportMode
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeAppInfoUseCase
import feature.setting.domain.FakeLanguageUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import network.FakeZzzHttp

@OptIn(ExperimentalTime::class)
class RedeemCodesViewModelTest : MainDispatcherTest() {
    private val httpClient = FakeZzzHttp()
    private val dao = FakeRedeemCodesDao(emptyList())
    private val preferences = FakePreferenceRepository()
    private val now = Instant.parse("2026-12-02T12:00:00+08:00")
    private val googleDocRepository = FakeGoogleDocRepository()
    private val pushClient = FakePushTopicClient()

    private val viewModel =
        RedeemCodesViewModel(
            RedeemCodeUseCase(RedeemCodeRepositoryImpl(httpClient, dao), preferences, now = { now }),
            ReportRedeemCodeUseCase(googleDocRepository, FakeAppInfoUseCase(), FakeLanguageUseCase()),
            RedeemNotificationUseCase(preferences, pushClient, FakeLanguageUseCase(), isLive = false)
        )

    @Test
    fun `Init loads codes from the asset repo`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(listOf("3BRINGER1202", "ZZZFOREVER"), state.redeemCodes.map { it.code })
        assertFalse(state.isLoading)
        assertFalse(state.hasError)
    }

    @Test
    fun `Init error with nothing cached reports the error and retry recovers`() = runViewModelTest {
        httpClient.setError(true)
        viewModel.uiState.first()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasError)

        httpClient.setError(false)
        viewModel.onAction(RedeemCodesAction.Retry)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.hasError)
        assertEquals(2, viewModel.uiState.value.redeemCodes.size)
    }

    @Test
    fun `Mark a code as redeemed`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        viewModel.onAction(RedeemCodesAction.ChangeRedeemed("3BRINGER1202", true))
        advanceUntilIdle()
        assertEquals(setOf("3BRINGER1202"), preferences.redeemedCodes.value)
        assertTrue(viewModel.uiState.value.redeemCodes.single { it.code == "3BRINGER1202" }.isRedeemed)
    }

    @Test
    fun `Report invalid codes through the feedback form`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        viewModel.onAction(RedeemCodesAction.OpenReportDialog)
        viewModel.onAction(RedeemCodesAction.ChangeReportSelection("ZZZFOREVER"))
        viewModel.onAction(RedeemCodesAction.ChangeReportSelection("3BRINGER1202"))
        viewModel.onAction(RedeemCodesAction.SubmitReport)
        advanceUntilIdle()

        // List order, not tap order, so the sheet reads the way the screen did.
        assertEquals(listOf("文本、內容錯誤" to "[兌換碼無效] 3BRINGER1202, ZZZFOREVER"), googleDocRepository.submissions)
        val state = viewModel.uiState.value
        assertNull(state.reportDialog)
        assertEquals(setOf("3BRINGER1202", "ZZZFOREVER"), state.reportedCodes)
        assertEquals(RedeemMessage.ReportSent, state.message)

        viewModel.onAction(RedeemCodesAction.ConsumeMessage)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `A failed report keeps the dialog and its selection`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        googleDocRepository.setError(true)
        viewModel.onAction(RedeemCodesAction.OpenReportDialog)
        viewModel.onAction(RedeemCodesAction.ChangeReportSelection("ZZZFOREVER"))
        viewModel.onAction(RedeemCodesAction.SubmitReport)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(setOf("ZZZFOREVER"), state.reportDialog?.selectedCodes)
        assertFalse(state.reportDialog!!.isSubmitting)
        assertEquals(RedeemMessage.ReportFailed, state.message)
        assertTrue(state.reportedCodes.isEmpty())
    }

    @Test
    fun `Submitting with nothing selected sends nothing`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        viewModel.onAction(RedeemCodesAction.OpenReportDialog)
        viewModel.onAction(RedeemCodesAction.SubmitReport)
        advanceUntilIdle()
        assertTrue(googleDocRepository.submissions.isEmpty())
    }

    @Test
    fun `Report a new code with a note`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        viewModel.onAction(RedeemCodesAction.OpenReportDialog)
        viewModel.onAction(RedeemCodesAction.ChangeReportMode(ReportMode.New))
        viewModel.onAction(RedeemCodesAction.ChangeNewCode(" newcode35 "))
        viewModel.onAction(RedeemCodesAction.ChangeNewCodeNote("菲林×60 from livestream"))
        viewModel.onAction(RedeemCodesAction.SubmitReport)
        advanceUntilIdle()

        assertEquals(listOf("建議" to "[新兌換碼] NEWCODE35｜菲林×60 from livestream"), googleDocRepository.submissions)
        assertNull(viewModel.uiState.value.reportDialog)
        assertEquals(RedeemMessage.ReportSent, viewModel.uiState.value.message)
    }

    @Test
    fun `A new code already on the list or malformed is not sent`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        viewModel.onAction(RedeemCodesAction.OpenReportDialog)
        viewModel.onAction(RedeemCodesAction.ChangeReportMode(ReportMode.New))
        viewModel.onAction(RedeemCodesAction.ChangeNewCode("zzzforever"))
        viewModel.onAction(RedeemCodesAction.SubmitReport)
        viewModel.onAction(RedeemCodesAction.ChangeNewCode("NOT A CODE"))
        viewModel.onAction(RedeemCodesAction.SubmitReport)
        advanceUntilIdle()

        assertTrue(googleDocRepository.submissions.isEmpty())
        assertEquals(ReportMode.New, viewModel.uiState.value.reportDialog?.mode)
    }

    @Test
    fun `Turn notifications on and off`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        viewModel.onAction(RedeemCodesAction.ChangeNotification(true))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isNotificationEnabled)
        assertEquals(setOf("redeem_codes_en_dev"), pushClient.subscribedTopics)
        assertEquals(RedeemMessage.NotificationOn, viewModel.uiState.value.message)

        viewModel.onAction(RedeemCodesAction.ChangeNotification(false))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isNotificationEnabled)
        assertTrue(pushClient.subscribedTopics.isEmpty())
        assertEquals(RedeemMessage.NotificationOff, viewModel.uiState.value.message)
    }

    @Test
    fun `A failed subscribe reports the failure and stays off`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        pushClient.isError = true
        viewModel.onAction(RedeemCodesAction.ChangeNotification(true))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isNotificationEnabled)
        assertEquals(RedeemMessage.NotificationFailed, viewModel.uiState.value.message)
    }

    @Test
    fun `The bell waits for the subscribe and ignores taps meanwhile`() = runViewModelTest {
        viewModel.uiState.first()
        advanceUntilIdle()
        pushClient.holdResults = true
        viewModel.onAction(RedeemCodesAction.ChangeNotification(true))
        viewModel.onAction(RedeemCodesAction.ChangeNotification(true))
        assertTrue(viewModel.uiState.value.isNotificationChanging)
        assertFalse(viewModel.uiState.value.isNotificationEnabled)
        assertNull(viewModel.uiState.value.message)

        pushClient.releaseResults()
        assertFalse(viewModel.uiState.value.isNotificationChanging)
        assertTrue(viewModel.uiState.value.isNotificationEnabled)
        assertEquals(listOf("subscribe:redeem_codes_en_dev"), pushClient.calls)
    }

    @Test
    fun `A subscribe that never answers reports the failure`() = runViewModelTest {
        // Stays subscribed like the screen does: the timeout is as long as uiState outlives its last subscriber.
        backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        pushClient.holdResults = true
        viewModel.onAction(RedeemCodesAction.ChangeNotification(true))
        testDispatcher.scheduler.advanceTimeBy(PUSH_TOPIC_TIMEOUT)
        testDispatcher.scheduler.runCurrent()
        assertFalse(viewModel.uiState.value.isNotificationChanging)
        assertFalse(viewModel.uiState.value.isNotificationEnabled)
        assertEquals(RedeemMessage.NotificationFailed, viewModel.uiState.value.message)
    }
}

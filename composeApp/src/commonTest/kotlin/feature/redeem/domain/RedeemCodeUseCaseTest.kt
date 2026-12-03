/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package feature.redeem.domain

import feature.redeem.data.database.FakeRedeemCodesDao
import feature.redeem.data.database.RedeemCodeEntity
import feature.redeem.data.database.stubPermanentRedeemCodeEntity
import feature.redeem.data.repository.RedeemCodeRepositoryImpl
import feature.setting.data.FakePreferenceRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import network.FakeZzzHttp

@OptIn(ExperimentalTime::class)
class RedeemCodeUseCaseTest {
    private val now = Instant.parse("2026-12-02T12:00:00+08:00")

    private fun limited(
        code: String,
        expiresAt: String?,
        addedAt: String = "2026-12-01T00:00:00Z"
    ) = RedeemCodeEntity(
        code = code,
        type = "limited",
        rewards = "[]",
        servers = "[]",
        expiresAtEpochMillis = expiresAt?.let { Instant.parse(it).toEpochMilliseconds() },
        addedAtEpochMillis = Instant.parse(addedAt).toEpochMilliseconds()
    )

    private val dao =
        FakeRedeemCodesDao(
            listOf(
                stubPermanentRedeemCodeEntity,
                limited("EXPIRED", "2026-12-02T11:00:00+08:00"),
                limited("LATER", "2026-12-10T00:00:00+08:00"),
                limited("SOON", "2026-12-02T23:59:00+08:00"),
                limited("UNKNOWN", null)
            )
        )
    private val preferences = FakePreferenceRepository()
    private val useCase =
        RedeemCodeUseCase(RedeemCodeRepositoryImpl(FakeZzzHttp(), dao), preferences, now = { now })

    @Test
    fun `Expired codes are hidden and limited ones come first by expiry before permanent`() = runTest {
        val result = useCase.invoke().first()
        assertEquals(listOf("SOON", "LATER", "UNKNOWN", "ZZZFOREVER"), result.map { it.code })
    }

    @Test
    fun `Redeemed codes sink below every code still to redeem`() = runTest {
        useCase.setRedeemed("SOON", true)
        val result = useCase.invoke().first()
        assertEquals(listOf("LATER", "UNKNOWN", "ZZZFOREVER", "SOON"), result.map { it.code })
        assertEquals(true, result.last().isRedeemed)
    }

    @Test
    fun `Unmarking a code restores it`() = runTest {
        useCase.setRedeemed("SOON", true)
        useCase.setRedeemed("SOON", false)
        assertEquals(emptySet(), preferences.redeemedCodes.value)
    }

    @Test
    fun `The first take records the list without announcing it`() = runTest {
        assertEquals(emptyList(), useCase.takeUnannouncedCodes())
        assertEquals(setOf("ZZZFOREVER", "LATER", "SOON", "UNKNOWN"), preferences.announcedRedeemCodes.value)
    }

    @Test
    fun `Later takes return only new codes that are not redeemed`() = runTest {
        preferences.announcedRedeemCodes.value = setOf("ZZZFOREVER")
        useCase.setRedeemed("UNKNOWN", true)
        assertEquals(listOf("SOON", "LATER"), useCase.takeUnannouncedCodes().map { it.code })
        assertEquals(emptyList(), useCase.takeUnannouncedCodes())
    }

    @Test
    fun `A code drops off once it expires while the list is observed`() = runTest {
        var clock = now
        val ticking =
            RedeemCodeUseCase(RedeemCodeRepositoryImpl(FakeZzzHttp(), dao), preferences, now = { clock })
        val lists = mutableListOf<List<String>>()
        backgroundScope.launch { ticking.invoke().collect { codes -> lists += codes.map { it.code } } }
        runCurrent()
        assertEquals(listOf("SOON", "LATER", "UNKNOWN", "ZZZFOREVER"), lists.last())
        // Past SOON's 23:59 expiry, with no write to the database or preferences in between.
        clock = Instant.parse("2026-12-03T00:00:00+08:00")
        advanceTimeBy(61.seconds)
        assertEquals(listOf("LATER", "UNKNOWN", "ZZZFOREVER"), lists.last())
    }
}

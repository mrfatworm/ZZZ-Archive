/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data

import feature.redeem.data.database.FakeRedeemCodesDao
import feature.redeem.data.repository.RedeemCodeRepositoryImpl
import feature.redeem.model.RedeemCodeResponse
import feature.redeem.model.RedeemCodesResponse
import feature.redeem.model.stubRedeemCodesResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import network.FakeZzzHttp

class RedeemCodeRepositoryTest {
    private val httpClient = FakeZzzHttp()
    private val database = FakeRedeemCodesDao()
    private val repository = RedeemCodeRepositoryImpl(httpClient, database)

    @Test
    fun `WHEN Request redeem codes success THEN DB holds the remote list`() = runTest {
        val result = repository.requestAndUpdateRedeemCodesDB()
        assertTrue(result.isSuccess)
        assertEquals(
            listOf("ZZZFOREVER", "3BRINGER1202").sorted(),
            repository.getRedeemCodes().first().map { it.code }.sorted()
        )
    }

    @Test
    fun `WHEN A code is removed from the remote list THEN it is removed from DB`() = runTest {
        httpClient.redeemCodesResponse =
            RedeemCodesResponse(listOf(stubRedeemCodesResponse.redeemCodes.last()))
        repository.requestAndUpdateRedeemCodesDB()
        assertEquals(listOf("3BRINGER1202"), repository.getRedeemCodes().first().map { it.code })
    }

    @Test
    fun `WHEN The remote list has a malformed entry THEN only that entry is dropped`() = runTest {
        httpClient.redeemCodesResponse =
            RedeemCodesResponse(
                stubRedeemCodesResponse.redeemCodes +
                    RedeemCodeResponse(code = "BAD CODE", addedAt = "2026-12-01T00:00:00Z") +
                    RedeemCodeResponse(code = "BADDATE", addedAt = "yesterday")
            )
        repository.requestAndUpdateRedeemCodesDB()
        assertEquals(2, repository.getRedeemCodes().first().size)
    }

    @Test
    fun `WHEN Request redeem codes error THEN keep the cached list`() = runTest {
        httpClient.setError(true)
        val result = repository.requestAndUpdateRedeemCodesDB()
        assertTrue(result.isFailure)
        assertEquals(listOf("ZZZFOREVER"), repository.getRedeemCodes().first().map { it.code })
    }
}

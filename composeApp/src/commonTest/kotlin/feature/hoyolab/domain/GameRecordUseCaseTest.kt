/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.domain

import feature.hoyolab.data.credential.FakeHoYoLabCredentialStore
import feature.hoyolab.data.database.FakeHoYoLabAccountDao
import feature.hoyolab.data.database.stubHoYoLabAccountEntity
import feature.hoyolab.data.repository.FakeHoYoLabConfigRepository
import feature.hoyolab.model.stubGameRecordResponse
import feature.hoyolab.model.stubSignResponse
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeLanguageUseCase
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class GameRecordUseCaseTest {
    private val hoYoLabRepository = FakeHoYoLabConfigRepository()
    private val accountDao = FakeHoYoLabAccountDao()
    private val preferencesRepository = FakePreferenceRepository()
    private val credentialStore = FakeHoYoLabCredentialStore()
    private val languageUseCase = FakeLanguageUseCase()
    private val useCase =
        GameRecordUseCase(
            hoYoLabConfigRepository = hoYoLabRepository,
            accountDao = accountDao,
            preferencesRepository = preferencesRepository,
            credentialStore = credentialStore,
            languageUseCase = languageUseCase
        )

    @BeforeTest
    fun `Insert account to database`() = runTest {
        accountDao.insertAccount(stubHoYoLabAccountEntity.copy(uid = 1300051361))
        preferencesRepository.setDefaultHoYoLabAccountUid(1300051361)
    }

    @Test
    fun `Get game record periodically success`() = runTest {
        val result = useCase.getGameRecordPeriodically(1).first()
        assertEquals(Result.success(stubGameRecordResponse.data), result)
    }

    @Test
    fun `GIVEN Migration finished WHEN Credential is missing THEN account is unlinked`() = runTest {
        preferencesRepository.setHoYoLabCredentialsMigrated(true)
        credentialStore.delete(1300051361)

        val result = useCase.getGameRecordPeriodically(1).first()

        assertIs<MissingHoYoLabCredentialException>(result.exceptionOrNull())
        assertFalse(accountDao.getAccountList().first().any { it.uid == 1300051361 })
    }

    @Test
    fun `GIVEN Another account is linked WHEN Default account is unlinked THEN it becomes the default`() = runTest {
        preferencesRepository.setHoYoLabCredentialsMigrated(true)
        credentialStore.delete(1300051361)

        useCase.getGameRecordPeriodically(1).first()

        assertEquals(stubHoYoLabAccountEntity.uid, preferencesRepository.getDefaultHoYoLabAccountUid().first())
    }

    @Test
    fun `GIVEN No other account is linked WHEN Default account is unlinked THEN there is no default`() = runTest {
        preferencesRepository.setHoYoLabCredentialsMigrated(true)
        accountDao.deleteAccount(stubHoYoLabAccountEntity.uid)
        credentialStore.delete(1300051361)

        useCase.getGameRecordPeriodically(1).first()

        assertEquals(0, preferencesRepository.getDefaultHoYoLabAccountUid().first())
    }

    @Test
    fun `GIVEN Migration not finished WHEN Credential is missing THEN account is kept for the retry`() = runTest {
        preferencesRepository.setHoYoLabCredentialsMigrated(false)
        credentialStore.delete(1300051361)

        val result = useCase.getGameRecordPeriodically(1).first()

        assertIs<MissingHoYoLabCredentialException>(result.exceptionOrNull())
        assertTrue(accountDao.getAccountList().first().any { it.uid == 1300051361 })
        assertEquals(1300051361, preferencesRepository.getDefaultHoYoLabAccountUid().first())
    }

    @Test
    fun `Sign success`() = runTest {
        val result = useCase.sign()
        assertEquals(Result.success(stubSignResponse), result)
    }

    @Test
    fun `Get default uid success`() = runTest {
        val result = useCase.getDefaultUid().first()
        assertEquals(1300051361, result)
    }

    @Test
    fun `Get default ho yo lab account success`() = runTest {
        val result = useCase.getDefaultHoYoLabAccount(1300051361).first()
        assertEquals(1300051361, result?.uid)
    }
}

/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.domain

import feature.hoyolab.data.credential.FakeHoYoLabCredentialStore
import feature.hoyolab.data.crypto.FakeZzzCrypto
import feature.hoyolab.data.database.stubHoYoLabAccountEntity
import feature.hoyolab.data.repository.FakeHoYoLabConfigRepository
import feature.setting.data.FakePreferenceRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class HoYoLabCredentialMigrationUseCaseTest {
    private val hoYoLabConfigRepository = FakeHoYoLabConfigRepository()
    private val credentialStore = FakeHoYoLabCredentialStore(initialCredentials = emptyMap())
    private val legacyCrypto = FakeZzzCrypto()
    private val preferencesRepository = FakePreferenceRepository()
    private val useCase =
        HoYoLabCredentialMigrationUseCase(
            hoYoLabConfigRepository = hoYoLabConfigRepository,
            credentialStore = credentialStore,
            legacyCrypto = legacyCrypto,
            preferencesRepository = preferencesRepository,
            hoYoLabManageUseCase =
                HoYoLabManageUseCase(hoYoLabConfigRepository, credentialStore, preferencesRepository)
        )

    @Test
    fun `Move the stored credentials into the credential store`() = runTest {
        val result = useCase.migrateIfNeeded()

        assertEquals(0, result.droppedAccounts)
        assertNotNull(credentialStore.read(123456789))
        assertTrue(preferencesRepository.getHoYoLabCredentialsMigrated().first())
    }

    @Test
    fun `Blank the columns the credentials came out of`() = runTest {
        useCase.migrateIfNeeded()

        val account = hoYoLabConfigRepository.getAllAccountsFromDB().first().first()
        assertEquals(0, account.lToken.size)
        assertEquals(0, account.ltUid.size)
    }

    @Test
    fun `GIVEN the migration already ran WHEN migrating THEN do nothing`() = runTest {
        preferencesRepository.setHoYoLabCredentialsMigrated(true)

        val result = useCase.migrateIfNeeded()

        assertEquals(0, result.droppedAccounts)
        assertNull(credentialStore.read(123456789))
    }

    @Test
    fun `GIVEN an earlier run already moved the account WHEN migrating again THEN leave it alone`() = runTest {
        // What an interrupted pass leaves behind: columns blanked, flag never set.
        hoYoLabConfigRepository.clearLegacyCredentialsInDB(123456789)

        val result = useCase.migrateIfNeeded()

        assertEquals(0, result.droppedAccounts)
        assertEquals(1, hoYoLabConfigRepository.getAllAccountsFromDB().first().size)
    }

    @Test
    fun `GIVEN the stored credentials cannot be decrypted WHEN migrating THEN unlink the account`() = runTest {
        legacyCrypto.setError(true)

        val result = useCase.migrateIfNeeded()

        assertEquals(1, result.droppedAccounts)
        assertNull(credentialStore.read(123456789))
        assertEquals(emptyList(), hoYoLabConfigRepository.getAllAccountsFromDB().first())
        assertTrue(preferencesRepository.getHoYoLabCredentialsMigrated().first())
    }

    @Test
    fun `GIVEN the unlinked account was the default WHEN migrating THEN there is no default`() = runTest {
        preferencesRepository.setDefaultHoYoLabAccountUid(123456789)
        legacyCrypto.setError(true)

        useCase.migrateIfNeeded()

        assertEquals(0, preferencesRepository.getDefaultHoYoLabAccountUid().first())
    }

    @Test
    fun `GIVEN the credential store refuses the write WHEN migrating THEN nothing is lost`() = runTest {
        credentialStore.failOnSave = true

        assertFailsWith<IllegalStateException> { useCase.migrateIfNeeded() }

        // The row still holds the only copy of the cookies, and the flag stays unset so the next
        // launch tries again.
        val account = hoYoLabConfigRepository.getAllAccountsFromDB().first().single()
        assertTrue(account.lToken.isNotEmpty())
        assertTrue(account.ltUid.isNotEmpty())
        assertFalse(preferencesRepository.getHoYoLabCredentialsMigrated().first())
    }

    @Test
    fun `GIVEN an earlier run failed WHEN migrating again THEN it finishes`() = runTest {
        credentialStore.failOnSave = true
        runCatching { useCase.migrateIfNeeded() }
        credentialStore.failOnSave = false

        val result = useCase.migrateIfNeeded()

        assertEquals(0, result.droppedAccounts)
        assertNotNull(credentialStore.read(123456789))
        assertTrue(preferencesRepository.getHoYoLabCredentialsMigrated().first())
    }

    @Test
    fun `GIVEN a run stopped between two accounts WHEN migrating again THEN only the rest is moved`() = runTest {
        hoYoLabConfigRepository.addLegacyAccount(stubHoYoLabAccountEntity.copy(uid = 1300051361))
        // The first account was moved and blanked before the interruption.
        credentialStore.save(123456789, FakeHoYoLabCredentialStore.STUB_CREDENTIAL)
        hoYoLabConfigRepository.clearLegacyCredentialsInDB(123456789)

        val result = useCase.migrateIfNeeded()

        assertEquals(0, result.droppedAccounts)
        assertEquals(setOf(123456789, 1300051361), credentialStore.storedUids)
        assertEquals(2, hoYoLabConfigRepository.getAllAccountsFromDB().first().size)
        assertTrue(hoYoLabConfigRepository.getAllAccountsFromDB().first().all { it.lToken.isEmpty() })
    }

    @Test
    fun `GIVEN no account is linked WHEN migrating THEN it still completes`() = runTest {
        hoYoLabConfigRepository.clearAccountList()

        val result = useCase.migrateIfNeeded()

        assertEquals(0, result.droppedAccounts)
        assertTrue(preferencesRepository.getHoYoLabCredentialsMigrated().first())
    }
}

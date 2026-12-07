/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package database

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import feature.agent.data.database.stubAgentsListItemEntity
import feature.cover.data.database.stubCoverImageListItemEntity
import feature.hoyolab.data.database.HoYoLabAccountDB
import feature.hoyolab.data.database.stubHoYoLabAccountEntity
import feature.redeem.data.database.stubPermanentRedeemCodeEntity
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * The DAOs on a real in-memory SQLite database, through the same bundled driver the app uses. The
 * hand-written Fake DAOs in `commonTest` stand in for these everywhere else, so this is where the
 * SQL itself, and what the Fakes are meant to imitate, gets checked.
 *
 * It lives in `desktopTest` because `commonTest` also runs as an Android host test, where Room
 * needs a `Context` that a plain JVM test does not have.
 */
class RoomDaoTest {
    private val cacheDb =
        Room.inMemoryDatabaseBuilder<ZzzCacheDB>().setDriver(BundledSQLiteDriver()).build()
    private val accountDb =
        Room.inMemoryDatabaseBuilder<HoYoLabAccountDB>().setDriver(BundledSQLiteDriver()).build()

    @AfterTest
    fun close() {
        cacheDb.close()
        accountDb.close()
    }

    @Test
    fun `Writing an agent again replaces it`() = runTest {
        val dao = cacheDb.agentsListDao
        dao.setAgentsList(listOf(stubAgentsListItemEntity.copy(id = 1, name = "Old")))
        dao.setAgentsList(listOf(stubAgentsListItemEntity.copy(id = 1, name = "New")))

        assertEquals(listOf("New"), dao.getAgentsList().first().map { it.name })
    }

    @Test
    fun `Agents missing from the new list are pruned`() = runTest {
        val dao = cacheDb.agentsListDao
        dao.setAgentsList((1..3).map { stubAgentsListItemEntity.copy(id = it) })

        dao.deleteAgentsExcept(listOf(1, 3))

        assertEquals(listOf(1, 3), dao.getAgentsList().first().map { it.id })
    }

    @Test
    fun `Cover images missing from the new list are pruned`() = runTest {
        val dao = cacheDb.coverImagesListDao
        dao.setCoverImagesList((1..3).map { stubCoverImageListItemEntity.copy(id = it) })

        dao.deleteCoverImagesExcept(listOf(2))

        assertEquals(listOf(2), dao.getCoverImagesList().first().map { it.id })
    }

    @Test
    fun `Redeem codes missing from the new list are pruned`() = runTest {
        val dao = cacheDb.redeemCodesDao
        dao.setRedeemCodes(listOf("A", "B").map { stubPermanentRedeemCodeEntity.copy(code = it) })

        dao.deleteRedeemCodesExcept(listOf("B"))

        assertEquals(listOf("B"), dao.getRedeemCodes().first().map { it.code })
    }

    @Test
    fun `A missing account reads as null`() = runTest {
        assertNull(accountDb.hoYoLabAccountDao.getAccount(42).first())
    }

    @Test
    fun `Linking an account again replaces its row`() = runTest {
        val dao = accountDb.hoYoLabAccountDao
        dao.insertAccount(stubHoYoLabAccountEntity)
        dao.insertAccount(stubHoYoLabAccountEntity.copy(level = 60))

        assertEquals(listOf(60), dao.getAccountList().first().map { it.level })
    }

    @Test
    fun `Clearing the legacy credentials blanks both columns and nothing else`() = runTest {
        val dao = accountDb.hoYoLabAccountDao
        dao.insertAccount(stubHoYoLabAccountEntity)

        dao.clearLegacyCredentials(stubHoYoLabAccountEntity.uid)

        val account = assertNotNull(dao.getAccount(stubHoYoLabAccountEntity.uid).first())
        assertEquals(0, account.lToken.size)
        assertEquals(0, account.ltUid.size)
        assertEquals(stubHoYoLabAccountEntity.nickName, account.nickName)
        assertEquals(stubHoYoLabAccountEntity.region, account.region)
    }

    @Test
    fun `Deleting an account that is not there does nothing`() = runTest {
        val dao = accountDb.hoYoLabAccountDao
        dao.insertAccount(stubHoYoLabAccountEntity)

        dao.deleteAccount(42)

        assertEquals(1, dao.getAccountList().first().size)
    }
}

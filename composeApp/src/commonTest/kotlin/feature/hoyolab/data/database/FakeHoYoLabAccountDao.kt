/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.data.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FakeHoYoLabAccountDao : HoYoLabAccountDao {
    private val accountList = mutableListOf(stubHoYoLabAccountEntity)

    // REPLACE on the primary key, like the real DAO.
    override suspend fun insertAccount(account: HoYoLabAccountEntity) {
        accountList.removeAll { it.uid == account.uid }
        accountList.add(account)
    }

    // A copy, like the snapshot Room hands out: callers iterate it while deleting rows.
    override fun getAccountList(): Flow<List<HoYoLabAccountEntity>> = flow {
        emit(accountList.toList())
    }

    // Null for a missing row, like Room.
    override fun getAccount(uid: Int): Flow<HoYoLabAccountEntity?> = flow {
        emit(accountList.firstOrNull { it.uid == uid })
    }

    override suspend fun clearLegacyCredentials(uid: Int) {
        val index = accountList.indexOfFirst { it.uid == uid }
        if (index >= 0) {
            accountList[index] = accountList[index].copy(lToken = ByteArray(0), ltUid = ByteArray(0))
        }
    }

    override suspend fun deleteAccount(uid: Int) {
        accountList.removeAll { it.uid == uid }
    }

    override suspend fun deleteAccountList() {
        accountList.clear()
    }
}

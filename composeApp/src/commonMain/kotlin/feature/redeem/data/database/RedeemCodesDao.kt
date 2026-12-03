/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RedeemCodesDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setRedeemCodes(redeemCodes: List<RedeemCodeEntity>)

    @Query("SELECT * FROM RedeemCodeEntity")
    fun getRedeemCodes(): Flow<List<RedeemCodeEntity>>

    /** Drops the codes the asset repo no longer lists, after [setRedeemCodes] wrote the rest. */
    @Query("DELETE FROM RedeemCodeEntity WHERE code NOT IN (:codes)")
    suspend fun deleteRedeemCodesExcept(codes: List<String>)
}

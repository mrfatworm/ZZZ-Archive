/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.cover.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CoverImagesListDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setCoverImagesList(coverImagesList: List<CoverImageListItemEntity>)

    @Query("SELECT * FROM CoverImageListItemEntity")
    fun getCoverImagesList(): Flow<List<CoverImageListItemEntity>>

    /** Drops the covers the asset repo no longer lists, after [setCoverImagesList] wrote the rest. */
    @Query("DELETE FROM CoverImageListItemEntity WHERE id NOT IN (:ids)")
    suspend fun deleteCoverImagesExcept(ids: List<Int>)

    @Query("DELETE FROM CoverImageListItemEntity")
    suspend fun deleteCoverImagesList()
}

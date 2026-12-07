/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.cover.data.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FakeCoverImagesListDao : CoverImagesListDao {
    private val coverImagesList = mutableListOf(stubCoverImageListItemEntity)

    // REPLACE on the primary key, like the real DAO: rows that are not in the new list stay.
    override suspend fun setCoverImagesList(coverImagesList: List<CoverImageListItemEntity>) {
        val newIds = coverImagesList.map { it.id }
        this.coverImagesList.removeAll { it.id in newIds }
        this.coverImagesList.addAll(coverImagesList)
    }

    override suspend fun deleteCoverImagesExcept(ids: List<Int>) {
        coverImagesList.removeAll { it.id !in ids }
    }

    override fun getCoverImagesList(): Flow<List<CoverImageListItemEntity>> = flow {
        emit(coverImagesList)
    }

    override suspend fun deleteCoverImagesList() {
        coverImagesList.clear()
    }
}

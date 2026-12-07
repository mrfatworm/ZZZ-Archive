/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.cover.data.repository

import feature.cover.data.database.CoverImageListItemEntity
import feature.cover.data.database.CoverImagesListDao
import feature.cover.data.mapper.toCoverImageListItemEntity
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import network.ZzzHttp

class CoverImageRepositoryImpl(private val httpClient: ZzzHttp, private val database: CoverImagesListDao) :
    CoverImageRepository {
    override suspend fun getCoverImagesList(): Flow<List<CoverImageListItemEntity>> {
        val cachedCoverImageList = database.getCoverImagesList()
        if (cachedCoverImageList.first().isEmpty()) {
            requestAndUpdateCoverImagesListDB()
        }
        return database.getCoverImagesList()
    }

    override suspend fun requestAndUpdateCoverImagesListDB(): Result<Unit> = try {
        val result = httpClient.requestCoverImage()
        val entities = result.coverImages.map { it.toCoverImageListItemEntity() }
        // Write first, prune second: a cover the asset repo dropped must not linger in the cache,
        // and the table never passes through an empty state on the way. An empty list is taken
        // for a bad publish, not for every cover being gone, and prunes nothing.
        database.setCoverImagesList(entities)
        if (entities.isNotEmpty()) {
            database.deleteCoverImagesExcept(entities.map { it.id })
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

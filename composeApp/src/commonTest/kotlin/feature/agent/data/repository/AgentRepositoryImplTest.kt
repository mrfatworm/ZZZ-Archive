/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.agent.data.repository

import feature.agent.data.database.FakeAgentListDao
import feature.agent.data.database.stubAgentsListItemEntity
import feature.agent.model.AgentsListResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import network.FakeZzzHttp

class AgentRepositoryImplTest {
    private val httpClient = FakeZzzHttp()
    private val agentsListDao = FakeAgentListDao()
    private val repository = AgentRepositoryImpl(httpClient, agentsListDao)
    // Remote: 3 agents, Local: 1 agent

    @Test
    fun `WHEN Get agents list success THEN return local DB`() = runTest {
        val result = repository.getAgentsList().first()
        assertEquals(1, result.size)
    }

    @Test
    fun `WHEN Request agents list success THEN return updated DB`() = runTest {
        repository.requestAndUpdateAgentsListDB()
        val result = repository.getAgentsList().first()
        assertEquals(3, result.size)
    }

    @Test
    fun `GIVEN Local agent is gone from remote WHEN Request agents list THEN it is dropped`() = runTest {
        agentsListDao.setAgentsList(listOf(stubAgentsListItemEntity.copy(id = 999)))
        repository.requestAndUpdateAgentsListDB()
        val result = repository.getAgentsList().first()
        assertEquals(setOf(3, 4, 16), result.map { it.id }.toSet())
    }

    @Test
    fun `GIVEN Remote agents list is empty WHEN Request agents list THEN local DB is kept`() = runTest {
        httpClient.agentsListResponse = AgentsListResponse(agents = emptyList())
        repository.requestAndUpdateAgentsListDB()
        val result = repository.getAgentsList().first()
        assertEquals(1, result.size)
    }

    @Test
    fun `GIVEN Agents list DB is empty WHEN Get agents list THEN Auto request and return updated DB`() = runTest {
        agentsListDao.deleteAgentsList()
        val result = repository.getAgentsList().first()
        assertEquals(3, result.size)
    }

    @Test
    fun `WHEN Request agents list error THEN return local DB`() = runTest {
        httpClient.setError(true)
        val result = repository.getAgentsList().first()
        assertEquals(1, result.size)
    }

    @Test
    fun `GIVEN Agents list DB is empty WHEN Request agents list error THEN return empty DB`() = runTest {
        httpClient.setError(true)
        agentsListDao.deleteAgentsList()
        val result = repository.getAgentsList().first()
        assertEquals(0, result.size)
    }
}

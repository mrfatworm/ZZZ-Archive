/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.agent.data.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FakeAgentListDao : AgentsListDao {
    private val agentsList = mutableListOf(stubAgentsListItemEntity)

    // REPLACE on the primary key, like the real DAO: rows that are not in the new list stay.
    override suspend fun setAgentsList(agentsList: List<AgentsListItemEntity>) {
        val newIds = agentsList.map { it.id }
        this.agentsList.removeAll { it.id in newIds }
        this.agentsList.addAll(agentsList)
    }

    override suspend fun deleteAgentsExcept(ids: List<Int>) {
        agentsList.removeAll { it.id !in ids }
    }

    override fun getAgentsList(): Flow<List<AgentsListItemEntity>> = flow {
        emit(agentsList)
    }

    override suspend fun deleteAgentsList() {
        agentsList.clear()
    }
}

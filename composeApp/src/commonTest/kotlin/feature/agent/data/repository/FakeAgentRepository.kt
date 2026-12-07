/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.agent.data.repository

import feature.agent.model.AgentListItem
import feature.agent.model.stubAgentsList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAgentRepository : AgentRepository {
    private var isError = false

    var requestAndUpdateAgentsListDBCount = 0
        private set

    fun setError(isError: Boolean) {
        this.isError = isError
    }

    /** Emits again when set, the way the DAO flow does after a refresh wrote to Room. */
    val agentsList = MutableStateFlow(stubAgentsList)

    override suspend fun getAgentsList(): Flow<List<AgentListItem>> = agentsList

    override suspend fun requestAndUpdateAgentsListDB(): Result<Unit> {
        requestAndUpdateAgentsListDBCount++
        return if (isError) {
            Result.failure(Exception())
        } else {
            Result.success(Unit)
        }
    }
}

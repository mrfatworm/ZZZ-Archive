/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.agent.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import database.UpdateDatabaseUseCase
import feature.agent.domain.AgentsListUseCase
import feature.agent.model.AgentsListState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AgentsListViewModel(
    private val agentsListUseCase: AgentsListUseCase,
    private val updateDatabaseUseCase: UpdateDatabaseUseCase
) : ViewModel() {
    private var agentsListJob: Job? = null

    private var _uiState = MutableStateFlow(AgentsListState())
    val uiState = _uiState
        .onStart {
            updateAgentsList()
            observeAgentsList()
        }
        .stateIn(
            viewModelScope,
            started = SharingStarted.WhileSubscribed(15000L),
            initialValue = _uiState.value
        )

    private fun updateAgentsList() {
        viewModelScope.launch {
            updateDatabaseUseCase.updateAgentsList()
        }
    }

    private fun observeAgentsList() {
        agentsListJob?.cancel()
        agentsListJob =
            viewModelScope.launch {
                agentsListUseCase.invoke().collect { agentsList ->
                    // Room re-emits on every refresh: the lists on screen have to go through the
                    // filter again, or the chips stay selected over an unfiltered list.
                    _uiState.update { currentState ->
                        currentState
                            .copy(
                                agentsList = agentsList,
                                factionsList = agentsListUseCase.getFactionsList(agentsList)
                            ).withFilteredLists()
                    }
                }
            }
    }

    fun onAction(action: AgentsListAction) {
        when (action) {
            is AgentsListAction.ChangeRarityFilter -> {
                _uiState.update {
                    it.copy(selectedRarity = action.rarities)
                }
                filterAgentsList()
            }

            is AgentsListAction.ChangeAttributeFilter -> {
                _uiState.update {
                    it.copy(selectedAttributes = action.attributes)
                }
                filterAgentsList()
            }

            is AgentsListAction.ChangeSpecialtyFilter -> {
                _uiState.update {
                    it.copy(selectedSpecialties = action.specialties)
                }
                filterAgentsList()
            }

            is AgentsListAction.ChangeFactionFilter -> {
                val factionId = action.factionId
                _uiState.update {
                    it.copy(selectedFactionId = if (it.selectedFactionId == factionId) 0 else factionId)
                }
                filterAgentsList()
            }

            is AgentsListAction.ClearFilter -> {
                _uiState.update {
                    it.copy(
                        selectedRarity = emptySet(),
                        selectedAttributes = emptySet(),
                        selectedSpecialties = emptySet(),
                        selectedFactionId = 0
                    )
                }
                filterAgentsList()
            }

            is AgentsListAction.ClickAgent -> {}

            AgentsListAction.ClickBack -> {}

            is AgentsListAction.ClickGallery -> {}
        }
    }

    private fun filterAgentsList() {
        _uiState.update { it.withFilteredLists() }
    }

    private fun AgentsListState.withFilteredLists(): AgentsListState {
        val filteredAgents =
            agentsListUseCase.filterAgentsList(
                agentsList,
                selectedRarity,
                selectedAttributes,
                selectedSpecialties,
                selectedFactionId
            )
        return copy(
            highlightAgentsList = filteredAgents.filter { it.isHighlight },
            filteredAgentsList = filteredAgents.filterNot { it.isHighlight }
        )
    }
}

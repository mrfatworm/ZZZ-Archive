package feature.hoyolab.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import feature.hoyolab.domain.HoYoLabAgentUseCase
import feature.hoyolab.model.MyAgentsListState
import feature.hoyolab.model.toHoYoLabLoadFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MyAgentsListViewModel(private val hoYoLabAgentUseCase: HoYoLabAgentUseCase) : ViewModel() {
    private val _uiState = MutableStateFlow(MyAgentsListState())
    val uiState = _uiState.asStateFlow()

    init {
        loadAgentsList()
    }

    fun onAction(action: MyAgentsListAction) {
        when (action) {
            MyAgentsListAction.Retry -> loadAgentsList()
            is MyAgentsListAction.ClickAgent -> {}
            MyAgentsListAction.ClickBack -> {}
        }
    }

    private fun loadAgentsList() {
        _uiState.update { it.copy(isLoading = true, loadFailure = null) }
        viewModelScope.launch {
            hoYoLabAgentUseCase.getAgentsList().fold(
                onSuccess = { agentsList ->
                    _uiState.update { it.copy(agentsList = agentsList, isLoading = false) }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, loadFailure = error.toHoYoLabLoadFailure()) }
                }
            )
        }
    }
}

package feature.hoyolab.model

data class MyAgentsListState(
    val agentsList: List<MyAgentListItem> = emptyList(),
    val isLoading: Boolean = true,
    val loadFailure: HoYoLabLoadFailure? = null
)

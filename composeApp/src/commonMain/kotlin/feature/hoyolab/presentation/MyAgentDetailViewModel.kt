/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import feature.hoyolab.domain.HoYoLabAgentUseCase
import feature.hoyolab.domain.HoYoLabPreferenceUseCase
import feature.hoyolab.model.agent.EquipPlanProperty
import feature.hoyolab.model.agent.MyAgentDetailEquipPlan
import feature.hoyolab.model.agent.MyAgentDetailState
import feature.hoyolab.model.agent.ShareMessage
import feature.hoyolab.model.toHoYoLabLoadFailure
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import ui.navigation.Screen
import utils.share.ImageShareHandler
import utils.share.ShareOutcome
import utils.todayIsoDate

class MyAgentDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val hoYoLabAgentUseCase: HoYoLabAgentUseCase,
    private val hoYoLabPreferenceUseCase: HoYoLabPreferenceUseCase,
    private val imageShareHandler: ImageShareHandler
) : ViewModel() {
    private val agentId: Int = checkNotNull(savedStateHandle.toRoute<Screen.MyAgentDetail>().id)

    private val _uiState = MutableStateFlow(MyAgentDetailState(canSaveImage = imageShareHandler.canSave))
    val uiState = _uiState.asStateFlow()

    init {
        loadAgentDetail()
        viewModelScope.launch {
            getDefaultUid()
        }
    }

    private fun loadAgentDetail() {
        _uiState.update { it.copy(isLoading = true, loadFailure = null) }
        viewModelScope.launch {
            updateMyAgentDetailFromHoYoLab()
        }
    }

    fun onAction(action: MyAgentDetailAction) {
        when (action) {
            MyAgentDetailAction.ClickBack -> {}

            MyAgentDetailAction.Retry -> loadAgentDetail()

            is MyAgentDetailAction.ConfirmEditImage -> {
                _uiState.update { state ->
                    state.copy(
                        showUid = action.showUid,
                        isCustomImage = action.isCustom,
                        customImgUrl = if (action.isCustom) action.imageUrl else "",
                        customImgAuthor = if (action.isCustom) action.author else "",
                        hasBlurBackground = if (action.isCustom) action.hasBlurBackground else false,
                        adjustMode = action.isCustom
                    )
                }
            }

            MyAgentDetailAction.AdjustImageDone -> {
                _uiState.update { state ->
                    state.copy(adjustMode = false)
                }
            }

            is MyAgentDetailAction.SelectSkin -> {
                _uiState.update { state ->
                    state.copy(selectedSkinId = action.skinId)
                }
            }

            is MyAgentDetailAction.SetShowUid -> {
                _uiState.update { state -> state.copy(showUid = action.showUid) }
            }

            is MyAgentDetailAction.SetShareDriveDetails -> {
                _uiState.update { state ->
                    state.copy(shareOptions = state.shareOptions.copy(showDriveDetails = action.showDriveDetails))
                }
            }

            is MyAgentDetailAction.SetShareDarkTheme -> {
                _uiState.update { state ->
                    state.copy(shareOptions = state.shareOptions.copy(isDarkTheme = action.isDarkTheme))
                }
            }

            is MyAgentDetailAction.ShareCard -> deliverCard { imageShareHandler.share(action.png, shareFileName()) }

            is MyAgentDetailAction.SaveCard -> deliverCard { imageShareHandler.save(action.png, shareFileName()) }

            MyAgentDetailAction.DismissShareMessage -> {
                _uiState.update { state -> state.copy(shareMessage = null) }
            }
        }
    }

    private fun deliverCard(deliver: suspend () -> Result<ShareOutcome>) {
        viewModelScope.launch {
            val message =
                deliver().fold(
                    onSuccess = { outcome ->
                        when (outcome) {
                            ShareOutcome.Shared, ShareOutcome.Cancelled -> null
                            ShareOutcome.Copied -> ShareMessage.Copied
                            ShareOutcome.Saved -> ShareMessage.Saved
                        }
                    },
                    onFailure = { ShareMessage.Failed }
                )
            _uiState.update { state -> state.copy(shareMessage = message) }
        }
    }

    private fun shareFileName(): String = "zzz-archive-agent-${_uiState.value.agentDetail.id}-${todayIsoDate()}.png"

    private suspend fun updateMyAgentDetailFromHoYoLab() {
        hoYoLabAgentUseCase.getAgentDetail(agentId).fold(onSuccess = {
            val planProperties =
                if (it.equipPlanInfo is MyAgentDetailEquipPlan.MyAgentEquipPlan &&
                    it.equipPlanInfo.planEffectivePropertyList.isNotEmpty()
                ) {
                    it.equipPlanInfo.planEffectivePropertyList.map { property ->
                        EquipPlanProperty(
                            id = property.id,
                            name = property.name,
                            fullName = property.fullName,
                            systemId = property.systemId,
                            isSelect = property.isSelect
                        )
                    }
                } else {
                    if (it.equipPlanInfo is MyAgentDetailEquipPlan.MyAgentEquipPlan) {
                        it.equipPlanInfo.gameDefaultPropertyList.map { property ->
                            EquipPlanProperty(
                                id = property.id,
                                name = property.name,
                                fullName = property.fullName,
                                systemId = property.systemId,
                                isSelect = property.isSelect
                            )
                        }
                    } else {
                        emptyList()
                    }
                }
            val defaultSkinId = (it.skins.firstOrNull { skin -> skin.isOriginal } ?: it.skins.firstOrNull())?.id ?: 0
            _uiState.update { state ->
                state.copy(
                    agentDetail = it,
                    planProperties = planProperties,
                    selectedSkinId = defaultSkinId,
                    isLoading = false
                )
            }
        }, onFailure = {
            _uiState.update { state ->
                state.copy(isLoading = false, loadFailure = it.toHoYoLabLoadFailure())
            }
        })
    }

    private suspend fun getDefaultUid() {
        hoYoLabPreferenceUseCase.getDefaultHoYoLabAccountUid().collect {
            _uiState.update { state ->
                state.copy(uid = it.toString())
            }
        }
    }
}

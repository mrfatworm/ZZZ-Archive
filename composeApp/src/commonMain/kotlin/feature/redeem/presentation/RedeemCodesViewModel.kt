/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import feature.redeem.domain.RedeemCodeUseCase
import feature.redeem.domain.RedeemNotificationUseCase
import feature.redeem.domain.ReportRedeemCodeUseCase
import feature.redeem.model.RedeemCodesState
import feature.redeem.model.RedeemMessage
import feature.redeem.model.ReportDialogState
import feature.redeem.model.ReportMode
import feature.redeem.model.newCodeProblem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RedeemCodesViewModel(
    private val redeemCodeUseCase: RedeemCodeUseCase,
    private val reportRedeemCodeUseCase: ReportRedeemCodeUseCase,
    private val redeemNotificationUseCase: RedeemNotificationUseCase
) : ViewModel() {
    private var redeemCodesJob: Job? = null
    private var notificationJob: Job? = null

    private val _uiState = MutableStateFlow(RedeemCodesState())
    val uiState = _uiState
        .onStart {
            observeRedeemCodes()
            observeNotificationEnabled()
            // Codes come and go within a day, so every visit asks the asset repo again instead
            // of trusting the cache the way the agent list does.
            updateRedeemCodes()
        }
        .stateIn(
            viewModelScope,
            started = SharingStarted.WhileSubscribed(15000L),
            initialValue = _uiState.value
        )

    private fun observeRedeemCodes() {
        redeemCodesJob?.cancel()
        redeemCodesJob =
            viewModelScope.launch {
                redeemCodeUseCase.invoke().collect { redeemCodes ->
                    _uiState.update { it.copy(redeemCodes = redeemCodes) }
                }
            }
    }

    private fun observeNotificationEnabled() {
        notificationJob?.cancel()
        notificationJob =
            viewModelScope.launch {
                combine(
                    redeemNotificationUseCase.isEnabled(),
                    redeemNotificationUseCase.isChanging
                ) { isEnabled, isChanging -> isEnabled to isChanging }
                    .collect { (isEnabled, isChanging) ->
                        _uiState.update {
                            it.copy(isNotificationEnabled = isEnabled, isNotificationChanging = isChanging)
                        }
                    }
            }
    }

    private fun changeNotification(enabled: Boolean) {
        if (redeemNotificationUseCase.isChanging.value) return
        viewModelScope.launch {
            val succeeded = redeemNotificationUseCase.setEnabled(enabled)
            val message = when {
                !succeeded -> RedeemMessage.NotificationFailed
                enabled -> RedeemMessage.NotificationOn
                else -> RedeemMessage.NotificationOff
            }
            _uiState.update { it.copy(message = message) }
        }
    }

    private fun updateRedeemCodes() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = redeemCodeUseCase.updateRedeemCodes()
            _uiState.update { it.copy(isLoading = false, hasError = result.isFailure) }
        }
    }

    private fun submitReport() {
        val state = _uiState.value
        val dialog = state.reportDialog ?: return
        if (dialog.isSubmitting) return
        val listedCodes = state.redeemCodes.map { it.code }
        // Keep invalid codes in list order so the report reads the way the screen did.
        val invalidCodes = listedCodes.filter { it in dialog.selectedCodes }
        val newCode = dialog.newCode.trim().uppercase()
        when (dialog.mode) {
            ReportMode.Invalid -> if (invalidCodes.isEmpty()) return
            ReportMode.New -> if (dialog.newCodeProblem(listedCodes) != null) return
        }
        _uiState.update { it.copy(reportDialog = dialog.copy(isSubmitting = true)) }
        viewModelScope.launch {
            val result = when (dialog.mode) {
                ReportMode.Invalid -> reportRedeemCodeUseCase.reportInvalid(invalidCodes)
                ReportMode.New -> reportRedeemCodeUseCase.reportNew(newCode, dialog.newCodeNote)
            }
            _uiState.update { current ->
                if (result.isSuccess) {
                    val reported = if (dialog.mode == ReportMode.Invalid) invalidCodes else emptyList()
                    current.copy(
                        reportDialog = null,
                        reportedCodes = current.reportedCodes + reported,
                        message = RedeemMessage.ReportSent
                    )
                } else {
                    // Keep the dialog and what was entered so the user can try again.
                    current.copy(
                        reportDialog = current.reportDialog?.copy(isSubmitting = false),
                        message = RedeemMessage.ReportFailed
                    )
                }
            }
        }
    }

    fun onAction(action: RedeemCodesAction) {
        when (action) {
            is RedeemCodesAction.ChangeRedeemed -> {
                viewModelScope.launch {
                    redeemCodeUseCase.setRedeemed(action.code, action.isRedeemed)
                }
            }

            RedeemCodesAction.Retry -> updateRedeemCodes()

            RedeemCodesAction.OpenReportDialog -> {
                _uiState.update { it.copy(reportDialog = ReportDialogState()) }
            }

            RedeemCodesAction.DismissReportDialog -> {
                _uiState.update { if (it.reportDialog?.isSubmitting == true) it else it.copy(reportDialog = null) }
            }

            is RedeemCodesAction.ChangeReportSelection -> updateReportDialog { dialog ->
                val selected = dialog.selectedCodes
                val code = action.code
                dialog.copy(selectedCodes = if (code in selected) selected - code else selected + code)
            }

            is RedeemCodesAction.ChangeReportMode -> updateReportDialog { it.copy(mode = action.mode) }

            is RedeemCodesAction.ChangeNewCode -> updateReportDialog {
                it.copy(newCode = action.value.take(MAX_CODE_LENGTH))
            }

            is RedeemCodesAction.ChangeNewCodeNote -> updateReportDialog {
                it.copy(newCodeNote = action.value.take(MAX_NOTE_LENGTH))
            }

            RedeemCodesAction.SubmitReport -> submitReport()

            is RedeemCodesAction.ChangeNotification -> changeNotification(action.enabled)

            RedeemCodesAction.ConsumeMessage -> {
                _uiState.update { it.copy(message = null) }
            }

            // Clipboard and browser are composition locals, so the Screen handles these two.
            is RedeemCodesAction.CopyCode -> {}

            is RedeemCodesAction.OpenRedemptionPage -> {}
        }
    }

    private fun updateReportDialog(transform: (ReportDialogState) -> ReportDialogState) {
        _uiState.update { state ->
            val dialog = state.reportDialog ?: return@update state
            if (dialog.isSubmitting) state else state.copy(reportDialog = transform(dialog))
        }
    }

    companion object {
        private const val MAX_CODE_LENGTH = 32
        private const val MAX_NOTE_LENGTH = 200
    }
}

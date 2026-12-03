/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.presentation

import feature.redeem.model.ReportMode

sealed interface RedeemCodesAction {
    data class CopyCode(val code: String) : RedeemCodesAction

    data class OpenRedemptionPage(val code: String) : RedeemCodesAction

    data class ChangeRedeemed(val code: String, val isRedeemed: Boolean) : RedeemCodesAction

    data object Retry : RedeemCodesAction

    data object OpenReportDialog : RedeemCodesAction

    data object DismissReportDialog : RedeemCodesAction

    data class ChangeReportMode(val mode: ReportMode) : RedeemCodesAction

    data class ChangeReportSelection(val code: String) : RedeemCodesAction

    data class ChangeNewCode(val value: String) : RedeemCodesAction

    data class ChangeNewCodeNote(val value: String) : RedeemCodesAction

    data object SubmitReport : RedeemCodesAction

    data object ConsumeMessage : RedeemCodesAction

    /** Turning on goes through the Screen first, which asks the OS for permission. */
    data class ChangeNotification(val enabled: Boolean) : RedeemCodesAction
}

/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.model

data class RedeemCodesState(
    val redeemCodes: List<RedeemCode> = emptyList(),
    val isLoading: Boolean = false,
    /** The last refresh failed. Only surfaced when there is nothing cached to show instead. */
    val hasError: Boolean = false,
    val reportDialog: ReportDialogState? = null,
    /** Codes already reported invalid this session, so the dialog does not offer them twice. */
    val reportedCodes: Set<String> = emptySet(),
    val isNotificationEnabled: Boolean = false,
    /** Waiting for a notification change to go through, which can take seconds on a bad network. */
    val isNotificationChanging: Boolean = false,
    /** One-shot outcome to show in a snackbar, cleared once the screen has shown it. */
    val message: RedeemMessage? = null
)

enum class ReportMode { Invalid, New }

data class ReportDialogState(
    val mode: ReportMode = ReportMode.Invalid,
    val selectedCodes: Set<String> = emptySet(),
    val newCode: String = "",
    val newCodeNote: String = "",
    val isSubmitting: Boolean = false
)

enum class RedeemMessage {
    ReportSent,
    ReportFailed,
    NotificationOn,
    NotificationOff,
    NotificationFailed
}

/** Why a typed-in new code cannot be sent yet; null when it can. */
enum class NewCodeProblem { Empty, InvalidFormat, AlreadyListed }

fun ReportDialogState.newCodeProblem(listedCodes: Collection<String>): NewCodeProblem? {
    val code = newCode.trim().uppercase()
    return when {
        code.isEmpty() -> NewCodeProblem.Empty
        !isValidRedeemCode(code) -> NewCodeProblem.InvalidFormat
        code in listedCodes -> NewCodeProblem.AlreadyListed
        else -> null
    }
}

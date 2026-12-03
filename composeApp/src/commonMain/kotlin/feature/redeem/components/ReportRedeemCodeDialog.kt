/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import feature.redeem.model.NewCodeProblem
import feature.redeem.model.RedeemCode
import feature.redeem.model.ReportDialogState
import feature.redeem.model.ReportMode
import feature.redeem.model.newCodeProblem
import feature.redeem.presentation.RedeemCodesAction
import org.jetbrains.compose.resources.stringResource
import ui.components.ZzzTextFiled
import ui.components.buttons.ZzzPrimaryButton
import ui.components.chips.ZzzFilterChip
import ui.components.dialogs.BasicDialog
import ui.components.dialogs.DialogTopBar
import ui.theme.AppTheme
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.redeem_report_code_already_listed
import zzzarchive.composeapp.generated.resources.redeem_report_code_hint
import zzzarchive.composeapp.generated.resources.redeem_report_code_invalid_format
import zzzarchive.composeapp.generated.resources.redeem_report_invalid_description
import zzzarchive.composeapp.generated.resources.redeem_report_new_description
import zzzarchive.composeapp.generated.resources.redeem_report_note_hint
import zzzarchive.composeapp.generated.resources.redeem_report_submit
import zzzarchive.composeapp.generated.resources.redeem_report_title
import zzzarchive.composeapp.generated.resources.redeem_report_type_invalid
import zzzarchive.composeapp.generated.resources.redeem_report_type_new

/** Laid out like the other app dialogs: padded top bar, padded content, one full-width action. */
@Composable
fun ReportRedeemCodeDialog(
    codes: List<RedeemCode>,
    reportedCodes: Set<String>,
    dialogState: ReportDialogState,
    onAction: (RedeemCodesAction) -> Unit
) {
    val dismiss = { onAction(RedeemCodesAction.DismissReportDialog) }
    val listedCodes = codes.map { it.code }
    val newCodeProblem = dialogState.newCodeProblem(listedCodes)
    BasicDialog(onDismissRequest = dismiss) {
        Column {
            DialogTopBar(
                modifier = Modifier.padding(horizontal = AppTheme.spacing.s400, vertical = AppTheme.spacing.s350),
                title = stringResource(Res.string.redeem_report_title),
                onDismiss = dismiss
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = AppTheme.spacing.s400),
                verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s400)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300)) {
                    ZzzFilterChip(
                        text = stringResource(Res.string.redeem_report_type_invalid),
                        selected = dialogState.mode == ReportMode.Invalid
                    ) {
                        onAction(RedeemCodesAction.ChangeReportMode(ReportMode.Invalid))
                    }
                    ZzzFilterChip(
                        text = stringResource(Res.string.redeem_report_type_new),
                        selected = dialogState.mode == ReportMode.New
                    ) {
                        onAction(RedeemCodesAction.ChangeReportMode(ReportMode.New))
                    }
                }
                when (dialogState.mode) {
                    ReportMode.Invalid -> InvalidCodesContent(codes, reportedCodes, dialogState, onAction)
                    ReportMode.New -> NewCodeContent(dialogState, newCodeProblem, onAction)
                }
            }
            ZzzPrimaryButton(
                modifier = Modifier.fillMaxWidth().padding(AppTheme.spacing.s400),
                text = stringResource(Res.string.redeem_report_submit),
                enabled = !dialogState.isSubmitting &&
                    when (dialogState.mode) {
                        ReportMode.Invalid -> dialogState.selectedCodes.isNotEmpty()
                        ReportMode.New -> newCodeProblem == null
                    }
            ) {
                onAction(RedeemCodesAction.SubmitReport)
            }
        }
    }
}

@Composable
private fun InvalidCodesContent(
    codes: List<RedeemCode>,
    reportedCodes: Set<String>,
    dialogState: ReportDialogState,
    onAction: (RedeemCodesAction) -> Unit
) {
    DescriptionText(stringResource(Res.string.redeem_report_invalid_description))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300)
    ) {
        // A code already reported this session is left out: a second report of the same code
        // would only be a duplicate row in the sheet.
        codes.filterNot { it.code in reportedCodes }.forEach { code ->
            ZzzFilterChip(
                text = code.code,
                selected = code.code in dialogState.selectedCodes
            ) {
                onAction(RedeemCodesAction.ChangeReportSelection(code.code))
            }
        }
    }
}

@Composable
private fun NewCodeContent(
    dialogState: ReportDialogState,
    problem: NewCodeProblem?,
    onAction: (RedeemCodesAction) -> Unit
) {
    DescriptionText(stringResource(Res.string.redeem_report_new_description))
    // "Empty" is not worth a red message: the disabled button already says so.
    val showProblem = problem == NewCodeProblem.InvalidFormat || problem == NewCodeProblem.AlreadyListed
    Column(verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s200)) {
        ZzzTextFiled(
            modifier = Modifier.fillMaxWidth(),
            hint = stringResource(Res.string.redeem_report_code_hint),
            value = dialogState.newCode,
            onValueChange = { onAction(RedeemCodesAction.ChangeNewCode(it)) },
            isError = showProblem,
            maxLines = 1,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
        )
        if (showProblem) {
            Text(
                text = stringResource(
                    if (problem == NewCodeProblem.AlreadyListed) {
                        Res.string.redeem_report_code_already_listed
                    } else {
                        Res.string.redeem_report_code_invalid_format
                    }
                ),
                color = AppTheme.colors.alert,
                style = AppTheme.typography.labelMedium
            )
        }
    }
    ZzzTextFiled(
        modifier = Modifier.fillMaxWidth(),
        hint = stringResource(Res.string.redeem_report_note_hint),
        value = dialogState.newCodeNote,
        onValueChange = { onAction(RedeemCodesAction.ChangeNewCodeNote(it)) },
        maxLines = 3
    )
}

@Composable
private fun DescriptionText(text: String) {
    Text(
        text = text,
        color = AppTheme.colors.onSurfaceVariant,
        style = AppTheme.typography.bodyMedium
    )
}

/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import feature.redeem.components.RedeemCodesCard
import feature.redeem.components.ReportRedeemCodeDialog
import feature.redeem.components.textRes
import feature.redeem.model.RedeemCodesState
import feature.redeem.model.redemptionUrl
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import ui.components.buttons.ZzzIconButton
import ui.components.buttons.ZzzOutlineButton
import ui.theme.AppTheme
import ui.theme.LocalSnackbarController
import ui.utils.horizontalSafePadding
import ui.utils.openUriSafe
import ui.utils.plainTextClipEntry
import ui.utils.rememberNotificationPermissionRequester
import ui.utils.verticalSafePadding
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.ic_notifications
import zzzarchive.composeapp.generated.resources.ic_notifications_off
import zzzarchive.composeapp.generated.resources.redeem_code_copied
import zzzarchive.composeapp.generated.resources.redeem_load_failed
import zzzarchive.composeapp.generated.resources.redeem_no_codes
import zzzarchive.composeapp.generated.resources.redeem_notify_permission_denied
import zzzarchive.composeapp.generated.resources.redeem_notify_turn_off
import zzzarchive.composeapp.generated.resources.redeem_notify_turn_on
import zzzarchive.composeapp.generated.resources.redeem_report
import zzzarchive.composeapp.generated.resources.retry

@Composable
fun RedeemCodesScreen() {
    val viewModel: RedeemCodesViewModel = koinViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val uriHandler = LocalUriHandler.current
    val snackbarController = LocalSnackbarController.current
    val coroutineScope = rememberCoroutineScope()
    val permissionRequester = rememberNotificationPermissionRequester()
    RedeemCodesContent(
        uiState = uiState,
        onAction = { action ->
            when (action) {
                is RedeemCodesAction.CopyCode -> {
                    coroutineScope.launch {
                        clipboard.setClipEntry(plainTextClipEntry(action.code))
                        snackbarController.showSnackbar(getString(Res.string.redeem_code_copied, action.code))
                    }
                }

                is RedeemCodesAction.OpenRedemptionPage -> {
                    uriHandler.openUriSafe(redemptionUrl(action.code))
                }

                is RedeemCodesAction.ChangeNotification -> {
                    if (!action.enabled) {
                        viewModel.onAction(action)
                    } else {
                        coroutineScope.launch {
                            if (permissionRequester.request()) {
                                viewModel.onAction(action)
                            } else {
                                snackbarController.showSnackbar(getString(Res.string.redeem_notify_permission_denied))
                            }
                        }
                    }
                }

                else -> viewModel.onAction(action)
            }
        }
    )
    LaunchedEffect(uiState.message) {
        val message = uiState.message ?: return@LaunchedEffect
        snackbarController.showSnackbar(getString(message.textRes))
        viewModel.onAction(RedeemCodesAction.ConsumeMessage)
    }
}

@Composable
fun RedeemCodesContent(
    uiState: RedeemCodesState,
    onAction: (RedeemCodesAction) -> Unit
) {
    val verticalPadding = verticalSafePadding()
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontalSafePadding())
                .padding(top = verticalPadding.calculateTopPadding()),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300)
    ) {
        // Outside the list on purpose: turning on notifications or reporting a new code matters
        // most exactly when the list is empty or failed to load.
        RedeemCodesHeader(uiState = uiState, onAction = onAction)
        if (uiState.redeemCodes.isEmpty()) {
            RedeemCodesPlaceholder(modifier = Modifier.weight(1f), uiState = uiState, onAction = onAction)
        } else {
            // One list at every width: each row is short enough that a second column would only
            // split the "most urgent first" order across two places.
            // The bottom padding scrolls with the list: outside it, it would be an empty strip that
            // makes the bottom bar look taller and takes its height from the list.
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = verticalPadding.calculateBottomPadding())
            ) {
                RedeemCodesCard(codes = uiState.redeemCodes, onAction = onAction)
            }
        }
    }
    uiState.reportDialog?.let { dialogState ->
        ReportRedeemCodeDialog(
            codes = uiState.redeemCodes,
            reportedCodes = uiState.reportedCodes,
            dialogState = dialogState,
            onAction = onAction
        )
    }
}

@Composable
private fun RedeemCodesHeader(
    uiState: RedeemCodesState,
    onAction: (RedeemCodesAction) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val enabled = uiState.isNotificationEnabled
        Box {
            ZzzIconButton(
                iconRes = if (enabled) Res.drawable.ic_notifications else Res.drawable.ic_notifications_off,
                contentDescriptionRes =
                    if (enabled) Res.string.redeem_notify_turn_off else Res.string.redeem_notify_turn_on,
                tint = if (enabled) AppTheme.colors.primary else AppTheme.colors.onSurfaceVariant,
                enabled = !uiState.isNotificationChanging
            ) {
                onAction(RedeemCodesAction.ChangeNotification(!enabled))
            }
            if (uiState.isNotificationChanging) {
                CircularProgressIndicator(
                    modifier = Modifier.matchParentSize(),
                    color = AppTheme.colors.primary,
                    strokeWidth = AppTheme.size.border * 2
                )
            }
        }
        ZzzOutlineButton(text = stringResource(Res.string.redeem_report)) {
            onAction(RedeemCodesAction.OpenReportDialog)
        }
    }
}

@Composable
private fun RedeemCodesPlaceholder(
    modifier: Modifier,
    uiState: RedeemCodesState,
    onAction: (RedeemCodesAction) -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        when {
            uiState.isLoading -> CircularProgressIndicator(color = AppTheme.colors.primary)

            uiState.hasError -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s400)
            ) {
                PlaceholderText(stringResource(Res.string.redeem_load_failed))
                ZzzOutlineButton(text = stringResource(Res.string.retry)) {
                    onAction(RedeemCodesAction.Retry)
                }
            }

            else -> PlaceholderText(stringResource(Res.string.redeem_no_codes))
        }
    }
}

@Composable
private fun PlaceholderText(text: String) {
    Text(
        modifier = Modifier.fillMaxWidth(),
        text = text,
        color = AppTheme.colors.onSurfaceVariant,
        style = AppTheme.typography.bodyMedium,
        textAlign = TextAlign.Center
    )
}

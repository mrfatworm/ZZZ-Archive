/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import ui.components.dialogs.DoubleActionDialog
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.redeem_notify_prompt
import zzzarchive.composeapp.generated.resources.redeem_notify_prompt_accept
import zzzarchive.composeapp.generated.resources.redeem_notify_prompt_decline

/**
 * Offers redeem-code notifications at first launch. Asked in the app before the OS dialog, because
 * iOS shows its own only once and Android stops showing it after two refusals.
 */
@Composable
fun RedeemNotificationPrompt(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    DoubleActionDialog(
        text = stringResource(Res.string.redeem_notify_prompt),
        primaryActionText = stringResource(Res.string.redeem_notify_prompt_accept),
        secondaryActionText = stringResource(Res.string.redeem_notify_prompt_decline),
        onPrimaryAction = onAccept,
        onSecondaryAction = onDecline,
        onDismiss = onDecline
    )
}

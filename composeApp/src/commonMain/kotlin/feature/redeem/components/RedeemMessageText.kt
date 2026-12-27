/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.components

import feature.redeem.model.RedeemMessage
import org.jetbrains.compose.resources.StringResource
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.redeem_notify_failed
import zzzarchive.composeapp.generated.resources.redeem_notify_off_message
import zzzarchive.composeapp.generated.resources.redeem_notify_on_message
import zzzarchive.composeapp.generated.resources.redeem_report_failed
import zzzarchive.composeapp.generated.resources.redeem_report_sent

/** The snackbar text for this outcome. */
val RedeemMessage.textRes: StringResource
    get() = when (this) {
        RedeemMessage.ReportSent -> Res.string.redeem_report_sent
        RedeemMessage.ReportFailed -> Res.string.redeem_report_failed
        RedeemMessage.NotificationOn -> Res.string.redeem_notify_on_message
        RedeemMessage.NotificationOff -> Res.string.redeem_notify_off_message
        RedeemMessage.NotificationFailed -> Res.string.redeem_notify_failed
    }

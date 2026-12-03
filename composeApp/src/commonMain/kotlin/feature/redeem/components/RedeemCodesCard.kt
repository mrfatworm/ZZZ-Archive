/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import feature.redeem.model.RedeemCode
import feature.redeem.model.RedeemCodeType
import feature.redeem.presentation.RedeemCodesAction
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import ui.components.cards.ContentCard
import ui.theme.AppTheme
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.ic_check_circle
import zzzarchive.composeapp.generated.resources.ic_copy
import zzzarchive.composeapp.generated.resources.ic_link
import zzzarchive.composeapp.generated.resources.redeem_copy
import zzzarchive.composeapp.generated.resources.redeem_days_left
import zzzarchive.composeapp.generated.resources.redeem_expires_at
import zzzarchive.composeapp.generated.resources.redeem_expiry_unknown
import zzzarchive.composeapp.generated.resources.redeem_hours_left
import zzzarchive.composeapp.generated.resources.redeem_less_than_an_hour_left
import zzzarchive.composeapp.generated.resources.redeem_limited
import zzzarchive.composeapp.generated.resources.redeem_mark_redeemed
import zzzarchive.composeapp.generated.resources.redeem_open_web
import zzzarchive.composeapp.generated.resources.redeem_server_only

@Composable
fun RedeemCodesCard(
    modifier: Modifier = Modifier,
    codes: List<RedeemCode>,
    onAction: (RedeemCodesAction) -> Unit
) {
    if (codes.isEmpty()) return
    ContentCard(modifier = modifier) {
        codes.forEachIndexed { index, code ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = AppTheme.spacing.s400),
                    color = AppTheme.colors.border
                )
            }
            RedeemCodeItem(redeemCode = code, onAction = onAction)
        }
    }
}

@Composable
private fun RedeemCodeItem(
    redeemCode: RedeemCode,
    onAction: (RedeemCodesAction) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).alpha(if (redeemCode.isRedeemed) 0.5f else 1f),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s200)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300),
                verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s200),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = redeemCode.code,
                    color = AppTheme.colors.onSurface,
                    style = AppTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace)
                )
                if (redeemCode.type == RedeemCodeType.Limited) {
                    LimitedLabel()
                }
            }
            if (redeemCode.rewards.isNotEmpty()) {
                Text(
                    text = redeemCode.rewards.map { "${stringResource(it.item.nameRes)} ×${it.count}" }
                        .joinToString("・"),
                    color = AppTheme.colors.onSurfaceVariant,
                    style = AppTheme.typography.bodyMedium
                )
            }
            RedeemCodeConditions(redeemCode)
        }
        // Material reserves a 48dp touch slot around every IconButton; three in a row then read as
        // three separate controls. Dropping the reserve keeps them together as one toolbar.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RedeemIconButton(
                    iconRes = Res.drawable.ic_copy,
                    contentDescriptionRes = Res.string.redeem_copy
                ) {
                    onAction(RedeemCodesAction.CopyCode(redeemCode.code))
                }
                RedeemIconButton(
                    iconRes = Res.drawable.ic_link,
                    contentDescriptionRes = Res.string.redeem_open_web
                ) {
                    onAction(RedeemCodesAction.OpenRedemptionPage(redeemCode.code))
                }
                RedeemIconButton(
                    iconRes = Res.drawable.ic_check_circle,
                    contentDescriptionRes = Res.string.redeem_mark_redeemed,
                    tint = if (redeemCode.isRedeemed) AppTheme.colors.primary else AppTheme.colors.onSurfaceVariant
                ) {
                    onAction(RedeemCodesAction.ChangeRedeemed(redeemCode.code, !redeemCode.isRedeemed))
                }
            }
        }
    }
}

/** A bare icon with a ripple: three per row, so the circled [ui.components.buttons.ZzzIconButton] gets too busy. */
@Composable
private fun RedeemIconButton(
    iconRes: DrawableResource,
    contentDescriptionRes: StringResource,
    tint: Color = AppTheme.colors.onSurface,
    onClick: () -> Unit
) {
    IconButton(
        modifier = Modifier.size(AppTheme.size.iconButtonSmall).pointerHoverIcon(PointerIcon.Hand),
        onClick = onClick
    ) {
        Icon(
            modifier = Modifier.size(AppTheme.size.icon),
            imageVector = vectorResource(iconRes),
            contentDescription = stringResource(contentDescriptionRes),
            tint = tint
        )
    }
}

@Composable
private fun LimitedLabel() {
    Text(
        modifier =
            Modifier
                .clip(AppTheme.shape.r200)
                .background(AppTheme.colors.secondary)
                .padding(horizontal = AppTheme.spacing.s250, vertical = AppTheme.spacing.s100),
        text = stringResource(Res.string.redeem_limited),
        color = AppTheme.colors.onSecondary,
        style = AppTheme.typography.labelMedium
    )
}

@OptIn(ExperimentalTime::class)
@Composable
private fun RedeemCodeConditions(redeemCode: RedeemCode) {
    val conditions = buildList {
        if (redeemCode.servers.isNotEmpty()) {
            add(
                stringResource(
                    Res.string.redeem_server_only,
                    redeemCode.servers.joinToString(", ") { it.localName }
                )
            )
        }
        if (redeemCode.type == RedeemCodeType.Limited) {
            add(expiryText(redeemCode.expiresAt))
        }
    }
    if (conditions.isEmpty()) return
    Text(
        text = conditions.joinToString("・"),
        color = if (redeemCode.isRedeemed) AppTheme.colors.onSurfaceVariant else AppTheme.colors.primary,
        style = AppTheme.typography.labelMedium
    )
}

@OptIn(ExperimentalTime::class)
@Composable
private fun expiryText(expiresAt: Instant?): String {
    if (expiresAt == null) return stringResource(Res.string.redeem_expiry_unknown)
    val remaining = expiresAt - Clock.System.now()
    val remainingText = when {
        remaining >= 48.hours -> remaining.inWholeDays.toInt().let {
            pluralStringResource(Res.plurals.redeem_days_left, it, it)
        }

        remaining >= 1.hours -> remaining.inWholeHours.toInt().let {
            pluralStringResource(Res.plurals.redeem_hours_left, it, it)
        }

        else -> stringResource(Res.string.redeem_less_than_an_hour_left)
    }
    return "${stringResource(Res.string.redeem_expires_at, expiresAt.toLocalText())} ($remainingText)"
}

/** `yyyy/MM/dd HH:mm` in the device's zone. */
@OptIn(ExperimentalTime::class)
private fun Instant.toLocalText(): String {
    val local = toLocalDateTime(TimeZone.currentSystemDefault())
    fun Int.pad() = toString().padStart(2, '0')
    return "${local.year}/${local.month.ordinal.plus(1).pad()}/${local.day.pad()} " +
        "${local.hour.pad()}:${local.minute.pad()}"
}

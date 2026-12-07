/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.hoyolab.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import feature.hoyolab.model.HoYoLabLoadFailure
import org.jetbrains.compose.resources.stringResource
import ui.components.ErrorScreen
import ui.components.ZzzLoadingIndicator
import ui.components.buttons.ZzzOutlineButton
import ui.theme.AppTheme
import ui.utils.horizontalSafePadding
import ui.utils.verticalSafePadding
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.back
import zzzarchive.composeapp.generated.resources.hoyolab_load_failed
import zzzarchive.composeapp.generated.resources.hoyolab_relink_required
import zzzarchive.composeapp.generated.resources.loading

/** Shown in place of a HoYoLab screen whose request failed, instead of the screen with nothing in it. */
@Composable
fun HoYoLabLoadFailed(
    failure: HoYoLabLoadFailure,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    HoYoLabLoadStateBox {
        when (failure) {
            HoYoLabLoadFailure.Retryable -> ErrorScreen(
                message = stringResource(Res.string.hoyolab_load_failed),
                onAction = onRetry,
                onBack = onBack
            )

            // No retry here: it could only fail the same way again.
            HoYoLabLoadFailure.RelinkRequired -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s300, Alignment.CenterVertically)
            ) {
                Text(
                    text = stringResource(Res.string.hoyolab_relink_required),
                    textAlign = TextAlign.Center,
                    color = AppTheme.colors.onSurface,
                    style = AppTheme.typography.bodyLarge
                )
                ZzzOutlineButton(text = stringResource(Res.string.back)) {
                    onBack()
                }
            }
        }
    }
}

/**
 * The loading state stands in for the whole screen, top bar included, so it carries its own way
 * back: a slow request must not hold the user here.
 */
@Composable
fun HoYoLabLoading(onBack: () -> Unit) {
    HoYoLabLoadStateBox {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s400, Alignment.CenterVertically)
        ) {
            ZzzLoadingIndicator()
            Text(
                text = stringResource(Res.string.loading),
                color = AppTheme.colors.onSurfaceVariant,
                style = AppTheme.typography.headlineMedium
            )
            ZzzOutlineButton(text = stringResource(Res.string.back)) {
                onBack()
            }
        }
    }
}

@Composable
private fun HoYoLabLoadStateBox(content: @Composable () -> Unit) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(AppTheme.colors.surface)
                .padding(horizontalSafePadding())
                .padding(verticalSafePadding())
    ) {
        content()
    }
}

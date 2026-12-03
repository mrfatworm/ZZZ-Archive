/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package ui.components

import androidx.annotation.IntRange
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.vectorResource
import ui.theme.AppTheme
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.ic_bangboo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZzzSlider(
    modifier: Modifier,
    value: Float,
    onValueChange: (Float) -> Unit,
    @IntRange(from = 0) steps: Int = 0,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    // Material3 1.5 dropped the value-based overload that takes a custom thumb. Keep the slider
    // controlled by the caller: the state is rebuilt only when the range changes, and takes the
    // caller's `value` after each composition, as the deprecated value-based overload does. Done in
    // a SideEffect, since writing state the composition has just read would invalidate it again.
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    SideEffect { state.value = value }

    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        colors =
            SliderDefaults.colors(
                thumbColor = AppTheme.colors.primary,
                activeTrackColor = AppTheme.colors.primary,
                inactiveTrackColor = AppTheme.colors.surface,
                inactiveTickColor = AppTheme.colors.primary
            ),
        thumb = { _ ->
            Icon(
                modifier = Modifier.size(36.dp),
                imageVector = vectorResource(Res.drawable.ic_bangboo),
                contentDescription = null,
                tint = AppTheme.colors.primary
            )
        }
    )
}

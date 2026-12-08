/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import ui.utils.NavigationRailSide

/**
 * The band along one side of the window where the system stacks its own status indicators (camera,
 * clock, signal) vertically. iPhone Duo has one on the trailing side in both postures: 84pt wide
 * on the 466x678 cover screen and on the 951x669 inner screen.
 *
 * The system reports it as a horizontal safe area inset plus, from iOS 27.1,
 * `UITraitCollection.verticalBarEdge`. Its intent is that the app's own vertical bar goes on the
 * same side, so the navigation rail moves into the band and the rest of the width is content.
 *
 * `WindowInsets` cannot say this on its own. Compose only counts a horizontal safe area inset as
 * `displayCutout` in landscape, so on the cover screen the band shows up in `systemBars` alone,
 * which on an ordinary iPhone in landscape is a symmetric inset on both sides. And no inset says
 * how far down the indicators reach. The iOS shell reads all of it and reports it here; every
 * other platform leaves it null.
 *
 * @property side Which side holds the band, following layout direction.
 * @property width The safe area inset on that side.
 * @property topClearance How far from the top of the window the system's indicators reach, or null
 * when the system did not say.
 * @property column Where inside the band the system centres its indicators, or null when the
 * system did not say (iOS 27.1) or said something unusable.
 */
@Immutable
data class SystemVerticalBar(
    val side: NavigationRailSide,
    val width: Dp,
    val topClearance: Dp?,
    val column: BarColumn? = null
) {
    /**
     * The column the clock and signal are centred in. It is not the middle of the band: on iPhone
     * Duo the system leaves 24pt on the outside and 12pt on the inside.
     *
     * @property outerMargin Towards the edge of the screen.
     * @property innerMargin Towards the content.
     */
    @Immutable
    data class BarColumn(val outerMargin: Dp, val innerMargin: Dp) {
        /**
         * What to pad the band by on its outer side so that the centre of what is left is the
         * centre of the column. Zero when the column sits towards the outside instead.
         */
        val outerPadding: Dp get() = (outerMargin - innerMargin).coerceAtLeast(0.dp)

        /** The same on the side towards the content, for a column that sits towards the outside. */
        val innerPadding: Dp get() = (innerMargin - outerMargin).coerceAtLeast(0.dp)
    }

    companion object {
        /**
         * The bar the system reported, or null when there is no band to move the rail into: no
         * edge, or an edge the system prefers without having set any width aside for it.
         *
         * The column is dropped when either margin is negative or the two do not fit inside
         * [width]. While the app switcher takes its snapshot of a closed iPhone Duo the system
         * lays the app out at another size, and for that pass the two do not agree.
         */
        fun of(
            side: NavigationRailSide?,
            width: Dp,
            topClearance: Dp?,
            columnOuterMargin: Dp?,
            columnInnerMargin: Dp?
        ): SystemVerticalBar? {
            if (side == null || width <= 0.dp) return null
            val column =
                if (columnOuterMargin != null && columnInnerMargin != null &&
                    columnOuterMargin >= 0.dp && columnInnerMargin >= 0.dp &&
                    columnOuterMargin + columnInnerMargin <= width
                ) {
                    BarColumn(outerMargin = columnOuterMargin, innerMargin = columnInnerMargin)
                } else {
                    null
                }
            return SystemVerticalBar(
                side = side,
                width = width,
                topClearance = topClearance?.takeIf { it > 0.dp },
                column = column
            )
        }
    }
}

/** One scene, so one value for the app. Written by the platform shell; see `updateSystemVerticalBar`. */
internal val systemVerticalBarState = mutableStateOf<SystemVerticalBar?>(null)

/**
 * The window inset on the side of the system's vertical bar, or none where there is no bar. The
 * rail fills that inset, so whatever sits beside the rail consumes it, and whatever is laid over
 * the whole window pads by it.
 */
@Composable
fun systemVerticalBarInsets(): WindowInsets {
    val bar = AppTheme.systemVerticalBar ?: return WindowInsets(0)
    return WindowInsets.safeDrawing.only(
        if (bar.side == NavigationRailSide.End) WindowInsetsSides.End else WindowInsetsSides.Start
    )
}

/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import com.formdev.flatlaf.FlatDarkLaf
import com.formdev.flatlaf.FlatLaf
import com.formdev.flatlaf.FlatLightLaf
import java.awt.Frame
import javax.swing.UIManager
import ui.theme.AppTheme
import ui.theme.ColorScheme

// The title bar takes the app theme's colors instead of the OS's, so it reads as part of the window.
//
// macOS keeps its native traffic lights but makes the title bar transparent and lets Compose draw
// underneath it. The navigation rail runs up to the top so the traffic lights sit on it, as in a
// native sidebar; the rest of the app keeps below [windowTopInset]. WindowTitleBar lies over that
// band and carries the window dragging that the native bar can no longer receive.
// Windows/Linux have no such option, so FlatLaf draws the whole title bar (real min/max/close,
// Snap Layouts on Windows 11) and its colors are taken from the same ColorScheme the app uses.

private val isMac = System.getProperty("os.name").orEmpty().startsWith("Mac", ignoreCase = true)

// Height of a standard NSWindow title bar.
private val MAC_TITLE_BAR_HEIGHT = 28.dp

/** How far the app draws under the title bar: the whole bar on macOS, none where FlatLaf draws it. */
val windowTopInset: Dp
    get() = if (isMac) MAC_TITLE_BAR_HEIGHT else 0.dp

/**
 * Call before the first window is created: FlatLaf has to be installed before the frame exists or
 * it opens with the native frame and swaps to FlatLaf's a moment later. The dark seed matches the
 * app's default theme; [applyWindowTheme] corrects it once the stored theme is known.
 */
fun setupWindowDecorations() {
    if (isMac) {
        // Keeps Metal drawing in step with live resize, so the content that now fills the whole
        // window does not leave blank strips at the edges while it is dragged. Only Skiko 0.156 and
        // later reads it, which is Compose 1.13: on 1.12 it does nothing and the strips can show.
        System.setProperty("skiko.rendering.macos.metalSynchronousLiveResize", "true")
    } else {
        System.setProperty("flatlaf.useWindowDecorations", "true")
        FlatDarkLaf.setup()
    }
}

/**
 * Extends the content into the macOS title bar, keeping the traffic lights and hiding the title
 * text. Call during the window's first composition so it is in place before the window shows.
 */
fun ComposeWindow.extendContentIntoTitleBar() {
    if (!isMac) return
    rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
    rootPane.putClientProperty("apple.awt.fullWindowContent", true)
    rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
}

/**
 * The window's title bar, laid over the app inside its theme: keeps the native chrome in step with
 * the theme and, on macOS, makes the band under the title bar draggable.
 */
@Composable
fun FrameWindowScope.WindowTitleBar() {
    val colors = AppTheme.colors
    val isDark = AppTheme.isDark
    LaunchedEffect(window, colors, isDark) {
        window.applyWindowTheme(colors, isDark)
    }
    if (isMac) {
        WindowDraggableArea(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(MAC_TITLE_BAR_HEIGHT)
                    // WindowDraggableArea does not do the native double-click-to-zoom itself.
                    .pointerInput(window) {
                        detectTapGestures(onDoubleTap = { window.toggleMaximized() })
                    }
        ) {}
    }
}

private fun ComposeWindow.applyWindowTheme(
    colors: ColorScheme,
    isDark: Boolean
) {
    if (isMac) {
        // Traffic lights and the title bar AppKit shows in full screen follow this, not the app.
        rootPane.putClientProperty(
            "apple.awt.windowAppearance",
            if (isDark) "NSAppearanceNameDarkAqua" else "NSAppearanceNameAqua"
        )
    } else {
        // setup() reloads the UI defaults, so the colors have to be put after it and before updateUI().
        if (isDark) FlatDarkLaf.setup() else FlatLightLaf.setup()
        UIManager.put("TitlePane.background", colors.surface.toAwtColor())
        UIManager.put("TitlePane.inactiveBackground", colors.surface.toAwtColor())
        UIManager.put("TitlePane.foreground", colors.onSurface.toAwtColor())
        UIManager.put("TitlePane.inactiveForeground", colors.onSurfaceVariant.toAwtColor())
        UIManager.put("TitlePane.buttonHoverBackground", colors.surfaceContainer.toAwtColor())
        UIManager.put("TitlePane.buttonPressedBackground", colors.surfaceLow.toAwtColor())
        UIManager.put("RootPane.background", colors.surface.toAwtColor())
        FlatLaf.updateUI()
    }
    // What shows while a resize repaints, so it is the theme's background rather than white.
    background = colors.surface.toAwtColor()
}

private fun Frame.toggleMaximized() {
    extendedState =
        if (extendedState and Frame.MAXIMIZED_BOTH == Frame.MAXIMIZED_BOTH) Frame.NORMAL else Frame.MAXIMIZED_BOTH
}

private fun Color.toAwtColor(): java.awt.Color = java.awt.Color(toArgb(), false)

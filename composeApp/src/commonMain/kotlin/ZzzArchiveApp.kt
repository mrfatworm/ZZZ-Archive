/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.github.panpf.sketch.SingletonSketch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import root.InitViewModel
import ui.navigation.MainFlow
import ui.navigation.graph.RootNavGraph
import ui.theme.AppTheme
import ui.theme.LocalSnackbarController
import ui.theme.ZzzArchiveTheme
import utils.newSketch
import zzzarchive.composeapp.generated.resources.Res
import zzzarchive.composeapp.generated.resources.hoyolab_account_relink_required

/**
 * @param windowTopInset See [AppTheme.windowTopInset].
 * @param windowOverlay Desktop's window title bar, laid over the app inside the theme so it can take
 * the app's colors. Mobile has none.
 */
@Composable
fun ZzzArchiveApp(
    windowTopInset: Dp = 0.dp,
    windowOverlay: @Composable () -> Unit = {}
) {
    // Initialize the Sketch image loader singleton
    SingletonSketch.setSafe { context ->
        newSketch(context)
    }
    ZzzArchiveTheme(windowTopInset = windowTopInset, windowOverlay = windowOverlay) {
        val viewModel: InitViewModel = koinViewModel()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val themeController = AppTheme.themeController

        LaunchedEffect(uiState.isDark) {
            themeController.setTheme(uiState.isDark)
        }

        LaunchedEffect(uiState.uiScale, uiState.fontScale) {
            themeController.setUiScale(uiState.uiScale)
            themeController.setFontScale(uiState.fontScale)
        }

        // The credential migration unlinked accounts it could not carry over; they only come back
        // if the user pastes the cookies again, so say so rather than letting them fail silently.
        val snackbarController = LocalSnackbarController.current
        val relinkMessage = stringResource(Res.string.hoyolab_account_relink_required)
        LaunchedEffect(uiState.unlinkedHoYoLabAccounts) {
            if (uiState.unlinkedHoYoLabAccounts > 0) {
                snackbarController.showSnackbar(relinkMessage)
            }
        }

        val language = uiState.language
        if (!uiState.isLoading && language != null) {
            // Compose Resources reads the platform locale without observing it, so a new language
            // only shows once the tree is rebuilt. Rebuilding also drops every screen's ViewModel,
            // which refetches what it got from the network in the old language.
            key(language) {
                val viewModelStoreOwner = remember {
                    object : ViewModelStoreOwner {
                        override val viewModelStore = viewModel.contentViewModelStore(language)
                    }
                }
                DisposableEffect(viewModelStoreOwner) {
                    onDispose { viewModel.releaseContentViewModelStore(language) }
                }
                CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner) {
                    RootNavGraph(initialFlow = if (uiState.isLanguageSwitched) MainFlow.Setting else null)
                }
            }
        }
    }
}

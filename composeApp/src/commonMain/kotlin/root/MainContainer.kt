/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package root

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import ui.components.navigation.ModalNavigationDrawerContent
import ui.components.navigation.ZzzArchiveBottomNavigationBar
import ui.components.navigation.ZzzArchiveNavigationRail
import ui.navigation.MainFlow
import ui.navigation.NAV_BOTTOM_MAIN_FLOW
import ui.navigation.NAV_RAIL_MAIN_FLOW
import ui.navigation.NavActions
import ui.navigation.PendingNavigation
import ui.navigation.graph.MainNavGraph
import ui.theme.AppTheme
import ui.theme.systemVerticalBarInsets
import ui.utils.NavigationRailSide

/**
 * @param initialFlow A tab to open once this container is first shown, for a UI rebuilt on a
 * language change, so the user stays in Settings rather than landing on Home.
 */
@Composable
fun MainContainer(
    rootNavActions: NavActions,
    initialFlow: MainFlow? = null
) {
    val mainFunNavController = rememberNavController()
    val mainFunNavActions =
        remember(mainFunNavController) {
            NavActions(mainFunNavController)
        }
    val navBackStackEntry by mainFunNavController.currentBackStackEntryAsState()

    val selectedDestination = navBackStackEntry?.destination

    val coroutineScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val viewModel: MainContainerViewModel = koinViewModel()
    val isDark by viewModel.isDark.collectAsStateWithLifecycle()
    // Saveable so a configuration change, which restores the back stack anyway, does not jump back.
    var isInitialFlowOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (initialFlow != null && !isInitialFlowOpened) {
            mainFunNavActions.navigationToMainScreen(initialFlow)
        }
        isInitialFlowOpened = true
    }
    val pendingDestination by PendingNavigation.destination.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDestination) {
        pendingDestination?.let {
            mainFunNavActions.navigationToMainScreen(it)
            PendingNavigation.consume()
        }
    }
    ModalNavigationDrawer(
        drawerContent = {
            ModalNavigationDrawerContent(
                selectedMainFlow = selectedDestination,
                navigationActions = mainFunNavActions,
                onDrawerClicked = {
                    coroutineScope.launch {
                        drawerState.close()
                    }
                },
                onThemeChanged = {
                    coroutineScope.launch {
                        viewModel.setIsDarkTheme(!isDark)
                    }
                }
            )
        },
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen
    ) {
        val canNavigateBack = selectedDestination != null &&
            NAV_RAIL_MAIN_FLOW.none { mainFlow ->
                selectedDestination.hasRoute(mainFlow.route.startScreen::class)
            }
        MainFuncContent(
            mainFunNavController = mainFunNavController,
            mainNavActions = mainFunNavActions,
            rootNavActions = rootNavActions,
            selectedDestination = selectedDestination,
            canNavigateBack = canNavigateBack,
            onDrawerClicked = {
                coroutineScope.launch {
                    drawerState.open()
                }
            },
            onBackClick = {
                mainFunNavActions.back()
            },
            onThemeChanged = {
                coroutineScope.launch {
                    viewModel.setIsDarkTheme(!isDark)
                }
            }
        )
    }
}

@Composable
fun MainFuncContent(
    mainFunNavController: NavHostController,
    mainNavActions: NavActions,
    rootNavActions: NavActions,
    selectedDestination: NavDestination?,
    canNavigateBack: Boolean,
    onDrawerClicked: () -> Unit,
    onBackClick: () -> Unit,
    onThemeChanged: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        val usesNavigationRail = AppTheme.usesNavigationRail
        val isRailAtEnd = AppTheme.navigationRailSide == NavigationRailSide.End
        // The system's vertical bar is reported after the first layout, which can be after the
        // first composition. That is the report catching up, not the window changing width, so
        // the rail and the bottom bar swap without their animations: each is keyed on the bar
        // and starts over in its new state.
        val hasSystemVerticalBar = AppTheme.systemVerticalBar != null
        val navigationRail: @Composable RowScope.() -> Unit = {
            key(hasSystemVerticalBar) {
                AnimatedVisibility(visible = usesNavigationRail) {
                    ZzzArchiveNavigationRail(
                        modifier = Modifier
                            .fillMaxHeight(),
                        selectedMainFlow = selectedDestination,
                        navActions = mainNavActions,
                        canNavigateBack = canNavigateBack,
                        onDrawerClicked = onDrawerClicked,
                        onBackClick = onBackClick,
                        onThemeChanged = onThemeChanged
                    )
                }
            }
        }
        // A rail inside the system's vertical bar has taken that side's inset for the whole
        // window, so nothing beside it insets from it again: a top bar would otherwise leave the
        // band's width empty a second time.
        val railSideInsets = systemVerticalBarInsets()
        Row(modifier = Modifier.weight(1f)) {
            if (!isRailAtEnd) navigationRail()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(top = AppTheme.windowTopInset)
                    .consumeWindowInsets(railSideInsets),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MainNavGraph(
                    modifier = Modifier.widthIn(max = AppTheme.size.maxContainerWidth),
                    navController = mainFunNavController,
                    navActions = mainNavActions,
                    rootNavActions = rootNavActions
                )
            }
            if (isRailAtEnd) navigationRail()
        }
        val isBottomNavItem =
            NAV_BOTTOM_MAIN_FLOW.find { mainFlow ->
                selectedDestination?.hierarchy?.any {
                    it.hasRoute(route = mainFlow.route.startScreen::class)
                } == true
            }
        key(hasSystemVerticalBar) {
            AnimatedVisibility(
                visible = !usesNavigationRail && isBottomNavItem != null
            ) {
                ZzzArchiveBottomNavigationBar(
                    selectedMainFlow = selectedDestination,
                    navigationActions = mainNavActions
                )
            }
        }
    }
}

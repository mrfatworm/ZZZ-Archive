/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package ui.navigation.graph

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import root.MainContainer
import ui.navigation.MainFlow
import ui.navigation.NavActions
import ui.navigation.RootFlow

/** @param initialFlow See [MainContainer]. */
@Composable
fun RootNavGraph(initialFlow: MainFlow? = null) {
    val rootNavController = rememberNavController()
    val rootNavActions =
        remember(rootNavController) {
            NavActions(rootNavController)
        }
    NavHost(
        navController = rootNavController,
        startDestination = RootFlow.MainContainer
    ) {
        composable<RootFlow.MainContainer> {
            MainContainer(
                rootNavActions = rootNavActions,
                initialFlow = initialFlow
            )
        }
    }
}

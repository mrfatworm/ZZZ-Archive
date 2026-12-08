/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package ui.theme

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import ui.utils.NavigationRailSide

class SystemVerticalBarTest {
    @Test
    fun `A reported bar keeps its side and width and clearance and column`() {
        val bar = SystemVerticalBar.of(
            side = NavigationRailSide.End,
            width = 84.dp,
            topClearance = 174.dp,
            columnOuterMargin = 24.dp,
            columnInnerMargin = 12.dp
        )

        assertEquals(
            SystemVerticalBar(
                side = NavigationRailSide.End,
                width = 84.dp,
                topClearance = 174.dp,
                column = SystemVerticalBar.BarColumn(outerMargin = 24.dp, innerMargin = 12.dp)
            ),
            bar
        )
    }

    @Test
    fun `No edge means no bar`() {
        assertNull(SystemVerticalBar.of(null, 84.dp, 174.dp, 24.dp, 12.dp))
    }

    @Test
    fun `An edge with no width set aside means no bar`() {
        assertNull(SystemVerticalBar.of(NavigationRailSide.End, 0.dp, null, null, null))
    }

    @Test
    fun `A bar without a column or clearance is still a bar`() {
        val bar = SystemVerticalBar.of(NavigationRailSide.End, 84.dp, null, null, null)

        assertEquals(SystemVerticalBar(NavigationRailSide.End, 84.dp, topClearance = null, column = null), bar)
    }

    @Test
    fun `A negative column margin drops the column but not the bar`() {
        val bar = SystemVerticalBar.of(NavigationRailSide.End, 84.dp, 174.dp, 24.dp, (-30).dp)

        assertEquals(SystemVerticalBar(NavigationRailSide.End, 84.dp, 174.dp, column = null), bar)
    }

    @Test
    fun `Column margins wider than the bar drop the column`() {
        val bar = SystemVerticalBar.of(NavigationRailSide.End, 84.dp, 174.dp, 60.dp, 30.dp)

        assertNull(bar?.column)
    }

    @Test
    fun `The column centre shifts towards the smaller margin`() {
        assertEquals(6.dp, SystemVerticalBar.BarColumn(outerMargin = 24.dp, innerMargin = 12.dp).inwardShift)
        assertEquals(0.dp, SystemVerticalBar.BarColumn(outerMargin = 18.dp, innerMargin = 18.dp).inwardShift)
    }
}

package org.carbure.app.ui

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.carbure.app.features.budget.BudgetCopyButton
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class BudgetCopyTest : ScreenTest() {

    @Test
    fun theCopyIsConfirmedWithItsMode() {
        val copies = mutableListOf<Boolean>()
        setScreen { BudgetCopyButton(YearMonth.of(2026, 2), onCopy = { copies += it }) }

        compose.onNodeWithText("Copy budgets from February").performClick()
        compose.onNodeWithText("Fill in only (keep the amounts already set)").assertIsSelected()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<Boolean>(), copies)

        compose.onNodeWithText("Copy budgets from February").performClick()
        compose.onNodeWithText("Overwrite the budgets of the displayed month").performClick()
        compose.onNodeWithText("Copy").performClick()
        assertEquals(listOf(true), copies)
    }
}

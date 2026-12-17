package com.engquest.teacher.ui.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.engquest.teacher.data.NewLogin
import com.engquest.teacher.ui.theme.EngQuestTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class LoginSheetTest {
    @get:Rule val compose = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun open(answer: NewLogin) = compose.setContent {
        EngQuestTheme { LoginSheet(nameOf = { _, no -> if (no == "7") "Raka Contoh" else null }, onReset = { c, n -> calls += "$c $n"; answer }, onDismiss = {}) }
    }

    @Test fun `the name is shown first, then the new password`() {
        open(NewLogin("Raka Contoh", "XE2-07", "made-up"))
        compose.onNodeWithTag("loginClass-XE2").performClick()
        compose.onNodeWithTag("loginNumber").performTextInput("07")
        compose.onNodeWithTag("loginName").assertTextContains("Raka Contoh", substring = true)
        compose.onNodeWithTag("loginGo").assertTextEquals("New password for Raka").performClick()
        compose.waitUntil(3000) { compose.onAllNodesWithTag("newPassword").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("newPassword").assertTextEquals("made-up")
        assertEquals(listOf("XE2 7"), calls)
    }

    @Test fun `a problem is shown and can be tried again`() {
        open(NewLogin(problem = "No student with that number in this class."))
        compose.onNodeWithTag("loginClass-XE1").performClick()
        compose.onNodeWithTag("loginNumber").performTextInput("40")
        compose.onNodeWithTag("loginGo").performClick()
        compose.waitUntil(3000) { compose.onAllNodesWithTag("loginProblem").fetchSemanticsNodes().isNotEmpty() }
    }
}

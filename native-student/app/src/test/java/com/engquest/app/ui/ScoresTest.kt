package com.engquest.app.ui

import android.content.Context
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import com.engquest.app.FakeServer
import com.engquest.app.domain.Grade
import com.engquest.app.domain.Profile
import com.engquest.app.testGraph
import com.engquest.app.ui.scores.ScoresScreen
import com.engquest.app.ui.theme.EqTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ScoresTest {
    @get:Rule val compose = createComposeRule()
    private val fake = FakeServer()
    private val context: Context = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        context.getSharedPreferences("student-test", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After fun tearDown() = fake.stop()

    private fun start(no: Int = 1) {
        val graph = testGraph(context, fake.start())
        compose.setContent { EqTheme(Grade.G10) { ScoresScreen(graph, Profile(Grade.G10, "XE2", no, "Student $no")) } }
    }

    private fun waitText(t: String) = compose.waitUntil(15_000) { compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    @Test fun chapterShowsEachScoreAndTheResult() {
        start()
        waitText("Formative")
        compose.onNodeWithTag("tile-Task 1").assertExists()
        waitText("80.25")
        waitText("76.0")
        waitText("Safe")
    }

    @Test fun finalTabShowsCalculatedScores() {
        start()
        waitText("Formative")
        compose.onNodeWithTag("tab-final").performClick()
        waitText("Not Safe")
        waitText("38.0")
        waitText("ASAS")
    }

    @Test fun classRankListsEveryoneByFinalScore() {
        start()
        waitText("Class rank")
        // The fixture's Final Score tab has 36 students; the top one (No. 15) scores 45.
        compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag("rank-row")).fetchSemanticsNodes().size == 36 }
        assertEquals(36, compose.onAllNodes(hasTestTag("rank-row")).fetchSemanticsNodes().size)
        waitText("45")
    }

    @Test fun chapterFilterShowsTopFive() {
        start()
        waitText("Class rank")
        // Press it through its click action: the test window is too short for a real tap down there.
        compose.onAllNodes(hasText("Ch 1")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitText("Chapter 1 top 5")
        compose.waitUntil(15_000) { compose.onAllNodes(hasTestTag("rank-row")).fetchSemanticsNodes().size == 5 }
    }

    private fun startLoggedIn() {
        fake.replies["getFinalScores"] = """{"inputCols":["ASAT"],"calcCols":["Final Score","Indicator"],"students":[{"no":1,"name":"Student 1","scores":{"ASAT":"40"},"calc":{"Final Score":"38","Indicator":"Safe"}}],"classSize":36,"rank":7,"ranked":30}"""
        fake.replies["getChapterScores"] = """{"inputCols":["Task 1"],"students":[{"no":1,"name":"Student 1","scores":{"Task 1":"80"},"average":76,"finalScore":76,"indicator":"Safe"}],"classSize":36,"rank":3,"ranked":28}"""
        val graph = testGraph(context, fake.start(), loggedIn = true)
        compose.setContent { EqTheme(Grade.G10) { ScoresScreen(graph, Profile(Grade.G10, "XE2", 1, "Student 1")) } }
    }

    @Test fun loggedInStudentSeesOwnPlaceFromTheServerNotAClassList() {
        startLoggedIn()
        waitText("#7 of 30")
        assertEquals(0, compose.onAllNodes(hasTestTag("rank-row")).fetchSemanticsNodes().size)
        compose.onAllNodes(hasText("Ch 1")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitText("#3 of 28")
    }

    @Test fun studentWithNoRowSeesNoDataYet() {
        start(no = 99)
        waitText("No scores yet")
    }
}

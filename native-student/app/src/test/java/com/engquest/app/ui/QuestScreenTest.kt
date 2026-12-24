package com.engquest.app.ui

import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.engquest.app.FakeServer
import com.engquest.app.domain.Grade
import com.engquest.app.domain.Profile
import com.engquest.app.domain.Quest
import com.engquest.app.domain.QuestGame
import com.engquest.app.testGraph
import com.engquest.app.ui.screens.QuestScreen
import com.engquest.app.ui.theme.EqTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Daily Quest from Home's card to the points, against a pretend server. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuestScreenTest {
    @get:Rule val compose = createComposeRule()
    private val fake = FakeServer()
    private val context: Context = RuntimeEnvironment.getApplication()
    private val back = OnBackPressedDispatcher()
    private val backOwner = object : OnBackPressedDispatcherOwner {
        private val reg = LifecycleRegistry.createUnsafe(this as LifecycleOwner).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = reg
        override val onBackPressedDispatcher get() = back
    }

    @Before fun setUp() {
        context.getSharedPreferences("student-test", Context.MODE_PRIVATE).edit().clear().commit()
        fake.replies["getMaterials"] = """{"materials":[]}"""
        fake.replies["getSemester"] = """{"success":true,"semester":2,"label":"","examLabel":"ASAT"}"""
        fake.replies["getChronicleStatus"] = """{"success":true,"active":false}"""
    }

    @After fun tearDown() = fake.stop()

    private fun start(quest: String) {
        fake.replies["getDailyQuest"] = """{"success":true,"quest":$quest}"""
        val graph = testGraph(context, fake.start(), loggedIn = true)
        graph.profiles.save(Profile(Grade.G10, "XE1", 1, "RAKA CONTOH"))
        compose.setContent { CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides backOwner) { StudentApp(graph) } }
    }

    private fun see(t: String) = compose.waitUntil(10_000) { compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(t: String) = compose.onNodeWithText(t).performScrollTo().performClick()
    private fun open() { see("Daily Quest"); compose.onNodeWithTag("quest-start").performScrollTo().performClick() }

    @Test fun matchingAllPairsSendsTheDayAndHomeSaysDone() {
        start("""{"day":"2027-01-04","game":"pairs","points":10,"pairs":[["brave","berani"],["lake","danau"]],"done":false}""")
        open()
        tap("brave"); tap("danau"); see("Not a pair")
        compose.mainClock.advanceTimeBy(1000)
        tap("brave"); tap("berani"); see("brave is berani")
        tap("danau"); tap("lake")
        see("+10 points")
        assertTrue(fake.calls("finishDailyQuest").single().contains("\"day\":\"2027-01-04\""))
        tap("Back to Home")
        // The pretend server still says "not done": the phone remembers what it just finished.
        see("Daily Quest done")
    }

    @Test fun theBattleCanBeLostAndTriedAgain() {
        start("""{"day":"2027-01-06","game":"battle","points":10,"lives":1,"questions":[{"q":"She ___ to school.","options":["goes","go","going","gone"]}],"done":false}""")
        open()
        tap("gone"); see("The answer is: goes")
        compose.onNodeWithTag("battle-next").performScrollTo().performClick()
        see("The monster won this time")
        compose.onNodeWithTag("quest-again").performScrollTo().performClick()
        tap("goes")
        see("+10 points")
    }

    @Test fun aWinWithoutInternetIsKeptAndSentAgain() {
        start("""{"day":"2027-01-05","game":"sentences","points":10,"sentences":[{"id":"Aku makan nasi.","en":["I eat rice"]}],"done":false}""")
        open()
        tap("rice"); tap("I"); tap("eat"); tap("Check"); see("Not yet")
        tap("rice"); tap("rice"); tap("Check"); see("Well done")
        fake.down = true
        compose.onNodeWithTag("next-sentence").performScrollTo().performClick()
        see("Your points are not saved yet")
        fake.down = false
        compose.onNodeWithTag("quest-resend").performScrollTo().performClick()
        see("+10 points")
    }

    @Test fun backAsksBeforeStopping() {
        start("""{"day":"2027-01-04","game":"pairs","points":10,"pairs":[["brave","berani"],["lake","danau"]],"done":false}""")
        open()
        see("then its meaning")
        compose.runOnIdle { back.onBackPressed() }
        see("Stop this quest?")
        compose.onNodeWithText("Stop").performClick()
        compose.onNodeWithTag("quest-card").assertExists()
        assertEquals(0, fake.calls("finishDailyQuest").size)
    }

    @Test fun aWinIsNotCarriedToTheNextDaysQuest() {
        val monday = Quest("2027-01-04", QuestGame.PAIRS, 10, done = false, pairs = listOf("brave" to "berani"))
        var today = monday
        val sent = mutableListOf<String>()
        val restore = StateRestorationTester(compose)
        restore.setContent {
            CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides backOwner) { EqTheme(Grade.G10) { QuestScreen(today, { sent += it.day; true }, {}) } }
        }
        tap("brave"); tap("berani"); see("+10 points")
        // Android closes the app on the win page; it opens again the next day.
        today = monday.copy(day = "2027-01-07", pairs = listOf("lake" to "danau"))
        restore.emulateSavedInstanceStateRestore()
        see("danau")
        compose.waitForIdle()
        assertEquals(listOf("2027-01-04"), sent)
    }

    @Test fun aServerWithoutQuestsShowsNoCard() {
        start("null")
        see("Hi, Raka")
        see("What is new")
        compose.onNodeWithTag("quest-card").assertDoesNotExist()
    }
}

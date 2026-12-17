package com.engquest.app.ui

import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.engquest.app.AppGraph
import com.engquest.app.FakeServer
import com.engquest.app.MainActivity
import com.engquest.app.data.PhotoSend
import com.engquest.app.data.ScoreNow
import com.engquest.app.domain.Event
import com.engquest.app.domain.Grade
import com.engquest.app.domain.Profile
import com.engquest.app.testGraph
import com.engquest.app.ui.screens.linkTarget
import com.engquest.app.ui.screens.plainNews
import com.engquest.app.ui.screens.scoreWords
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole app against a pretend server: what a student sees and what their taps send. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp") // a normal phone; the default test screen is tiny
@GraphicsMode(GraphicsMode.Mode.NATIVE) // without it, taps on a panel with two rounded corners miss it
class ScreensTest {
    @get:Rule val compose = createComposeRule()
    private val fake = FakeServer()
    private val context: Context = RuntimeEnvironment.getApplication()
    private lateinit var graph: AppGraph
    private val back = OnBackPressedDispatcher()
    private val backOwner = object : OnBackPressedDispatcherOwner {
        private val reg = LifecycleRegistry.createUnsafe(this as LifecycleOwner).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = reg
        override val onBackPressedDispatcher get() = back
    }
    private val me = Profile(Grade.G10, "XE1", 1, "RAKA CONTOH")

    @Before fun setUp() {
        context.getSharedPreferences("student-test", Context.MODE_PRIVATE).edit().clear().commit()
        fake.replies["getMaterials"] = """{"materials":[]}"""
        fake.replies["getMaterials|assign1"] = """{"materials":[{"title":"Task 1 Describe a friend","link":"https://drive.google.com/file/d/a/view","fileType":"pdf"},{"title":"Fix the verbs","link":"https://drive.google.com/file/d/b/view","fileType":"pdf"}]}"""
        fake.replies["getMySubmissions"] = """{"success":true,"statuses":{"C1T1":"pending"},"items":[{"id":5,"task":"C1T1","status":"pending","date":"2027-01-10 08:00","reviewedAt":""}]}"""
        fake.replies["getChapterScores"] = """{"students":[{"no":1,"scores":{"Task 1":"","Task 2":"","Task 3":"","Formative":"","Summative":""},"average":"","finalScore":""}]}"""
        fake.replies["getChapterScores|4"] = """{"students":[{"no":1,"scores":{"Task 1":90,"Task 2":0,"Task 3":"","Formative":80,"Summative":""},"average":30,"finalScore":30}]}"""
        fake.replies["getFinalScores"] = """{"students":[{"no":1,"name":"R","scores":{"ASAT":0},"calc":{"Chapter 1":30,"Chapter 2":"","Chapter 3":"","Average":15,"Final Score":15,"Indicator":"Not Safe"}}],"rank":4,"ranked":36,"classSize":36}"""
        fake.replies["getTaskStatus"] = """{"tasks":{}}"""
        fake.replies["getSemester"] = """{"success":true,"semester":2,"label":"","examLabel":"ASAT"}"""
        fake.replies["getMyEvents"] = """{"success":true,"events":[{"id":9,"kind":"approved","title":"Task approved","detail":"C1 Task 3 · Score 90","link":"send","at":"2027-01-10 08:00"}]}"""
        fake.replies["getVocabulary"] = """{"success":true,"words":[{"english":"brave","indonesian":"berani","type":"adjective","at":"","status":""}],"total":1,"weekCount":1,"weeklyCap":30,"weeklyRemaining":29,"nextSlotAt":0}"""
        fake.replies["getChronicleStatus"] = """{"success":true,"active":false}"""
    }

    @After fun tearDown() = fake.stop()

    private fun start(link: String? = null, buzzAsked: Boolean = true, prepare: (AppGraph) -> Unit = {}) {
        graph = testGraph(context, fake.start(), loggedIn = true, buzzAsked = buzzAsked)
        graph.profiles.save(me)
        prepare(graph)
        compose.setContent { CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides backOwner) { StudentApp(graph, link) } }
    }

    private fun see(t: String) = compose.waitUntil(10_000) { compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    private fun gone(t: String) = compose.waitUntil(10_000) { compose.onAllNodes(hasText(t)).fetchSemanticsNodes().isEmpty() }
    private fun tab(name: String) = compose.onNodeWithTag("tab-$name").performClick()

    @Test fun homeShowsTheNextTaskAndOpensIt() {
        start()
        see("Hi, Raka")
        see("Chapter 1, Task 2")
        compose.onNodeWithText("1 of 2").assertExists()
        compose.onNodeWithText("Chapter 1, Task 3. Score 90").assertExists()
        // Everything came in one trip, with the login in the body and never in the link.
        assertEquals(1, fake.calls("batch").size)
        assertTrue(fake.paths.none { it.contains("token") })
        compose.onNodeWithTag("next-task").performClick()
        see("Read the instructions")
        compose.onNodeWithTag("send-button").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle { back.onBackPressed() }
        gone("Read the instructions")
    }

    @Test fun fiveTabsAndBackGoesHome() {
        start()
        for (t in listOf("Home", "Tasks", "Scores", "Learn", "Me")) compose.onNodeWithTag("tab-$t").assertIsDisplayed()
        tab("Scores")
        compose.onNodeWithTag("screen-scores").assertExists()
        compose.runOnIdle { back.onBackPressed() }
        compose.onNodeWithTag("screen-home").assertExists()
    }

    @Test fun tasksShowWhatIsSentAndASentPhotoCanBeDeleted() {
        start()
        tab("Tasks")
        see("Describe a friend. 1 photo. Score 90")
        compose.onNodeWithTag("task-1").performClick()
        see("Sent. Your teacher will check it.")
        compose.onNodeWithText("Delete").performScrollTo().performClick()
        assertTrue(fake.calls("deleteMySubmission").isEmpty())
        compose.onNodeWithText("Tap again").performClick()
        compose.waitUntil(10_000) { fake.calls("deleteMySubmission").isNotEmpty() }
        assertTrue(fake.calls("deleteMySubmission").single().contains("\"id\":\"5\""))
    }

    @Test fun photosWaitingOnThePhoneAreShown() {
        start { g -> runBlocking { g.db.photoSendDao().insert(PhotoSend(rid = "r", classId = "XE1", studentNo = 1, taskKey = "C1T2", photoPaths = "[]", createdAt = 1)) } }
        tab("Tasks")
        see("Waiting for the internet")
        compose.onNodeWithTag("task-2").performClick()
        see("Your photos go by themselves")
        compose.onNodeWithTag("send-button").assertDoesNotExist()
    }

    @Test fun scoresExplainThemselves() {
        start()
        tab("Scores")
        see("Your score now")
        see("The ASAT and parts you have not done count as 0 for now.")
        compose.onNodeWithText("Number 4 of 36 in your class").assertExists()
        compose.onNodeWithText("Chapter 1").performClick()
        see("Chapter score")
        see("A part that is not done counts as 0")
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("How is my score counted?").performScrollTo().performClick()
        see("3 tasks together")
    }

    @Test fun addingAWordSendsItAndADuplicateIsExplained() {
        start()
        tab("Learn")
        compose.onNodeWithTag("seg-My words").performClick()
        see("berani")
        fake.replies["addVocabulary"] = """{"success":true,"added":0,"rejected":[{"english":"brave","reason":"duplicate"}]}"""
        compose.onNodeWithTag("word-english").performTextInput("brave")
        compose.onNodeWithTag("word-meaning").performTextInput("berani")
        compose.onNodeWithTag("type-adjective").performScrollTo().performClick()
        compose.onNodeWithTag("add-word").performScrollTo().performClick()
        see("You already have this word.")
        assertTrue(fake.calls("addVocabulary").single().contains("adjective"))
    }

    @Test fun meShowsPointsAndLogsOutAfterASecondTap() {
        start()
        tab("Me")
        see("RAKA CONTOH")
        compose.onNodeWithTag("log-out").performScrollTo().performClick()
        assertTrue(graph.tokens.get() != null)
        compose.onNodeWithTag("log-out").performClick()
        see("Use the username and password your teacher gave you.")
        assertNull(graph.tokens.get())
        assertNull(graph.profiles.get())
    }

    @Test fun withoutInternetTheSavedCopyShows() {
        start()
        see("Chapter 1, Task 2")
        fake.down = true
        runBlocking { com.engquest.app.data.Student(graph.repo, me).let { it.refresh(); assertEquals(15, it.data!!.score!!.final); assertTrue(it.problem!!.contains("last saved data")) } }
    }

    @Test fun anEndedLoginInsideTheBundleGoesBackToLogin() {
        fake.replies["getFinalScores"] = """{"success":false,"error":"Unauthorized","needLogin":true}"""
        start()
        see("Please log in again.")
        assertNull(graph.tokens.get())
    }

    @Test fun theNotificationQuestionIsAskedOnce() {
        start(buzzAsked = false)
        compose.onNodeWithText("Not now").performClick()
        compose.onNodeWithText("Get news on your phone?").assertDoesNotExist()
        assertTrue(graph.notify.asked)
        assertFalse(graph.notify.on)
    }

    @Test fun aNotificationOpensItsPlace() {
        start(link = "strikes")
        compose.waitUntil(10_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("screen-me")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun everyServerLinkLeadsSomewhere() {
        for (l in listOf("send", "levelxp", "attendance", "strikes", "materials", "assignments", "reading", "home")) assertTrue(l, linkTarget(l) != null)
        assertNull(linkTarget("https://evil.example"))
        assertNull(MainActivity.linkFrom(android.content.Intent().putExtra("link", "nope")))
    }

    @Test fun newsAndScoreWords() {
        fun e(title: String, detail: String) = Event(1, "xp", title, detail, "", "")
        assertEquals("+5 points" to "Answering", plainNews(e("+5 XP", "Answering")))
        assertEquals("Task approved" to "Chapter 1, Task 2. Score 90", plainNews(e("Task approved", "C1 Task 2 · Score 90")))
        assertTrue(scoreWords(ScoreNow(80, emptyList(), null, null, 0), "ASAT").first.startsWith("You pass"))
        assertTrue(scoreWords(ScoreNow(60, emptyList(), 50.0, null, 0), "ASAT").first.startsWith("You need 15 more"))
        assertTrue(scoreWords(ScoreNow(30, emptyList(), null, null, 0), "ASAT").first.contains("ASAT"))
    }
}

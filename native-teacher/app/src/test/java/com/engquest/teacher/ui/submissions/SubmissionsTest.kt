package com.engquest.teacher.ui.submissions

import android.content.Context
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import com.engquest.teacher.AppGraph
import com.engquest.teacher.data.Repo
import com.engquest.teacher.data.jpegBase64
import com.engquest.teacher.domain.SubmissionRow
import com.engquest.teacher.testGraph
import com.engquest.teacher.ui.TeacherApp
import com.engquest.teacher.ui.theme.EngQuestTheme
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The first test in a run also pays for starting Robolectric's graphics. */
private const val WAIT = 30_000L

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class SubmissionsTest {
    @get:Rule
    val compose = createComposeRule()

    private val server = MockWebServer()
    private val context: Context = RuntimeEnvironment.getApplication()
    private lateinit var graph: AppGraph

    // Waiting, oldest first: Ayu's C1T1 (2 photos, 1 and 2), Ayu's C1T2, Budi's C9X (no score column),
    // Dewi in another class. Citra's photo is already approved.
    private var submissions = """{"success":true,"submissions":[
        {"subId":"6","className":"XE2","studentNo":"2","studentName":"Dewi Putri","task":"C1T1","timestamp":"2026-10-22","status":"pending"},
        {"subId":"5","className":"XE1","studentNo":"7","studentName":"Citra Dewi","task":"C2T1","timestamp":"2026-10-19","status":"reviewed"},
        {"subId":"4","className":"XE1","studentNo":"5","studentName":"Budi Santoso","task":"C9X","timestamp":"2026-10-21","status":"pending"},
        {"subId":"3","className":"XE1","studentNo":"3","studentName":"Ayu Lestari","task":"C1T2","timestamp":"2026-10-21","status":"pending"},
        {"subId":"2","className":"XE1","studentNo":"3","studentName":"Ayu Lestari","task":"c1t1","timestamp":"2026-10-20","status":"pending"},
        {"subId":"1","className":"XE1","studentNo":"3","studentName":"Ayu Lestari","task":"C1T1","timestamp":"2026-10-20","status":"pending"}]}"""

    private lateinit var goodPhoto: String

    @Before
    fun setUp() {
        goodPhoto = jpegBase64(60, 40)
        server.start()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                return when (url.queryParameter("action")) {
                    "getTaskSubmissions" -> MockResponse().setBody(submissions)
                    // The mime type is a student's upload: a wrong one must not stop a good picture.
                    "getSubmissionPhoto" -> MockResponse().setBody(
                        if (url.queryParameter("fileId") == "4") """{"success":true,"mimeType":"image/jpeg","dataBase64":"%%%garbage%%%"}"""
                        else """{"success":true,"mimeType":"text/html","dataBase64":"$goodPhoto"}""",
                    )
                    else -> MockResponse().setBody("""{"success":true}""")
                }
            }
        }
        context.getSharedPreferences("session-test", Context.MODE_PRIVATE).edit().clear()
            .putString("username", "teacher").putString("password", "pw1").commit()
        context.getSharedPreferences("ui-test", Context.MODE_PRIVATE).edit().clear().putString("startTab", "submissions").commit()
        graph = testGraph(context, server.url("/exec").toString())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    /** Shows the app; without a [link] it opens the first paper from the list, as a tap would. */
    private fun show(link: SubmissionLink? = null) {
        compose.setContent { EngQuestTheme { TeacherApp(graph, link) } }
        if (link == null) {
            waitFor("paper-XE1|3|C1T1")
            compose.onNodeWithTag("paper-XE1|3|C1T1").performClick()
        }
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(WAIT) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForText(text: String) =
        compose.waitUntil(WAIT) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun who(name: String) =
        compose.waitUntil(WAIT) { runCatching { compose.onNodeWithTag("subWho").assertTextContains(name, substring = true) }.isSuccess }

    private fun unsent() = runBlocking { graph.db.outboxDao().countUnsent() }

    private fun item(id: Long) = runBlocking { graph.db.outboxDao().get(id) }!!

    private fun params(id: Long) = Json.parseToJsonElement(item(id).paramsJson) as JsonObject

    private fun JsonObject.str(key: String) = this[key]!!.jsonPrimitive.content

    @Test
    fun `papers are one per task, oldest first, from every class`() {
        val rows = parseSubmissions(Json.parseToJsonElement(submissions) as JsonObject)
        val papers = waitingPapers(rows)
        assertEquals(listOf("XE1|3|C1T1", "XE1|3|C1T2", "XE1|5|C9X", "XE2|2|C1T1"), papers.map { it.key })
        assertEquals(listOf("1", "2"), papers[0].photos.map(SubmissionRow::subId))
        assertEquals("Chapter 1, Task 1", papers[0].place)
        assertEquals(null, papers[2].place)
    }

    @Test
    fun `typing a score and pressing the keyboard tick approves it in one step, then the next paper comes`() {
        show()
        waitFor("scoreBox-C1T1")
        who("Ayu Lestari")
        compose.onNodeWithTag("subCount").assertTextContains("1 of 4", substring = true)
        compose.onNodeWithTag("scoreBox-C1T1").performTextReplacement("85")
        compose.onNodeWithTag("scoreBox-C1T1").performImeAction()
        compose.waitUntil(WAIT) { unsent() == 1 }

        assertEquals("checkTask", item(1).action)
        assertEquals("XE1", item(1).className)
        val p = params(1)
        assertEquals("3", p.str("studentNo"))
        assertEquals("C1T1", p.str("taskKey"))
        assertEquals("approved", p.str("decision"))
        assertEquals("85", p.str("score"))
        assertEquals("""["1","2"]""", p.str("subIds"))

        // Ayu's next task is up, with an empty score box.
        waitFor("scoreBox-C1T2")
        compose.onNodeWithTag("subCount").assertTextContains("1 of 3", substring = true)
        compose.onNodeWithTag("tabBadge-submissions", useUnmergedTree = true).assertTextContains("3")
    }

    @Test
    fun `the list shows every class's waiting work, and back returns to it`() {
        compose.setContent { EngQuestTheme { TeacherApp(graph) } }
        waitFor("paper-XE2|2|C1T1")
        waitFor("paper-XE1|5|C9X")
        compose.onNodeWithTag("paper-XE2|2|C1T1").performClick()
        who("Dewi Putri")
        compose.onNodeWithTag("allWork").performClick()
        waitFor("paperList")
    }

    @Test
    fun `undo takes back an approval that has not left the phone`() {
        show()
        waitFor("scoreBox-C1T1")
        compose.onNodeWithTag("scoreBox-C1T1").performTextReplacement("85")
        compose.onNodeWithTag("approve").performClick()
        compose.waitUntil(WAIT) { unsent() == 1 }
        compose.onNodeWithTag("undo").performClick()
        compose.waitUntil(WAIT) { unsent() == 0 }
        waitFor("scoreBox-C1T1")
        compose.onNodeWithTag("scoreBox-C1T1").assertTextContains("85")
    }

    @Test
    fun `a bad score stops the approval with the reason`() {
        show()
        waitFor("scoreBox-C1T1")
        compose.onNodeWithTag("scoreBox-C1T1").performTextReplacement("120")
        compose.onNodeWithTag("approve").performClick()
        waitForText("between 0 and 100")
        compose.waitForIdle()
        assertEquals(0, unsent())
    }

    @Test
    fun `a task code without a score column has no box and still goes photo by photo`() {
        show()
        waitFor("scoreBox-C1T1")
        compose.onNodeWithTag("skip").performClick()
        compose.onNodeWithTag("skip").performClick()
        who("Budi Santoso")
        waitForText("no score box")
        assertEquals(0, compose.onAllNodesWithTag("scoreBox-C9X").fetchSemanticsNodes().size)
        compose.onNodeWithTag("approve").performClick()
        compose.waitUntil(WAIT) { unsent() == 2 }
        assertEquals("reviewTaskSubmission", item(1).action)
        assertEquals("saveTaskStatus", item(2).action)
    }

    @Test
    fun `send back asks first, then sends the whole task back`() {
        show()
        waitFor("sendBack")
        compose.onNodeWithTag("sendBack").performClick()
        waitFor("confirmDialog")
        compose.waitForIdle()
        assertEquals(0, unsent())
        compose.onNodeWithTag("confirmDialog").performClick()
        compose.waitUntil(WAIT) { unsent() == 1 }
        assertEquals("checkTask", item(1).action)
        assertEquals("rejected", params(1).str("decision"))
        assertEquals("""["1","2"]""", params(1).str("subIds"))
    }

    @Test
    fun `the score also goes into Scores' saved copy at once`() {
        val chapterKey = Repo.cacheKey("getChapterScores", "XE1", "4")
        runBlocking {
            graph.repo.putStored(chapterKey, Json.parseToJsonElement("""{"ok":true,"inputCols":["Task 1"],"students":[{"no":3,"name":"Ayu Lestari","scores":{"Task 1":""}}]}""") as JsonObject)
        }
        show()
        waitFor("scoreBox-C1T1")
        compose.onNodeWithTag("scoreBox-C1T1").performTextReplacement("85")
        compose.onNodeWithTag("approve").performClick()
        compose.waitUntil(WAIT) { runBlocking { graph.repo.storedJson(chapterKey) }.toString().contains("\"Task 1\":\"85\"") }
    }

    @Test
    fun `bad mime still shows the photo, garbage shows the can't-be-shown message`() {
        show()
        waitFor("photo-1")
        compose.onNodeWithTag("skip").performClick()
        compose.onNodeWithTag("skip").performClick()
        waitForText("Photo can't be shown")
    }

    @Test
    fun `a typed score is kept back by the leave check`() {
        show()
        waitFor("scoreBox-C1T1")
        compose.onNodeWithTag("scoreBox-C1T1").performTextReplacement("90")
        compose.onAllNodesWithText("XP")[0].performClick()
        waitFor("confirmLeave")
    }

    @Test
    fun `a notification brings that student's work to the front`() {
        show(SubmissionLink("XE2", "2"))
        who("Dewi Putri")
        compose.onNodeWithTag("screenTitle").assertTextContains("Check work")
    }
}

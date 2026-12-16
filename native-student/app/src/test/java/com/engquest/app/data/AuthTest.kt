package com.engquest.app.data

import android.content.Context
import com.engquest.app.FakeServer
import com.engquest.app.TEST_TOKEN
import com.engquest.app.domain.Parse
import com.engquest.app.testGraph
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AuthTest {
    private val fake = FakeServer()
    private val context: Context = RuntimeEnvironment.getApplication()

    @Before fun setUp() = Unit

    @After fun tearDown() = fake.stop()

    @Test fun loggedInReadsArePostsWithTheTokenInTheBodyNotTheLink() = runBlocking {
        val graph = testGraph(context, fake.start(), loggedIn = true)
        graph.repo.finalScores("XE2")
        assertTrue(fake.paths.none { it.contains(TEST_TOKEN) })
        val body = fake.calls("getFinalScores").single()
        assertTrue(body.contains("\"token\":\"$TEST_TOKEN\""))
        assertTrue(body.contains("\"className\":\"XE2\""))
    }

    @Test fun loggedOutReadsStayPlainGets() = runBlocking {
        val graph = testGraph(context, fake.start())
        graph.repo.finalScores("XE2")
        assertTrue(fake.calls("getFinalScores").single().contains("className=XE2"))
        assertFalse(fake.calls("getFinalScores").single().contains("token"))
    }

    @Test fun writesCarryTheToken() = runBlocking {
        val graph = testGraph(context, fake.start(), loggedIn = true)
        graph.repo.write("addVocabulary", mapOf("english" to "cat"))
        assertTrue(fake.calls("addVocabulary").single().contains("\"token\":\"$TEST_TOKEN\""))
    }

    @Test fun pushTokenCallsKeepTheirTokenAndSendTheLoginAsAuthToken() = runBlocking {
        val graph = testGraph(context, fake.start(), loggedIn = true)
        graph.repo.write("registerStudentDevice", mapOf("token" to "push-123"))
        val body = Json.parseToJsonElement(fake.calls("registerStudentDevice").single()).jsonObject
        assertEquals("push-123", body["token"]!!.toString().trim('"'))
        assertEquals(TEST_TOKEN, body["authToken"]!!.toString().trim('"'))
    }

    @Test fun loginCallsNeverSendAnOldToken() = runBlocking {
        val graph = testGraph(context, fake.start(), loggedIn = true)
        fake.replies["studentLogin"] = """{"error":"Wrong username or password","triesLeft":2}"""
        val r = graph.auth.login("XE2-01", "nope")
        assertEquals(AuthResult.WrongPassword(2), r)
        assertFalse(fake.calls("studentLogin").single().contains(TEST_TOKEN))
    }

    @Test fun needLoginClearsTheTokenAndFailsTheCall() {
        val graph = testGraph(context, fake.start(), loggedIn = true)
        fake.replies["getFinalScores"] = """{"success":false,"error":"Unauthorized","needLogin":true}"""
        val e = runCatching { runBlocking { graph.repo.finalScores("XE2") } }.exceptionOrNull()
        assertTrue(e is ApiError.Unauthorized)
        assertNull(graph.tokens.get())
        assertTrue(graph.tokens.expired.value)
    }

    @Test fun loginParsesTheTokenAndStudent() = runBlocking {
        val graph = testGraph(context, fake.start())
        fake.replies["studentLogin"] = """{"success":true,"token":"$TEST_TOKEN","mustChange":true,"student":{"className":"XIF7","studentNo":4,"name":"Ani","nickname":"A"}}"""
        val r = graph.auth.login("  xif7-04 ", "x") as AuthResult.LoggedIn
        assertEquals(TEST_TOKEN, r.token)
        assertTrue(r.mustChange)
        assertEquals(StudentInfo("XIF7", 4, "Ani", "A"), r.student)
        assertTrue(fake.calls("studentLogin").single().contains("\"username\":\"xif7-04\""))
    }

    @Test fun changePasswordGivesANewToken() = runBlocking {
        val graph = testGraph(context, fake.start())
        fake.replies["studentChangePassword"] = """{"success":true,"token":"$TEST_TOKEN"}"""
        assertEquals(AuthResult.PasswordChanged(TEST_TOKEN), graph.auth.changePassword("XE1-01", "old", "newpass"))
    }

    @Test fun serverRefusalsAreKept() = runBlocking {
        val graph = testGraph(context, fake.start())
        fake.replies["studentChangePassword"] = """{"error":"New password must be 6-64 characters"}"""
        assertEquals(AuthResult.Refused("New password must be 6-64 characters"), graph.auth.changePassword("XE1-01", "old", "abc"))
    }

    @Test fun deadConnectionIsNoNetwork() = runBlocking {
        val graph = testGraph(context, fake.start())
        fake.stop() // nothing answers: a dead connection
        assertEquals(AuthResult.NoNetwork, graph.auth.login("XE1-01", "x"))
    }

    @Test fun messagesMatchTheWebsite() {
        val now = 1_000_000L
        assertEquals("Too many wrong tries. Try again in 15 minutes, or ask your teacher.", authMessage(AuthResult.Locked(now + 15 * 60_000), now))
        assertEquals("Too many wrong tries. Try again in 1 minute, or ask your teacher.", authMessage(AuthResult.Locked(now + 10), now))
        assertEquals("Wrong username or password. 4 tries left.", authMessage(AuthResult.WrongPassword(4), now))
        assertEquals("Wrong username or password.", authMessage(AuthResult.WrongPassword(null), now))
        assertTrue(authMessage(AuthResult.NoNetwork, now).contains("one.one.one.one"))
    }

    @Test fun rankFieldsAreReadFromTheReply() {
        val j = Json.parseToJsonElement("""{"students":[],"classSize":36,"rank":7,"ranked":30}""").jsonObject
        assertEquals(com.engquest.app.domain.RankInfo(7, 30, 36), Parse.rank(j))
        val unranked = Json.parseToJsonElement("""{"students":[],"classSize":36,"rank":null,"ranked":30}""").jsonObject
        assertEquals(com.engquest.app.domain.RankInfo(null, 30, 36), Parse.rank(unranked))
        assertNull(Parse.rank(Json.parseToJsonElement("""{"students":[]}""").jsonObject))
    }
}

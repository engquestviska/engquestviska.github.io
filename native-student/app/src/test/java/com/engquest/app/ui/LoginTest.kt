package com.engquest.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.engquest.app.FakeServer
import com.engquest.app.TEST_TOKEN
import com.engquest.app.testGraph
import com.engquest.app.ui.login.LoginScreen
import com.engquest.app.ui.login.LoginSuccess
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LoginTest {
    @get:Rule val compose = createComposeRule()
    private val fake = FakeServer()
    private val context: Context = RuntimeEnvironment.getApplication()
    private var done: LoginSuccess? = null

    @Before fun setUp() {
        context.getSharedPreferences("student-test", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After fun tearDown() = fake.stop()

    private fun start(note: String? = null) {
        val graph = testGraph(context, fake.start())
        compose.setContent { LoginScreen(graph.auth, note, onLoggedIn = { done = it }) }
    }

    private fun waitText(t: String) = compose.waitUntil(10_000) { compose.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private fun type(tag: String, text: String) = compose.onNodeWithTag(tag).performTextInput(text)

    private fun logIn(user: String = "XE2-01", pass: String = "abc123") {
        type("username", user)
        type("password", pass)
        compose.onNodeWithTag("login-button").performClick()
    }

    private val ok = """{"success":true,"token":"$TEST_TOKEN","mustChange":false,"student":{"className":"XE2","studentNo":1,"name":"Student 1","nickname":""}}"""

    @Test fun goodLoginHandsOverTheTokenAndStudent() {
        fake.replies["studentLogin"] = ok
        start()
        logIn()
        compose.waitUntil(10_000) { done != null }
        assertEquals(TEST_TOKEN, done!!.token)
        assertEquals("XE2", done!!.student.className)
        assertEquals(1, done!!.student.studentNo)
        // The password went in the body, never the link.
        assertTrue(fake.paths.none { it.contains("abc123") })
        assertTrue(fake.calls("studentLogin").single().contains("abc123"))
    }

    @Test fun emptyFieldsAskForBoth() {
        start()
        compose.onNodeWithTag("login-button").performClick()
        waitText("Type your username and password.")
        assertTrue(fake.calls("studentLogin").isEmpty())
    }

    @Test fun wrongPasswordSaysHowManyTriesAreLeft() {
        fake.replies["studentLogin"] = """{"error":"Wrong username or password","triesLeft":3}"""
        start()
        logIn()
        waitText("Wrong username or password. 3 tries left.")
        assertNull(done)
    }

    @Test fun lockedSaysHowManyMinutes() {
        fake.replies["studentLogin"] = """{"error":"Locked","retryAt":${System.currentTimeMillis() + 7 * 60_000L - 5_000}}"""
        start()
        logIn()
        waitText("Try again in 7 minutes")
    }

    @Test fun noNetworkMentionsPrivateDnsForXl() {
        start()
        fake.stop() // nothing answers: a dead connection
        logIn()
        waitText("one.one.one.one")
        waitText("Cannot reach the server")
    }

    @Test fun showAndHideRevealsThePassword() {
        start()
        type("password", "secret1")
        compose.onNodeWithText("secret1").assertDoesNotExist()
        compose.onNodeWithText("Show").performClick()
        compose.onNodeWithText("secret1").assertIsDisplayed()
        compose.onNodeWithText("Hide").performClick()
        compose.onNodeWithText("secret1").assertDoesNotExist()
    }

    @Test fun noteIsShown() {
        start(note = "Your login ended. Please log in again.")
        compose.onNodeWithTag("login-note").assertIsDisplayed()
    }

    private fun starterLogin() {
        fake.replies["studentLogin"] = ok.replace("\"mustChange\":false", "\"mustChange\":true")
        fake.replies["studentChangePassword"] = """{"success":true,"token":"$TEST_TOKEN"}"""
        start()
        logIn(pass = "starter1")
        waitText("Choose your own password")
        assertNull(done)
    }

    @Test fun newPasswordMustBeLongEnoughAndTypedTwiceTheSame() {
        starterLogin()
        type("new-password", "abc"); type("new-password2", "abc")
        compose.onNodeWithTag("login-button").performClick()
        waitText("Use at least 6 characters.")
        type("new-password", "def"); // now "abcdef" vs "abc"
        compose.onNodeWithTag("login-button").performClick()
        waitText("The two passwords are not the same.")
        assertTrue(fake.calls("studentChangePassword").isEmpty())
    }

    @Test fun newPasswordCannotBeTheStarterOne() {
        starterLogin()
        type("new-password", "starter1"); type("new-password2", "starter1")
        compose.onNodeWithTag("login-button").performClick()
        waitText("Choose a different password from the one on your slip.")
        assertTrue(fake.calls("studentChangePassword").isEmpty())
    }

    @Test fun savingTheNewPasswordLogsInAgainWithIt() {
        starterLogin()
        type("new-password", "mine-now"); type("new-password2", "mine-now")
        compose.onNodeWithTag("login-button").performClick()
        compose.waitUntil(10_000) { done != null }
        assertTrue(fake.calls("studentChangePassword").single().contains("mine-now"))
        // The second studentLogin call used the NEW password.
        assertTrue(fake.calls("studentLogin").last().contains("mine-now"))
        assertEquals("Student 1", done!!.student.name)
    }
}

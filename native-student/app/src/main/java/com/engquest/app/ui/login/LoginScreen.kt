package com.engquest.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.engquest.app.TestStudent
import com.engquest.app.data.AuthResult
import com.engquest.app.data.StudentAuth
import com.engquest.app.data.StudentInfo
import com.engquest.app.domain.Grade
import com.engquest.app.ui.common.Btn
import com.engquest.app.ui.common.Card
import com.engquest.app.ui.common.ErrorText
import com.engquest.app.ui.common.Field
import com.engquest.app.ui.common.Group
import com.engquest.app.ui.common.Line
import com.engquest.app.ui.common.Note
import com.engquest.app.ui.theme.Corner
import com.engquest.app.ui.theme.EqTheme
import com.engquest.app.ui.theme.LocalEq
import com.engquest.app.ui.theme.Tint
import kotlinx.coroutines.launch

/** What a finished login gives the app. */
data class LoginSuccess(val token: String, val student: StudentInfo)

/** The shortest new password the server accepts. */
const val MIN_PASSWORD = 6

/** Why a new password is refused, in words for the student (same as the website), or null if fine. */
fun newPasswordProblem(old: String, a: String, b: String): String? = when {
    a.length < MIN_PASSWORD -> "Use at least $MIN_PASSWORD letters or numbers."
    a != b -> "The two passwords are not the same."
    a == old -> "Choose a password that is different from the old one."
    else -> null
}

/**
 * The one way in: username + password (made by the teacher). A starter password goes on to a forced
 * new-password step. [note] says why the student is here (the login ended, etc.).
 */
@Composable
fun LoginScreen(auth: StudentAuth, note: String?, testStudents: List<TestStudent> = emptyList(), onLoggedIn: (LoginSuccess) -> Unit) {
    var username by rememberSaveable { mutableStateOf("") }
    // Passwords are not kept in saved state (they would be copied into the activity's state bundle).
    var password by remember { mutableStateOf("") }
    var changing by remember { mutableStateOf(false) }
    var newPass by remember { mutableStateOf("") }
    var newPass2 by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun finish(r: AuthResult.LoggedIn) = onLoggedIn(LoginSuccess(r.token, r.student))

    fun submitLogin() {
        if (username.isBlank() || password.isEmpty()) { message = "Type your username and password."; return }
        busy = true; message = null
        scope.launch {
            when (val r = auth.login(username, password)) {
                is AuthResult.LoggedIn -> if (r.mustChange) changing = true else finish(r)
                else -> message = auth.message(r)
            }
            busy = false
        }
    }

    fun submitChange() {
        newPasswordProblem(password, newPass, newPass2)?.let { message = it; return }
        busy = true; message = null
        scope.launch {
            when (val r = auth.changePassword(username, password, newPass)) {
                // The change reply has no student details, so log in once more with the new password.
                is AuthResult.PasswordChanged -> when (val again = auth.login(username, newPass)) {
                    is AuthResult.LoggedIn -> finish(again)
                    else -> { changing = false; password = ""; message = "Password saved. Please log in again." }
                }
                else -> message = auth.message(r)
            }
            busy = false
        }
    }

    EqTheme(Grade.G10) {
        val eq = LocalEq.current
        Column(Modifier.fillMaxSize().background(eq.bg).statusBarsPadding().imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 48.dp)) {
            Text(if (changing) "Make your own password" else "English Quest", style = MaterialTheme.typography.headlineLarge, color = eq.ink)
            Text(
                if (changing) "You only do this once. Pick something you will remember." else "Use the username and password your teacher gave you.",
                style = MaterialTheme.typography.bodyLarge, color = eq.muted, modifier = Modifier.padding(top = 6.dp),
            )
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = Tint.amberInk, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(Corner.button).background(Tint.amber).padding(14.dp).testTag("login-note"))
            if (!changing && testStudents.isNotEmpty()) Group(testStudents.map { t -> { Line(t.label, t.about, onClick = { username = t.username; password = t.password; submitLogin() }) } }, "Test app: tap a name to enter")
            Spacer(Modifier.height(22.dp))
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (!changing) {
                        Field("Username", username, { username = it }, "username", placeholder = "Like XE1-07", enabled = !busy, keyboard = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii))
                        Field("Password", password, { password = it }, "password", secret = true, enabled = !busy)
                    } else {
                        Field("New password", newPass, { newPass = it }, "new-password", secret = true, enabled = !busy)
                        Field("Type it again", newPass2, { newPass2 = it }, "new-password2", secret = true, enabled = !busy)
                    }
                    ErrorText(message)
                    Btn(if (busy) "Checking" else if (changing) "Save and continue" else "Log in", { if (changing) submitChange() else submitLogin() }, Modifier.testTag("login-button"), enabled = !busy)
                }
            }
            Note(if (changing) "At least $MIN_PASSWORD letters or numbers." else "Forgot your password? Ask your teacher for a new one.")
        }
    }
}

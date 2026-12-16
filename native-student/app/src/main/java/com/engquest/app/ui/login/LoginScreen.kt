package com.engquest.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.engquest.app.data.AuthResult
import com.engquest.app.data.StudentAuth
import com.engquest.app.data.StudentInfo
import com.engquest.app.domain.Grade
import com.engquest.app.ui.common.QuestHeader
import com.engquest.app.ui.theme.EqTheme
import com.engquest.app.ui.theme.LocalEq
import kotlinx.coroutines.launch

/** What a finished login gives the app. */
data class LoginSuccess(val token: String, val student: StudentInfo)

/** The shortest new password the server accepts. */
const val MIN_PASSWORD = 6

/** Why [newPasswordProblem] refused, in words for the student (same as the website), or null if fine. */
fun newPasswordProblem(starter: String, a: String, b: String): String? = when {
    a.length < MIN_PASSWORD -> "Use at least $MIN_PASSWORD characters."
    a != b -> "The two passwords are not the same."
    a == starter -> "Choose a different password from the one on your slip."
    else -> null
}

/**
 * Username + password (made by the teacher). A starter password goes on to a forced new-password
 * step. [note] says why the student is here (the login ended, etc.).
 */
@Composable
fun LoginScreen(auth: StudentAuth, note: String?, onLoggedIn: (LoginSuccess) -> Unit) {
    var username by rememberSaveable { mutableStateOf("") }
    // Passwords are not kept in saved state (they would be copied into the activity's state bundle).
    var password by remember { mutableStateOf("") }
    // Set after a starter-password login: the typed username/password are kept for the change call.
    var changing by remember { mutableStateOf(false) }
    var newPass by remember { mutableStateOf("") }
    var newPass2 by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var show by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun finish(r: AuthResult.LoggedIn) = onLoggedIn(LoginSuccess(r.token, r.student))

    fun submitLogin() {
        if (username.isBlank() || password.isEmpty()) { message = "Type your username and password."; return }
        busy = true; message = null
        scope.launch {
            when (val r = auth.login(username, password)) {
                is AuthResult.LoggedIn -> if (r.mustChange) { changing = true; show = false } else finish(r)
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
                is AuthResult.PasswordChanged -> {
                    // The change reply has no student details, so log in once more with the new password.
                    when (val again = auth.login(username, newPass)) {
                        is AuthResult.LoggedIn -> finish(again)
                        else -> { changing = false; password = ""; message = "Password saved. Please log in again." }
                    }
                }
                else -> message = auth.message(r)
            }
            busy = false
        }
    }

    EqTheme(Grade.G10) {
        Column(Modifier.fillMaxSize().background(LocalEq.current.bg).imePadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            QuestHeader(
                eyebrow = "Welcome to",
                title = "EngQuest",
                subtitle = if (changing) "Choose your own password" else "Log in with your username and password",
                onBack = if (changing) ({ changing = false; newPass = ""; newPass2 = ""; message = null }) else null,
            )
            if (note != null) {
                Text(
                    note, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF92400E),
                    modifier = Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFEF3C7)).padding(12.dp).testTag("login-note"),
                )
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!changing) {
                    OutlinedTextField(
                        value = username, onValueChange = { username = it }, singleLine = true, enabled = !busy,
                        label = { Text("Username") }, placeholder = { Text("Example: XE1-07") },
                        modifier = Modifier.fillMaxWidth().testTag("username"), shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                    )
                    PasswordField("Password", password, show, !busy, { password = it }, { show = !show }, Modifier.testTag("password"))
                } else {
                    Text("Your teacher gave you a starter password. Choose a new one that only you know (at least $MIN_PASSWORD characters).",
                        style = MaterialTheme.typography.bodyMedium)
                    PasswordField("New password", newPass, show, !busy, { newPass = it }, { show = !show }, Modifier.testTag("new-password"))
                    PasswordField("Type it again", newPass2, show, !busy, { newPass2 = it }, { show = !show }, Modifier.testTag("new-password2"))
                }
                if (message != null) {
                    Text(message.orEmpty(), color = Color(0xFFB91C1C), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("login-message"))
                }
                Button(
                    onClick = { if (changing) submitChange() else submitLogin() }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("login-button"), shape = RoundedCornerShape(16.dp),
                ) { Text(if (busy) "Checking..." else if (changing) "Save and continue" else "Log in", modifier = Modifier.padding(vertical = 6.dp)) }
                if (!changing) {
                    Text("Forgot your password? Ask your teacher for a new one.", style = MaterialTheme.typography.bodySmall, color = LocalEq.current.muted)
                }
            }
        }
    }
}

@Composable
private fun PasswordField(
    label: String, value: String, shown: Boolean, enabled: Boolean,
    onChange: (String) -> Unit, onToggle: () -> Unit, modifier: Modifier,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, enabled = enabled,
        label = { Text(label) }, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = { TextButton(onClick = onToggle) { Text(if (shown) "Hide" else "Show") } },
    )
}

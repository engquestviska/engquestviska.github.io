package com.engquest.teacher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.engquest.teacher.TestCopy
import com.engquest.teacher.data.ApiError
import com.engquest.teacher.data.Session
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.PageGrey
import kotlinx.coroutines.launch

/**
 * The login screen. [note] is the line under the title (e.g. the
 * "log in again" message after the password stopped working); [initialUsername] pre-fills.
 */
@Composable
fun LoginScreen(session: Session, note: String, initialUsername: String) {
    var username by rememberSaveable { mutableStateOf(initialUsername) }
    // Not saveable: the password never goes into saved instance state.
    var password by remember { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    // Not saveable: a recreated screen has lost the check in progress, so it must not stay "Checking…".
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        val u = username.trim()
        val p = password.trim()
        if (busy) return
        if (u.isEmpty() || p.isEmpty()) {
            error = "Please type your username and password."
            return
        }
        busy = true
        error = null
        scope.launch {
            error = try {
                if (session.login(u, p)) null else "That username or password didn't work. Please check and try again."
            } catch (e: ApiError) {
                loginErrorText(e)
            }
            busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().background(PageGrey).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(72.dp).background(Brand, Corner.card), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Logo, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
        }
        Text("EngQuest Teacher", style = MaterialTheme.typography.headlineLarge, color = Ink, modifier = Modifier.padding(top = 16.dp))
        Text(note, style = MaterialTheme.typography.bodyMedium, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 22.dp))
        TestCopy.teacher?.let { pretend ->
            Btn("Enter with pretend classes", {
                username = pretend.username
                password = pretend.password
                submit()
            }, Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(bottom = 16.dp), Kind.QUIET)
        }
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(Corner.card).background(Color.White).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Field("Username", username, { username = it }, "loginUser", keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next))
            Field("Password", password, { password = it }, "loginPass", secret = true, keyboard = KeyboardOptions(imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { submit() }))
            error?.let { Text(it, color = Bad, style = MaterialTheme.typography.bodySmall) }
            Btn(if (busy) "Checking…" else "Log in", { submit() }, Modifier.fillMaxWidth(), enabled = !busy)
        }
    }
}

/** Why the login could not be checked, in plain words. */
fun loginErrorText(e: ApiError): String = when (e) {
    is ApiError.Offline -> "No internet connection. Check your Wi-Fi or mobile data, then try again."
    is ApiError.RetryLater -> "The server is busy right now. Please try again in a moment."
    is ApiError.Unauthorized -> "That username or password didn't work. Please check and try again."
    is ApiError.Server -> {
        val code = Regex("""\b(\d{3})\b""").find(e.userMessage)?.value
        if (code != null) "The server had a problem ($code). Please try again later."
        else "The server had a problem. Please try again later."
    }
}

package com.engquest.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.engquest.app.AppGraph
import com.engquest.app.data.AuthResult
import com.engquest.app.domain.Profile
import com.engquest.app.push.NOTIFY_KINDS
import com.engquest.app.ui.common.Btn
import com.engquest.app.ui.common.ErrorText
import com.engquest.app.ui.common.Field
import com.engquest.app.ui.common.Group
import com.engquest.app.ui.common.Line
import com.engquest.app.ui.common.Link
import com.engquest.app.ui.common.Note
import com.engquest.app.ui.login.newPasswordProblem
import com.engquest.app.ui.theme.LocalEq
import kotlinx.coroutines.launch

/** Which news makes the phone buzz. [allowed] and [ask] come from Android's own permission. */
@Composable
fun NotificationsSheet(graph: AppGraph, p: Profile, allowed: () -> Boolean, ask: () -> Unit) {
    val n = graph.notify
    var tick by remember { mutableIntStateOf(0) }
    fun changed() { tick++; graph.syncNotifyPrefs(p) }
    key(tick) {
        Group(listOf({ Line("Notifications", if (n.on) "Your phone tells you the news" else "Off") { Toggle("Notifications", n.on, "switch-on") { on -> n.on = on; if (on && !allowed()) ask(); changed() } } }))
        if (n.on && !allowed()) { Note("Your phone is blocking EngQuest."); Link("Open phone settings", ask) }
        if (n.on) Group(NOTIFY_KINDS.map { (k, label) -> { Line(label) { Toggle(label, n.wants(k), "switch-$k") { n.set(k, it); changed() } } } }, "Tell me about", "All news is always on Home too.")
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, tag: String, onChange: (Boolean) -> Unit) =
    Switch(on, onChange, Modifier.testTag(tag).semantics { contentDescription = label }, colors = SwitchDefaults.colors(checkedTrackColor = LocalEq.current.accent))

@Composable
fun PasswordSheet(graph: AppGraph, p: Profile, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Field("Password now", old, { old = it }, "pass-old", secret = true, enabled = !busy)
        Field("New password", new, { new = it }, "pass-new", secret = true, enabled = !busy)
        Field("New password again", again, { again = it }, "pass-again", secret = true, enabled = !busy)
        ErrorText(error)
        Btn(if (busy) "Saving" else "Save", {
            error = if (old.isEmpty()) "Type your password now first." else newPasswordProblem(old, new, again)
            if (error != null) return@Btn
            busy = true
            scope.launch {
                when (val r = graph.auth.changePassword("${p.classId}-${p.studentNo.toString().padStart(2, '0')}", old, new)) {
                    is AuthResult.PasswordChanged -> { graph.tokens.save(r.token); onDone() }
                    is AuthResult.LoggedIn -> { graph.tokens.save(r.token); onDone() }
                    else -> error = graph.auth.message(r).replace("username or ", "")
                }
                busy = false
            }
        }, Modifier.testTag("pass-save"), enabled = !busy)
    }
}

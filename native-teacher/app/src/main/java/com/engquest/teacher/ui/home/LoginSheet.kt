package com.engquest.teacher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.engquest.teacher.data.NewLogin
import com.engquest.teacher.data.Repo
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.BottomSheet
import com.engquest.teacher.ui.Btn
import com.engquest.teacher.ui.Field
import com.engquest.teacher.ui.Pick
import com.engquest.teacher.ui.attendance.parseStudents
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Muted
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/** The student's name for a class and number, from the saved class list first; null when there is none. */
internal suspend fun studentName(repo: Repo, className: String, no: String): String? =
    repo.load("getClassData", className).firstOrNull { it.json != null || !it.refreshing }
        ?.json?.let(::parseStudents)?.firstOrNull { it.no == no }?.name

/**
 * "A student forgot their password": pick the class, type the number, check the name, and read the new
 * password out. The name is shown before anything happens, so a wrong number is noticed in time.
 */
@Composable
fun LoginSheet(nameOf: suspend (className: String, no: String) -> String?, onReset: suspend (className: String, no: String) -> NewLogin, onDismiss: () -> Unit) {
    var cls by remember { mutableStateOf<String?>(null) }
    var number by remember { mutableStateOf("") }
    var name by remember(cls, number) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<NewLogin?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(cls, number) {
        val c = cls
        if (c != null && number.isNotEmpty()) name = nameOf(c, number)
    }

    fun submit() {
        val c = cls ?: return
        if (busy || number.isEmpty()) return
        busy = true
        scope.launch {
            // Shown whatever happens meanwhile: a password that was made must never be lost.
            result = onReset(c, number)
            busy = false
        }
    }

    BottomSheet("Forgot password", onDismiss) {
        val made = result?.takeIf { it.problem == null }
        if (made != null) {
            Column(Modifier.fillMaxWidth().clip(Corner.card).background(Color.White).padding(18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("New password for ${made.name}", color = Ink, style = MaterialTheme.typography.titleMedium)
                SelectionContainer(Modifier.padding(top = 12.dp)) {
                    Column {
                        Text("Username", color = Muted, style = MaterialTheme.typography.bodySmall)
                        Text(made.username, color = Ink, style = MaterialTheme.typography.headlineMedium)
                        Text("Password", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
                        Text(made.password, color = Ink, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("newPassword"))
                    }
                }
                Text(
                    "Give it to the student now. It is shown only this one time. They choose their own password when they log in.",
                    color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp),
                )
            }
            Btn("Done", onDismiss, Modifier.fillMaxWidth().padding(top = 14.dp))
        } else {
            Text("Class", color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Classes.ALL.forEach { c ->
                    Pick(c.label, cls == c.id, Modifier.testTag("loginClass-${c.id}")) { if (!busy) { cls = c.id; result = null } }
                }
            }
            Field(
                "Student number", number,
                { v -> if (!busy) { number = v.filter(Char::isDigit).trimStart('0').take(2); result = null } },
                "loginNumber", Modifier.padding(top = 14.dp),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            name?.let { Text("$it. The old password stops working.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 8.dp).testTag("loginName")) }
            result?.problem?.let { Text(it, color = Bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 10.dp).testTag("loginProblem")) }
            Btn(
                if (busy) "Making it…" else name?.let { "New password for ${Core.firstName(it)}" } ?: "Make a new password",
                ::submit, Modifier.fillMaxWidth().padding(top = 14.dp).testTag("loginGo"),
                enabled = !busy && cls != null && number.isNotEmpty(),
            )
        }
    }
}

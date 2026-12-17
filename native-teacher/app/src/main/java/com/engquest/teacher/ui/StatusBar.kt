package com.engquest.teacher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.engquest.teacher.data.OutboxItem
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.BadSoft
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.BrandSoft
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.Warn
import com.engquest.teacher.ui.theme.WarnSoft
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * A small floating label over the page: how many changes are still on their way, and
 * how many the server refused. It sits over the page (not in it), so the page never jumps when it
 * appears or goes away. Shows nothing when everything is sent.
 */
@Composable
fun StatusBar(pending: Int, failed: Int, online: Boolean, onOpenFailed: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = pending > 0 || failed > 0,
        modifier = modifier,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (pending > 0) {
                val changes = if (pending == 1) "1 change" else "$pending changes"
                StatusChip(
                    text = if (online) "$changes waiting to send" else "No internet. $changes waiting to send",
                    icon = AppIcons.Cloud,
                    color = if (online) Brand else Warn,
                    background = if (online) BrandSoft else WarnSoft,
                )
            }
            if (failed > 0) {
                StatusChip("$failed not saved. Tap to see", AppIcons.Warning, Bad, BadSoft, onOpenFailed)
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, icon: ImageVector, color: Color, background: Color, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .shadow(4.dp, Corner.button) // lifted: it lies over the list
            .background(background, Corner.button)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 44.dp) else Modifier)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium)
    }
}

/** Lists the changes the server refused, each with what it was, why, and Try again / Throw away. */
@Composable
fun FailedSheet(items: List<OutboxItem>, onRetry: (OutboxItem) -> Unit, onDiscard: (OutboxItem) -> Unit, onDismiss: () -> Unit) {
    BottomSheet("Changes not saved", onDismiss) {
        Text("The server did not accept these.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { item ->
                Column(Modifier.fillMaxWidth().clip(Corner.card).background(Color.White).padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)) {
                    Text(describeChange(item), color = Ink, style = MaterialTheme.typography.titleMedium)
                    Text(plainServerError(item.error), color = Bad, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Link("Throw away", { onDiscard(item) }, color = Bad)
                        Link("Try again", { onRetry(item) })
                    }
                }
            }
        }
    }
}

/** What a queued change was, in plain words, e.g. "Attendance for X E-2 (2026-10-27)". */
fun describeChange(item: OutboxItem): String {
    val p = runCatching { Json.parseToJsonElement(item.paramsJson) as JsonObject }.getOrNull()
        ?.mapValues { (it.value as? JsonPrimitive)?.contentOrNull.orEmpty() }
        .orEmpty()
    val cls = Classes.ALL.firstOrNull { it.id == item.className }?.label ?: item.className
    val student = p["studentNo"]?.takeIf { it.isNotBlank() }?.let { "student no. $it, " }.orEmpty()
    val date = p["date"]?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    return when (item.action) {
        "saveAttendance" -> "Attendance for $cls$date"
        "removeAttendanceMeeting" -> "Removing a meeting from $cls$date"
        "incrementActiveness" -> {
            val taking = p["delta"]?.startsWith("-") == true
            val reason = p["column"]?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            (if (taking) "Taking back XP$reason" else "XP$reason") + " for $student$cls"
        }
        "awardXp" -> {
            val taking = p["delta"]?.startsWith("-") == true
            val reason = p["reason"]?.takeIf { it.isNotBlank() }?.let { " (${p["points"]} for $it)" }.orEmpty()
            (if (taking) "Taking back XP$reason" else "XP$reason") + " for $student$cls"
        }
        "saveXpCategory" -> "Saving the XP button ${p["name"].orEmpty()}"
        "deleteXpCategory" -> "Deleting the XP button ${p["name"].orEmpty()}"
        "saveChapterScore", "saveFinalScore" -> "Score for $student$cls"
        "checkTask" -> (if (p["decision"] == "rejected") "Sending back " else "Approving ") + "${Core.taskLabel(p["taskKey"].orEmpty())} for $student$cls"
        "reviewTaskSubmission" -> "Reviewing a submission for $student$cls"
        "registerDevice" -> "Turning on notifications for this phone"
        else -> if (cls.isNotBlank()) "A change for $cls" else "A change"
    }
}

private val HTTP_CODE = Regex("""^Server error (\d{3})\.?$""")

/** The server's reason for refusing a change, in words a teacher can read. */
fun plainServerError(message: String?): String {
    val text = message?.trim().orEmpty()
    HTTP_CODE.matchEntire(text)?.let { return "The server couldn't save this (${it.groupValues[1]})." }
    return when {
        text.isEmpty() -> "The server couldn't save this."
        // Never show raw data or code to the teacher.
        text.startsWith("{") || text.startsWith("[") || text.contains("Exception") || text.length > 160 ->
            "The server couldn't save this."
        else -> text
    }
}

package com.engquest.teacher.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engquest.teacher.AppGraph
import com.engquest.teacher.domain.ClassInfo
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.AppIcons
import com.engquest.teacher.ui.Btn
import com.engquest.teacher.ui.ConfirmDialog
import com.engquest.teacher.ui.Divider
import com.engquest.teacher.ui.LeaveGuard
import com.engquest.teacher.ui.Link
import com.engquest.teacher.ui.Loading
import com.engquest.teacher.ui.Message
import com.engquest.teacher.ui.home.listShape
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Fill
import com.engquest.teacher.ui.theme.Good
import com.engquest.teacher.ui.theme.GreyInk
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Line
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.Warn
import java.util.Calendar
import java.util.TimeZone

private val DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val LETTER = mapOf("Present" to "P", "Absent" to "A", "Sick" to "S", "Permit" to "I")

private fun statusColor(status: String): Color = when (status) {
    "Present" -> Good
    "Absent" -> Bad
    "Sick" -> Warn
    else -> Brand
}

private fun isoParts(iso: String): Triple<Int, Int, Int>? {
    val p = iso.split('-').mapNotNull { it.toIntOrNull() }
    return if (p.size == 3) Triple(p[0], p[1], p[2]) else null
}

/** "Tue, 27 Oct (today)" for a yyyy-MM-dd date. */
internal fun niceDate(iso: String, today: String = todayIso()): String {
    val (y, m, d) = isoParts(iso) ?: return iso
    val day = Calendar.getInstance().apply { clear(); set(y, m - 1, d) }.get(Calendar.DAY_OF_WEEK) - 1
    return "${DAYS[day]}, $d ${MONTHS[m - 1]}" + if (iso == today) " (today)" else ""
}

private fun utcMillis(iso: String): Long? {
    val (y, m, d) = isoParts(iso) ?: return null
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d) }.timeInMillis
}

private fun isoFromUtcMillis(ms: Long): String {
    val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms }
    return "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

/** The Attendance tab: pick a day, tap P / A / S / I for each student, then Save. */
@Composable
fun AttendanceScreen(graph: AppGraph, classInfo: ClassInfo, guard: LeaveGuard) {
    val scope = rememberCoroutineScope()
    val vm = remember(classInfo.id) { AttendanceViewModel(graph, classInfo, scope) }
    DisposableEffect(vm) { onDispose { vm.close() } }

    // Tell the shell while there are marks that would be lost by leaving.
    val unsaved = vm.dirty
    LaunchedEffect(unsaved, classInfo.id) {
        guard.unsaved = if (unsaved) "Your attendance changes for ${classInfo.label} are not saved yet." else null
    }
    DisposableEffect(vm) { onDispose { guard.unsaved = null } }

    if (vm.loaded && vm.students.isNotEmpty()) AttendanceBody(vm)
    else Box(Modifier.padding(horizontal = 16.dp)) {
        when {
            !vm.loaded && vm.loading -> Loading("Loading ${classInfo.label}")
            !vm.loaded -> Message("Could not load the class", vm.error ?: "Please check the internet and try again.", "Try again" to vm::start)
            else -> Message("No students in ${classInfo.label}", "Pick another class at the top.", null)
        }
    }
}

@Composable
private fun AttendanceBody(vm: AttendanceViewModel) {
    var pickDate by remember { mutableStateOf(false) }
    var askRemove by remember { mutableStateOf(false) }
    var switchTo by remember { mutableStateOf<String?>(null) }
    val today = remember { todayIso() }

    fun goToDate(iso: String) {
        if (iso == vm.date) return
        if (vm.dirty) switchTo = iso else vm.showDate(iso)
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().testTag("attendanceList"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            item { DateRow(vm, today, onPick = { pickDate = true }, onAllPresent = vm::markEveryonePresent, onRemove = { askRemove = true }) }
            item { Summary(vm.counts) }
            itemsIndexed(vm.students, key = { _, s -> s.no }) { i, s ->
                Column(Modifier.clip(listShape(i, vm.students.size)).background(Color.White)) {
                    if (i > 0) Divider()
                    StudentRow(s.no, s.nickname.ifBlank { s.name }, vm.marks[s.no] ?: "Present", vm.saving) { vm.mark(s.no, it) }
                }
            }
        }
        SaveBar(vm)
    }

    if (pickDate) {
        DatePickerSheet(
            current = vm.date,
            today = today,
            onPick = { pickDate = false; goToDate(it) },
            onDismiss = { pickDate = false },
        )
    }
    if (askRemove) {
        ConfirmDialog(
            title = "Remove this meeting?",
            text = "This deletes everyone's marks for ${niceDate(vm.date, today)} in ${vm.classInfo.label}. It cannot be undone.",
            confirmLabel = "Remove",
            confirmTag = "confirmRemove",
            onConfirm = { askRemove = false; vm.removeMeeting() },
            onDismiss = { askRemove = false },
        )
    }
    switchTo?.let { iso ->
        ConfirmDialog(
            title = "Leave without saving?",
            text = "Your attendance changes for ${vm.classInfo.label} are not saved yet.",
            confirmLabel = "Leave",
            confirmTag = "confirmSwitchDate",
            onConfirm = { switchTo = null; vm.showDate(iso) },
            onDismiss = { switchTo = null },
        )
    }
}

@Composable
private fun DateRow(
    vm: AttendanceViewModel,
    today: String,
    onPick: () -> Unit,
    onAllPresent: () -> Unit,
    onRemove: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(Corner.card).background(Color.White), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable(role = Role.Button, onClick = onPick).padding(horizontal = 16.dp, vertical = 10.dp).testTag("dateRow")) {
            Text(niceDate(vm.date, today), style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(
                (vm.meeting?.let { "Meeting ${it.number}" } ?: "New meeting") + ". Tap to change the day",
                color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("meetingLabel"),
            )
        }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.testTag("attendanceMenu")) {
                Icon(AppIcons.More, contentDescription = "More for this meeting", tint = Brand, modifier = Modifier.size(24.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Mark everyone Present", style = MaterialTheme.typography.bodyMedium) },
                    onClick = { menu = false; onAllPresent() },
                )
                if (vm.meeting != null) {
                    DropdownMenuItem(
                        text = { Text("Remove this meeting", color = Bad, style = MaterialTheme.typography.bodyMedium) },
                        onClick = { menu = false; onRemove() },
                    )
                }
            }
        }
    }
}

/** The four counts. They also teach the letters on the buttons below. */
@Composable
private fun Summary(counts: Map<String, Int>) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Core.STATUSES.forEach { status ->
            Column(Modifier.weight(1f).testTag("chip-$status"), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${counts[status] ?: 0}", style = MaterialTheme.typography.headlineMedium, color = statusColor(status), modifier = Modifier.testTag("count-$status"))
                Text("${LETTER.getValue(status)}  $status", style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun StudentRow(no: String, name: String, mark: String, locked: Boolean, onMark: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).testTag("row-$no"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(no, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(28.dp))
        Text(name, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Core.STATUSES.forEach { status ->
                val on = mark == status
                Box(
                    Modifier.size(width = 42.dp, height = 44.dp).clip(Corner.small).background(if (on) statusColor(status) else Fill)
                        .selectable(selected = on, enabled = !locked, role = Role.RadioButton, onClick = { onMark(status) })
                        .semantics { contentDescription = "$status, $name" }.testTag("mark-$no-$status"),
                    contentAlignment = Alignment.Center,
                ) { Text(LETTER.getValue(status), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else GreyInk) }
            }
        }
    }
}

@Composable
private fun SaveBar(vm: AttendanceViewModel) {
    val n = vm.changes
    val title: String
    val sub: String
    when {
        vm.saving -> { title = "Saving…"; sub = "${vm.students.size} students" }
        vm.meeting == null -> {
            title = "Not saved yet"
            sub = if (n > 0) "$n marked not present" else "Everyone is Present"
        }
        n > 0 -> { title = "Not saved yet"; sub = "$n change" + if (n > 1) "s" else "" }
        else -> { title = "Saved"; sub = "Meeting ${vm.meeting?.number}. ${vm.counts["Present"] ?: 0} present" }
    }
    Column(Modifier.fillMaxWidth().background(Color.White).testTag("saveBar")) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = if (title == "Saved") Good else Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("saveTitle"))
                Text(sub, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Btn("Save", vm::save, Modifier.width(120.dp).testTag("saveButton"), enabled = vm.canSave)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerSheet(current: String, today: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val latest = remember(today) { utcMillis(today) ?: Long.MAX_VALUE }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = utcMillis(current),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= latest
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Link("Show", { onPick(state.selectedDateMillis?.let(::isoFromUtcMillis) ?: current) }, Modifier.testTag("showDate")) },
        dismissButton = {
            Row {
                Link("Today", { onPick(today) }, Modifier.testTag("todayDate"))
                Link("Cancel", onDismiss)
            }
        },
    ) {
        DatePicker(state = state)
    }
}

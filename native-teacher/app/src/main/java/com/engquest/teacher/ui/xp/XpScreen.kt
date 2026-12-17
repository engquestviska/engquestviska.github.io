package com.engquest.teacher.ui.xp

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engquest.teacher.AppGraph
import com.engquest.teacher.domain.ClassInfo
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.Avatar
import com.engquest.teacher.ui.BottomSheet
import com.engquest.teacher.ui.Btn
import com.engquest.teacher.ui.ConfirmDialog
import com.engquest.teacher.ui.Field
import com.engquest.teacher.ui.Link
import com.engquest.teacher.ui.Loading
import com.engquest.teacher.ui.Message
import com.engquest.teacher.ui.Segment
import com.engquest.teacher.ui.Segments
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.BadSoft
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.BrandSoft
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Good
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Muted
import kotlinx.coroutines.delay

private const val MINUS = "−"

/** The Give XP tab: pick a reason once, then tap each student who earned it. */
@Composable
fun XpScreen(graph: AppGraph, classInfo: ClassInfo) {
    val scope = rememberCoroutineScope()
    val vm = remember(classInfo.id) { XpViewModel(graph, classInfo, scope) }
    DisposableEffect(vm) { onDispose { vm.close() } }

    if (vm.loaded && vm.students.isNotEmpty()) XpBody(vm)
    else Box(Modifier.padding(horizontal = 16.dp)) {
        when {
            !vm.loaded && vm.loading -> Loading("Loading ${classInfo.label}")
            !vm.loaded -> Message("Could not load the class", vm.error ?: "Please check the internet and try again.", "Try again" to vm::start)
            else -> Message("No students in ${classInfo.label}", "Pick another class at the top.", null)
        }
    }
}

/** The "+ New" sheet is open with nothing to change, or open on the saved button being changed. */
private sealed interface Sheet {
    data object New : Sheet
    data class Edit(val reason: Reason) : Sheet
}

@Composable
private fun XpBody(vm: XpViewModel) {
    val r = vm.reason
    val sign = if (vm.takeBack) MINUS else "+"
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Segments(
                listOf(Segment("Give", "mode-give"), Segment("Take back", "mode-minus", hot = Bad)),
                if (vm.takeBack) 1 else 0, Modifier.padding(bottom = 10.dp),
            ) { vm.chooseTakeBack(it == 1) }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NewChip { sheet = Sheet.New }
                vm.reasons.forEach { x ->
                    val onHold = if (x.key.startsWith("custom:")) ({ sheet = Sheet.Edit(x) }) else null
                    ReasonChip(x, x.key == r.key, sign, onHold) { vm.pickReason(x) }
                }
            }
            Text(
                if (vm.takeBack) "Tap a student to take back ${r.xp} XP for ${r.label}" else "Tap a student to give +${r.xp} XP for ${r.label}",
                color = if (vm.takeBack) Bad else Muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp).testTag("xpHint"),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 84.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(vm.students, key = { it.no }) { s ->
                    Tile(s, vm.takeBack, vm.pops[s.no]) { vm.tap(s.no) }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(16.dp)) {
            vm.toast?.let { Toast(it, onGone = { vm.clearToast(it) }) }
        }
        sheet?.let { open -> CustomSheet((open as? Sheet.Edit)?.reason, vm) { sheet = null } }
    }
}

/** Type a reason and exact points: new when [editing] is null, otherwise changes that saved button. */
@Composable
private fun CustomSheet(editing: Reason?, vm: XpViewModel, onClose: () -> Unit) {
    var label by remember { mutableStateOf(editing?.label.orEmpty()) }
    var points by remember { mutableStateOf(editing?.xp?.toString().orEmpty()) }
    var keep by remember { mutableStateOf(true) }
    var problem by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }

    fun done() {
        problem = customXpProblem(label, points)
        if (problem != null) return
        val reason = label.trim()
        val xp = points.trim().toInt()
        if (keep || editing != null) vm.saveCategory(reason, xp, editing) else vm.useOnce(reason, xp)
        onClose()
    }

    BottomSheet(if (editing == null) "New XP reason" else "Change this button", onClose) {
        Field(
            "Reason", label, { label = it; problem = null }, "customReason",
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        Field(
            "Points", points, { typed -> points = typed.filter(Char::isDigit); problem = null }, "customPoints", Modifier.padding(top = 12.dp),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { done() }),
        )
        if (editing == null) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Keep this as a button", color = Ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = keep, onCheckedChange = { keep = it }, modifier = Modifier.testTag("customKeep"))
            }
        }
        problem?.let { Text(it, color = Bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 8.dp).testTag("customProblem")) }
        Btn(if (editing == null) "Use these points" else "Save changes", ::done, Modifier.fillMaxWidth().padding(top = 14.dp).testTag("customDone"))
        if (editing != null) Link("Delete this button", { deleting = true }, Modifier.fillMaxWidth().testTag("customDelete"), color = Bad)
    }
    if (deleting && editing != null) {
        ConfirmDialog(
            title = "Delete ${editing.label}?",
            text = "Students keep the points they already earned.",
            confirmLabel = "Delete",
            confirmTag = "confirmDeleteCategory",
            onConfirm = {
                vm.deleteCategory(editing)
                onClose()
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun NewChip(onClick: () -> Unit) {
    Box(
        Modifier.clip(Corner.small).background(BrandSoft).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = 14.dp).testTag("reason-new"),
        contentAlignment = Alignment.Center,
    ) { Text("New", color = Brand, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReasonChip(reason: Reason, on: Boolean, sign: String, onHold: (() -> Unit)?, onClick: () -> Unit) {
    Row(
        Modifier.clip(Corner.small).background(if (on) Brand else Color.White).semantics { selected = on }
            .combinedClickable(role = Role.RadioButton, onLongClickLabel = "Change", onLongClick = onHold, onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = 14.dp).testTag("reason-${reason.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(reason.label, color = if (on) Color.White else Ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Text("$sign${reason.xp}", color = if (on) Color.White else Brand, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Tile(s: XpStudent, takeBack: Boolean, pop: XpPop?, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(Corner.card).background(if (takeBack) BadSoft else Color.White).clickable(role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 10.dp).testTag("tile-${s.no}"),
    ) {
        Text(s.no, color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.TopStart))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            // The points that were just given take the place of the initials for a moment.
            if (pop == null) Avatar(Core.initials(s.name), 44)
            else Box(Modifier.size(44.dp).background(if (pop.negative) Bad else Good, CircleShape), contentAlignment = Alignment.Center) {
                Text(pop.text, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.testTag("pop-${s.no}"))
            }
            Text(
                Core.firstName(s.name), color = Ink, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
            )
            Text("${s.total} XP", color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("total-${s.no}"))
        }
    }
}

@Composable
private fun Toast(toast: XpToast, onGone: () -> Unit) {
    LaunchedEffect(toast) {
        delay(if (toast.undo != null) 5_000 else 3_000)
        onGone()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (toast.isError) Bad else Ink, Corner.button)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            toast.text,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp).testTag("toast"),
        )
        toast.undo?.let { undo ->
            Link("Undo", undo, Modifier.testTag("toastUndo"), color = Color.White)
        }
    }
}

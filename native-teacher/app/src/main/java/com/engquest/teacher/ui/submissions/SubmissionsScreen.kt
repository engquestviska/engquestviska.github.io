package com.engquest.teacher.ui.submissions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.engquest.teacher.data.ApiError
import com.engquest.teacher.data.Photos
import com.engquest.teacher.domain.ClassInfo
import com.engquest.teacher.domain.Core
import com.engquest.teacher.domain.SubmissionGroup
import com.engquest.teacher.domain.SubmissionRow
import com.engquest.teacher.ui.Btn
import com.engquest.teacher.ui.Chip
import com.engquest.teacher.ui.ConfirmDialog
import com.engquest.teacher.ui.Kind
import com.engquest.teacher.ui.LeaveGuard
import com.engquest.teacher.ui.Loading
import com.engquest.teacher.ui.Message
import com.engquest.teacher.ui.Pick
import com.engquest.teacher.ui.Segment
import com.engquest.teacher.ui.Segments
import com.engquest.teacher.ui.home.timeLabel
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.BadSoft
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Good
import com.engquest.teacher.ui.theme.GoodSoft
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.PageGrey
import com.engquest.teacher.ui.theme.Warn
import com.engquest.teacher.ui.theme.WarnSoft

private val PhotoNote = Color(0xFFD1D1D6)

/**
 * The Submissions tab: Waiting / All, one student at a time with their photos (swipe between
 * them, tap one to see it full screen), one score box per waiting task that has a score column
 * (however many photos it has), then Approve or Send back, and a strip of the other students below.
 */
@Composable
fun SubmissionsScreen(vm: SubmissionsViewModel, photos: Photos, classInfo: ClassInfo, guard: LeaveGuard) {
    // Typed scores are only saved by Approve: leaving would lose them, so the shell asks first.
    val typed = vm.hasTypedScores
    LaunchedEffect(typed, classInfo.id) {
        guard.unsaved = if (typed) "Scores you typed here are only saved when you tap Approve." else null
    }
    DisposableEffect(vm) {
        onDispose {
            guard.unsaved = null
            vm.forgetTyped()
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Segments(
            listOf(Segment(if (vm.waiting > 0) "Waiting (${vm.waiting})" else "Waiting", "filter-waiting"), Segment("All", "filter-all")),
            if (vm.showAll) 1 else 0, Modifier.padding(bottom = 10.dp),
        ) { vm.chooseFilter(it == 1) }
        val current = vm.current
        when {
            !vm.loaded && vm.loading -> Loading("Loading photos")
            !vm.loaded -> Message("Could not load the photos", vm.error ?: "Please check the internet and try again.", "Try again" to vm::start)
            current == null && vm.showAll -> Message("No photos from ${classInfo.label} yet", null, null)
            current == null -> Message("Nothing to check in ${classInfo.label}", "New photos will show up here.", null)
            else -> SubmissionsBody(vm, current, photos)
        }
    }
}

private fun plural(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"

@Composable
private fun ColumnScope.SubmissionsBody(vm: SubmissionsViewModel, g: SubmissionGroup, photos: Photos) {
    var viewing by remember { mutableStateOf<ImageBitmap?>(null) }
    var askSendBack by remember { mutableStateOf<SubmissionRow?>(null) }
    val item = vm.currentItem ?: return

    // Get the next student's first photo ready while this one is being checked.
    val nextPhoto = vm.groups.getOrNull(vm.position + 1)?.items?.firstOrNull()?.subId
    LaunchedEffect(nextPhoto) {
        if (nextPhoto != null) {
            try {
                photos.load(nextPhoto)
            } catch (e: ApiError) {
                // Shown (with Retry) when the teacher gets there.
            }
        }
    }

    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("subScroll")) {
        StudentHeader(vm, g)
        key(g.studentNo, vm.showAll) {
            PhotoPager(vm, g, photos, onOpen = { viewing = it })
        }
        SlideInfo(g, item)
        TaskScores(vm)
        if (vm.groups.size > 1) Queue(vm)
        Box(Modifier.height(12.dp))
    }
    vm.note?.let { n ->
        Text(
            n.text,
            color = if (n.isError) Bad else Good,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp).testTag("subNote"),
        )
    }
    Actions(vm, g, item, onSendBack = { askSendBack = it })
    Box(Modifier.height(10.dp))

    viewing?.let { PhotoViewer(it, onClose = { viewing = null }) }
    askSendBack?.let { row ->
        ConfirmDialog(
            title = "Send this work back?",
            text = "The student will see ${Core.taskLabel(row.task).ifBlank { "this task" }} as sent back, and can send new photos.",
            confirmLabel = "Send back",
            onConfirm = {
                askSendBack = null
                vm.sendBack(row)
            },
            onDismiss = { askSendBack = null },
        )
    }
}

@Composable
private fun StudentHeader(vm: SubmissionsViewModel, g: SubmissionGroup) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}.testTag("subWho")) {
            Text(g.studentName, color = Ink, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Number ${g.studentNo}, ${plural(g.items.size, "photo")}", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (vm.groups.size > 1) Text("${vm.position + 1} of ${vm.groups.size}", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PhotoPager(vm: SubmissionsViewModel, g: SubmissionGroup, photos: Photos, onOpen: (ImageBitmap) -> Unit) {
    val count = g.items.size
    val pager = rememberPagerState(initialPage = vm.slide.coerceIn(0, count - 1)) { count }
    LaunchedEffect(pager.currentPage) { vm.showSlide(pager.currentPage) }
    // The screen can ask for a photo too (e.g. the one whose score needs fixing).
    LaunchedEffect(vm.slide) { if (vm.slide in 0 until count && vm.slide != pager.currentPage) pager.animateScrollToPage(vm.slide) }
    Column(Modifier.fillMaxWidth().clip(Corner.card).background(Ink)) {
        HorizontalPager(pager, Modifier.fillMaxWidth().height(330.dp), key = { g.items[it].subId }) { page ->
            PhotoPage(g.items[page].subId, photos, onOpen)
        }
        if (count > 1) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            ) {
                repeat(count) { i ->
                    val on = i == pager.currentPage
                    Box(
                        Modifier
                            .size(width = if (on) 16.dp else 6.dp, height = 6.dp)
                            .background(if (on) Color.White else Color(0xFF8E8E96), RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}

private sealed interface PhotoState {
    data object Loading : PhotoState
    data class Shown(val image: ImageBitmap) : PhotoState
    data object CannotShow : PhotoState
    data class Failed(val message: String) : PhotoState
}

@Composable
private fun PhotoPage(fileId: String, photos: Photos, onOpen: (ImageBitmap) -> Unit) {
    var attempt by remember(fileId) { mutableIntStateOf(0) }
    var state by remember(fileId) { mutableStateOf<PhotoState>(PhotoState.Loading) }
    LaunchedEffect(fileId, attempt) {
        state = PhotoState.Loading
        state = try {
            photos.load(fileId)?.let { PhotoState.Shown(it) } ?: PhotoState.CannotShow
        } catch (e: ApiError) {
            PhotoState.Failed(e.userMessage)
        }
    }
    Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
        when (val s = state) {
            PhotoState.Loading -> CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
            is PhotoState.Shown -> Image(
                bitmap = s.image,
                contentDescription = "Submitted work. Tap to see it full screen.",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().clickable { onOpen(s.image) }.testTag("photo-$fileId"),
            )
            PhotoState.CannotShow -> Text(
                "Photo can't be shown",
                color = PhotoNote,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("photoBad-$fileId"),
            )
            is PhotoState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Could not load this photo", color = Color.White, style = MaterialTheme.typography.bodySmall)
                Text(s.message, color = PhotoNote, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                TextButton(onClick = { attempt++ }) { Text("Try again", color = Color.White, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun SlideInfo(g: SubmissionGroup, item: SubmissionRow) {
    val label = Core.taskLabel(item.task).ifBlank { "No task" }
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Ink, style = MaterialTheme.typography.titleMedium)
            Text(
                (if (g.items.size > 1) "Photo ${g.items.indexOf(item) + 1} of ${g.items.size}. " else "") + if (item.timestamp.isNotBlank()) "Sent ${timeLabel(item.timestamp).replaceFirstChar { it.lowercase() }}" else "",
                color = Muted, style = MaterialTheme.typography.bodySmall,
            )
        }
        when (item.status) {
            REVIEWED -> Chip("Approved", GoodSoft, Good)
            REJECTED -> Chip("Sent back", BadSoft, Bad)
            else -> Chip("Waiting", WarnSoft, Warn)
        }
    }
}

/** One score box per waiting task (a task sent as three photos is still one task, one score). */
@Composable
private fun TaskScores(vm: SubmissionsViewModel) {
    val tasks = vm.waitingTasks
    if (tasks.isEmpty()) return
    tasks.filter { it.place != null }.forEach { ScoreBox(vm, it) }
    val noColumn = tasks.filter { it.place == null }
    if (noColumn.isNotEmpty()) {
        val names = noColumn.joinToString(", ") { Core.taskLabel(it.task).ifBlank { "A photo without a task" } }
        Text(
            if (noColumn.size == 1) "$names has no score column, so approving only ticks it."
            else "$names have no score column, so approving only ticks them.",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 10.dp, start = 4.dp),
        )
    }
}

@Composable
private fun ScoreBox(vm: SubmissionsViewModel, task: TaskScore) {
    val focus = LocalFocusManager.current
    val ok = vm.scoreOk(task.key)
    val label = Core.taskLabel(task.task)
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(Corner.card).background(Color.White).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Score for $label", color = Ink, style = MaterialTheme.typography.titleMedium)
            Text((if (task.photos > 1) "One score for ${task.photos} photos. " else "") + "Empty means no score.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        BasicTextField(
            value = vm.typed(task.key),
            onValueChange = { vm.type(task.key, it) },
            singleLine = true,
            textStyle = TextStyle(
                color = if (ok) Ink else Bad,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(Brand),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier
                .width(80.dp)
                .height(48.dp)
                .semantics { contentDescription = "Score for $label" }
                .testTag("scoreBox-${task.task.uppercase()}"),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (ok) PageGrey else BadSoft, Corner.small)
                        .border(BorderStroke(1.dp, if (ok) Color(0xFF8A8A93) else Bad), Corner.small),
                    contentAlignment = Alignment.Center,
                ) {
                    if (vm.typed(task.key).isEmpty()) Text("–", color = Muted, fontSize = 20.sp)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun Queue(vm: SubmissionsViewModel) {
    val current = vm.current?.studentNo
    LazyRow(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(vm.groups, key = { it.studentNo }) { q ->
            val on = q.studentNo == current
            val n = q.items.count { it.status == PENDING }
            Pick(Core.firstName(q.studentName).ifBlank { "Number ${q.studentNo}" } + if (n > 1) "  $n" else "", on, Modifier.testTag("queue-${q.studentNo}")) { vm.choose(q.studentNo) }
        }
    }
}

@Composable
private fun Actions(vm: SubmissionsViewModel, g: SubmissionGroup, item: SubmissionRow, onSendBack: (SubmissionRow) -> Unit) {
    val focus = LocalFocusManager.current
    val pend = g.items.count { it.status == PENDING }
    val hasNext = vm.position < vm.groups.size - 1
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (pend > 0) {
            if (item.status == PENDING) Btn("Send back", { onSendBack(item) }, Modifier.weight(1f).testTag("sendBack"), Kind.DANGER)
            Btn("Approve" + (if (pend > 1) " all $pend" else "") + (if (hasNext) ", next" else ""), {
                focus.clearFocus()
                vm.approve()
            }, Modifier.weight(1.6f).testTag("approve"))
        } else {
            Btn("Next student", vm::next, Modifier.weight(1f).testTag("nextStudent"), Kind.QUIET, enabled = hasNext)
        }
    }
}

package com.engquest.teacher.ui.submissions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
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
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.Avatar
import com.engquest.teacher.ui.Group
import com.engquest.teacher.ui.ListLine
import com.engquest.teacher.ui.Btn
import com.engquest.teacher.ui.ConfirmDialog
import com.engquest.teacher.ui.Kind
import com.engquest.teacher.ui.LeaveGuard
import com.engquest.teacher.ui.Link
import com.engquest.teacher.ui.Loading
import com.engquest.teacher.ui.Message
import com.engquest.teacher.ui.home.timeLabel
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.BadSoft
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Good
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.PageGrey

private val PhotoNote = Color(0xFFD1D1D6)
private val Dark = Color(0xFF111114)

/**
 * Check work: a list of everything waiting in every class; tap one to open it with the photo as big as the
 * phone allows. Tap the score box, type, and the keyboard's tick approves it and opens the next paper.
 */
@Composable
fun SubmissionsScreen(vm: SubmissionsViewModel, photos: Photos, guard: LeaveGuard) {
    // A typed score is only saved by approving: leaving would lose it, so the shell asks first.
    val typed = vm.hasTypedScore
    LaunchedEffect(typed) { guard.unsaved = if (typed) "The score you typed is only saved when you approve." else null }
    DisposableEffect(vm) {
        onDispose {
            guard.unsaved = null
            vm.forgetTyped()
        }
    }
    val p = vm.current
    when {
        !vm.loaded && vm.loading -> Box(Modifier.padding(horizontal = 16.dp)) { Loading("Loading the photos") }
        !vm.loaded -> Box(Modifier.padding(horizontal = 16.dp)) { Message("Could not load the photos", vm.error ?: "Please check the internet and try again.", "Try again" to vm::start) }
        p == null -> Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Message("Nothing to check", "You are done. New photos from every class show up here.", null)
            vm.note?.let { NoteLine(it) }
        }
        !vm.opened -> PaperList(vm)
        else -> {
            BackHandler(onBack = vm::backToList)
            key(p.key) { PaperView(vm, p, photos) }
        }
    }
}

@Composable
private fun PaperView(vm: SubmissionsViewModel, p: Paper, photos: Photos) {
    var viewing by remember { mutableStateOf<ImageBitmap?>(null) }
    var askSendBack by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    // Get the next paper's first photo ready while this one is being checked.
    val next = vm.papers.getOrNull(vm.position + 1)?.photos?.firstOrNull()?.subId
    LaunchedEffect(next) { if (next != null) runCatching { photos.load(next) } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Link("‹ All work", vm::backToList, Modifier.testTag("allWork"))
            Text("${vm.position + 1} of ${vm.papers.size}", color = Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).testTag("subCount"))
            if (vm.papers.size > 1) Link("Next ›", vm::skip, Modifier.testTag("skip")) else Box(Modifier.width(72.dp))
        }
        PhotoPager(p, photos, Modifier.weight(1f)) { viewing = it }
        Column(
            Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}.testTag("subWho")) {
                    Text(p.studentName, color = Ink, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${p.classLabel}, number ${p.studentNo}. ${Core.taskLabel(p.task).ifBlank { "No task" }}" +
                            p.photos.last().timestamp.takeIf { it.isNotBlank() }?.let { ". Sent ${timeLabel(it).replaceFirstChar { c -> c.lowercase() }}" }.orEmpty(),
                        color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                    )
                }
                if (p.place != null) ScoreBox(vm, p, focus)
            }
            if (p.place == null) Text("This task has no score box, so approving only ticks it.", color = Muted, style = MaterialTheme.typography.bodySmall)
            vm.note?.let { NoteLine(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Send back", { askSendBack = true }, Modifier.weight(1f).testTag("sendBack"), Kind.DANGER)
                Btn("Approve", vm::approve, Modifier.weight(1.6f).testTag("approve"))
            }
        }
    }

    viewing?.let { PhotoViewer(it, onClose = { viewing = null }) }
    if (askSendBack) {
        ConfirmDialog(
            title = "Send this work back?",
            text = "${Core.firstName(p.studentName)} will see ${Core.taskLabel(p.task).ifBlank { "this task" }} as sent back, and can send new photos.",
            confirmLabel = "Send back",
            onConfirm = {
                askSendBack = false
                vm.sendBack(p)
            },
            onDismiss = { askSendBack = false },
        )
    }
}

/** Everything waiting, by class, the oldest first in each. Tap one to open it. */
@Composable
private fun PaperList(vm: SubmissionsViewModel) {
    val byClass = vm.papers.groupBy { it.className }
    LazyColumn(Modifier.fillMaxSize().testTag("paperList"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Column {
                Text("${vm.papers.size} waiting", color = Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp))
                vm.note?.let { Box(Modifier.padding(start = 4.dp, top = 6.dp)) { NoteLine(it) } }
            }
        }
        Classes.ALL.filter { it.id in byClass }.forEach { c ->
            item(key = c.id) {
                Group(c.label, byClass.getValue(c.id).map { paper ->
                    {
                        ListLine(
                            paper.studentName,
                            Core.taskLabel(paper.task).ifBlank { "No task" } + ". " + (if (paper.photos.size == 1) "1 photo" else "${paper.photos.size} photos"),
                            Modifier.testTag("paper-${paper.key}"), onClick = { vm.openPaper(paper.key) },
                            start = { Avatar(Core.initials(paper.studentName)) },
                        ) {
                            paper.photos.last().timestamp.takeIf { it.isNotBlank() }?.let { Text(timeLabel(it), color = Muted, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                })
            }
        }
    }
}

/** The score: tap the box for the number keys; the keyboard's tick approves. */
@Composable
private fun ScoreBox(vm: SubmissionsViewModel, p: Paper, focus: FocusRequester) {
    val ok = vm.scoreOk
    BasicTextField(
        value = vm.score,
        onValueChange = { vm.type(it.filter { c -> c.isDigit() || c == '.' }.take(5)) },
        singleLine = true,
        textStyle = TextStyle(color = if (ok) Ink else Bad, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(Ink),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { vm.approve() }),
        modifier = Modifier.width(84.dp).height(52.dp).focusRequester(focus)
            .semantics { contentDescription = "Score for ${p.place}" }.testTag("scoreBox-${p.task.uppercase()}"),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxSize().background(if (ok) PageGrey else BadSoft, Corner.small)
                    .border(BorderStroke(1.dp, if (ok) Color(0xFF8A8A93) else Bad), Corner.small),
                contentAlignment = Alignment.Center,
            ) {
                if (vm.score.isEmpty()) Text("Score", color = Muted, fontSize = 15.sp)
                inner()
            }
        },
    )
}

@Composable
private fun NoteLine(n: SubNote) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(n.text, color = if (n.isError) Bad else Good, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).testTag("subNote"))
        n.undo?.let { Link("Undo", it, Modifier.testTag("undo")) }
    }
}

@Composable
private fun PhotoPager(p: Paper, photos: Photos, modifier: Modifier, onOpen: (ImageBitmap) -> Unit) {
    val count = p.photos.size
    val pager = rememberPagerState { count }
    Box(modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(Corner.card).background(Dark)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { p.photos[it].subId }) { page -> PhotoPage(p.photos[page].subId, photos, onOpen) }
        if (count > 1) {
            Text(
                "Photo ${pager.currentPage + 1} of $count. Swipe for the next",
                color = Color.White, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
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
    Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
        when (val s = state) {
            PhotoState.Loading -> CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
            is PhotoState.Shown -> Image(
                bitmap = s.image,
                contentDescription = "Submitted work. Tap to zoom.",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().clickable { onOpen(s.image) }.testTag("photo-$fileId"),
            )
            PhotoState.CannotShow -> Text("Photo can't be shown", color = PhotoNote, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("photoBad-$fileId"))
            is PhotoState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Could not load this photo", color = Color.White, style = MaterialTheme.typography.bodySmall)
                Text(s.message, color = PhotoNote, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                Link("Try again", { attempt++ }, color = Color.White)
            }
        }
    }
}

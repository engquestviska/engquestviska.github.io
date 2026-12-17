package com.engquest.teacher.ui.scores

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.engquest.teacher.AppGraph
import com.engquest.teacher.domain.ClassInfo
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.Divider
import com.engquest.teacher.ui.Loading
import com.engquest.teacher.ui.Message
import com.engquest.teacher.ui.Segment
import com.engquest.teacher.ui.Segments
import com.engquest.teacher.ui.home.listShape
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.BadSoft
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Good
import com.engquest.teacher.ui.theme.GoodSoft
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Line
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.PageGrey
import com.engquest.teacher.ui.theme.Warn
import kotlinx.coroutines.delay

/** The Scores tab: pick a chapter and a column, then type scores down the list. */
@Composable
fun ScoresScreen(graph: AppGraph, classInfo: ClassInfo) {
    val scope = rememberCoroutineScope()
    val vm = remember(classInfo.id) { ScoresViewModel(graph, classInfo, scope) }
    DisposableEffect(vm) { onDispose { vm.close() } }

    // When the keyboard goes away (Back, or its own close key), leave the box: the score saves and
    // the typing line disappears.
    val focusManager = LocalFocusManager.current
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    LaunchedEffect(keyboardOpen) { if (!keyboardOpen) focusManager.clearFocus() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Segments(SCORE_CHAPTERS.map { Segment(it.label, "chip-${it.id}") }, SCORE_CHAPTERS.indexOfFirst { it.id == vm.chapter }, Modifier.padding(bottom = 8.dp)) {
            vm.chooseChapter(SCORE_CHAPTERS[it].id)
        }
        when {
            !vm.loaded && vm.loading -> Loading("Loading scores")
            !vm.loaded -> Message("Could not load the scores", vm.error ?: "Please check the internet and try again.", "Try again" to vm::start)
            vm.students.isEmpty() -> Message("No students in ${classInfo.label}", "Pick another class at the top.", null)
            vm.column == null -> Message("Nothing to type here", "This part has no score boxes.", null)
            else -> ScoresBody(vm)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ColumnScope.ScoresBody(vm: ScoresViewModel) {
    val focus = LocalFocusManager.current
    val columns = vm.columns
    if (columns.size > 1) {
        Segments(columns.map { Segment(Core.colLabel(it), "col-$it") }, columns.indexOf(vm.column), Modifier.padding(bottom = 10.dp)) {
            focus.clearFocus()
            vm.chooseColumn(columns[it])
        }
    }
    val status = vm.status
    Text(vm.heading, color = Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp).testTag("scHeading"))
    Text(
        status.text,
        color = if (status.isError) Bad else if (status.ok) Good else Muted,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp).testTag("scStatus"),
    )
    // Pull the list down to read the scores again (e.g. after checking photos).
    PullToRefreshBox(
        isRefreshing = vm.refreshing,
        onRefresh = {
            focus.clearFocus()
            vm.refresh()
        },
        modifier = Modifier.weight(1f).fillMaxWidth().testTag("scoresRefresh"),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("scoresList")) {
            val last = vm.students.lastIndex
            vm.students.forEachIndexed { i, s ->
                Column(Modifier.clip(listShape(i, last + 1)).background(Color.White)) {
                    if (i > 0) Divider()
                    ScoreRow(vm, s, label = Core.colLabel(vm.column.orEmpty()), isLast = i == last)
                }
            }
            Box(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ScoreRow(vm: ScoresViewModel, s: ScoreStudent, label: String, isLast: Boolean) {
    val focus = LocalFocusManager.current
    var hadFocus by remember { mutableStateOf(false) }
    val invalid = vm.isInvalid(s.no)
    val low = vm.isLow(s.no)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(s.no, color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(22.dp))
        Text(s.name, color = Ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        BasicTextField(
            value = vm.shown(s.no),
            onValueChange = { vm.type(s.no, it) },
            singleLine = true,
            textStyle = TextStyle(
                color = if (invalid) Bad else if (low) Warn else Ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(Brand),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = if (isLast) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(
                onNext = {
                    vm.commit(s.no)
                    focus.moveFocus(FocusDirection.Down)
                },
                onDone = {
                    vm.commit(s.no)
                    focus.clearFocus()
                },
            ),
            modifier = Modifier
                .width(72.dp)
                .height(44.dp)
                .onFocusChanged {
                    if (it.isFocused) hadFocus = true else if (hadFocus) {
                        hadFocus = false
                        vm.commit(s.no)
                    }
                }
                .semantics { contentDescription = "$label for ${s.name}" }
                .testTag("score-${s.no}"),
            decorationBox = { inner ->
                val savedSeq = vm.justSaved[s.no]
                val saved = savedSeq != null
                if (savedSeq != null) {
                    LaunchedEffect(savedSeq) {
                        delay(1500)
                        vm.clearSaved(s.no, savedSeq)
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (invalid) BadSoft else if (saved) GoodSoft else PageGrey, Corner.small)
                        .border(BorderStroke(1.dp, if (invalid) Bad else if (saved) Good else Line), Corner.small),
                    contentAlignment = Alignment.Center,
                ) {
                    // An empty box counts as 0 (except the exam on Final), so it shows a grey 0.
                    if (vm.shown(s.no).isEmpty()) {
                        Text(if (vm.isFinal) "–" else "0", color = Color(0xFF767680), fontSize = 18.sp)
                    }
                    inner()
                    if (saved) {
                        Text(
                            "✓", color = Good, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            // Drawn only: kept out of the box's text so the score itself still reads as just the number.
                            modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp).clearAndSetSemantics { testTag = "saved-${s.no}" },
                        )
                    }
                }
            },
        )
        Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (vm.isFinal) "Final" else "Average", color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Text(
                vm.total(s.no).ifEmpty { "–" },
                color = Ink,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("avg-${s.no}"),
            )
        }
    }
}

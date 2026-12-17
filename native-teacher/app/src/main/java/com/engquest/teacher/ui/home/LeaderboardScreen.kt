package com.engquest.teacher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.engquest.teacher.data.Cached
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.domain.Leaderboard
import com.engquest.teacher.ui.Divider
import com.engquest.teacher.ui.ListLine
import com.engquest.teacher.ui.Loading
import com.engquest.teacher.ui.Message
import com.engquest.teacher.ui.Pick
import com.engquest.teacher.ui.Segment
import com.engquest.teacher.ui.Segments
import com.engquest.teacher.ui.theme.Ink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

enum class Board(val title: String, val action: String) { SCORE("Score", "getFinalScores"), LEVEL("Level", "getAllActiveness") }

private val GROUPS = listOf("G10" to "Grade 10", "G11" to "Grade 11") + Classes.ALL.map { it.id to it.label }

/** Which classes a choice covers: a whole grade, or one class. */
internal fun classesFor(choice: String): List<String> = when (choice) {
    "G10" -> Classes.ALL.filter { it.grade == "10" }.map { it.id }
    "G11" -> Classes.ALL.filter { it.grade == "11" }.map { it.id }
    else -> listOf(choice)
}

/**
 * Score or Level ranking for a whole grade or one class, 1 to last. Each class is read on its own
 * (saved copy first, so it works offline); a grade is its classes put together.
 */
@Composable
fun LeaderboardScreen(start: Board, load: (action: String, className: String) -> Flow<Cached>) {
    var board by rememberSaveable { mutableStateOf(start) }
    var choice by rememberSaveable { mutableStateOf("G10") }
    var data by remember(board, choice) { mutableStateOf<Map<String, JsonObject>>(emptyMap()) }
    var error by remember(board, choice) { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    val classes = classesFor(choice)

    LaunchedEffect(board, choice, attempt) {
        classes.forEach { cls ->
            launch {
                load(board.action, cls).collect { c ->
                    c.json?.let { data = data + (cls to it) }
                    if (c.json == null && c.error != null) error = c.error
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().testTag("leaderboard")) {
        Segments(Board.entries.map { Segment(it.title, "board-${it.name}") }, board.ordinal, Modifier.padding(horizontal = 16.dp)) { board = Board.entries[it] }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GROUPS.forEach { (id, label) -> Pick(label, id == choice, Modifier.testTag("group-$id")) { choice = id } }
        }
        val rows = if (board == Board.SCORE) Leaderboard.scores(data) else Leaderboard.levels(data)
        if (rows.isEmpty()) Column(Modifier.padding(horizontal = 16.dp)) {
            when {
                data.isEmpty() && error != null -> Message("Could not load the ranking", error, "Try again" to { error = null; attempt++ })
                data.size < classes.size -> Loading("Loading the ranking")
                else -> Message(if (board == Board.SCORE) "No final scores yet" else "No XP yet", "The ranking starts when there are some.", null)
            }
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            itemsIndexed(rows, key = { _, it -> "${it.classId}|${it.no}|${it.name}" }) { i, r ->
                Column(Modifier.clip(listShape(i, rows.size)).background(Color.White)) {
                    if (i > 0) Divider()
                    ListLine(r.name, if (classes.size > 1) classLabel(r.classId) else "", Modifier.testTag("rankRow"), start = { Place(r.rank) }) {
                        Text(r.value, color = Ink, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** Rounds only the first and last line, so a long list that is drawn line by line still looks like one card. */
internal fun listShape(i: Int, count: Int): RoundedCornerShape {
    val top = if (i == 0) 16.dp else 0.dp
    val bottom = if (i == count - 1) 16.dp else 0.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

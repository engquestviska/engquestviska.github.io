package com.engquest.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.engquest.app.data.ApiError
import com.engquest.app.data.ScoreNow
import com.engquest.app.data.Student
import com.engquest.app.data.StudentData
import com.engquest.app.domain.Event
import com.engquest.app.domain.Material
import com.engquest.app.domain.PASS_SCORE
import com.engquest.app.domain.Profile
import com.engquest.app.domain.Task
import com.engquest.app.domain.TaskState
import com.engquest.app.domain.VocabWord
import com.engquest.app.domain.Vocabulary
import com.engquest.app.domain.classLabel
import com.engquest.app.domain.currentChapter
import com.engquest.app.domain.firstName
import com.engquest.app.domain.levelFromXp
import com.engquest.app.domain.nextTask
import com.engquest.app.domain.niceDate
import com.engquest.app.domain.plain
import com.engquest.app.domain.taskCounts
import com.engquest.app.ui.common.Btn
import com.engquest.app.ui.common.Card
import com.engquest.app.ui.common.Chip
import com.engquest.app.ui.common.Empty
import com.engquest.app.ui.common.ErrorText
import com.engquest.app.ui.common.Field
import com.engquest.app.ui.common.Group
import com.engquest.app.ui.common.Kind
import com.engquest.app.ui.common.Line
import com.engquest.app.ui.common.Link
import com.engquest.app.ui.common.Loading
import com.engquest.app.ui.common.Note
import com.engquest.app.ui.common.Page
import com.engquest.app.ui.common.Segments
import com.engquest.app.ui.common.StateChip
import com.engquest.app.ui.common.SureLink
import com.engquest.app.ui.common.Value
import com.engquest.app.ui.common.When
import com.engquest.app.ui.theme.Corner
import com.engquest.app.ui.theme.LocalEq
import com.engquest.app.ui.theme.Tint
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Where a tap goes: a tab ("tasks") or a sheet over the current one ("task:C2T1"). */
typealias Go = (String) -> Unit

private fun who(p: Profile) = "${classLabel(p.classId)}, number ${p.studentNo}"
private fun photos(n: Int) = if (n == 1) "1 photo" else "$n photos"

/** Why the screen may be old, with a way to try again. */
@Composable
fun Problem(text: String?, onRetry: () -> Unit) {
    if (text == null) return
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(Corner.button).background(Tint.amber).padding(start = 14.dp, end = 14.dp, top = 10.dp)) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = Tint.amberInk)
        Link("Try again", onRetry)
    }
}

// ---------------------------------------------------------------- Home

@Composable
fun HomeScreen(s: Student, queued: Set<String>, onRetry: () -> Unit, go: Go, questOpen: Boolean = true, onNextDay: (() -> Unit)? = null, banners: @Composable ColumnScope.() -> Unit = {}) = Page("Hi, ${firstName(s.profile.name)}", who(s.profile)) {
    val d = s.data
    Problem(s.problem, onRetry)
    banners()
    if (d == null) { if (s.problem == null) Loading(); return@Page }
    val chapters = d.chapters(queued)
    val next = nextTask(chapters)
    val (sent, total) = taskCounts(chapters)
    val waiting = chapters.flatMap { it.tasks }.count { it.state == TaskState.WAIT }
    val eq = LocalEq.current
    d.quest?.takeIf { questOpen }?.let { QuestCard(it, { go("quest") }, onNextDay) }
    Card {
        val back = next?.state == TaskState.BACK
        Text(if (next == null) "Nothing to do now" else if (back) "Your teacher sent this back" else "Do this next", style = MaterialTheme.typography.titleMedium, color = eq.accent)
        Text(next?.title ?: if (total > 0) "All your work is sent" else "No tasks yet", style = MaterialTheme.typography.headlineMedium, color = eq.ink, modifier = Modifier.padding(vertical = 3.dp))
        Text(
            when {
                back -> "Fix your work, then send new photos."
                next != null -> next.file?.title.orEmpty()
                waiting > 0 -> "Your teacher is checking ${if (waiting == 1) "1 task" else "$waiting tasks"}."
                total > 0 -> "Nice work. New tasks will show up here."
                else -> "When your teacher gives a task, it shows up here."
            },
            style = MaterialTheme.typography.bodyLarge, color = eq.muted,
        )
        Spacer(Modifier.height(16.dp))
        if (next != null) Btn("Open this task", { go("task:${next.key}") }, Modifier.testTag("next-task")) else Btn("See my tasks", { go("tasks") }, kind = Kind.QUIET)
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Fact(d.score?.final?.toString() ?: "None", if (d.score == null) "No score yet" else "Score now", Modifier.weight(1f)) { go("scores") }
        Fact(if (total > 0) "$sent of $total" else "0", "Tasks sent", Modifier.weight(1f)) { go("tasks") }
        Fact(d.attendancePercent?.let { "$it%" } ?: "None", "Attendance", Modifier.weight(1f)) { go("me") }
    }
    d.announcement?.let { a ->
        Group(listOf({ Column(Modifier.padding(16.dp)) { Text(a.title, style = MaterialTheme.typography.titleMedium, color = eq.ink); if (a.body.isNotBlank()) Text(a.body, style = MaterialTheme.typography.bodyLarge, color = eq.muted) } }), "From your teacher")
    }
    // The teacher's notice already has its own box.
    val news = d.events.filter { it.title != d.announcement?.title }
    Group(buildList<@Composable () -> Unit> {
        if (news.isEmpty()) add { Empty("No news yet", "Scores, points and new lessons will show up here.") }
        news.take(4).forEach { e -> add { EventLine(e, go) } }
        if (news.size > 4) add { Link("See all news", { go("news") }, Modifier.padding(horizontal = 12.dp)) }
    }, "What is new")
}

@Composable
private fun Fact(big: String, small: String, modifier: Modifier, onClick: () -> Unit) = Column(modifier.clip(Corner.button).clickable(role = Role.Button) { onClick() }.padding(horizontal = 4.dp, vertical = 8.dp)) {
    Text(big, style = MaterialTheme.typography.headlineMedium, color = LocalEq.current.ink, maxLines = 1)
    Text(small, style = MaterialTheme.typography.labelMedium, color = LocalEq.current.muted)
}

/** The server's short news ("C1 Task 2 · Score 90", "+5 XP") as a plain sentence. */
fun plainNews(e: Event): Pair<String, String> =
    e.title.replace(Regex(" XP$"), " points") to e.detail.replace(Regex("\\bC(\\d) "), "Chapter $1, ").replace(" · ", ". ")

@Composable
fun EventLine(e: Event, go: Go) {
    val (title, detail) = plainNews(e)
    val to = linkTarget(e.link).takeIf { e.link != "home" && it != null }
    Line(title, detail, onClick = to?.let { { go(it) } }) { When(niceDate(e.at)) }
}

/** The app place a server link or a notification points to; null for one this app does not know. */
fun linkTarget(link: String): String? = when (link) {
    "home", "bell" -> "home"
    "send", "taskstatus", "assignments", "tasks" -> "tasks"
    "scores", "stats" -> "scores"
    "materials", "reading", "learn", "vocab" -> "learn"
    "levelxp", "attendance", "strikes", "settings", "more", "me" -> "me"
    else -> null
}

// ---------------------------------------------------------------- Tasks

private fun stateWords(t: Task) = when (t.state) {
    TaskState.TODO -> "Not sent yet"
    TaskState.BACK -> "Please fix it and send again"
    TaskState.SENDING -> "Waiting for the internet"
    TaskState.WAIT -> "Your teacher will check it"
    TaskState.DONE -> "Checked"
}

@Composable
fun TasksScreen(s: Student, queued: Set<String>, onRetry: () -> Unit, go: Go, openFile: (Material) -> Unit) {
    var picked by rememberSaveable { mutableIntStateOf(0) }
    val chapters = s.data?.chapters(queued)
    val ch = if (picked > 0 || chapters == null) picked.coerceAtLeast(1) else currentChapter(chapters)
    val c = chapters?.get(ch - 1)
    Page("Tasks", if (c == null) "" else if (c.name.isBlank()) "Chapter $ch" else "Chapter $ch: ${c.name}") {
        Problem(s.problem, onRetry)
        if (c == null) { if (s.problem == null) Loading(); return@Page }
        Segments(listOf("Chapter 1", "Chapter 2", "Chapter 3"), ch - 1) { picked = it + 1 }
        Group(c.tasks.map { t ->
            {
                val words = if (t.score != null) "Score ${plain(t.score)}" else if (t.state == TaskState.TODO && t.file != null) "" else stateWords(t)
                Line("Task ${t.number}", listOf(t.file?.title.orEmpty(), if (t.photos.isEmpty()) "" else photos(t.photos.size), words).filter { it.isNotBlank() }.joinToString(". "), Modifier.testTag("task-${t.number}"), onClick = { go("task:${t.key}") }) { StateChip(t.state) }
            }
        }, note = "Tap a task to read it and send your photos.")
        if (c.extra.isNotEmpty()) Group(c.extra.map { f -> { Line(f.title, onClick = { openFile(f) }) } }, "More files")
    }
}

// ---------------------------------------------------------------- Scores

@Composable
fun ScoresScreen(s: Student, onRetry: () -> Unit, go: Go) = Page("Scores", s.data?.semester.orEmpty()) {
    val eq = LocalEq.current
    val d = s.data
    Problem(s.problem, onRetry)
    if (d == null) { if (s.problem == null) Loading(); return@Page }
    val now = d.score
    if (now == null) { Card(padding = PaddingValues(0.dp)) { Empty("No scores yet", "Your first score will show up here after your teacher checks your work.") }; return@Page }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("${now.final}", style = MaterialTheme.typography.displayLarge, color = eq.ink, modifier = Modifier.testTag("score-now"))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Your score now", style = MaterialTheme.typography.titleLarge, color = eq.ink)
                val (text, ink) = scoreWords(now, d.examName)
                Text(text, style = MaterialTheme.typography.bodySmall, color = ink ?: eq.muted)
                if (now.rank != null) Text("Number ${now.rank} of ${now.of} in your class", style = MaterialTheme.typography.bodySmall, color = eq.muted)
            }
        }
    }
    Group(
        (1..3).map<Int, @Composable () -> Unit> { c -> { Line("Chapter $c", d.unitNames.getOrNull(c - 1).orEmpty(), onClick = { go("marks:$c") }) { Value(now.chapters[c - 1]?.toString() ?: "None") } } } +
            { Line(d.examName, "The exam at the end of the semester") { Value(now.exam?.let(::plain) ?: "None") } },
        note = "Tap a chapter to see each score.",
    )
    Link("How is my score counted?", { go("how") })
}

/** Before the exam the number is always low, because the exam counts as 0 until then. */
fun scoreWords(now: ScoreNow, exam: String): Pair<String, Color?> = when {
    now.final >= PASS_SCORE -> "You pass. The pass score is $PASS_SCORE." to Tint.greenInk
    now.exam == null -> "It goes up with every task and test. The $exam and parts you have not done count as 0 for now." to null
    else -> "You need ${PASS_SCORE - now.final} more to pass. The pass score is $PASS_SCORE." to Tint.redInk
}

@Composable
fun MarksSheet(d: StudentData, chapter: Int) {
    val scores = d.marks.getOrNull(chapter - 1)?.scores.orEmpty()
    if (scores.values.all { it == null }) { Card(padding = PaddingValues(0.dp)) { Empty("No scores in this chapter yet", "They show up here after your teacher adds them.") }; return }
    val parts = listOf("Task 1", "Task 2", "Task 3", "Formative", "Summative")
    Group(parts.map<String, @Composable () -> Unit> { p -> val v = scores[p]?.takeIf { it != 0.0 }; { Line(p, if (v == null) "Not done yet" else "") { Value(v?.let(::plain) ?: "0") } } } +
        { Line("Chapter score", d.unitNames.getOrNull(chapter - 1).orEmpty()) { Value("${d.score?.chapters?.get(chapter - 1) ?: 0}") } },
        note = if (parts.any { (scores[it] ?: 0.0) == 0.0 }) "A part that is not done counts as 0. Finish it and your score goes up." else "", modifier = Modifier.padding(top = 0.dp))
}

@Composable
fun HowSheet(exam: String) {
    Group(listOf({ Line("3 tasks together") { Value("20%") } }, { Line("Formative") { Value("30%") } }, { Line("Summative") { Value("50%") } }), "One chapter")
    Group(listOf({ Text("It is the average of the chapters you have scores in, plus the $exam. The exam counts as 0 until you take it, so your score looks low before the exam. That is normal.", style = MaterialTheme.typography.bodyLarge, color = LocalEq.current.ink, modifier = Modifier.padding(16.dp)) }), "Your score now")
}

// ---------------------------------------------------------------- Learn

@Composable
fun LearnScreen(s: Student, words: Boolean, onWords: (Boolean) -> Unit, closed: Boolean, onRetry: () -> Unit, go: Go, openFile: (Material) -> Unit, changed: suspend () -> Unit) = Page("Learn") {
    Segments(listOf("Lessons", "My words"), if (words) 1 else 0) { onWords(it == 1) }
    Spacer(Modifier.height(4.dp))
    val l = s.learn
    if (l == null) { Spacer(Modifier.height(16.dp)); if (s.learnProblem == null) Loading() else Card(padding = PaddingValues(0.dp)) { Empty("Could not load this page", s.learnProblem.orEmpty(), onRetry) }; return@Page }
    if (words) { if (l.words == null) Card(padding = PaddingValues(0.dp)) { Empty("Could not load your words", "Check your internet.", onRetry) } else Words(s, l.words, closed, go, changed); return@Page }
    @Composable fun files(list: List<Material>, title: String) { if (list.isNotEmpty()) Group(list.map { f -> { Line(f.title, onClick = { openFile(f) }) } }, title) }
    if (l.chapters.all { it.isEmpty() } && l.reading.isEmpty() && l.video.isEmpty()) { Spacer(Modifier.height(16.dp)); Card(padding = PaddingValues(0.dp)) { Empty("No lessons yet", "Slides and files from your teacher will show up here.") } }
    l.chapters.forEachIndexed { i, list -> files(list, "Chapter ${i + 1}" + (s.data?.unitNames?.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "")) }
    files(l.reading, "Reading")
    files(l.video, "Videos")
    // Last semester stays out of the way: one closed line, opened only on purpose.
    val old = l.old ?: return@Page
    var open by rememberSaveable { mutableStateOf(false) }
    Group(listOf { Line(if (open) "Hide Semester 1 lessons" else "Semester 1 lessons", "${old.count} ${if (old.count == 1) "file" else "files"} from last semester", Modifier.testTag("oldLessons"), onClick = { open = !open }) })
    if (open) {
        old.chapters.forEachIndexed { i, list -> files(list, "Semester 1, Chapter ${i + 1}" + (old.names.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "")) }
        files(old.reading, "Semester 1, Reading")
        files(old.video, "Semester 1, Videos")
    }
}

val WORD_TYPES = listOf("noun" to "Noun", "verb" to "Verb", "adjective" to "Adjective", "adverb" to "Adverb", "other" to "Other")
fun typeName(t: String) = WORD_TYPES.firstOrNull { it.first == t.lowercase() }?.second.orEmpty()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypePicker(type: String, onType: (String) -> Unit) {
    val eq = LocalEq.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Word type", style = MaterialTheme.typography.bodySmall.copy(fontWeight = MaterialTheme.typography.labelLarge.fontWeight), color = eq.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WORD_TYPES.forEach { (k, label) ->
                val on = type.lowercase() == k
                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) eq.accent else eq.fill).clickable(role = Role.Button) { onType(if (on) "" else k) }.semantics { selected = on }.heightIn(min = 48.dp).padding(horizontal = 14.dp).testTag("type-$k"), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = if (on) Color.White else eq.ink)
                }
            }
        }
    }
}

@Composable
private fun Words(s: Student, w: Vocabulary, closed: Boolean, go: Go, changed: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var english by rememberSaveable { mutableStateOf("") }
    var meaning by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var find by rememberSaveable { mutableStateOf("") }
    Spacer(Modifier.height(16.dp))
    if (closed) Card(padding = PaddingValues(0.dp)) { Empty("My words is closed for this semester", "Your words so far are saved.") }
    else if (w.weeklyRemaining <= 0) Card(padding = PaddingValues(0.dp)) {
        val day = if (w.nextSlotAt > 0) java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta") }.format(w.nextSlotAt) else ""
        Empty("You added ${w.weeklyCap} words this week", "Great work. You can add more ${if (day.isEmpty()) "next week" else "on ${niceDate(day)}"}.")
    } else {
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("English word", english, { english = it; error = null }, "word-english")
                Field("Meaning in Indonesian", meaning, { meaning = it; error = null }, "word-meaning")
                TypePicker(type) { type = it }
                ErrorText(error)
                Btn(if (busy) "Adding" else "Add word", {
                    if (english.isBlank() || meaning.isBlank()) { error = "Write the word and its meaning."; return@Btn }
                    busy = true
                    scope.launch {
                        val word = JsonArray(listOf(JsonObject(mapOf("english" to JsonPrimitive(english.trim()), "indonesian" to JsonPrimitive(meaning.trim()), "type" to JsonPrimitive(type)))))
                        try {
                            val r = s.write("addVocabulary", mapOf("words" to word.toString()))
                            val why = ((r["rejected"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("reason")?.jsonPrimitive?.contentOrNull
                            if ((r["added"]?.jsonPrimitive?.intOrNull ?: 0) > 0) { english = ""; meaning = ""; type = ""; changed() }
                            else error = when (why) { "duplicate" -> "You already have this word."; "weekly-cap" -> "You reached the limit for this week."; else -> "It did not work. Please try again." }
                        } catch (e: ApiError) { error = e.userMessage }
                        busy = false
                    }
                }, Modifier.testTag("add-word"), enabled = !busy)
            }
        }
        Note("Each word gives you 2 points. You can add ${w.weeklyRemaining} more this week.")
    }
    val all = w.words.asReversed()
    val shown = if (find.isBlank()) all else all.filter { (it.english + " " + it.indonesian).contains(find.trim(), ignoreCase = true) }
    if (all.size > 8) { Spacer(Modifier.height(20.dp)); Field("Find a word", find, { find = it }, "word-find") }
    Group(
        if (shown.isEmpty()) listOf({ Empty(if (find.isBlank()) "No words yet" else "No word found", if (find.isBlank()) "Add the first word you learned today." else "Try other letters.") })
        else shown.map { x -> { Line(x.english, x.indonesian, onClick = if (closed) null else ({ go("word:${x.english}") })) { if (x.type.isNotBlank()) When(typeName(x.type)) } } },
        if (all.isEmpty()) "My words" else if (all.size == 1) "1 word" else "${all.size} words",
    )
}

@Composable
fun WordSheet(s: Student, w: VocabWord, done: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var type by rememberSaveable { mutableStateOf(w.type) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun save(action: String, extra: Map<String, String>) {
        busy = true
        scope.launch { try { s.write(action, mapOf("english" to w.english) + extra); done() } catch (e: ApiError) { error = e.userMessage }; busy = false }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(w.indonesian, style = MaterialTheme.typography.headlineMedium, color = LocalEq.current.ink)
        TypePicker(type) { type = it }
        ErrorText(error)
        Btn(if (busy) "Saving" else "Save", { save("setVocabularyType", mapOf("type" to type)) }, enabled = !busy)
        SureLink("Delete this word", "Tap again to delete", { save("removeVocabulary", emptyMap()) }, Modifier.testTag("delete-word"))
    }
    Note("Deleting a word takes back its 2 points.")
}

// ---------------------------------------------------------------- Me

private val WHATSAPP = mapOf(
    "XE1" to "F24neQIpmgmGn98HZStemi", "XE2" to "J5IWYsJ85CtKiGyOHvcv3f", "XE3" to "L8h94zuFMNWGU6xz1LI2oX", "XE4" to "IoqDsttUr9KF7j83nf7TI2", "XE5" to "JQMuAGvlbECD5ojOoCZJ8i",
    "XIF7" to "HcMUXxFggeL4cKE5yyXoPQ", "XIF8" to "JqQIDurQooKLO1SIDDQI9P", "XIF9" to "Jb9eNXQnsBiDwQMLJqUaHG",
)

@Composable
fun MeScreen(s: Student, version: String, onRetry: () -> Unit, go: Go, openWeb: (String) -> Unit, onLogOut: () -> Unit) = Page(s.profile.name, who(s.profile)) {
    val eq = LocalEq.current
    val d = s.data
    Problem(s.problem, onRetry)
    if (d == null) { if (s.problem == null) Loading() } else {
        val xp = d.xp?.total ?: 0
        val lv = levelFromXp(xp)
        Card(padding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp)) {
            Text("Level ${lv.level}", style = MaterialTheme.typography.headlineMedium, color = eq.ink)
            Text("${lv.toNext} more points to level ${lv.level + 1}", style = MaterialTheme.typography.bodyLarge, color = eq.muted)
            Box(Modifier.padding(top = 14.dp, bottom = 4.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(eq.fill).semantics { contentDescription = "${lv.into} of ${lv.needForNext} points" }) {
                Box(Modifier.fillMaxWidth(lv.progress.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(eq.accent))
            }
            Link("Where my points come from", { go("points") })
        }
        Group(listOf(
            { Line("Attendance", if (d.attendance.isEmpty()) "No meetings yet" else "${d.attendance.count { it.second == "Present" }} of ${d.attendance.size} meetings", onClick = if (d.attendance.isEmpty()) null else ({ go("attendance") })) { Value(d.attendancePercent?.let { "$it%" } ?: "None") } },
            { Line("Strikes", if (d.strikes == 0) "No warnings. Keep it up." else "Talk to your teacher about it") { Value("${d.strikes} of 3") } },
        ))
    }
    Group(buildList {
        WHATSAPP[s.profile.classId]?.let { code -> add { Line("Class WhatsApp group", "Open the group", onClick = { openWeb("https://chat.whatsapp.com/$code") }) } }
        add { Line("Notifications", "Choose what your phone tells you", onClick = { go("settings") }) }
        add { Line("Change my password", onClick = { go("password") }) }
    })
    Spacer(Modifier.height(14.dp))
    var armed by remember { mutableStateOf(false) }
    Btn(if (armed) "Tap again to log out" else "Log out", { if (armed) onLogOut() else armed = true }, Modifier.testTag("log-out"), kind = Kind.DANGER)
    Note("Version $version")
}

private val XP_PARTS = listOf<Triple<String, Int, (com.engquest.app.domain.Activeness) -> Int>>(
    Triple("New words", 2) { it.vocabularyBox }, Triple("Answering", 5) { it.answering }, Triple("Presenting", 20) { it.presenting },
    Triple("Doing tasks", 20) { it.doingTask }, Triple("Helping others", 20) { it.helpingHand }, Triple("Quiz", 10) { it.quiz },
)

@Composable
fun PointsSheet(d: StudentData) {
    val x = d.xp
    Text("${x?.total ?: 0} points", style = MaterialTheme.typography.headlineMedium, color = LocalEq.current.ink)
    val parts = if (x == null) emptyList() else XP_PARTS.map { (name, each, of) -> name to of(x) * each }.filter { it.second > 0 } +
        x.customAwards.groupBy { it.reason }.map { (why, list) -> why to list.sumOf { it.points * it.count } }
    Group(if (parts.isEmpty()) listOf({ Empty("No points yet", "Answer in class, send tasks and add words to get points.") }) else parts.map { (name, n) -> { Line(name) { Value("$n") } } })
}

@Composable
fun AttendanceSheet(d: StudentData) = Group(d.attendance.map { (date, status) ->
    {
        Line(niceDate(date)) {
            when (status) { "Present" -> Chip(status, Tint.green, Tint.greenInk); "Absent" -> Chip(status, Tint.red, Tint.redInk); else -> Chip(status, Tint.amber, Tint.amberInk) }
        }
    }
})

@Composable
fun NewsSheet(d: StudentData, go: Go) = Group(d.events.map { e -> { EventLine(e, go) } })

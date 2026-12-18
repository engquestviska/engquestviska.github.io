package com.engquest.teacher.ui.submissions

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.engquest.teacher.AppGraph
import com.engquest.teacher.data.Repo
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.domain.Core
import com.engquest.teacher.domain.SubmissionRow
import com.engquest.teacher.ui.onMain
import com.engquest.teacher.ui.scores.withScore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Where a notification points: one student's work in one class. */
data class SubmissionLink(val className: String, val studentNo: String)

/** The line under the paper: what just happened (with Undo while it can still be taken back), or what is wrong. */
data class SubNote(val text: String, val isError: Boolean, val undo: (() -> Unit)? = null)

/**
 * One paper to check: one student's photos of one task, however many there are. One score, one decision.
 * [place] is its score column ("Chapter 1, Task 1"), or null when the task code has none.
 */
data class Paper(
    val key: String,
    val className: String,
    val studentNo: String,
    val studentName: String,
    val task: String,
    val photos: List<SubmissionRow>,
    val place: String?,
) {
    val classLabel: String get() = Classes.ALL.firstOrNull { it.id == className }?.label ?: className
}

/** Typed scores belong to a student's task, not to a photo ("c1t1 " and "C1T1" are the same task). */
internal fun taskKey(studentNo: String, task: String): String = studentNo + "|" + task.trim().uppercase()

const val PENDING = "pending"
const val REVIEWED = "reviewed"
const val REJECTED = "rejected"

private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.contentOrNull

internal fun parseSubmissions(raw: JsonObject): List<SubmissionRow> =
    (raw["submissions"] as? JsonArray).orEmpty().mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val subId = o["subId"].text()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        SubmissionRow(
            subId = subId,
            className = o["className"].text().orEmpty(),
            studentNo = o["studentNo"].text().orEmpty(),
            studentName = o["studentName"].text().orEmpty(),
            task = o["task"].text().orEmpty(),
            timestamp = o["timestamp"].text().orEmpty(),
            status = o["status"].text() ?: PENDING,
        )
    }

/** [raw] with the status of each photo in [statuses] (by subId) changed. */
internal fun withStatus(raw: JsonObject, statuses: Map<String, String>): JsonObject {
    val rows = (raw["submissions"] as? JsonArray).orEmpty().map { el ->
        val o = el as? JsonObject ?: return@map el
        val status = statuses[o["subId"].text()] ?: return@map el
        JsonObject(o + ("status" to JsonPrimitive(status)))
    }
    return JsonObject(raw + ("submissions" to JsonArray(rows)))
}

/** The waiting papers of every class, the oldest first, so the work is checked in the order it came in. */
internal fun waitingPapers(rows: List<SubmissionRow>): List<Paper> =
    rows.filter { it.status == PENDING }
        .groupBy { it.className + "|" + taskKey(it.studentNo, it.task) }
        .map { (key, photos) ->
            val inOrder = photos.sortedBy { it.subId.toLongOrNull() ?: Long.MAX_VALUE }
            val first = inOrder.first()
            val task = first.task.trim()
            val place = Core.taskToChapterCol(task)?.let { "Chapter ${(it.chapter.toIntOrNull() ?: 4) - 3}, ${it.column}" }
            Paper(key, first.className, first.studentNo, first.studentName, task, inOrder, place)
        }
        .sortedBy { it.photos.first().subId.toLongOrNull() ?: Long.MAX_VALUE }

/**
 * Check work: one stack of waiting papers from every class. The teacher types a score and presses the
 * keyboard's tick (or Approve); the decision shows at once, goes into the outbox as one step, and the next
 * paper comes up. Undo takes it back while it has not left the phone yet.
 */
class SubmissionsViewModel(
    private val graph: AppGraph,
    private val scope: CoroutineScope,
) {
    private val cacheKey = Repo.cacheKey("getTaskSubmissions", ALL)
    private var raw by mutableStateOf<JsonObject?>(null)
    private var adoptedAt: Long? = null
    private var loader: Job? = null
    private var inFlight = 0

    /** Work for the outbox, run one after another so decisions keep their order. */
    private val work = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    private var selected by mutableStateOf<String?>(null)

    /** True while one paper is open; false shows the list of everything waiting. */
    var opened by mutableStateOf(false)
        private set

    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** The score typed for the paper on screen. */
    var score by mutableStateOf("")
        private set
    var note by mutableStateOf<SubNote?>(null)
        private set

    val loaded: Boolean get() = raw != null

    private val rows: List<SubmissionRow> by derivedStateOf { raw?.let(::parseSubmissions).orEmpty() }

    val papers: List<Paper> by derivedStateOf { waitingPapers(rows) }

    /** Papers waiting to be checked (the tab badge). */
    val waiting: Int get() = papers.size

    /** Photos already judged, by id (Home uses it, so its counts are right at once). */
    val decided: Map<String, String> by derivedStateOf { rows.filter { it.status != PENDING }.associate { it.subId to it.status } }

    val current: Paper? by derivedStateOf { papers.firstOrNull { it.key == selected } ?: papers.firstOrNull() }

    val position: Int get() = current?.let { c -> papers.indexOfFirst { it.key == c.key } } ?: -1

    val scoreOk: Boolean get() = Core.validateScore(score).ok

    /** True while a typed score would be lost by leaving. */
    val hasTypedScore: Boolean get() = score.isNotBlank()

    /** A student a notification asked for, until the list holding them has arrived. */
    private var linked: Pair<String, String?>? = null

    /** Starts sending queued decisions and reading the list (from an effect, never during composition). */
    fun open() {
        // After a log out nothing more is queued (the teacher was told unsent changes are lost).
        graph.scope.launch { for (job in work) if (graph.session.hasLogin()) job() }
        start()
    }

    /** (Re)starts reading the list; also what "Try again" does. */
    fun start() {
        loader?.cancel()
        loading = raw == null
        error = null
        loader = scope.launch {
            graph.repo.load("getTaskSubmissions", ALL).collect { c ->
                val json = c.json
                // A reply that arrives while decisions are still being queued would undo them on screen.
                if (json != null && c.savedAt != adoptedAt && inFlight == 0) {
                    adoptedAt = c.savedAt
                    raw = json
                }
                loading = raw == null && c.refreshing
                error = if (raw == null) c.error else null
                applyLink(finalTry = !c.refreshing)
            }
        }
    }

    /** Brings [studentNo]'s waiting work in [className] to the front (a notification); null = that class's first. */
    fun focus(className: String, studentNo: String?) {
        linked = className to studentNo
        applyLink(finalTry = false)
    }

    private fun applyLink(finalTry: Boolean) {
        val (cls, no) = linked ?: return
        val hit = papers.firstOrNull { it.className == cls && (no == null || it.studentNo == no) }
        if (hit != null) {
            show(hit.key)
            opened = true
            linked = null
        } else if (finalTry) {
            linked = null
        }
    }

    private fun show(key: String?) {
        selected = key
        score = ""
    }

    /** Opens one paper from the list. */
    fun openPaper(key: String) {
        show(key)
        opened = true
        note = null
    }

    /** Back to the list of everything waiting. */
    fun backToList() {
        opened = false
        score = ""
    }

    fun type(text: String) {
        score = text
        note = null
    }

    /** The next paper (or the first again after the last), without deciding this one. */
    fun skip() {
        if (papers.size < 2) return
        show(papers[(position + 1) % papers.size].key)
        note = null
    }

    /**
     * Approves the paper on screen: every photo, its score (when typed and the task has a score column)
     * and its tick, in one step. The next paper comes up at once.
     */
    fun approve() {
        val p = current ?: return
        val check = Core.validateScore(score)
        if (!check.ok) {
            note = SubNote(check.error.orEmpty(), isError = true)
            return
        }
        decide(p, REVIEWED, check.value)
    }

    /** Sends the paper back: the student sees the task as sent back and sends new photos. */
    fun sendBack(p: Paper) = decide(p, REJECTED, "")

    private fun decide(p: Paper, status: String, value: String) {
        val before = raw ?: return
        val at = position
        raw = withStatus(before, p.photos.associate { it.subId to status })
        // The next paper opens by itself; after the last one the list (now empty) shows.
        show(papers.getOrNull(at.coerceAtMost(papers.size - 1))?.key)
        if (papers.isEmpty()) opened = false
        val first = Core.firstName(p.studentName)
        val ids = CompletableDeferred<List<Long>>()
        val what = if (status == REJECTED) "Sent back $first's ${Core.taskLabel(p.task)}" else "Approved $first" + if (value.isNotEmpty()) ", $value" else ""
        note = SubNote(what, isError = false, undo = { undo(p, status, value, ids) })
        inFlight++
        work.trySend {
            try {
                ids.complete(enqueue(p, status, value))
                runCatching { store() }
            } catch (e: Throwable) {
                // Nothing was queued: the paper is waiting again.
                ids.completeExceptionally(e)
                scope.onMain {
                    raw = raw?.let { withStatus(it, p.photos.associate { r -> r.subId to PENDING }) }
                    note = SubNote("Could not save $first's work. Please try again.", isError = true)
                }
            } finally {
                scope.onMain { inFlight-- }
            }
        }
    }

    /** Takes a decision back while it is still waiting on the phone; once sent, it says so instead. */
    private fun undo(p: Paper, status: String, value: String, ids: CompletableDeferred<List<Long>>) {
        note = null
        inFlight++
        work.trySend {
            try {
                val queued = runCatching { ids.await() }.getOrDefault(emptyList())
                val back = queued.isNotEmpty() && queued.all { graph.outbox.cancelIfPending(it) }
                scope.onMain {
                    if (back) {
                        raw = raw?.let { withStatus(it, p.photos.associate { r -> r.subId to PENDING }) }
                        show(p.key)
                        opened = true
                        score = if (status == REVIEWED) value else ""
                        note = SubNote("Undone. ${Core.firstName(p.studentName)}'s work is back.", isError = false)
                    } else {
                        note = SubNote("Already sent, so it can't be undone here. Fix the score in Scores.", isError = true)
                    }
                }
                runCatching { store() }
            } finally {
                scope.onMain { inFlight-- }
            }
        }
    }

    /**
     * Queues the decision. A C1T1-style task goes as one step (photos, score and tick together); the
     * server saves it only if the student has not changed the photos meanwhile, so it gets every photo id
     * of the task this list knows. Other task codes go photo by photo, as before. Returns the outbox ids.
     */
    private suspend fun enqueue(p: Paper, status: String, value: String): List<Long> {
        val code = p.task.uppercase()
        val decision = if (status == REJECTED) "rejected" else "approved"
        val map = Core.taskToChapterCol(code)
        if (status == REVIEWED && value.isNotEmpty() && map != null) {
            // Scores shows its saved copy first: put the score there too, so it is there before the server has it.
            val key = Repo.cacheKey("getChapterScores", p.className, map.chapter)
            runCatching { graph.repo.storedJson(key)?.let { graph.repo.putStored(key, withScore(it, p.studentNo, map.column, value, final = false)) } }
        }
        if (TASK_CODE.matches(code)) {
            val known = scope.onMain {
                rows.filter { it.className == p.className && taskKey(it.studentNo, it.task) == taskKey(p.studentNo, code) }.map { it.subId }
                    .sortedBy { it.toLongOrNull() ?: Long.MAX_VALUE }
            }
            return listOf(
                graph.outbox.enqueue(
                    "checkTask", p.className,
                    mapOf(
                        "className" to p.className, "studentNo" to p.studentNo, "taskKey" to code, "decision" to decision,
                        "score" to value, "subIds" to JsonArray(known.map { JsonPrimitive(it) }).toString(),
                    ),
                ),
            )
        }
        val ids = mutableListOf<Long>()
        for (photo in p.photos) ids += graph.outbox.enqueue("reviewTaskSubmission", p.className, mapOf("subId" to photo.subId, "decision" to decision))
        if (status == REVIEWED && p.task.isNotEmpty()) {
            ids += graph.outbox.enqueue(
                "saveTaskStatus", p.className,
                mapOf("className" to p.className, "studentNo" to p.studentNo, "tasks" to JsonObject(mapOf(p.task to JsonPrimitive(true))).toString()),
            )
        }
        return ids
    }

    private suspend fun store() {
        scope.onMain { raw }?.let { graph.repo.putStored(cacheKey, it) }
    }

    /** Drops a typed score (the teacher chose to leave without approving). */
    fun forgetTyped() {
        score = ""
    }

    fun close() {
        loader?.cancel()
        work.close() // decisions already queued still reach the outbox
    }

    companion object {
        /** The server sends every class for this read; this only names the saved copy. */
        const val ALL = "ALL"

        /** The task codes the server can judge in one step. */
        private val TASK_CODE = Regex("^C[1-3]T[1-3]$")
    }
}

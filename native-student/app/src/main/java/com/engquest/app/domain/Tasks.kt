package com.engquest.app.domain

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// The rules behind Home and Tasks. The website has the same ones in student/js/logic.js.

const val PASS_SCORE = 75

/** SENDING means the photos are still on this phone, waiting for a connection. */
enum class TaskState { TODO, BACK, SENDING, WAIT, DONE }

data class Task(val key: String, val chapter: Int, val number: Int, val state: TaskState, val score: Double?, val photos: List<MySubmission>, val file: Material?) {
    val title get() = "Chapter $chapter, Task $number"
}

data class Chapter(val number: Int, val name: String, val tasks: List<Task>, val extra: List<Material>)

/**
 * Which file belongs to which task. A title that says "Task 2 …" goes to task 2 and loses that prefix,
 * because the screen already says it; the others fill the empty places in upload order.
 */
fun placeFiles(files: List<Material>): Pair<List<Material?>, List<Material>> {
    val slots = arrayOfNulls<Material>(3)
    val rest = mutableListOf<Material>()
    val named = Regex("^\\s*task\\s*([1-3])\\b[\\s:.,-]*(.*)$", RegexOption.IGNORE_CASE)
    for (f in files) {
        val m = named.find(f.title)
        val at = m?.groupValues?.get(1)?.toInt()?.minus(1)
        if (at != null && slots[at] == null) slots[at] = f.copy(title = m.groupValues[2].ifBlank { "Instructions" }) else rest += f
    }
    val extra = rest.filter { f -> val i = slots.indexOfFirst { it == null }; if (i < 0) true else { slots[i] = f; false } }
    return slots.toList() to extra
}

/** A 0 in the grade book means "not handed in yet", so it is not shown as a score. */
fun realScore(v: Double?): Double? = v?.takeIf { it != 0.0 }

fun buildChapters(
    names: List<String>, subs: MySubmissions, ticks: Map<String, Boolean>,
    assignments: List<List<Material>>, marks: List<ChapterRow?>, queued: Set<String> = emptySet(),
): List<Chapter> = (1..3).map { ch ->
    val (slots, extra) = placeFiles(assignments.getOrNull(ch - 1).orEmpty())
    val tasks = (1..3).map { n ->
        val key = "C${ch}T$n"
        val photos = subs.items.filter { it.task == key }
        val raw = subs.statuses[key]
        val score = realScore(marks.getOrNull(ch - 1)?.scores?.get("Task $n"))
        // A new upload replaces all older photos, so one judged photo means the task was judged.
        fun judged(vararg words: String) = raw in words || photos.any { it.status in words }
        val state = when {
            key in queued -> TaskState.SENDING
            judged("rejected") -> TaskState.BACK
            judged("approved", "reviewed") -> TaskState.DONE
            raw == "pending" -> TaskState.WAIT
            // Work handed in on paper: the teacher ticked it or gave a score without any photo.
            ticks[key] == true || score != null -> TaskState.DONE
            else -> TaskState.TODO
        }
        Task(key, ch, n, state, score, photos, slots[n - 1])
    }
    Chapter(ch, names.getOrNull(ch - 1).orEmpty(), tasks, extra)
}

/** The one thing to do now: sent-back work first, then the earliest task with instructions. */
fun nextTask(chapters: List<Chapter>): Task? {
    val all = chapters.flatMap { it.tasks }
    return all.firstOrNull { it.state == TaskState.BACK } ?: all.firstOrNull { it.state == TaskState.TODO && it.file != null }
}

private fun Task.open() = file != null || state != TaskState.TODO

/** The chapter the class is working on: where the next task is, or the last one with anything in it. */
fun currentChapter(chapters: List<Chapter>): Int =
    nextTask(chapters)?.chapter ?: chapters.lastOrNull { c -> c.tasks.any { it.open() } }?.number ?: 1

/** Sent tasks and all open ones. */
fun taskCounts(chapters: List<Chapter>): Pair<Int, Int> {
    val open = chapters.flatMap { it.tasks }.filter { it.open() }
    return open.count { it.state == TaskState.DONE || it.state == TaskState.WAIT || it.state == TaskState.SENDING } to open.size
}

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val DAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

/** "2027-01-12 09:30" (Jakarta time, from the server) as "Today", "Yesterday" or "Tue, 12 Jan". */
fun niceDate(stamp: String, now: Long = System.currentTimeMillis()): String {
    val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(stamp) ?: return ""
    val (y, mo, d) = m.destructured
    val day = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply { clear(); set(y.toInt(), mo.toInt() - 1, d.toInt()) }
    val today = Math.floorDiv(now + 7 * 3600_000L, 86_400_000L)
    return when (today - day.timeInMillis / 86_400_000L) {
        0L -> "Today"
        1L -> "Yesterday"
        else -> "${DAYS[day.get(Calendar.DAY_OF_WEEK) - 1]}, ${d.toInt()} ${MONTHS[mo.toInt() - 1]}"
    }
}

/** "XIF7" as "XI F-7". */
fun classLabel(id: String): String = Regex("^(XI|X)([A-Z])(\\d+)$").find(id)?.let { "${it.groupValues[1]} ${it.groupValues[2]}-${it.groupValues[3]}" } ?: id

/** "RAKA CONTOH" as "Raka". */
fun firstName(name: String): String = name.trim().split(Regex("\\s+")).first().ifBlank { "there" }.lowercase().replaceFirstChar { it.uppercase() }

/** 90.0 as "90", 85.5 as "85.5". */
fun plain(d: Double): String = if (d == Math.floor(d)) d.toInt().toString() else d.toString()

fun youtubeId(link: String): String? = Regex("(?:youtu\\.be/|[?&]v=|/embed/|/shorts/)([A-Za-z0-9_-]{6,})").find(link)?.groupValues?.get(1)

/** The web address a file opens at, or null when it has none. Videos are stored as a YouTube id in a Drive-style link. */
fun openLink(f: Material): String? {
    val id = Regex("/d/([A-Za-z0-9_-]+)").find(f.link)?.groupValues?.get(1)
    val yt = youtubeId(f.link) ?: id.takeIf { f.fileType == "yt" }
    return if (yt != null) "https://www.youtube.com/watch?v=$yt" else f.link.takeIf { it.startsWith("https://") || it.startsWith("http://") }
}

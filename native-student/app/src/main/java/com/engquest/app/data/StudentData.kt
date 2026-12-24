package com.engquest.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.engquest.app.domain.Activeness
import com.engquest.app.domain.Announcement
import com.engquest.app.domain.ChapterRow
import com.engquest.app.domain.Event
import com.engquest.app.domain.Material
import com.engquest.app.domain.MySubmissions
import com.engquest.app.domain.Parse
import com.engquest.app.domain.Profile
import com.engquest.app.domain.Quest
import com.engquest.app.domain.Rank
import com.engquest.app.domain.Vocabulary
import com.engquest.app.domain.buildChapters
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** The final score so far: [chapters] and [exam] are null when nothing was entered. */
data class ScoreNow(val final: Int, val chapters: List<Int?>, val exam: Double?, val rank: Int?, val of: Int)

/** Everything Home, Tasks, Scores and Me show, from one trip to the server. */
data class StudentData(
    val unitNames: List<String>,
    val submissions: MySubmissions,
    val ticks: Map<String, Boolean>,
    val assignments: List<List<Material>>,
    val marks: List<ChapterRow?>,
    val score: ScoreNow?,
    val examName: String,
    val semester: String,
    val xp: Activeness?,
    /** Newest first: date and Present / Sick / Permit / Absent. */
    val attendance: List<Pair<String, String>>,
    val strikes: Int,
    val events: List<Event>,
    val announcement: Announcement?,
    val quest: Quest? = null,
) {
    fun chapters(queued: Set<String>) = buildChapters(unitNames, submissions, ticks, assignments, marks, queued)
    val attendancePercent: Int? get() = if (attendance.isEmpty()) null else Math.round(attendance.count { it.second == "Present" } * 100f / attendance.size)
}

data class LearnData(val chapters: List<List<Material>>, val reading: List<Material>, val video: List<Material>, val words: Vocabulary?, val old: OldLessons? = null)

/** Last semester's files, shown only when the student opens Learn's closed "Semester 1" section. */
data class OldLessons(val names: List<String>, val chapters: List<List<Material>>, val reading: List<Material>, val video: List<Material>) {
    val count get() = chapters.sumOf { it.size } + reading.size + video.size
}

private typealias Call = Pair<String, Map<String, String>>

private fun me(p: Profile) = mapOf("className" to p.classId, "studentNo" to p.studentNo.toString())

private fun coreCalls(p: Profile): List<Call> {
    val grade = mapOf("grade" to p.grade.number)
    return listOf("getFinalScores", "getAllActiveness", "getMySubmissions", "getTaskStatus", "getStudentStrikes", "getClassData", "getAnnouncement", "getSemester", "getMyEvents").map { it to me(p) } +
        ("getUnitNames" to grade) +
        (1..3).map { "getMaterials" to grade + ("chapter" to "assign$it") } +
        // The score book numbers the three chapters 4, 5 and 6.
        (4..6).map { "getChapterScores" to me(p) + ("chapter" to "$it") } +
        // Last, because a copy saved by an older app ends before it.
        ("getDailyQuest" to me(p))
}

private fun JsonObject.text(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()

internal fun shapeCore(r: List<JsonObject>, p: Profile): StudentData {
    // Without scores and submissions the screens would show wrong zeros, so that is a failed load.
    for (i in listOf(0, 2)) if ("error" in r[i]) throw ApiError.Server(r[i].text("error"))
    val fin = Parse.finalScores(r[0])
    val row = fin.rows.firstOrNull { it.no == p.studentNo }
    val final = row?.calc?.get("Final Score")?.toDoubleOrNull()
    val place = Rank.finalScore(fin, p.studentNo)
    val att = Parse.classAttendance(r[5])
    val mine = att.byStudent[p.studentNo].orEmpty()
    val news = Parse.announcement(r[6])?.takeIf { it.audience in setOf("both", p.grade.number) }
    return StudentData(
        unitNames = Parse.unitNames(r[9]),
        submissions = Parse.mySubmissions(r[2]),
        ticks = Parse.taskStatus(r[3]),
        assignments = r.slice(10..12).map(Parse::materials),
        marks = r.slice(13..15).map { j -> Parse.chapterScores(j).rows.firstOrNull { it.no == p.studentNo } },
        score = final?.let { ScoreNow(it.toInt(), (1..3).map { c -> row.calc["Chapter $c"]?.toDoubleOrNull()?.toInt() }, row.inputs["ASAT"]?.takeIf { e -> e != 0.0 }, place?.rank, place?.ranked ?: 0) },
        examName = r[7].text("examLabel").ifBlank { "Final exam" },
        semester = r[7].text("semester").let { if (it.isBlank()) "" else "Semester $it" },
        xp = Parse.activeness(r[1]).firstOrNull { it.no == p.studentNo },
        attendance = att.meetings.sortedByDescending { it.number }.mapNotNull { m ->
            val s = mine["m${m.number}"].orEmpty().let { if (it == "Permission") "Permit" else it }
            if (s.isBlank()) null else m.date to s
        },
        strikes = Parse.strikeCount(r[4]),
        events = Parse.events(r[8]),
        announcement = news,
        quest = r.getOrNull(16)?.let(Parse::quest),
    )
}

private fun learnCalls(p: Profile): List<Call> =
    listOf("1", "2", "3", "reading", "video").map { "getMaterials" to mapOf("grade" to p.grade.number, "chapter" to it) } + ("getVocabulary" to me(p)) +
        ("getOldLessons" to mapOf("grade" to p.grade.number))

internal fun shapeLearn(r: List<JsonObject>) = LearnData(
    chapters = r.slice(0..2).map(Parse::materials), reading = Parse.materials(r[3]), video = Parse.materials(r[4]),
    words = if ("error" in r[5]) null else Parse.vocabulary(r[5]),
    old = r.getOrNull(6)?.let(Parse::oldLessons)?.takeIf { it.count > 0 },
)

/**
 * What the screens read. The copy saved on the phone shows first, then the server's answer replaces it.
 * [problem] and [learnProblem] say why a screen may be old or empty.
 */
class Student(private val repo: Repo, val profile: Profile) {
    var data by mutableStateOf<StudentData?>(null)
        private set
    var learn by mutableStateOf<LearnData?>(null)
        private set
    var problem by mutableStateOf<String?>(null)
        private set
    var learnProblem by mutableStateOf<String?>(null)
        private set
    private val one = Mutex()
    /** The quest day finished on this phone: an answer asked for just before that would still say "not done". */
    private var questDone: String? = null
    private val id = "${profile.classId}-${profile.studentNo}"

    suspend fun refresh() {
        if (!one.tryLock()) return
        try {
            // The saved quest may be an old one, so it waits for the server.
            if (data == null) repo.savedBundle("core:$id")?.let { saved -> data = runCatching { shapeCore(saved, profile).copy(quest = null) }.getOrNull() }
            data = markQuest(shapeCore(repo.bundle("core:$id", coreCalls(profile)), profile))
            problem = null
        } catch (e: ApiError) {
            if (e !is ApiError.Unauthorized) problem = (if (e is ApiError.Offline) "No internet connection." else "Could not load your data.") + if (data != null) " This is your last saved data." else ""
        } finally { one.unlock() }
    }

    suspend fun refreshLearn() {
        try {
            if (learn == null) repo.savedBundle("learn:$id")?.let { saved -> learn = runCatching { shapeLearn(saved) }.getOrNull() }
            learn = shapeLearn(repo.bundle("learn:$id", learnCalls(profile)))
            learnProblem = null
        } catch (e: ApiError) {
            learnProblem = e.userMessage
        }
    }

    private fun markQuest(d: StudentData) = d.quest?.takeIf { it.day == questDone }?.let { d.copy(quest = it.copy(done = true)) } ?: d

    /** Sends a won quest; the server gives the points once a day. False when the quest's day is over. */
    suspend fun finishQuest(q: Quest): Boolean {
        val r = write("finishDailyQuest", mapOf("day" to q.day))
        if ((r["over"] as? JsonPrimitive)?.booleanOrNull == true) return false
        questDone = q.day
        data = data?.let(::markQuest)
        return true
    }

    suspend fun write(action: String, params: Map<String, String>) = repo.write(action, me(profile) + params)
}

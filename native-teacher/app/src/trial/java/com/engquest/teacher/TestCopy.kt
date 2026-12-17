package com.engquest.teacher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import com.engquest.teacher.data.Creds
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.attendance.withSavedAttendance
import com.engquest.teacher.ui.attendance.withoutMeeting
import com.engquest.teacher.ui.scores.chapterAverage
import com.engquest.teacher.ui.scores.parseScoreColumns
import com.engquest.teacher.ui.scores.parseScoreStudents
import com.engquest.teacher.ui.scores.withScore
import com.engquest.teacher.ui.submissions.withStatus
import com.engquest.teacher.ui.xp.XpReasons
import com.engquest.teacher.ui.xp.parseCategories
import com.engquest.teacher.ui.xp.withCategories
import com.engquest.teacher.ui.xp.withXp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.ByteArrayOutputStream

/**
 * The "EngQuest Teacher Test" app: pretend classes, and a pretend server inside the phone. Nothing is
 * ever sent to the internet, because every request is answered right here. Closing the app forgets the changes.
 */
object TestCopy {
    const val on = true
    var teacher: Creds? = null
        private set
    private val replies = HashMap<String, JsonObject>()

    fun client(context: Context): OkHttpClient {
        val file = context.assets.open("test-classes.json").bufferedReader().use { Json.parseToJsonElement(it.readText()).jsonObject }
        teacher = Creds(file.text("username"), file.text("password"))
        file.getValue("replies").jsonObject.forEach { (k, v) -> replies[k] = v.jsonObject }
        return OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            val req = chain.request()
            val body = req.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() }.orEmpty()
            val p = req.url.queryParameterNames.associateWith { JsonPrimitive(req.url.queryParameter(it)) } +
                (if (body.isBlank()) emptyMap() else Json.parseToJsonElement(body).jsonObject)
            Thread.sleep(250) // a little wait, as with a real server
            val reply = synchronized(this) { answer(JsonObject(p)) }
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(reply.toString().toResponseBody("application/json".toMediaType())).build()
        }).build()
    }

    private fun JsonObject.text(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun obj(vararg p: Pair<String, JsonElement>) = JsonObject(mapOf(*p))
    private fun s(v: String) = JsonPrimitive(v)
    private val OK = obj("success" to JsonPrimitive(true))

    private fun answer(p: JsonObject): JsonObject {
        val known = p.text("username").equals(teacher?.username, ignoreCase = true) && p.text("password") == teacher?.password
        val action = p.text("action")
        if (action == "checkLogin") return obj("ok" to JsonPrimitive(known))
        if (!known) return obj("success" to JsonPrimitive(false), "error" to s("Unauthorized"))
        val cls = p.text("className")
        val no = p.text("studentNo")
        fun change(key: String, how: (JsonObject) -> JsonObject) { replies[key]?.let { replies[key] = how(it) } }
        when (action) {
            "getTaskSubmissions", "getLeaderboard" -> return replies[action] ?: OK
            "getChapterScores" -> return replies["$action|$cls|${p.text("chapter")}"] ?: OK
            "getSubmissionPhoto" -> return obj("success" to JsonPrimitive(true), "mimeType" to s("image/jpeg"), "dataBase64" to s(page(p.text("fileId"))))
            "saveAttendance" -> change("getClassData|$cls") { raw ->
                withSavedAttendance(raw, p.text("date"), Json.parseToJsonElement(p.text("records")).jsonArray.map { it.jsonObject.text("no") to it.jsonObject.text("status") })
            }
            "removeAttendanceMeeting" -> change("getClassData|$cls") { withoutMeeting(it, p.text("date")) }
            "incrementActiveness" -> change("getAllActiveness|$cls") { withXp(it, no, XpReasons.byKey(p.text("column")), p.text("delta").toInt()) }
            "awardXp" -> change("getAllActiveness|$cls") { withXp(it, no, XpReasons.saved(p.text("reason"), p.text("points").toInt()), p.text("delta").toInt()) }
            // The real server keeps one list of buttons for every class.
            "saveXpCategory", "deleteXpCategory" -> replies.keys.filter { it.startsWith("getAllActiveness|") }.forEach { key ->
                change(key) { raw ->
                    val left = parseCategories(raw).filterNot { it.label == p.text("name") || it.label == p.text("oldName") }
                    withCategories(raw, if (action == "saveXpCategory") left + XpReasons.saved(p.text("name"), p.text("points").toInt()) else left)
                }
            }
            "saveChapterScore" -> saveScore(cls, p.text("chapter"), no, p.text("column"), p.text("value"))
            "saveFinalScore" -> change("getFinalScores|$cls") { withScore(it, no, p.text("column"), p.text("value"), final = true) }
            "checkTask" -> {
                val status = if (p.text("decision") == "rejected") "rejected" else "reviewed"
                change("getTaskSubmissions") { raw -> withStatus(raw, Json.parseToJsonElement(p.text("subIds")).jsonArray.associate { (it as JsonPrimitive).content to status }) }
                val place = Core.taskToChapterCol(p.text("taskKey"))
                if (status == "reviewed" && place != null && p.text("score").isNotEmpty()) saveScore(cls, place.chapter, no, place.column, p.text("score"))
            }
            "resetStudentPassword" -> {
                val one = (replies["getClassData|$cls"]?.get("students") as? JsonArray).orEmpty().map { it.jsonObject }.firstOrNull { it.text("no") == no }
                    ?: return obj("error" to s("Student not found"))
                return obj("success" to JsonPrimitive(true), "name" to one.getValue("name"), "username" to s("$cls-${no.padStart(2, '0')}"), "password" to s("pretend-${(100..999).random()}"))
            }
            else -> return replies["$action|$cls"] ?: OK
        }
        return OK
    }

    /** Saves one chapter score, and works the chapter and final numbers out again as the real server does. */
    private fun saveScore(cls: String, chapter: String, no: String, column: String, value: String) {
        val key = "getChapterScores|$cls|$chapter"
        val raw = withScore(replies[key] ?: return, no, column, value, final = false)
        replies[key] = raw
        val average = chapterAverage(parseScoreStudents(raw).first { it.no == no }.scores, parseScoreColumns(raw))
        val finals = replies["getFinalScores|$cls"] ?: return
        val students = finals.getValue("students").jsonArray.map { el ->
            val o = el.jsonObject
            if (o.text("no") != no) o else JsonObject(o + ("calc" to JsonObject((o["calc"] as? JsonObject).orEmpty() + ("Chapter ${chapter.toInt() - 3}" to s(average)))))
        }
        val exam = parseScoreStudents(finals).first { it.no == no }.scores["ASAT"].orEmpty()
        replies["getFinalScores|$cls"] = withScore(JsonObject(finals + ("students" to JsonArray(students))), no, "ASAT", exam, final = true)
    }

    /** A made-up page of handwriting, so there is something to look at. */
    private fun page(id: String): String {
        val bitmap = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.rgb(253, 251, 243)) }
        val rule = Paint().apply { color = Color.rgb(185, 203, 230); strokeWidth = 2f }
        for (i in 0..16) canvas.drawLine(60f, 170f + i * 58, 840f, 170f + i * 58, rule)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(38, 50, 77); textSize = 40f; textSkewX = -0.15f }
        canvas.drawText("Pretend work, photo $id", 70f, 110f, ink)
        ink.textSize = 34f
        listOf(
            "Last holiday I went to the beach", "with my family. We left early in", "the morning and arrived at nine.", "I swam with my little sister and",
            "we built a big sand castle.", "After lunch it rained, so we sat", "in a small shop and drank tea.", "It was a short trip, but I was", "very happy that day.",
        ).forEachIndexed { i, line -> canvas.drawText(line, 70f, 215f + i * 58, ink) }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}

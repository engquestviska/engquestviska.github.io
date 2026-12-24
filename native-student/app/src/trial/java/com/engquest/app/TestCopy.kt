package com.engquest.app

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

/**
 * The "EngQuest Test" app: pretend students, and a pretend server inside the phone. Nothing is ever sent
 * to the internet, because every request is answered right here. Closing the app forgets the changes.
 */
object TestCopy {
    const val on = true
    private var users: List<JsonObject> = emptyList()
    var students: List<TestStudent> = emptyList()
        private set

    fun client(context: Context): OkHttpClient {
        val file = context.assets.open("test-students.json").bufferedReader().use { it.readText() }
        users = Json.parseToJsonElement(file).jsonObject.getValue("users").jsonArray.map { it.jsonObject }
        students = users.map { TestStudent(it.text("label"), it.text("about"), it.text("username"), it.text("password")) }
        val phones = users.associate { it.text("username") to Pretend(it) }
        return OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            val req = chain.request()
            val body = req.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() }.orEmpty()
            val p = (if (body.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(body).jsonObject) +
                req.url.queryParameterNames.associateWith { JsonPrimitive(req.url.queryParameter(it)) }
            Thread.sleep(250) // a little wait, as with a real server
            val reply = synchronized(this) { answer(phones, JsonObject(p)) }
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(reply.toString().toResponseBody("application/json".toMediaType())).build()
        }).build()
    }

    private fun answer(phones: Map<String, Pretend>, p: JsonObject): JsonObject {
        if (p.text("action").startsWith("student")) {
            val name = p.text("username").uppercase().filter { it.isLetterOrDigit() }
            val one = phones.entries.firstOrNull { (k, _) -> k.filter { it.isLetterOrDigit() } == name }?.value
            return one?.login(p) ?: obj("error" to s("Wrong username or password"), "triesLeft" to JsonPrimitive(4))
        }
        val me = phones[p.text("token").ifBlank { p.text("authToken") }.removePrefix("test.")] ?: return obj("success" to JsonPrimitive(false), "error" to s("Unauthorized"), "needLogin" to JsonPrimitive(true))
        if (p.text("action") != "batch") return me.reply(p)
        val calls = Json.parseToJsonElement(p.text("calls")).jsonArray
        return obj("success" to JsonPrimitive(true), "results" to JsonArray(calls.map { me.reply(it.jsonObject) }))
    }
}

private fun s(v: String) = JsonPrimitive(v)
private fun obj(vararg p: Pair<String, JsonElement>) = JsonObject(mapOf(*p))
private fun JsonObject.text(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
private val OK = obj("success" to JsonPrimitive(true))

/** One pretend student and what they changed since the app opened. */
private class Pretend(user: JsonObject) {
    private val username = user.text("username")
    private val student = user.getValue("student")
    private var password = user.text("password")
    private var mustChange = user.text("mustChange") == "true"
    private val replies = user.getValue("replies").jsonObject
    private var items = replies.getValue("getMySubmissions").jsonObject.getValue("items").jsonArray.map { it.jsonObject }
    private var words = replies.getValue("getVocabulary").jsonObject.getValue("words").jsonArray.map { it.jsonObject }
    private val photos = mutableMapOf<String, String>()
    private var nextId = 1000
    private val quests = user.getValue("quests").jsonArray.map { it.jsonObject }
    private var questNo = 0
    private var questDone = false
    private var questPoints = 0

    fun login(p: JsonObject): JsonObject {
        if (p.text("password") != password) return obj("error" to s("Wrong username or password"), "triesLeft" to JsonPrimitive(4))
        if (p.text("action") == "studentChangePassword") { password = p.text("newPassword"); mustChange = false; return obj("success" to JsonPrimitive(true), "token" to s("test.$username")) }
        return obj("success" to JsonPrimitive(true), "token" to s("test.$username"), "mustChange" to JsonPrimitive(mustChange), "student" to student)
    }

    private fun withQuestPoints(all: JsonObject): JsonObject {
        if (questPoints == 0) return all
        val no = student.jsonObject.text("studentNo")
        return JsonObject(all + ("students" to JsonArray(all.getValue("students").jsonArray.map { it.jsonObject }.map { row ->
            if (row.text("no") != no) row else JsonObject(row + mapOf(
                "Total" to JsonPrimitive(row.text("Total").toInt() + questPoints),
                "CustomAwards" to JsonArray((row["CustomAwards"] as? JsonArray).orEmpty() + obj("reason" to s("Daily Quest"), "points" to JsonPrimitive(questPoints), "count" to JsonPrimitive(1))),
            ))
        })))
    }

    fun reply(p: JsonObject): JsonObject = when (val action = p.text("action")) {
        "getMySubmissions" -> obj("success" to JsonPrimitive(true), "items" to JsonArray(items), "statuses" to JsonObject(items.associate { it.text("task") to it.getValue("status") }))
        "getMyPhoto" -> photos[p.text("id")]?.let { obj("success" to JsonPrimitive(true), "mimeType" to s("image/jpeg"), "dataBase64" to s(it)) } ?: replies["getMyPhoto|" + p.text("id")]?.jsonObject ?: obj("error" to s("Not found"))
        "submitTaskPhoto" -> {
            val key = p.text("taskKey")
            val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())
            items = items.filter { it.text("task") != key } + p.getValue("images").jsonArray.map {
                val id = "${nextId++}"
                photos[id] = it.jsonPrimitive.content
                obj("id" to JsonPrimitive(id.toInt()), "task" to s(key), "status" to s("pending"), "date" to s(now), "reviewedAt" to s(""))
            }
            OK
        }
        // A week of quests, one after the other: Home's test button goes to the next day.
        "getDailyQuest" -> obj("success" to JsonPrimitive(true), "quest" to JsonObject(quests[questNo] + ("done" to JsonPrimitive(questDone))))
        "finishDailyQuest" -> {
            if (!questDone) { questDone = true; questPoints += quests[questNo].text("points").toInt() }
            obj("success" to JsonPrimitive(true), "over" to JsonPrimitive(false))
        }
        "testNextDay" -> { questNo = (questNo + 1) % quests.size; questDone = false; OK }
        "getAllActiveness" -> withQuestPoints(replies.getValue(action).jsonObject)
        "deleteMySubmission" -> { items = items.filter { it.text("id") != p.text("id") }; OK }
        "getVocabulary" -> JsonObject(replies.getValue(action).jsonObject + obj("words" to JsonArray(words), "total" to JsonPrimitive(words.size), "weeklyRemaining" to JsonPrimitive((30 - words.size).coerceAtLeast(0))))
        "addVocabulary" -> {
            val w = Json.parseToJsonElement(p.text("words")).jsonArray.first().jsonObject
            if (words.any { it.text("english").equals(w.text("english"), true) }) obj("success" to JsonPrimitive(true), "added" to JsonPrimitive(0), "rejected" to JsonArray(listOf(obj("reason" to s("duplicate")))))
            else { words = words + obj("english" to s(w.text("english")), "indonesian" to s(w.text("indonesian")), "type" to s(w.text("type")), "status" to s("")); obj("success" to JsonPrimitive(true), "added" to JsonPrimitive(1), "xp" to JsonPrimitive(2)) }
        }
        "removeVocabulary" -> { words = words.filter { it.text("english") != p.text("english") }; OK }
        "setVocabularyType" -> { words = words.map { if (it.text("english") == p.text("english")) JsonObject(it + ("type" to s(p.text("type")))) else it }; OK }
        else -> (replies[action] ?: replies[action + "|" + p.text("chapter")])?.jsonObject ?: OK
    }
}

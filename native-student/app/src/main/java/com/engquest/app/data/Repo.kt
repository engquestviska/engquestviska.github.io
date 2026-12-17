package com.engquest.app.data

import com.engquest.app.domain.Parse
import com.engquest.app.domain.Profile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A reply plus where it came from: [fromCache] means no signal, showing what was saved at [savedAt]. */
data class Fresh<T>(val value: T, val fromCache: Boolean, val savedAt: Long)

/**
 * Every read the app makes. Network first; with no signal (or a busy server) the last saved reply
 * for the same question is used instead, so screens still show something offline.
 */
class Repo(
    private val api: Api,
    private val db: AppDb,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun <T> cached(action: String, params: Map<String, String>, parse: (JsonObject) -> T): Fresh<T> {
        val key = action + "?" + params.toSortedMap().entries.joinToString("&") { "${it.key}=${it.value}" }
        return try {
            val json = api.read(action, params)
            val now = clock()
            db.cacheDao().put(CacheEntry(key, json.toString(), now))
            Fresh(parse(json), fromCache = false, savedAt = now)
        } catch (e: ApiError) {
            if (e !is ApiError.Offline && e !is ApiError.RetryLater) throw e
            val saved = db.cacheDao().get(key) ?: throw e
            Fresh(parse(Json.parseToJsonElement(saved.json).jsonObject), fromCache = true, savedAt = saved.savedAt)
        }
    }

    /** Several reads in one trip, saved on the phone under [name] for [savedBundle]. */
    suspend fun bundle(name: String, calls: List<Pair<String, Map<String, String>>>): List<JsonObject> {
        val results = api.bundle(calls)
        db.cacheDao().put(CacheEntry("bundle:$name", JsonObject(mapOf("results" to JsonArray(results))).toString(), clock()))
        return results
    }

    suspend fun savedBundle(name: String): List<JsonObject>? = db.cacheDao().get("bundle:$name")?.let { saved ->
        runCatching { (Json.parseToJsonElement(saved.json).jsonObject.getValue("results") as JsonArray).map { it.jsonObject } }.getOrNull()
    }

    suspend fun classmates(classId: String) = cached("getStudents", mapOf("className" to classId), Parse::classmates)
    suspend fun myEvents(p: Profile, beforeId: Long) = cached(
        "getMyEvents", mapOf("className" to p.classId, "studentNo" to p.studentNo.toString()) + (if (beforeId > 0) mapOf("beforeId" to beforeId.toString()) else emptyMap()), Parse::events,
    )

    /** One of the student's own photos, as JPEG or PNG bytes. */
    suspend fun myPhoto(p: Profile, id: Long): ByteArray {
        val j = api.read("getMyPhoto", mapOf("className" to p.classId, "studentNo" to p.studentNo.toString(), "id" to id.toString()))
        return android.util.Base64.decode(j["dataBase64"]?.jsonPrimitive?.contentOrNull.orEmpty(), android.util.Base64.DEFAULT)
    }

    /** True once the semester has ended for [classId] (exempt classes such as XE5 never) and the app
     *  shows EngQuest Chronicle. Any error -> false (normal app). */
    suspend fun chronicleActive(classId: String): Boolean = chronicleStatus(classId).active

    /** Chronicle for [classId]: on (stats-only), open (the story can be watched), and when it opens.
     *  Any error -> off (normal app). */
    suspend fun chronicleStatus(classId: String): ChronicleStatus = try {
        val o = api.read("getChronicleStatus", mapOf("className" to classId))
        ChronicleStatus(
            active = o["active"]?.jsonPrimitive?.booleanOrNull == true,
            open = o["open"]?.jsonPrimitive?.booleanOrNull == true,
            openAt = o["openAt"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    } catch (e: ApiError) {
        ChronicleStatus()
    }

    /** Writes go straight to the server (no cache); they throw [ApiError] when they could not be saved. */
    suspend fun write(action: String, params: Map<String, String>): JsonObject = api.write(action, params)

    suspend fun forgetAll() = db.cacheDao().clear()
}

/** What the server says about EngQuest Chronicle for one class. */
data class ChronicleStatus(val active: Boolean = false, val open: Boolean = false, val openAt: String = "")

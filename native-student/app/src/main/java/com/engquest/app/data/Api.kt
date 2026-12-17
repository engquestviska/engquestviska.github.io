package com.engquest.app.data

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Why a call to the server did not give a usable reply. [userMessage] is shown to the student. */
sealed class ApiError(message: String, val userMessage: String, cause: Throwable? = null) :
    Exception(message, cause) {
    /** No connection, or no reply within 20 seconds. Safe to try again later. */
    class Offline(cause: Throwable? = null) :
        ApiError("offline", "No internet connection.", cause)

    /** The saved username/password no longer works (e.g. changed on the website). */
    class Unauthorized : ApiError("Unauthorized", "Please log in again.")

    /** `retry: true` reply, or HTTP 5xx/408/429: the server is busy or briefly down. Treat like [Offline]. */
    class RetryLater(message: String) : ApiError(message, "The server is busy. Trying again soon.")

    /** The server refused the request or sent something unreadable. */
    class Server(message: String) : ApiError(message, message)
}

/**
 * Talks to the Worker's `/exec` bridge. Reads are GET with query params (no `callback`, so the
 * reply is plain JSON) until the student is logged in, then POST; writes are POST with every param in a JSON body.
 */
class Api(baseUrl: String, client: OkHttpClient, private val tokens: TokenStore? = null) {
    private val base = baseUrl.toHttpUrl()
    private val client = client.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()
    /** Photo sends can be ~1.5 MB: a slow classroom connection needs minutes, not 20 seconds. */
    private val uploadClient = client.newBuilder().callTimeout(3, TimeUnit.MINUTES).build()

    /**
     * A read. Logged out it is a GET with the params in the link; logged in it is a POST so the
     * login token goes in the body and never in the link.
     */
    suspend fun read(action: String, params: Map<String, String>): JsonObject {
        val token = tokens?.get()
        if (token != null) return write(action, params)
        val url = base.newBuilder().addQueryParameter("action", action).apply {
            for ((k, v) in params) addQueryParameter(k, v)
        }.build()
        return send(Request.Builder().url(url).get().build())
    }

    suspend fun write(action: String, params: Map<String, String>): JsonObject {
        val url = base.newBuilder().addQueryParameter("action", action).build()
        val body = JsonObject(withToken(params.mapValues<String, String, JsonElement> { JsonPrimitive(it.value) } + ("action" to JsonPrimitive(action))))
        return send(Request.Builder().url(url).post(body.toString().toRequestBody(JSON_TYPE)).build())
    }

    /** A write whose params are not all plain text (the photo list of submitTaskPhoto). */
    suspend fun writeJson(action: String, body: JsonObject): JsonObject {
        val url = base.newBuilder().addQueryParameter("action", action).build()
        val full = JsonObject(withToken(body + ("action" to JsonPrimitive(action))))
        return send(Request.Builder().url(url).post(full.toString().toRequestBody(JSON_TYPE)).build(), uploadClient)
    }

    /**
     * Login calls: no saved token is sent, and a refusal ("Wrong username or password", "Locked") is
     * returned as the reply so the caller can read `triesLeft` / `retryAt`. Network trouble still throws.
     */
    suspend fun writeRaw(action: String, params: Map<String, String>): JsonObject {
        val url = base.newBuilder().addQueryParameter("action", action).build()
        val body = JsonObject(params.mapValues<String, String, JsonElement> { JsonPrimitive(it.value) } + ("action" to JsonPrimitive(action)))
        return sendRaw(Request.Builder().url(url).post(body.toString().toRequestBody(JSON_TYPE)).build(), client)
    }

    /**
     * Adds the login token to a body. A call that already uses `token` for something else (the push
     * token of registerStudentDevice) gets it as `authToken` instead.
     */
    private fun withToken(body: Map<String, JsonElement>): Map<String, JsonElement> {
        val t = tokens?.get() ?: return body
        return when {
            "authToken" in body -> body
            "token" in body -> body + ("authToken" to JsonPrimitive(t))
            else -> body + ("token" to JsonPrimitive(t))
        }
    }

    /**
     * Several reads in one trip (the server's `batch`). A read an older server does not bundle is asked
     * for on its own. The answers come back one by one, so an ended login is inside them.
     */
    suspend fun bundle(calls: List<Pair<String, Map<String, String>>>): List<JsonObject> {
        val list = JsonArray(calls.map { (action, p) -> JsonObject(p.mapValues { JsonPrimitive(it.value) } + ("action" to JsonPrimitive(action))) })
        val results = try {
            read("batch", mapOf("calls" to list.toString()))["results"] as? JsonArray
        } catch (e: ApiError.Server) { null }
        return calls.mapIndexed { i, (action, p) ->
            val r = results?.getOrNull(i) as? JsonObject
            if ((r?.get("needLogin") as? JsonPrimitive)?.booleanOrNull == true) { tokens?.expire(); throw ApiError.Unauthorized() }
            if (r != null && (r["error"] as? JsonPrimitive)?.contentOrNull?.startsWith("Not allowed in batch") != true) r
            else try { read(action, p) } catch (e: ApiError.Server) { JsonObject(mapOf("error" to JsonPrimitive(e.userMessage))) }
        }
    }

    private suspend fun send(request: Request, via: OkHttpClient = client): JsonObject = check(sendRaw(request, via))

    private suspend fun sendRaw(request: Request, via: OkHttpClient): JsonObject {
        val text = suspendCancellableCoroutine { cont ->
            val call = via.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    cont.resumeWithException(ApiError.Offline(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use {
                            // Busy or briefly down: resend later (the rid keeps a resend from doubling).
                            if (it.code >= 500 || it.code == 408 || it.code == 429) {
                                throw ApiError.RetryLater("Server error ${it.code}.")
                            }
                            if (!it.isSuccessful) throw ApiError.Server("Server error ${it.code}.")
                            it.body!!.string()
                        }
                        cont.resume(result)
                    } catch (e: Throwable) {
                        // Every outcome must end the call, or the caller waits forever.
                        cont.resumeWithException(
                            when (e) {
                                is ApiError -> e
                                is IOException -> ApiError.Offline(e)
                                // Only a photo reply is big enough to run the phone out of memory.
                                is OutOfMemoryError -> ApiError.Server("This photo is too big to show on this phone.")
                                else -> ApiError.Server("The server sent an unreadable reply.")
                            },
                        )
                    }
                }
            })
        }
        return parse(text)
    }

    private fun parse(text: String): JsonObject =
        try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (e: SerializationException) {
            null
        } ?: throw ApiError.Server("The server sent an unreadable reply.")

    private fun check(json: JsonObject): JsonObject {
        val error = (json["error"] as? JsonPrimitive)?.contentOrNull
        if ((json["retry"] as? JsonPrimitive)?.booleanOrNull == true) {
            throw ApiError.RetryLater(error ?: "Request in progress")
        }
        // The login token is missing, ended or no longer valid: forget it so the app shows the login.
        if ((json["needLogin"] as? JsonPrimitive)?.booleanOrNull == true) {
            tokens?.expire()
            throw ApiError.Unauthorized()
        }
        if (error == "Unauthorized") throw ApiError.Unauthorized()
        if (error != null) throw ApiError.Server(error)
        if ((json["success"] as? JsonPrimitive)?.booleanOrNull == false) {
            throw ApiError.Server("The server did not save this.")
        }
        return json
    }

    private companion object {
        val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

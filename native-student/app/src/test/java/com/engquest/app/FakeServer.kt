package com.engquest.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A stand-in for the Worker: answers each action with [replies] (set by the test) or, failing that,
 * the anonymised sample reply in test resources/fixtures. Unknown actions get {"success":true}.
 * [requests] keeps every call as action -> params (query for GET, JSON body text for POST).
 */
class FakeServer {
    val server = MockWebServer()
    val replies = mutableMapOf<String, String>()
    val requests = CopyOnWriteArrayList<Pair<String, String>>()
    /** The path + query of every request, so a test can check nothing secret is in the link. */
    val paths = CopyOnWriteArrayList<String>()
    /** When true every request fails like a dead connection. */
    @Volatile var down = false

    fun start(): String {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (down) return MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AT_START)
                val url = request.requestUrl!!
                val action = url.queryParameter("action").orEmpty()
                val body = request.body.readUtf8()
                paths += request.path.orEmpty()
                requests += action to (if (request.method == "POST") body else url.query.orEmpty())
                return MockResponse().setBody(if (action == "batch") batch(body) else reply(action, null))
            }
        }
        server.start()
        return server.url("/exec").toString()
    }

    /** [chapter] picks a reply set as "getMaterials|assign1" before the plain one. */
    private fun reply(action: String, chapter: String?): String = chapter?.let { replies["$action|$it"] } ?: replies[action]
        ?: FakeServer::class.java.getResource("/fixtures/$action.json")?.readText()
        ?: """{"success":true}"""

    private fun batch(body: String): String {
        val calls = Json.parseToJsonElement(Json.parseToJsonElement(body).jsonObject.getValue("calls").jsonPrimitive.content).jsonArray.map { it.jsonObject }
        return calls.joinToString(",", """{"success":true,"results":[""", "]}") { reply(it.getValue("action").jsonPrimitive.content, it["chapter"]?.jsonPrimitive?.content) }
    }

    fun calls(action: String) = requests.filter { it.first == action }.map { it.second }

    fun stop() = server.shutdown()
}

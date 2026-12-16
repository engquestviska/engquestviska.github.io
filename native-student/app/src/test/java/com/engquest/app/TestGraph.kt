package com.engquest.app

import android.content.Context
import androidx.room.Room
import com.engquest.app.data.Api
import com.engquest.app.data.AppDb
import com.engquest.app.data.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient

/** An [AppGraph] for tests: plain prefs ("student-test"), in-memory database, a network switch the test controls. */
fun testGraph(
    context: Context,
    baseUrl: String,
    online: MutableStateFlow<Boolean> = MutableStateFlow(true),
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
    /** False shows the one-time "Want a buzz?" question; most tests start past it. */
    buzzAsked: Boolean = true,
    /** Records Firebase topic changes: "+topic" subscribed, "-topic" unsubscribed. */
    topicLog: MutableList<String> = mutableListOf(),
    /** True starts a logged-in student (token saved), so every call carries it. */
    loggedIn: Boolean = false,
    tokens: TokenStore = TokenStore(context.getSharedPreferences("student-token-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() })
        .also { if (loggedIn) it.save(TEST_TOKEN) },
): AppGraph = AppGraph(
    api = Api(baseUrl, OkHttpClient(), tokens),
    tokens = tokens,
    prefs = context.getSharedPreferences("student-test", Context.MODE_PRIVATE).also {
        it.edit().putBoolean("notifyAsked", buzzAsked).commit()
    },
    legacyPrefs = context.getSharedPreferences("engquest-test", Context.MODE_PRIVATE),
    db = Room.inMemoryDatabaseBuilder(context, AppDb::class.java).allowMainThreadQueries().build(),
    online = online,
    scope = scope,
    sendDir = java.io.File(context.cacheDir, "sends-test"),
    kickSender = {},
    topics = { on, off -> on.sorted().forEach { topicLog += "+$it" }; off.sorted().forEach { topicLog += "-$it" } },
)

/** Looks like a real login token (base64 part, a dot, 64 hex). */
const val TEST_TOKEN = "eyJzaWQiOjF9.0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

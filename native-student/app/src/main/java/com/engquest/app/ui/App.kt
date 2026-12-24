package com.engquest.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.engquest.app.AppGraph
import com.engquest.app.BuildConfig
import com.engquest.app.TestCopy
import com.engquest.app.data.ChronicleStatus
import com.engquest.app.data.Student
import com.engquest.app.domain.Grade
import com.engquest.app.domain.Material
import com.engquest.app.domain.Profile
import com.engquest.app.domain.openLink
import com.engquest.app.ui.chronicle.CHRONICLE_URL
import com.engquest.app.ui.chronicle.ChronicleBanner
import com.engquest.app.ui.chronicle.ChronicleScreen
import com.engquest.app.ui.common.Link
import com.engquest.app.ui.common.Sheet
import com.engquest.app.ui.login.LoginScreen
import com.engquest.app.ui.screens.AttendanceSheet
import com.engquest.app.ui.screens.HomeScreen
import com.engquest.app.ui.screens.HowSheet
import com.engquest.app.ui.screens.LearnScreen
import com.engquest.app.ui.screens.MarksSheet
import com.engquest.app.ui.screens.MeScreen
import com.engquest.app.ui.screens.NewsSheet
import com.engquest.app.ui.screens.NotificationsSheet
import com.engquest.app.ui.screens.PasswordSheet
import com.engquest.app.ui.screens.PointsSheet
import com.engquest.app.ui.screens.QuestScreen
import com.engquest.app.ui.screens.ScoresScreen
import com.engquest.app.ui.screens.SentPhoto
import com.engquest.app.ui.screens.TaskSheet
import com.engquest.app.ui.screens.TasksScreen
import com.engquest.app.ui.screens.WordSheet
import com.engquest.app.ui.screens.linkTarget
import com.engquest.app.ui.shell.BottomBar
import com.engquest.app.ui.shell.Tab
import com.engquest.app.ui.theme.Corner
import com.engquest.app.ui.theme.EqTheme
import com.engquest.app.ui.theme.LocalEq
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * Login first (username + password). Once a student is logged in the app shows; if the server
 * ends the login (`needLogin`) the token is cleared and this goes back to the login screen.
 */
@Composable
fun StudentApp(graph: AppGraph, link: String? = null, onLinkUsed: () -> Unit = {}) {
    var profile by remember { mutableStateOf(graph.profiles.get()) }
    val token by graph.tokens.state.collectAsState()
    val expired by graph.tokens.expired.collectAsState()
    val p = profile
    if (p == null || token == null) {
        LoginScreen(graph.auth, if (expired) "Please log in again." else null, TestCopy.students, onLoggedIn = { ok ->
            val s = ok.student
            val me = Grade.ofClass(s.className)?.let { Profile(it, s.className.uppercase(), s.studentNo, s.name) } ?: return@LoginScreen
            if (p != null && (p.classId != me.classId || p.studentNo != me.studentNo)) {
                // A different student on this phone: nothing of the last one goes on.
                graph.scope.launch { graph.sendQueue.clear(); graph.repo.forgetAll() }
                graph.forgetDevice()
            }
            graph.profiles.save(me)
            graph.tokens.save(ok.token)
            profile = me
        })
        return
    }
    EqTheme(p.grade) {
        Shell(graph, p, link, onLinkUsed, onLogOut = {
            graph.tokens.clear()
            graph.profiles.clear()
            profile = null
        })
    }
}

/**
 * The five tabs and one sheet over them. Back closes the sheet, then goes Home; on Home a second
 * back within 2 seconds closes the app.
 */
@Composable
fun Shell(graph: AppGraph, profile: Profile, link: String? = null, onLinkUsed: () -> Unit = {}, onLogOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val student = remember(profile) { Student(graph.repo, profile) }
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    // "task:C2T1", "marks:2", "news"... kept when Android closes the app behind the camera.
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var words by rememberSaveable { mutableStateOf(false) }
    var chroniclePage by rememberSaveable { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var askClose by remember { mutableStateOf(false) }
    var askBuzz by remember { mutableStateOf(!graph.notify.asked && !TestCopy.on) }
    var lastBackAt by remember { mutableLongStateOf(0L) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val sends by graph.sendQueue.observe().collectAsState(initial = emptyList())
    val queued = sends.map { it.taskKey }.toSet()
    val holder = rememberSaveableStateHolder()

    // Once the semester has ended for this class (the server decides), sending and adding words close
    // and Home shows the Chronicle.
    var chronicle by remember { mutableStateOf(ChronicleStatus(active = BuildConfig.CHRONICLE_DEMO)) }
    val closed = chronicle.active

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun open(address: String) {
        if (TestCopy.on) toast("This opens in the real app.")
        else runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }.onFailure { toast("No app on this phone can open this.") }
    }
    fun openFile(f: Material) { openLink(f)?.let { open(it) } ?: toast("This file cannot be opened. Tell your teacher.") }
    fun go(to: String) {
        val t = Tab.of(to)
        if (t == null) { sheet = to; return }
        sheet = null
        tab = t
    }
    fun closeSheet(sure: Boolean = false) { if (dirty && !sure) askClose = true else { dirty = false; askClose = false; sheet = null } }
    fun reload() { scope.launch { student.refresh(); if (tab == Tab.LEARN) student.refreshLearn() } }

    LaunchedEffect(profile) {
        // Each start re-tells the server about this phone, so a "yes" given without internet still counts.
        if (graph.notify.on || graph.notify.token() != null) graph.syncNotifyPrefs(profile)
        if (!chronicle.active) chronicle = graph.repo.chronicleStatus(profile.classId)
    }
    // Opening the app again, and every finished send, brings fresh data.
    LifecycleResumeEffect(profile) { scope.launch { student.refresh() }; onPauseOrDispose { } }
    var sending by remember { mutableStateOf(0) }
    LaunchedEffect(sends.size) { if (sends.size < sending) student.refresh(); sending = sends.size }
    LaunchedEffect(tab) { if (tab == Tab.LEARN) student.refreshLearn() }
    // A tapped notification opens its place.
    LaunchedEffect(link) { if (link != null) { linkTarget(link)?.let { go(it) }; if (link == "vocab") words = true; onLinkUsed() } }

    fun logOut() {
        graph.forgetDevice()
        graph.scope.launch { graph.sendQueue.clear(); graph.repo.forgetAll() }
        onLogOut()
    }

    BackHandler {
        when {
            chroniclePage -> chroniclePage = false
            tab != Tab.HOME -> tab = Tab.HOME
            System.currentTimeMillis() - lastBackAt < 2000 -> (context as? Activity)?.finish()
            else -> { lastBackAt = System.currentTimeMillis(); toast("Press back again to close the app") }
        }
    }

    Box(Modifier.fillMaxSize().background(LocalEq.current.bg)) {
        if (chroniclePage) Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Link("Back", { chroniclePage = false }, Modifier.padding(horizontal = 12.dp))
            ChronicleScreen(profile, url = CHRONICLE_URL + if (BuildConfig.CHRONICLE_DEMO) "?demo=1" else "", token = graph.tokens.get(), onLogOut = ::logOut)
        } else Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).testTag("screen-${tab.id}")) {
                holder.SaveableStateProvider(tab.id) {
                    when (tab) {
                        Tab.HOME -> HomeScreen(student, queued, ::reload, ::go, questOpen = !closed, onNextDay = if (TestCopy.on) ({ scope.launch { student.write("testNextDay", emptyMap()); student.refresh() } }) else null) {
                            graph.updates?.let { checker -> UpdateBanner(checker) { url, failed -> UpdateInstaller(context).start(url, failed) } }
                            if (closed) ChronicleBanner(chronicle, onOpen = { chroniclePage = true }, modifier = Modifier.padding(bottom = 14.dp))
                        }
                        Tab.TASKS -> TasksScreen(student, queued, ::reload, ::go, ::openFile)
                        Tab.SCORES -> ScoresScreen(student, ::reload, ::go)
                        Tab.LEARN -> LearnScreen(student, words, { words = it }, closed, ::reload, ::go, ::openFile) { student.refreshLearn(); student.refresh(); toast("Added. You got 2 points.") }
                        Tab.ME -> MeScreen(student, BuildConfig.VERSION_NAME, ::reload, ::go, { open(it) }, ::logOut)
                    }
                }
            }
            BottomBar(tab, onTab = { tab = it }, modifier = Modifier.navigationBarsPadding())
        }

        val current = sheet
        val d = student.data
        if (current != null) {
            val arg = current.substringAfter(':', "")
            when (current.substringBefore(':')) {
                "task" -> d?.chapters(queued)?.flatMap { it.tasks }?.firstOrNull { it.key == arg }?.let { t ->
                    Sheet(t.title, { closeSheet() }) {
                        TaskSheet(
                            graph, student, t, sends.firstOrNull { it.taskKey == t.key }, closed, ::openFile, onDirty = { dirty = it },
                            onSent = { closeSheet(true); toast(if (graph.online.value) "Sending to your teacher." else "Saved. It goes when you have internet.") },
                            onPhoto = { if (dirty) toast("Send your new photos first.") else sheet = "photo:$it:${t.key}" }, refresh = { student.refresh() },
                        )
                    }
                }
                "quest" -> d?.quest?.let { q -> QuestScreen(q, { won -> scope.async { runCatching { student.finishQuest(won) }.also { launch { student.refresh() } } }.await().getOrThrow() }, { sheet = null }) }
                "photo" -> Sheet("Your photo", { sheet = "task:" + arg.substringAfter(':') }) { SentPhoto(graph, student, arg.substringBefore(':').toLong(), small = false, Modifier.fillMaxWidth().clip(Corner.card)) }
                "marks" -> if (d != null) Sheet("Chapter $arg", { closeSheet() }) { MarksSheet(d, arg.toInt()) }
                "how" -> Sheet("How your score is counted", { closeSheet() }) { HowSheet(d?.examName ?: "exam") }
                "news" -> if (d != null) Sheet("What is new", { closeSheet() }) { NewsSheet(d, ::go) }
                "points" -> if (d != null) Sheet("Where my points come from", { closeSheet() }) { PointsSheet(d) }
                "attendance" -> if (d != null) Sheet("Attendance", { closeSheet() }) { AttendanceSheet(d) }
                "word" -> student.learn?.words?.words?.firstOrNull { it.english == arg }?.let { w -> Sheet(w.english, { closeSheet() }) { WordSheet(student, w) { student.refreshLearn(); student.refresh(); closeSheet(); toast("Saved.") } } }
                "password" -> Sheet("Change my password", { closeSheet() }) { PasswordSheet(graph, profile) { closeSheet(); toast("Your new password is saved.") } }
                "settings" -> Sheet("Notifications", { closeSheet() }) {
                    NotificationsSheet(graph, profile, { notificationsAllowed(context) }) {
                        if (Build.VERSION.SDK_INT >= 33 && (context as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
                    }
                }
            }
        }
    }

    if (askClose) AlertDialog(
        onDismissRequest = { askClose = false },
        title = { Text("Close without sending?") }, text = { Text("The photos you chose will not be sent.") },
        confirmButton = { Link("Keep them", { askClose = false }) }, dismissButton = { Link("Close", { closeSheet(true) }, danger = true) },
    )
    if (askBuzz) AlertDialog(
        onDismissRequest = { },
        title = { Text("Get news on your phone?") },
        text = { Text("Your phone tells you when your teacher checks your work, gives you points or posts news. You can change this in Me.") },
        confirmButton = {
            Link("Yes", {
                askBuzz = false
                graph.notify.asked = true
                graph.notify.on = true
                if (Build.VERSION.SDK_INT >= 33 && !notificationsAllowed(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                graph.syncNotifyPrefs(profile)
            })
        },
        dismissButton = { Link("Not now", { askBuzz = false; graph.notify.asked = true }) },
    )
}

/** True when Android lets this app show notifications (always before Android 13, which has no question). */
fun notificationsAllowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

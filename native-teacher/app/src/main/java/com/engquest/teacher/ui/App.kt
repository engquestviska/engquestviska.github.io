package com.engquest.teacher.ui

import android.Manifest
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.engquest.teacher.AppGraph
import com.engquest.teacher.data.LoginReset
import com.engquest.teacher.domain.ClassInfo
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.ui.attendance.AttendanceScreen
import com.engquest.teacher.ui.home.ActivityScreen
import com.engquest.teacher.ui.home.Board
import com.engquest.teacher.ui.home.HomeScreen
import com.engquest.teacher.ui.home.HomeViewModel
import com.engquest.teacher.ui.home.LeaderboardScreen
import com.engquest.teacher.ui.home.LoginSheet
import com.engquest.teacher.ui.home.studentName
import com.engquest.teacher.ui.scores.ScoresScreen
import com.engquest.teacher.ui.submissions.SubmissionLink
import com.engquest.teacher.ui.submissions.SubmissionsScreen
import com.engquest.teacher.ui.submissions.SubmissionsViewModel
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Line
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.PageGrey
import com.engquest.teacher.ui.xp.XpScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SEND_NUDGE_MS = 15_000L

/**
 * The bottom-bar tabs; [key] is what the `tab` pref holds. The app opens on Home each time it
 * starts (nothing saves the pref; only tests set it to open a given tab).
 */
enum class Tab(val key: String, val title: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", "Home", AppIcons.Home),
    ATTENDANCE("attendance", "Attendance", "Attendance", AppIcons.Attendance),
    SUBMISSIONS("submissions", "Submissions", "Submissions", AppIcons.Submissions),
    XP("xp", "Give XP", "XP", AppIcons.Xp),
    SCORES("scores", "Scores", "Scores", AppIcons.Scores),
    ;

    companion object {
        fun fromKey(key: String?): Tab = entries.firstOrNull { it.key == key } ?: HOME
    }
}

private enum class ShellSheet { CLASS, FAILED, LOGIN }

/**
 * Lets a tab's screen ask the shell to check before the teacher leaves it (another tab,
 * another class, logging out). The screen sets [unsaved] to a plain sentence while it holds
 * changes that would be lost, and back to null when it holds none.
 */
@Stable
class LeaveGuard {
    var unsaved by mutableStateOf<String?>(null)
}

/**
 * The whole app: the login screen while nobody is logged in (or the saved password stopped
 * working), otherwise the top bar, status line, the selected tab's screen and the bottom bar.
 */
@Composable
fun TeacherApp(graph: AppGraph, link: SubmissionLink? = null, onLinkUsed: () -> Unit = {}) {
    val user by graph.session.user.collectAsState()
    val expired by graph.session.expired.collectAsState()
    var loggedOutHere by rememberSaveable { mutableStateOf(false) }

    if (user == null) {
        val note = when {
            expired -> "Please log in again. Your unsent changes are kept."
            loggedOutHere -> "You are logged out."
            else -> "Log in once. The app remembers you on this phone."
        }
        key(expired) { LoginScreen(graph.session, note, graph.session.savedUsername().orEmpty()) }
    } else {
        AppShell(graph, link, onLinkUsed, onLoggedOut = { loggedOutHere = true })
    }
}

@Composable
private fun AppShell(graph: AppGraph, link: SubmissionLink?, onLinkUsed: () -> Unit, onLoggedOut: () -> Unit) {
    val prefs = graph.prefs
    var classId by rememberSaveable {
        mutableStateOf(
            prefs.getString(AppGraph.KEY_CLASS, null)?.takeIf { id -> Classes.ALL.any { it.id == id } }
                ?: Classes.ALL.first().id,
        )
    }
    var tab by rememberSaveable { mutableStateOf(Tab.fromKey(prefs.getString(AppGraph.KEY_TAB, null))) }
    val pending by graph.outbox.pending.collectAsState(initial = 0)
    val failed by graph.outbox.failed.collectAsState(initial = emptyList())
    val online by graph.online.collectAsState()
    // While the app is open with changes waiting, try again every 15 seconds instead of sitting
    // out a growing retry pause (what turning the internet off and on used to do by hand).
    LaunchedEffect(pending > 0 && online) {
        while (pending > 0 && online) {
            delay(SEND_NUDGE_MS)
            graph.outbox.sendNow()
        }
    }
    var sheet by remember { mutableStateOf<ShellSheet?>(null) }
    var askLogout by remember { mutableStateOf(false) }
    val guard = remember { LeaveGuard() }
    var leaving by remember { mutableStateOf<(() -> Unit)?>(null) }
    /** Runs [go] now, or after the teacher agrees to leave unsaved changes behind. */
    fun leaveThen(go: () -> Unit) {
        if (guard.unsaved == null) go() else leaving = go
    }
    val scope = rememberCoroutineScope()
    val classInfo = Classes.ALL.first { it.id == classId }

    // Submissions load here, not only on their tab, so the tab badge shows what is waiting.
    val submissions = remember(classId) { SubmissionsViewModel(graph, classInfo, scope) }
    DisposableEffect(submissions) {
        submissions.open()
        onDispose { submissions.close() }
    }

    // Home's numbers and the bell's list of uploads (every class), loaded once for the whole shell.
    val feed = remember { HomeViewModel(graph, scope) }
    LaunchedEffect(feed) { if (tab != Tab.HOME) feed.start() }
    LaunchedEffect(feed, tab) { if (tab == Tab.HOME) feed.start() } // fresh numbers each time Home opens
    LaunchedEffect(submissions, submissions.decided) { feed.judged(submissions.classInfo.id, submissions.decided) }
    var showUploads by rememberSaveable { mutableStateOf(false) }
    // The leaderboard opened from Home (Score or Level), shown over the tab like the uploads list.
    var board by rememberSaveable { mutableStateOf<Board?>(null) }
    BackHandler(enabled = board != null) { board = null }
    var seenUpload by remember { mutableStateOf(prefs.getLong(AppGraph.KEY_SEEN_UPLOAD, 0L)) }
    val newUploads = feed.newSince(seenUpload)
    fun openUploads() {
        leaveThen {
            showUploads = true
            seenUpload = feed.newestId
            prefs.edit().putLong(AppGraph.KEY_SEEN_UPLOAD, feed.newestId).apply()
        }
    }
    BackHandler(enabled = showUploads) { showUploads = false }
    // The very first time, start counting from now instead of calling the whole list "new".
    LaunchedEffect(feed.newestId) {
        if (seenUpload == 0L && feed.newestId > 0L) {
            seenUpload = feed.newestId
            prefs.edit().putLong(AppGraph.KEY_SEEN_UPLOAD, feed.newestId).apply()
        }
    }

    // A notification's link (or a tap in the uploads list): that class, the Submissions tab, that student.
    var linkedStudent by remember { mutableStateOf<String?>(null) }
    fun openSubmission(className: String, studentNo: String?) {
        val target = Classes.ALL.firstOrNull { it.id == className } ?: return
        leaveThen {
            sheet = null
            showUploads = false
            board = null
            classId = target.id
            prefs.edit().putString(AppGraph.KEY_CLASS, target.id).apply()
            tab = Tab.SUBMISSIONS
            linkedStudent = studentNo
        }
    }
    LaunchedEffect(link) {
        val l = link ?: return@LaunchedEffect
        onLinkUsed()
        openSubmission(l.className, l.studentNo)
    }
    LaunchedEffect(submissions, linkedStudent) {
        linkedStudent?.let {
            submissions.focus(it)
            linkedStudent = null
        }
    }

    // Notifications: register this phone after login, and ask once to allow them.
    graph.push?.let { push ->
        LaunchedEffect(push) {
            push.current { token -> graph.scope.launch { graph.registerDevice(token) } }
        }
        NotificationQuestion(prefs)
    }

    // Android Back with unsaved work asks first; with nothing unsaved it behaves as usual.
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    var backConfirmed by remember { mutableStateOf(false) }
    var keptNote by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = guard.unsaved != null && !backConfirmed) {
        val note = guard.unsaved
        leaving = {
            keptNote = note
            backConfirmed = true
        }
    }
    LaunchedEffect(backConfirmed) {
        if (backConfirmed) {
            backDispatcher?.onBackPressed()
            // Back may only send the app to the background: the work is still unsaved, so ask again next time.
            guard.unsaved = keptNote
            backConfirmed = false
        }
    }

    // Everything retried or discarded: nothing left to show.
    LaunchedEffect(failed.isEmpty()) {
        if (failed.isEmpty() && sheet == ShellSheet.FAILED) sheet = null
    }

    val host = remember { SheetHost() }
    val loginReset = remember { LoginReset(graph.api) { graph.session.creds() } }

    // The app draws edge to edge, so the keyboard would cover the screen: leave room for it, so the
    // box being typed in scrolls into view above the keyboard.
    CompositionLocalProvider(LocalSheetHost provides host) {
        Box(Modifier.fillMaxSize().background(PageGrey)) {
            Column(Modifier.fillMaxSize().imePadding()) {
                val over = showUploads || board != null
                TopBar(
                    title = if (showUploads) "New photos" else if (board != null) "Ranking" else tab.title,
                    // Home shows every class, so it has no class to choose.
                    classLabel = if (over || tab == Tab.HOME) null else classInfo.label,
                    onClassClick = { sheet = ShellSheet.CLASS },
                    newUploads = newUploads,
                    onBell = if (showUploads) null else ::openUploads,
                    onBack = if (showUploads) ({ showUploads = false }) else if (board != null) ({ board = null }) else null,
                )
                graph.updates?.let { checker ->
                    val context = LocalContext.current
                    UpdateBanner(checker) { url, onFailed -> UpdateInstaller(context).start(url, onFailed) }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (showUploads) {
                        ActivityScreen(feed, ::openSubmission)
                    } else if (board != null) {
                        LeaderboardScreen(board!!) { action, cls -> graph.repo.load(action, cls) }
                    } else when (tab) {
                        Tab.HOME -> HomeScreen(
                            feed,
                            onClass = { cls -> openSubmission(cls, null) },
                            onLeaderboard = { board = it },
                            onForgotPassword = { sheet = ShellSheet.LOGIN },
                            onLogOut = { leaveThen { askLogout = true } },
                        )
                        Tab.ATTENDANCE -> AttendanceScreen(graph, classInfo, guard)
                        Tab.SUBMISSIONS -> SubmissionsScreen(submissions, graph.photos, classInfo, guard)
                        Tab.XP -> XpScreen(graph, classInfo)
                        Tab.SCORES -> ScoresScreen(graph, classInfo)
                    }
                    // Floats at the top of the page (not in it), so the page doesn't jump when it
                    // appears or goes away, and it never covers the buttons at the bottom.
                    StatusBar(
                        pending, failed.size, online,
                        onOpenFailed = { sheet = ShellSheet.FAILED },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
                TabBar(tab, badges = mapOf(Tab.SUBMISSIONS to submissions.waiting)) { picked ->
                    if (picked != tab || over) leaveThen {
                        showUploads = false
                        board = null
                        tab = picked
                    }
                }
            }
            when (sheet) {
                ShellSheet.CLASS -> ClassPicker(
                    selectedId = classId,
                    onPick = { picked ->
                        if (picked.id == classId) {
                            sheet = null
                        } else {
                            leaveThen {
                                classId = picked.id
                                prefs.edit().putString(AppGraph.KEY_CLASS, picked.id).apply()
                                sheet = null
                            }
                        }
                    },
                    onDismiss = { sheet = null },
                )
                ShellSheet.FAILED -> FailedSheet(
                    items = failed,
                    onRetry = { graph.outbox.retry(it.id) },
                    onDiscard = { graph.outbox.discard(it.id) },
                    onDismiss = { sheet = null },
                )
                ShellSheet.LOGIN -> LoginSheet(
                    nameOf = { cls, no -> studentName(graph.repo, cls, no) },
                    onReset = loginReset::reset,
                    onDismiss = { sheet = null },
                )
                null -> Unit
            }
            host.panel?.invoke()
        }
    }

    leaving?.let { go ->
        ConfirmDialog(
            title = "Leave without saving?",
            text = guard.unsaved.orEmpty(),
            confirmLabel = "Leave",
            confirmTag = "confirmLeave",
            onConfirm = {
                leaving = null
                guard.unsaved = null
                go()
            },
            onDismiss = { leaving = null },
        )
    }

    if (askLogout) {
        val unsent = pending + failed.size
        AlertDialog(
            onDismissRequest = { askLogout = false },
            title = { Text("Log out?") },
            text = {
                Text(
                    if (unsent > 0) {
                        val changes = if (unsent == 1) "1 change that is not sent yet" else "$unsent changes that are not sent yet"
                        "You have $changes. They will be lost if you log out now."
                    } else {
                        "You'll need your username and password to log in again."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        askLogout = false
                        sheet = null
                        scope.launch {
                            graph.logOut()
                            onLoggedOut()
                        }
                    },
                    modifier = Modifier.testTag("confirmLogout"),
                ) { Text("Log out", color = Bad, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { askLogout = false }) { Text("Cancel") }
            },
        )
    }
}

/**
 * Asks once (Android 13+, where notifications need the teacher's OK) whether to allow them.
 * Either answer is remembered; "Yes" then shows the phone's own permission question.
 */
@Composable
private fun NotificationQuestion(prefs: SharedPreferences) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var ask by remember {
        mutableStateOf(
            !prefs.getBoolean(AppGraph.KEY_ASKED_NOTIFICATIONS, false) &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun answer(yes: Boolean) {
        ask = false
        prefs.edit().putBoolean(AppGraph.KEY_ASKED_NOTIFICATIONS, true).apply()
        if (yes) request.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (ask) {
        AlertDialog(
            onDismissRequest = { answer(false) },
            text = { Text("Get a notification when a student sends a submission?") },
            confirmButton = { TextButton(onClick = { answer(true) }) { Text("Yes", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { answer(false) }) { Text("Not now") } },
        )
    }
}

// ---- Frame ---------------------------------------------------------------------------------

@Composable
private fun TopBar(
    title: String,
    classLabel: String?,
    onClassClick: () -> Unit,
    newUploads: Int,
    onBell: (() -> Unit)?,
    onBack: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = if (onBack != null) 4.dp else 20.dp, end = 8.dp, top = 10.dp, bottom = 8.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("pageBack")) {
                Icon(AppIcons.Back, contentDescription = "Back", tint = Brand, modifier = Modifier.size(22.dp))
            }
        }
        Text(
            title, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = if (onBack != null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
            modifier = Modifier.weight(1f).semantics { heading() }.testTag("screenTitle"),
        )
        if (classLabel != null) ClassChip(classLabel, onClassClick)
        if (onBell != null) Bell(newUploads, onBell)
    }
}

@Composable
private fun TabBar(selected: Tab, badges: Map<Tab, Int>, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color(0xFFFAFAFC)).windowInsetsPadding(WindowInsets.navigationBars)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Row(Modifier.fillMaxWidth().testTag("tabBar")) {
            Tab.entries.forEach { tab ->
                val on = tab == selected
                val color = if (on) Brand else Muted
                Column(
                    Modifier.weight(1f).selectable(selected = on, role = Role.Tab, onClick = { onSelect(tab) }).heightIn(min = 58.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Box {
                        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                        val count = badges[tab] ?: 0
                        if (count > 0) {
                            Badge(
                                if (count > 99) "99+" else count.toString(),
                                Modifier.align(Alignment.TopStart).offset(x = 15.dp, y = (-5).dp)
                                    .semantics { contentDescription = "$count waiting" }.testTag("tabBadge-${tab.key}"),
                            )
                        }
                    }
                    Text(tab.label, color = color, style = MaterialTheme.typography.labelSmall, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

/** A number that is waiting for the teacher. */
@Composable
private fun Badge(text: String, modifier: Modifier) = Text(
    text, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
    modifier = modifier.background(Bad, CircleShape).widthIn(min = 18.dp).padding(horizontal = 5.dp, vertical = 2.dp),
)

/** The bell: opens the list of new photos; the red number is photos not seen yet. */
@Composable
private fun Bell(count: Int, onClick: () -> Unit) {
    Box {
        IconButton(onClick = onClick, modifier = Modifier.testTag("bell")) {
            Icon(AppIcons.Bell, contentDescription = "New photos", tint = Brand, modifier = Modifier.size(24.dp))
        }
        if (count > 0) Badge(if (count > 9) "9+" else "$count", Modifier.align(Alignment.TopEnd).offset(x = (-3).dp, y = 3.dp).testTag("bellCount"))
    }
}

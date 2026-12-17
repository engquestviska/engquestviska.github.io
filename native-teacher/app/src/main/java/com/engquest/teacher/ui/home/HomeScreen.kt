package com.engquest.teacher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.domain.Core
import com.engquest.teacher.ui.Avatar
import com.engquest.teacher.ui.Chip
import com.engquest.teacher.ui.Group
import com.engquest.teacher.ui.ListLine
import com.engquest.teacher.ui.Loading
import com.engquest.teacher.ui.Message
import com.engquest.teacher.ui.submissions.PENDING
import com.engquest.teacher.ui.submissions.REJECTED
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.BadSoft
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.Good
import com.engquest.teacher.ui.theme.GoodSoft
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Muted
import com.engquest.teacher.ui.theme.Warn
import com.engquest.teacher.ui.theme.WarnSoft
import java.util.Calendar

private val DAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
private val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

private fun photos(n: Int) = if (n == 1) "1 photo" else "$n photos"

/** The first screen: which classes have photos waiting, the top students, and the few rare jobs. */
@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onClass: (String) -> Unit,
    onLeaderboard: (Board) -> Unit,
    onForgotPassword: () -> Unit,
    onLogOut: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("home"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            val now = Calendar.getInstance()
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    "${DAYS[now.get(Calendar.DAY_OF_WEEK) - 1]}, ${now.get(Calendar.DAY_OF_MONTH)} ${MONTHS[now.get(Calendar.MONTH)]}",
                    color = Muted, style = MaterialTheme.typography.bodyLarge,
                )
                if (!vm.loading && vm.error == null) Text(
                    when (vm.waiting) {
                        0 -> "No photos are waiting for you."
                        1 -> "1 photo is waiting for you to check."
                        else -> "${vm.waiting} photos are waiting for you to check."
                    },
                    color = Ink, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp).testTag("homeWaiting"),
                )
            }
        }
        if (vm.loading) item { Loading("Loading what is waiting") }
        vm.error?.let { problem -> item { Message("Could not load your classes", problem, "Try again" to vm::start) } }
        if (vm.waitingByClass.isNotEmpty()) item {
            Group("To check", Classes.ALL.filter { it.id in vm.waitingByClass }.map { c ->
                {
                    ListLine(c.label, modifier = Modifier.testTag("waiting-${c.id}"), onClick = { onClass(c.id) }) {
                        Chip(photos(vm.waitingByClass.getValue(c.id)), WarnSoft, Warn)
                    }
                }
            })
        }
        item {
            Group("Top students", buildList<@Composable () -> Unit> {
                vm.champions.take(3).forEachIndexed { place, c ->
                    add {
                        ListLine(c.name, classLabel(c.className), start = { Place(place + 1) }) {
                            Text("${c.xp} XP", color = Ink, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                add { ListLine("Ranking by score", modifier = Modifier.testTag("open-SCORE"), onClick = { onLeaderboard(Board.SCORE) }) }
                add { ListLine("Ranking by level", modifier = Modifier.testTag("open-LEVEL"), onClick = { onLeaderboard(Board.LEVEL) }) }
            })
        }
        item {
            Group("More", listOf(
                { ListLine("A student forgot their password", "Make a new one for them", Modifier.testTag("forgot"), onForgotPassword) },
                { ListLine("Log out", modifier = Modifier.testTag("logOut"), onClick = onLogOut, color = Bad) },
            ))
        }
    }
}

/** A place number, lined up under each other. */
@Composable
internal fun Place(n: Int) = Text(
    "$n", color = if (n <= 3) Brand else Muted, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp),
)

/**
 * Every recent upload from every class, newest first, with the time it arrived (opened from
 * the bell). Tapping one opens that student's submissions ([onOpen] gets class and student).
 */
@Composable
fun ActivityScreen(vm: HomeViewModel, onOpen: (className: String, studentNo: String) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("activityList"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            vm.loading -> item { Loading("Loading new photos") }
            vm.activity.isEmpty() && vm.error != null -> item { Message("Could not load the photos", vm.error, "Try again" to vm::start) }
            vm.activity.isEmpty() -> item { Message("No photos yet", "Photos your students send show up here.", null) }
            else -> items(vm.activity, key = { "${it.className}|${it.studentNo}|${it.task}|${it.day}" }) { a ->
                Group("", listOf { ActivityRow(a) { onOpen(a.className, a.studentNo) } })
            }
        }
    }
}

@Composable
private fun ActivityRow(a: Activity, onClick: () -> Unit) {
    ListLine(
        a.studentName, "${classLabel(a.className)}, ${photos(a.photos)}\n${Core.taskLabel(a.task)}",
        Modifier.testTag("activity"), onClick, start = { Avatar(Core.initials(a.studentName)) },
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (a.status) {
                PENDING -> Chip("Waiting", WarnSoft, Warn)
                REJECTED -> Chip("Sent back", BadSoft, Bad)
                else -> Chip("Approved", GoodSoft, Good)
            }
            Text(timeLabel(a.time), color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("activityTime"))
        }
    }
}

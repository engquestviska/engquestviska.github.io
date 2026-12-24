package com.engquest.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.engquest.app.data.ApiError
import com.engquest.app.domain.Battle
import com.engquest.app.domain.Quest
import com.engquest.app.domain.QuestGame
import com.engquest.app.domain.SentenceBuild
import com.engquest.app.ui.common.Btn
import com.engquest.app.ui.common.Card
import com.engquest.app.ui.common.Icons
import com.engquest.app.ui.common.Kind
import com.engquest.app.ui.common.Line
import com.engquest.app.ui.common.Link
import com.engquest.app.ui.theme.Corner
import com.engquest.app.ui.theme.LocalEq
import com.engquest.app.ui.theme.Tint
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- Home's card

/** [onNextDay] is only for the test copy: it brings the next day's quest. */
@Composable
fun QuestCard(q: Quest, onStart: () -> Unit, onNextDay: (() -> Unit)? = null) {
    val eq = LocalEq.current
    if (q.done) {
        Card(padding = PaddingValues(0.dp)) {
            Line("Daily Quest done", "A new quest comes tomorrow.") { Icon(Icons.check, null, Modifier.size(26.dp), tint = Tint.greenInk) }
            if (onNextDay != null) Link("Test app: go to the next day", onNextDay, Modifier.padding(horizontal = 12.dp))
        }
    } else Card(Modifier.testTag("quest-card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Daily Quest", style = MaterialTheme.typography.titleMedium, color = eq.accent)
                Text(q.game.title, style = MaterialTheme.typography.headlineMedium, color = eq.ink, modifier = Modifier.padding(vertical = 3.dp))
                Text("${q.about} You get ${q.points} points.", style = MaterialTheme.typography.bodyLarge, color = eq.muted)
            }
            Monster(q.day, q.game == QuestGame.BOSS, Modifier.width(88.dp))
        }
        Spacer(Modifier.height(16.dp))
        Btn("Start the quest", onStart, Modifier.testTag("quest-start"))
    }
    Spacer(Modifier.height(14.dp))
}

// ---------------------------------------------------------------- The quest page

/** How telling the server went. The win itself is never lost: it can be sent again. */
private sealed interface Sent {
    data object Sending : Sent
    data object Paid : Sent
    data object Over : Sent
    data class Failed(val why: String) : Sent
}

/** The whole-screen game. [onFinish] tells the server and is false when that quest's day is over. */
@Composable
fun QuestScreen(today: Quest, onFinish: suspend (Quest) -> Boolean, onClose: () -> Unit) {
    val eq = LocalEq.current
    // The game stays the one that was started, also when Home loads new data behind it.
    val quest = remember { today }
    // The day that was won, not just "won": Android may bring this page back on another day, with a new quest.
    var wonDay by rememberSaveable { mutableStateOf(if (quest.done) quest.day else null) }
    val won = wonDay == quest.day
    fun win() { wonDay = quest.day }
    var lost by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var askLeave by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf<Sent>(Sent.Sending) }
    var sendTry by remember { mutableIntStateOf(0) }
    fun leave() { if (won || lost) onClose() else askLeave = true }

    LaunchedEffect(won, sendTry) {
        if (!won) return@LaunchedEffect
        sent = Sent.Sending
        sent = try { if (onFinish(quest)) Sent.Paid else Sent.Over } catch (e: ApiError) { Sent.Failed(e.userMessage) }
    }
    BackHandler(onBack = ::leave)

    // Taps on empty space must not reach Home behind it.
    Column(Modifier.fillMaxSize().background(eq.bg).pointerInput(Unit) { detectTapGestures { } }.statusBarsPadding().navigationBarsPadding().semantics { paneTitle = "Daily Quest" }.testTag("quest")) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(quest.game.title, style = MaterialTheme.typography.titleLarge, color = eq.ink, modifier = Modifier.weight(1f).semantics { heading() })
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = ::leave).semantics { contentDescription = "Close" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(eq.fill), contentAlignment = Alignment.Center) { Icon(Icons.close, null, Modifier.size(15.dp), tint = Tint.greyInk) }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
            when {
                won -> WonPage(quest, sent, { sendTry++ }, onClose)
                lost -> EndPage("The monster won this time", "Try again. You will meet the same questions.") {
                    Monster(quest.day, quest.game == QuestGame.BOSS, Modifier.width(170.dp))
                    Spacer(Modifier.height(20.dp))
                    Btn("Try again", { lost = false; attempt++ }, Modifier.testTag("quest-again"))
                    Link("Stop for now", onClose)
                }
                else -> key(attempt) {
                    when (quest.game) {
                        QuestGame.PAIRS -> PairsGame(quest, ::win)
                        QuestGame.SENTENCES -> SentencesGame(quest, ::win)
                        QuestGame.BATTLE, QuestGame.BOSS -> BattleGame(quest, ::win) { lost = true }
                    }
                }
            }
        }
    }
    if (askLeave) AlertDialog(
        onDismissRequest = { askLeave = false },
        title = { Text("Stop this quest?") }, text = { Text("You can start it again later today.") },
        confirmButton = { Link("Keep playing", { askLeave = false }) }, dismissButton = { Link("Stop", { askLeave = false; onClose() }, danger = true) },
    )
}

@Composable
private fun EndPage(title: String, text: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(title, style = MaterialTheme.typography.headlineMedium, color = LocalEq.current.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
    Text(text, style = MaterialTheme.typography.bodyLarge, color = LocalEq.current.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
    content()
}

@Composable
private fun WonPage(q: Quest, sent: Sent, onRetry: () -> Unit, onClose: () -> Unit) = EndPage(
    if (sent == Sent.Over) "This quest is over" else "Quest complete",
    when (sent) {
        Sent.Sending -> "Saving your points."
        Sent.Paid -> "A new quest comes tomorrow."
        Sent.Over -> "Its day has passed. Go back to Home for today's quest."
        is Sent.Failed -> "${sent.why} Your points are not saved yet. Keep this page open and try again."
    },
) {
    Monster(q.day, q.game == QuestGame.BOSS, Modifier.width(170.dp), beaten = true)
    if (sent == Sent.Paid) Text("+${q.points} points", style = MaterialTheme.typography.headlineLarge, color = Tint.greenInk, modifier = Modifier.padding(top = 18.dp).testTag("quest-points"))
    Spacer(Modifier.height(24.dp))
    if (sent is Sent.Failed) { Btn("Try again", onRetry, Modifier.testTag("quest-resend")); Link("Close without points", onClose, danger = true) }
    else Btn("Back to Home", onClose, enabled = sent != Sent.Sending)
}

// ---------------------------------------------------------------- Shared pieces

private enum class Look { PLAIN, PICKED, RIGHT, WRONG }

/** A word or an answer that can be tapped. */
@Composable
private fun Choice(text: String, look: Look, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val eq = LocalEq.current
    val (bg, ink, edge) = when (look) {
        Look.PLAIN -> Triple(eq.card, eq.ink, eq.line)
        Look.PICKED -> Triple(eq.accentSoft, eq.accent, eq.accent)
        Look.RIGHT -> Triple(Tint.green, Tint.greenInk, Tint.greenInk)
        Look.WRONG -> Triple(Tint.red, Tint.redInk, Tint.redInk)
    }
    Box(
        modifier.clip(Corner.button).background(bg).border(1.5.dp, edge, Corner.button).clickable(role = Role.Button) { onClick() }
            .semantics { selected = look == Look.PICKED; if (look == Look.RIGHT) stateDescription = "Right"; if (look == Look.WRONG) stateDescription = "Wrong" }
            .heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleMedium, color = ink, textAlign = TextAlign.Center) }
}

/** What just happened, read aloud by a screen reader. It keeps its height so nothing jumps. */
@Composable
private fun Say(text: String) = Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = LocalEq.current.muted, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun Bar(part: Float, color: Color, about: String) {
    val shown by animateFloatAsState(part, tween(300), label = "bar")
    Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(LocalEq.current.fill).clearAndSetSemantics { contentDescription = about }) {
        Box(Modifier.fillMaxWidth(shown).height(12.dp).clip(CircleShape).background(color))
    }
}

// ---------------------------------------------------------------- Match the pairs

@Composable
private fun PairsGame(q: Quest, onWon: () -> Unit) {
    val left = remember { q.pairs.shuffled() }
    val right = remember { q.pairs.shuffled() }
    var found by remember { mutableStateOf(emptySet<String>()) }
    var picked by remember { mutableStateOf<Pair<Boolean, Pair<String, String>>?>(null) } // English side?, which pair
    var wrong by remember { mutableStateOf<Pair<String, String>?>(null) } // the English word and the pair whose meaning was tapped
    var say by remember { mutableStateOf("Tap a word, then its meaning.") }
    LaunchedEffect(wrong) { if (wrong != null) { delay(700); wrong = null } }
    LaunchedEffect(found) { if (found.size == q.pairs.size) { delay(700); onWon() } }

    fun tap(english: Boolean, pair: Pair<String, String>) {
        if (wrong != null || pair.first in found) return
        val first = picked
        if (first == null || first.first == english) { picked = english to pair; return }
        picked = null
        if (first.second == pair) { found = found + pair.first; say = "Right. ${pair.first} is ${pair.second}." }
        else { wrong = if (english) pair.first to first.second.first else first.second.first to pair.first; say = "Not a pair. Try again." }
    }
    fun look(english: Boolean, pair: Pair<String, String>) = when {
        pair.first in found -> Look.RIGHT
        pair.first == (if (english) wrong?.first else wrong?.second) -> Look.WRONG
        picked == english to pair -> Look.PICKED
        else -> Look.PLAIN
    }

    Bar(found.size / q.pairs.size.toFloat(), LocalEq.current.accent, "${found.size} of ${q.pairs.size} pairs")
    Say(say)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        left.zip(right).forEach { (l, r) ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice(l.first, look(true, l), Modifier.weight(1f)) { tap(true, l) }
                Choice(r.second, look(false, r), Modifier.weight(1f)) { tap(false, r) }
            }
        }
    }
}

// ---------------------------------------------------------------- Build the sentence

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentencesGame(q: Quest, onWon: () -> Unit) {
    var n by remember { mutableIntStateOf(0) }
    val s = q.sentences[n]
    var build by remember(n) { mutableStateOf(SentenceBuild.of(s)) }
    var solved by remember(n) { mutableStateOf(false) }
    var misses by remember(n) { mutableIntStateOf(0) }
    var say by remember(n) { mutableStateOf("Tap the words in the right order.") }
    val eq = LocalEq.current

    Bar((n + if (solved) 1 else 0) / q.sentences.size.toFloat(), eq.accent, "Sentence ${n + 1} of ${q.sentences.size}")
    Text("Sentence ${n + 1} of ${q.sentences.size}", style = MaterialTheme.typography.labelMedium, color = eq.muted, modifier = Modifier.padding(top = 18.dp))
    Text(s.meaning, style = MaterialTheme.typography.headlineMedium, color = eq.ink, modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))
    FlowRow(
        Modifier.fillMaxWidth().clip(Corner.card).background(eq.fill).heightIn(min = 140.dp).padding(10.dp).testTag("placed"),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { build.placed.forEach { t -> Choice(t.text, if (solved) Look.RIGHT else Look.PLAIN) { if (!solved) build = build.move(t) } } }
    Say(say)
    if (solved) Btn(if (n + 1 < q.sentences.size) "Next sentence" else "Finish the quest", { if (n + 1 < q.sentences.size) n++ else onWon() }, Modifier.testTag("next-sentence"))
    else {
        FlowRow(Modifier.fillMaxWidth().testTag("bank"), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            build.bank.forEach { t -> Choice(t.text, Look.PLAIN) { build = build.move(t) } }
        }
        Spacer(Modifier.height(18.dp))
        Btn("Check", {
            when {
                build.bank.isNotEmpty() -> say = "Use all the words first."
                build.right -> { solved = true; say = "Right. Well done." }
                else -> { misses++; say = "Not yet. Tap a word to move it back." }
            }
        }, Modifier.testTag("check"))
        // Two misses open a way forward, so everyone can finish.
        if (misses >= 2) Link("Help me with the next word", { build = build.help(); say = "The first ${build.placed.size} words are right now.".replace("first 1 words are", "first word is") })
    }
}

// ---------------------------------------------------------------- Monster battle

@Composable
private fun BattleGame(q: Quest, onWon: () -> Unit, onLost: () -> Unit) {
    var battle by remember { mutableStateOf(Battle.of(q)) }
    var turn by remember { mutableIntStateOf(0) }
    val asked = remember(turn) { battle.queue.first() }
    val options = remember(turn) { asked.options.shuffled() }
    var chosen by remember(turn) { mutableStateOf<String?>(null) }
    val hit = chosen == asked.right
    val shake = remember { Animatable(0f) }
    val eq = LocalEq.current
    val boss = q.game == QuestGame.BOSS

    fun next() { if (battle.won) onWon() else if (battle.lost) onLost() else turn++ }
    LaunchedEffect(chosen) {
        if (!hit) return@LaunchedEffect
        for (x in listOf(14f, -10f, 6f, 0f)) shake.animateTo(x, tween(70))
        delay(650)
        next()
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (boss) "Boss" else "Monster", style = MaterialTheme.typography.labelMedium, color = eq.muted, modifier = Modifier.weight(1f))
        Row(Modifier.clearAndSetSemantics { contentDescription = "Lives left: ${battle.lives} of ${q.lives}" }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until q.lives) Icon(Icons.heart, null, Modifier.size(24.dp), tint = if (i < battle.lives) Tint.redInk else eq.line)
        }
    }
    Spacer(Modifier.height(6.dp))
    Bar(battle.queue.size / battle.total.toFloat(), Tint.redInk, "Hits needed: ${battle.queue.size} of ${battle.total}")
    Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
        Monster(q.day, boss, Modifier.width(if (boss) 170.dp else 140.dp).offset(x = shake.value.dp), beaten = battle.won)
    }
    Text(asked.text, style = MaterialTheme.typography.titleLarge, color = eq.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("question"))
    Spacer(Modifier.height(10.dp))
    // Short answers sit two by two, long ones under each other.
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.chunked(if (options.all { it.length <= 13 }) 2 else 1).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                line.forEach { o ->
                    val look = when { chosen == null -> Look.PLAIN; o == asked.right -> Look.RIGHT; o == chosen -> Look.WRONG; else -> Look.PLAIN }
                    Choice(o, look, Modifier.weight(1f)) {
                        if (chosen == null) { chosen = o; battle = if (o == asked.right) battle.hit() else battle.miss() }
                    }
                }
            }
        }
    }
    Say(when {
        chosen == null -> "A right answer hits the ${if (boss) "boss" else "monster"}."
        hit -> "Hit!"
        battle.lost -> "The answer is: ${asked.right}. No lives left."
        else -> "The answer is: ${asked.right}. This question comes back later."
    })
    if (chosen != null && !hit) Btn("Next", ::next, Modifier.testTag("battle-next"), kind = Kind.QUIET)
}

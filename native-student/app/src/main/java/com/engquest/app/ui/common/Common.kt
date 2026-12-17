package com.engquest.app.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.engquest.app.domain.TaskState
import com.engquest.app.ui.theme.Corner
import com.engquest.app.ui.theme.LocalEq
import com.engquest.app.ui.theme.Tint

/** One scrolling screen with a big title, like an iPhone settings page. */
@Composable
fun Page(title: String, subtitle: String = "", content: @Composable ColumnScope.() -> Unit) {
    val eq = LocalEq.current
    Column(Modifier.fillMaxSize().background(eq.bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 28.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, color = eq.ink, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })
        if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = eq.muted, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp))
        Spacer(Modifier.height(16.dp))
        content()
    }
}

/** A white card. */
@Composable
fun Card(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(18.dp), content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(Corner.card).background(LocalEq.current.card).padding(padding), content = content)
}

/** White lines under an optional heading, with thin dividers between them. */
@Composable
fun Group(lines: List<@Composable () -> Unit>, title: String = "", note: String = "", modifier: Modifier = Modifier) {
    val eq = LocalEq.current
    Column(modifier.fillMaxWidth().padding(top = 22.dp)) {
        if (title.isNotEmpty()) Heading(title)
        Column(Modifier.fillMaxWidth().clip(Corner.card).background(eq.card)) {
            lines.forEachIndexed { i, line ->
                if (i > 0) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(eq.line))
                line()
            }
        }
        if (note.isNotEmpty()) Note(note)
    }
}

@Composable
fun Heading(text: String) = Text(
    text, style = MaterialTheme.typography.titleLarge, color = LocalEq.current.ink,
    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp).semantics { heading() },
)

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = LocalEq.current.muted, modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))

/** One line of a [Group]. With [onClick] it can be tapped and shows a small arrow. */
@Composable
fun Line(title: String, sub: String = "", modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, end: @Composable () -> Unit = {}) {
    val eq = LocalEq.current
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button) { onClick() } else Modifier)
            .heightIn(min = 58.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = eq.ink)
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = eq.muted)
        }
        end()
        if (onClick != null) Icon(Icons.next, null, Modifier.size(15.dp), tint = Color(0xFF8E8E96))
    }
}

@Composable
fun Value(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, color = LocalEq.current.ink)

@Composable
fun When(text: String) = Text(text, style = MaterialTheme.typography.labelMedium, color = LocalEq.current.muted)

/** A small status label. */
@Composable
fun Chip(text: String, bg: Color, ink: Color) =
    Text(text, color = ink, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(bg).padding(horizontal = 9.dp, vertical = 3.dp))

@Composable
fun StateChip(state: TaskState) = when (state) {
    TaskState.TODO -> Chip("To do", Tint.amber, Tint.amberInk)
    TaskState.BACK -> Chip("Sent back", Tint.red, Tint.redInk)
    TaskState.SENDING -> Chip("Sending", Tint.grey, Tint.greyInk)
    TaskState.WAIT -> Chip("Sent", Tint.grey, Tint.greyInk)
    TaskState.DONE -> Chip("Done", Tint.green, Tint.greenInk)
}

enum class Kind { MAIN, QUIET, DANGER }

@Composable
fun Btn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: Kind = Kind.MAIN, enabled: Boolean = true, icon: ImageVector? = null) {
    val eq = LocalEq.current
    val (bg, ink) = when (kind) {
        Kind.MAIN -> eq.accent to Color.White
        Kind.QUIET -> eq.accentSoft to eq.accent
        Kind.DANGER -> eq.card to Tint.redInk
    }
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.45f).clip(Corner.button).background(bg)
            .clickable(enabled = enabled, role = Role.Button) { onClick() }.semantics { if (!enabled) disabled() }
            .heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = ink)
        Text(text, color = ink, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** A text button, at least 48 dp tall. */
@Composable
fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false, enabled: Boolean = true) =
    TextButton(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, contentPadding = PaddingValues(horizontal = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (danger) Tint.redInk else LocalEq.current.accent)
    }

/** Deleting asks for a second tap on the same button. */
@Composable
fun SureLink(text: String, again: String, onSure: () -> Unit, modifier: Modifier = Modifier) {
    var armed by remember { mutableStateOf(false) }
    Link(if (armed) again else text, { if (armed) { armed = false; onSure() } else armed = true }, modifier, danger = true)
}

/** A grey track with white for the chosen one. */
@Composable
fun Segments(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val eq = LocalEq.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(eq.fill).padding(3.dp)) {
        options.forEachIndexed { i, label ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (i == selected) eq.card else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) }.semantics { this.selected = i == selected }
                    .heightIn(min = 46.dp).testTag("seg-$label"),
                contentAlignment = Alignment.Center,
            ) { Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = if (i == selected) eq.ink else Tint.greyInk) }
        }
    }
}

@Composable
fun Empty(title: String, text: String, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = LocalEq.current.ink, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodySmall, color = LocalEq.current.muted, textAlign = TextAlign.Center)
        if (onRetry != null) Link("Try again", onRetry)
    }
}

/** Grey bars where text is about to be. */
@Composable
fun Loading() = Card(Modifier.semantics { contentDescription = "Loading" }) {
    for (w in listOf(1f, 0.78f, 0.52f)) Box(Modifier.padding(vertical = 7.dp).fillMaxWidth(w).height(16.dp).clip(RoundedCornerShape(6.dp)).background(LocalEq.current.fill))
}

@Composable
fun Field(label: String, value: String, onChange: (String) -> Unit, tag: String, modifier: Modifier = Modifier, placeholder: String = "", enabled: Boolean = true, secret: Boolean = false, keyboard: KeyboardOptions = KeyboardOptions.Default) {
    var shown by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = LocalEq.current.ink)
        OutlinedTextField(
            value, onChange, Modifier.fillMaxWidth().testTag(tag).semantics { contentDescription = label }, enabled = enabled, singleLine = true,
            placeholder = if (placeholder.isEmpty()) null else ({ Text(placeholder, color = Color(0xFF6C6C74)) }),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White, disabledContainerColor = Color.White),
            visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false) else keyboard,
            trailingIcon = if (secret) ({ Link(if (shown) "Hide" else "Show", { shown = !shown }, Modifier.padding(end = 8.dp)) }) else null,
        )
    }
}

@Composable
fun ErrorText(text: String?) {
    if (!text.isNullOrEmpty()) Text(text, style = MaterialTheme.typography.bodySmall, color = Tint.redInk, modifier = Modifier.testTag("error"))
}

/** A panel that slides up over the screen. Tapping the dark part, the cross or Back asks to [onClose]. */
@Composable
fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val eq = LocalEq.current
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220)) }
    BackHandler(onBack = onClose)
    BoxWithConstraints(Modifier.fillMaxSize().semantics { paneTitle = title }) {
        Box(Modifier.fillMaxSize().alpha(enter.value).background(Color.Black.copy(alpha = 0.36f)).clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Close") { onClose() })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().heightIn(max = maxHeight * 0.92f)
                .graphicsLayer { translationY = (1 - enter.value) * 120.dp.toPx(); alpha = enter.value }
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(eq.bg)
                // Taps on the panel's own empty space must not fall through to the dark part.
                .pointerInput(Unit) { detectTapGestures { } }
                .navigationBarsPadding().testTag("sheet"),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = eq.ink, modifier = Modifier.weight(1f).semantics { heading() })
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { onClose() }.semantics { contentDescription = "Close" },
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(30.dp).clip(CircleShape).background(eq.fill), contentAlignment = Alignment.Center) { Icon(Icons.close, null, Modifier.size(15.dp), tint = Tint.greyInk) } }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 22.dp), content = content)
        }
    }
}

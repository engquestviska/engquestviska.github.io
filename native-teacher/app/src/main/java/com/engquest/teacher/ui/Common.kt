package com.engquest.teacher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.BrandSoft
import com.engquest.teacher.ui.theme.Corner
import com.engquest.teacher.ui.theme.Fill
import com.engquest.teacher.ui.theme.GreyInk
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.Line
import com.engquest.teacher.ui.theme.Muted

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) = Text(
    text, style = MaterialTheme.typography.titleLarge, color = Ink,
    modifier = modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp).semantics { heading() },
)

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))

/** White lines under an optional heading, with thin dividers between them. */
@Composable
fun Group(title: String, lines: List<@Composable () -> Unit>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        if (title.isNotEmpty()) Heading(title)
        Column(Modifier.fillMaxWidth().clip(Corner.card).background(Color.White)) {
            lines.forEachIndexed { i, line ->
                if (i > 0) Divider()
                line()
            }
        }
    }
}

@Composable
fun Divider() = Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Line))

/** One line of a [Group]. With [onClick] it can be tapped and shows a small arrow. */
@Composable
fun ListLine(
    title: String, sub: String = "", modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    color: Color = Ink, start: (@Composable () -> Unit)? = null, end: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        start?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        end()
        if (onClick != null) Icon(AppIcons.Next, null, Modifier.size(15.dp), tint = Color(0xFF8E8E96))
    }
}

/** A small status label. */
@Composable
fun Chip(text: String, bg: Color, ink: Color, modifier: Modifier = Modifier) = Text(
    text, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1,
    modifier = modifier.clip(RoundedCornerShape(7.dp)).background(bg).padding(horizontal = 9.dp, vertical = 3.dp),
)

/** Initials in a soft circle. */
@Composable
fun Avatar(initials: String, size: Int = 40) =
    Box(Modifier.size(size.dp).background(BrandSoft, CircleShape), contentAlignment = Alignment.Center) {
        Text(initials, color = Brand, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }

enum class Kind { MAIN, QUIET, DANGER }

@Composable
fun Btn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: Kind = Kind.MAIN, enabled: Boolean = true) {
    val (bg, ink) = when (kind) {
        Kind.MAIN -> Brand to Color.White
        Kind.QUIET -> BrandSoft to Brand
        Kind.DANGER -> Color.White to Bad
    }
    Box(
        modifier.alpha(if (enabled) 1f else 0.45f).clip(Corner.button).background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { if (!enabled) disabled() }
            .heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = ink, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** A text button, at least 48 dp tall. */
@Composable
fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Brand, enabled: Boolean = true) =
    TextButton(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, contentPadding = PaddingValues(horizontal = 10.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }

/** One choice of [Segments]; [hot] paints it when chosen (red for "Take back"). */
data class Segment(val label: String, val tag: String, val hot: Color? = null)

/** A grey track with white for the chosen one. */
@Composable
fun Segments(options: List<Segment>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(Fill).padding(3.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (!on) Color.Transparent else o.hot ?: Color.White)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) })
                    .heightIn(min = 44.dp).testTag(o.tag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    o.label, maxLines = 1,
                    // Five choices share a small phone's width, so their words are a little smaller.
                    style = if (options.size > 4) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (!on) GreyInk else if (o.hot != null) Color.White else Ink,
                )
            }
        }
    }
}

/** A choice in a sideways row (reasons, class groups). */
@Composable
fun Pick(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    Modifier.clip(Corner.small).background(if (on) Brand else Color.White).selectable(selected = on, role = Role.RadioButton, onClick = onClick)
        .then(modifier).heightIn(min = 44.dp).padding(horizontal = 14.dp),
    contentAlignment = Alignment.Center,
) { Text(label, style = MaterialTheme.typography.labelMedium, color = if (on) Color.White else Ink, maxLines = 1) }

/** A card that says why there is nothing here, and what to do. */
@Composable
internal fun Message(title: String, detail: String?, action: Pair<String, () -> Unit>?) {
    Column(
        Modifier.fillMaxWidth().clip(Corner.card).background(Color.White).padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, textAlign = TextAlign.Center)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted, textAlign = TextAlign.Center)
        if (action != null) Link(action.first, action.second, Modifier.testTag("retry"))
    }
}

/** Grey bars where the list is about to be. */
@Composable
fun Loading(what: String) = Column(
    Modifier.fillMaxWidth().clip(Corner.card).background(Color.White).padding(18.dp).semantics { contentDescription = what },
) {
    for (w in listOf(1f, 0.78f, 0.9f, 0.52f)) Box(Modifier.padding(vertical = 9.dp).fillMaxWidth(w).height(16.dp).clip(RoundedCornerShape(6.dp)).background(Fill))
}

@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit, tag: String, modifier: Modifier = Modifier,
    secret: Boolean = false, keyboard: KeyboardOptions = KeyboardOptions.Default, actions: KeyboardActions = KeyboardActions.Default,
) {
    var shown by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = Ink)
        OutlinedTextField(
            value, onChange, Modifier.fillMaxWidth().testTag(tag).semantics { contentDescription = label }, singleLine = true,
            shape = Corner.small,
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
            visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (secret) keyboard.copy(keyboardType = KeyboardType.Password, autoCorrectEnabled = false) else keyboard,
            keyboardActions = actions,
            trailingIcon = if (secret) ({ Link(if (shown) "Hide" else "Show", { shown = !shown }) }) else null,
        )
    }
}

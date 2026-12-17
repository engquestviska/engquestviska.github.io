package com.engquest.teacher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.engquest.teacher.ui.theme.Bad
import com.engquest.teacher.ui.theme.Fill
import com.engquest.teacher.ui.theme.GreyInk
import com.engquest.teacher.ui.theme.Ink
import com.engquest.teacher.ui.theme.PageGrey

/** Where the shell draws an open sheet, so a sheet opened by one tab still covers the whole phone. */
@Stable
class SheetHost {
    var panel by mutableStateOf<(@Composable () -> Unit)?>(null)
}

val LocalSheetHost = staticCompositionLocalOf<SheetHost?> { null }

/** A panel that slides up over the screen. Tapping the dark part, the cross or Back closes it. */
@Composable
fun BottomSheet(title: String, onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val host = LocalSheetHost.current
    if (host == null) return Panel(title, onDismiss, modifier, content)
    val name by rememberUpdatedState(title)
    val close by rememberUpdatedState(onDismiss)
    val body by rememberUpdatedState(content)
    DisposableEffect(host) {
        val mine: @Composable () -> Unit = { Panel(name, { close() }, modifier) { body() } }
        host.panel = mine
        onDispose { if (host.panel === mine) host.panel = null }
    }
}

@Composable
private fun Panel(title: String, onDismiss: () -> Unit, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220)) }
    BackHandler(onBack = onDismiss)
    BoxWithConstraints(Modifier.fillMaxSize().semantics { paneTitle = title }) {
        Box(
            Modifier.fillMaxSize().alpha(enter.value).background(Color.Black.copy(alpha = 0.36f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", onClick = onDismiss),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().heightIn(max = maxHeight * 0.92f)
                .graphicsLayer { translationY = (1 - enter.value) * 120.dp.toPx(); alpha = enter.value }
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(PageGrey)
                // Taps on the panel's own empty space must not fall through to the dark part.
                .pointerInput(Unit) { detectTapGestures { } }
                .navigationBarsPadding(),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f).semantics { heading() })
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss).semantics { contentDescription = "Close" }.testTag("sheetClose"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(30.dp).background(Fill, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Close, null, Modifier.size(15.dp), tint = GreyInk)
                    }
                }
            }
            Column(modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 22.dp), content = content)
        }
    }
}

/** A two-button question; [confirmTag] lets tests find the confirming button. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    cancelLabel: String = "Cancel",
    confirmTag: String = "confirmDialog",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(confirmTag)) {
                Text(confirmLabel, color = Bad, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancelLabel, style = MaterialTheme.typography.labelLarge) } },
    )
}

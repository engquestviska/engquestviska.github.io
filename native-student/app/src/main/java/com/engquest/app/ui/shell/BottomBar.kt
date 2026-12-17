package com.engquest.app.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.engquest.app.ui.common.Icons
import com.engquest.app.ui.theme.LocalEq

/** The five places of the app, the same as on the website. */
enum class Tab(val id: String, val label: String) {
    HOME("home", "Home"), TASKS("tasks", "Tasks"), SCORES("scores", "Scores"), LEARN("learn", "Learn"), ME("me", "Me");

    val icon: ImageVector get() = when (this) { HOME -> Icons.home; TASKS -> Icons.tasks; SCORES -> Icons.scores; LEARN -> Icons.learn; ME -> Icons.me }

    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } }
}

@Composable
fun BottomBar(current: Tab, onTab: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val eq = LocalEq.current
    Column(Modifier.fillMaxWidth().background(Color(0xFFFAFAFC))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(eq.line))
        Row(modifier.fillMaxWidth()) {
            Tab.entries.forEach { tab ->
                val on = tab == current
                val tint = if (on) eq.accent else eq.muted
                Column(
                    Modifier.weight(1f).clickable(role = Role.Tab) { onTab(tab) }.semantics { selected = on }.heightIn(min = 58.dp).testTag("tab-${tab.label}"),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Icon(tab.icon, null, Modifier.size(24.dp), tint = tint)
                    Text(tab.label, style = MaterialTheme.typography.labelSmall, color = tint)
                }
            }
        }
    }
}

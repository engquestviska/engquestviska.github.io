package com.engquest.teacher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.engquest.teacher.domain.ClassInfo
import com.engquest.teacher.domain.Classes
import com.engquest.teacher.ui.theme.Brand
import com.engquest.teacher.ui.theme.BrandSoft
import com.engquest.teacher.ui.theme.Corner

/** "Choose a class": Grade 10, then Grade 11; a tick marks the current class. */
@Composable
fun ClassPicker(selectedId: String, onPick: (ClassInfo) -> Unit, onDismiss: () -> Unit) {
    BottomSheet("Choose a class", onDismiss, Modifier.testTag("classSheet")) {
        for (grade in listOf("10", "11")) {
            Group("Grade $grade", Classes.ALL.filter { it.grade == grade }.map { c ->
                {
                    Row(
                        Modifier.clickable(role = Role.Button) { onPick(c) }.semantics { selected = c.id == selectedId }
                            .heightIn(min = 50.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (c.id == selectedId) Icon(AppIcons.Check, null, Modifier.size(20.dp), tint = Brand)
                    }
                }
            }, Modifier.padding(top = if (grade == "10") 4.dp else 18.dp))
        }
    }
}

/** The button showing the class; opens [ClassPicker]. */
@Composable
fun ClassChip(label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(Corner.small).background(BrandSoft).testTag("classChip")
            .clickable(role = Role.Button, onClickLabel = "Choose a class", onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, color = Brand, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Icon(AppIcons.ChevronDown, contentDescription = null, tint = Brand, modifier = Modifier.size(14.dp))
    }
}

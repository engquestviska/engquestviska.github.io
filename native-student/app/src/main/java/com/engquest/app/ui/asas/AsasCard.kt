package com.engquest.app.ui.asas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.engquest.app.ui.theme.LocalEq

private val Blue = Color(0xFF2450E0)
private val Teal = Color(0xFF0F766E)

/** Home card once the teacher opens My ASAS: same words as the website's card. Tap opens the result page. */
@Composable
fun AsasCard(onOpen: () -> Unit, modifier: Modifier = Modifier, teal: Boolean = false) {
    val eq = LocalEq.current
    val c = if (teal) Teal else Blue   // grade 11 is teal, grade 10 blue
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().testTag("asas-card")
            .semantics { role = Role.Button }
            .clip(shape).background(eq.card).border(1.5.dp, c, shape)
            .clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("📝", fontSize = 26.sp)
        Column(Modifier.weight(1f)) {
            Text("Hasil ASAS-mu sudah keluar", color = eq.ink, fontSize = 16.sp, fontWeight = FontWeight.Black)
            Text("Lihat nilai PG dan alasan setiap poin Uraian.", color = eq.muted, style = MaterialTheme.typography.bodySmall)
        }
        Text("→", color = c, fontSize = 20.sp, fontWeight = FontWeight.Black)
    }
}

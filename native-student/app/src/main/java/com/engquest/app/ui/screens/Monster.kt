package com.engquest.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale

private class Costume(val body: Color, val dark: Color, val top: Top, val eyes: Int)
private enum class Top { HORNS, EARS, ANTENNA, CROWN }

private val LOOKS = listOf(
    Costume(Color(0xFF7F77DD), Color(0xFF3C3489), Top.HORNS, 2),
    Costume(Color(0xFF3FB58A), Color(0xFF085041), Top.ANTENNA, 1),
    Costume(Color(0xFFE58A3C), Color(0xFF6B3208), Top.EARS, 2),
    Costume(Color(0xFFD9709A), Color(0xFF72243E), Top.ANTENNA, 3),
    Costume(Color(0xFF4F97DC), Color(0xFF0C447C), Top.HORNS, 1),
)
private val BOSS = Costume(Color(0xFFC9423F), Color(0xFF5A1414), Top.CROWN, 2)

/** The quest's monster. The day picks its look, so everyone meets the same one; Sunday's boss wears a crown. */
@Composable
fun Monster(day: String, boss: Boolean, modifier: Modifier = Modifier, beaten: Boolean = false) {
    val look = if (boss) BOSS else LOOKS[Math.floorMod(day.hashCode(), LOOKS.size)]
    // Drawn on a 160 x 130 sheet and scaled to the space it gets.
    Canvas(modifier.aspectRatio(160f / 130f)) { scale(size.width / 160f, size.height / 130f, Offset.Zero) { monster(look, beaten) } }
}

private fun DrawScope.monster(k: Costume, beaten: Boolean) {
    fun shape(color: Color, build: Path.() -> Unit) = drawPath(Path().apply(build), color)
    fun triangle(c: Color, ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float) = shape(c) { moveTo(ax, ay); lineTo(bx, by); lineTo(cx, cy); close() }
    when (k.top) {
        Top.HORNS -> { triangle(k.dark, 44f, 48f, 32f, 12f, 66f, 34f); triangle(k.dark, 116f, 48f, 128f, 12f, 94f, 34f) }
        Top.EARS -> for (x in listOf(42f, 118f)) { drawCircle(k.body, 17f, Offset(x, 34f)); drawCircle(k.dark, 8f, Offset(x, 34f)) }
        Top.ANTENNA -> for ((x, tip) in listOf(62f to 48f, 98f to 112f)) {
            drawLine(k.dark, Offset(x, 40f), Offset(tip, 14f), 5f, StrokeCap.Round); drawCircle(k.dark, 7f, Offset(tip, 13f))
        }
        Top.CROWN -> shape(Color(0xFFF2B632)) { moveTo(50f, 36f); lineTo(46f, 6f); lineTo(64f, 20f); lineTo(80f, 2f); lineTo(96f, 20f); lineTo(114f, 6f); lineTo(110f, 36f); close() }
    }
    // The body: a dome with four round feet.
    shape(k.body) {
        moveTo(26f, 116f); lineTo(26f, 78f); cubicTo(26f, 14f, 134f, 14f, 134f, 78f); lineTo(134f, 116f)
        for (i in 0 until 4) { val r = 134f - i * 27f; quadraticBezierTo(r - 13.5f, 136f, r - 27f, 116f) }
        close()
    }
    val eyes = when (k.eyes) { 1 -> listOf(80f); 3 -> listOf(52f, 80f, 108f); else -> listOf(61f, 99f) }
    val r = when (k.eyes) { 1 -> 18f; 3 -> 11f; else -> 13f }
    for (x in eyes) {
        if (beaten) {
            drawLine(k.dark, Offset(x - 7f, 57f), Offset(x + 7f, 71f), 5f, StrokeCap.Round)
            drawLine(k.dark, Offset(x + 7f, 57f), Offset(x - 7f, 71f), 5f, StrokeCap.Round)
        } else {
            drawCircle(Color.White, r, Offset(x, 64f)); drawCircle(k.dark, r * 0.5f, Offset(x, 66f))
        }
    }
    if (beaten) drawRoundRect(k.dark, Offset(66f, 93f), Size(28f, 6f), CornerRadius(3f, 3f))
    else {
        drawRoundRect(k.dark, Offset(56f, 88f), Size(48f, 16f), CornerRadius(8f, 8f))
        triangle(Color.White, 63f, 88f, 73f, 88f, 68f, 97f); triangle(Color.White, 87f, 88f, 97f, 88f, 92f, 97f)
    }
}

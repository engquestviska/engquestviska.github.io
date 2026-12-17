package com.engquest.teacher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Solid icons in the website's style (24×24), drawn in the current content colour. */
object AppIcons {
    private fun icon(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd).build()

    val Back = icon("Back", "M15 5l-7 7 7 7 1.8-1.8L11.600 12 16.800 6.800z")
    val Next = icon("Next", "M9 5l7 7-7 7-1.8-1.8L12.4 12 7.2 6.8z")
    val ChevronDown = icon("ChevronDown", "M5 9l7 7 7-7-1.800-1.800L12 12.400 6.800 7.200z")
    val Close = icon("Close", "M6.8 5L12 10.2 17.2 5 19 6.8 13.8 12l5.2 5.2-1.8 1.8-5.2-5.2L6.8 19 5 17.2l5.2-5.2L5 6.8z")
    val Check = icon("Check", "M9.500 18.300L3.600 12.400l1.900-1.900 4 4L18.500 5.500l1.900 1.900z")
    val Home = icon("Home", "M12 3L2.5 11H5v9h5.5v-6h3v6H19v-9h2.5z")
    val Bell = icon("Bell", "M12 2.500a6.500 6.500 0 0 0-6.500 6.500c0 5-2.500 6.500-2.500 8h18c0-1.500-2.500-3-2.500-8A6.500 6.500 0 0 0 12 2.500zM9.500 18.500a2.500 2.500 0 0 0 5 0z")
    val Attendance = icon("Attendance", "M7 2.500h2V4h6V2.500h2V4h2a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2zM5 9v10h14V9zM10.800 17.300L7.600 14.100l1.400-1.400 1.800 1.800 4.200-4.200 1.400 1.400z")
    val Submissions = icon("Submissions", "M6 4h12l4 9v6a1.500 1.500 0 0 1-1.500 1.500h-17A1.500 1.500 0 0 1 2 19v-6zM7.400 6L4.300 13H8.500a3.500 3.500 0 0 0 7 0h4.200L16.600 6z")
    val Xp = icon("XP", "M12 2.500l2.900 6.100 6.600 0.900-4.800 4.600 1.200 6.600L12 17.500l-5.900 3.200 1.200-6.600L2.500 9.500l6.600-0.900z")
    val Scores = icon("Scores", "M3 13h4.5v8H3zM9.75 3h4.5v18h-4.5zM16.5 8.5H21V21h-4.5z")
    val Warning = icon("Warning", "M12 2.500L1.500 21h21zM11 9.500h2v5.500h-2zM11 16.500h2v2h-2z")
    val Cloud = icon("Cloud", "M7 19a5.500 5.500 0 0 1-0.700-10.950A6.500 6.500 0 0 1 18.800 9.600 4.750 4.750 0 0 1 18 19z")
    val More = icon("More", "M5 10a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM12 10a2 2 0 1 0 0 4 2 2 0 0 0 0-4zM19 10a2 2 0 1 0 0 4 2 2 0 0 0 0-4z")
    val Logo = icon("Logo", "M12 4L1 10l11 6 11-6zM5.500 14v4c3.500 3 9.500 3 13 0v-4L12 17.500z")
}

package com.engquest.app.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The website's own icons (student/index.html), drawn from the same shapes. */
object Icons {
    private fun icon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(addPathNodes(path), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd).build()

    val home by lazy { icon("home", "M12 3L2.5 11H5v9h5.5v-6h3v6H19v-9h2.5z") }
    val tasks by lazy { icon("tasks", "M6 3h12a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM8 9.5l2.5 2.5 5-5-1.4-1.4-3.6 3.6-1.1-1.1zM8 15v2h8v-2z") }
    val scores by lazy { icon("scores", "M3 13h4.5v8H3zM9.75 3h4.5v18h-4.5zM16.5 8.5H21V21h-4.5z") }
    val learn by lazy { icon("learn", "M2 5c4-1.5 7-1 9.2 1v14C9 18.3 6 18 2 19zM22 5c-4-1.5-7-1-9.2 1v14c2.200-1.700 5.200-2 9.200-1z") }
    val me by lazy { icon("me", "M12 12a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9zM3 21c.5-5 4-7.5 9-7.5s8.5 2.5 9 7.5z") }
    val check by lazy { icon("check", "M9.5 18.5L3 12l2-2 4.500 4.500L19 5l2 2z") }
    val heart by lazy { icon("heart", "M12 21C5 15.500 2.500 12.500 2.500 8.800 2.500 6 4.600 4 7.200 4 9.200 4 11 5 12 6.800 13 5 14.800 4 16.800 4c2.600 0 4.700 2 4.700 4.800C21.500 12.500 19 15.500 12 21z") }
    val next by lazy { icon("next", "M9 5l7 7-7 7-1.8-1.8L12.4 12 7.2 6.8z") }
    val close by lazy { icon("close", "M6.8 5L12 10.2 17.2 5 19 6.8 13.8 12l5.2 5.2-1.8 1.8-5.2-5.2L6.8 19 5 17.2l5.2-5.2L5 6.8z") }
    val camera by lazy { icon("camera", "M8.5 4L7 6.5H4A1.5 1.5 0 0 0 2.5 8v10A1.5 1.5 0 0 0 4 19.5h16a1.5 1.5 0 0 0 1.5-1.5V8A1.5 1.5 0 0 0 20 6.5h-3L15.5 4zM12 16.5a4 4 0 1 0 0-8 4 4 0 0 0 0 8z") }
    val photos by lazy { icon("photos", "M4 4h16a1.500 1.500 0 0 1 1.500 1.500v13A1.500 1.500 0 0 1 20 20H4a1.500 1.500 0 0 1-1.500-1.500v-13A1.500 1.500 0 0 1 4 4zM4.5 17.500h15L14.500 10l-3.700 5-2.300-2.500zM8 9.500a1.500 1.500 0 1 0 0-3 1.500 1.500 0 0 0 0 3z") }
}

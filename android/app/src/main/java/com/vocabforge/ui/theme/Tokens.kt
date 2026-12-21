package com.vocabforge.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val huge = 40.dp
    val screen = 20.dp
    val section = 28.dp
}

object Radii {
    val xs = RoundedCornerShape(8.dp)
    val sm = RoundedCornerShape(12.dp)
    val md = RoundedCornerShape(16.dp)
    val lg = RoundedCornerShape(22.dp)
    val xl = RoundedCornerShape(28.dp)
    val hero = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

object Motion {
    /** Exits, cross-fades between tabs and other "get out of the way" motion. */
    const val fast = 150
    /** Tab switches: a pure cross-fade is the cheapest transition to draw. */
    const val tab = 170
    /** Pushes to a detail or session screen. */
    const val standard = 240
    const val deliberate = 360
}

object Layout {
    val navHeight = 64.dp
    val navGutter = 18.dp
    val contentBottom = 108.dp
    val touchTarget = 44.dp
}

package com.vocabforge.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Shared "glass" look: a soft surface, a thin violet rim that is brightest at the
// top edge, and an optional violet glow. Used by cards, buttons, chips and the
// navigation bar so every screen feels like one product.

/** Soft surface fill for glass cards. Slightly lighter at the top. */
@Composable
fun glassFill(): Brush {
    val scheme = MaterialTheme.colorScheme
    return Brush.verticalGradient(
        listOf(
            scheme.surface.copy(alpha = 0.96f),
            scheme.surfaceContainerLow.copy(alpha = 0.96f),
        ),
    )
}

/** Thin violet rim for the border of a glass surface. */
@Composable
fun glassRim(strength: Float = 1f): Brush {
    val primary = MaterialTheme.colorScheme.primary
    return Brush.verticalGradient(
        listOf(
            primary.copy(alpha = 0.38f * strength),
            primary.copy(alpha = 0.08f * strength),
        ),
    )
}

/** Violet gradient used for primary buttons and highlights. */
@Composable
fun accentBrush(): Brush {
    val scheme = MaterialTheme.colorScheme
    return Brush.horizontalGradient(
        listOf(scheme.primary, lerp(scheme.primary, scheme.secondary, 0.6f)),
    )
}

/** Soft violet glow around a shape. */
@Composable
fun Modifier.violetGlow(
    shape: Shape,
    elevation: Dp = 14.dp,
    alpha: Float = 0.22f,
): Modifier {
    val color: Color = MaterialTheme.colorScheme.primary.copy(alpha = alpha)
    return shadow(elevation = elevation, shape = shape, ambientColor = color, spotColor = color)
}

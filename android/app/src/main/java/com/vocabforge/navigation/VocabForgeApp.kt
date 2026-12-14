package com.vocabforge.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vocabforge.ui.theme.Layout
import com.vocabforge.ui.theme.Motion
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private val BarHeight = 66.dp
private val NavPurple = Color(0xFF6D35E8)
private val NavPurpleOnDark = Color(0xFF9F75FF)

/** Space the floating bar covers. Scrolling screens add it below their last item. */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

@Composable
fun VocabForgeApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = TopLevelDestination.entries
        .firstOrNull { it.route == currentRoute }
        ?: TopLevelDestination.Home
    val showBottomBar = TopLevelDestination.entries.any { it.route == currentRoute }

    // Content that is blurred behind both bars.
    val hazeState = rememberHazeState()

    // How far the current screen has scrolled down, used to reveal the top bar.
    val scrolled = remember(currentRoute) { mutableFloatStateOf(0f) }
    val scrollTracker = remember(scrolled) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                scrolled.floatValue = if (available.y > 0f) {
                    0f // Reached the top.
                } else {
                    (scrolled.floatValue - consumed.y).coerceAtLeast(0f)
                }
                return Offset.Zero
            }
        }
    }
    val revealDistance = with(LocalDensity.current) { 48.dp.toPx() }
    val scrolledPastHeader by remember(scrolled, revealDistance) {
        derivedStateOf { scrolled.floatValue > revealDistance }
    }

    // TODO: open your "add word" screen here, for example:
    // navController.navigateSingle("your_add_word_route")
    val onAddWord: () -> Unit = {}

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = fadeIn(tween(Motion.standard)) +
                        slideInVertically(tween(Motion.standard)) { it },
                exit = fadeOut(tween(Motion.fast)) +
                        slideOutVertically(tween(Motion.fast)) { it },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            start = Layout.navGutter,
                            end = Layout.navGutter,
                            top = 8.dp,
                            bottom = 10.dp,
                        ),
                ) {
                    FloatingNavigationBar(
                        selected = currentDestination,
                        hazeState = hazeState,
                        onSelect = { navController.navigateToTopLevel(it) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomPadding = innerPadding.calculateBottomPadding()

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
                    .nestedScroll(scrollTracker),
            ) {
                CompositionLocalProvider(
                    LocalBottomBarPadding provides if (showBottomBar) bottomPadding else 0.dp,
                ) {
                    VocabForgeNavHost(
                        navController = navController,
                        // With the bar visible, screens extend behind it so it reads as glass.
                        modifier = Modifier.padding(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            top = innerPadding.calculateTopPadding(),
                            end = innerPadding.calculateEndPadding(layoutDirection),
                            bottom = if (showBottomBar) 0.dp else bottomPadding,
                        ),
                    )
                }
            }

            AnimatedVisibility(
                visible = showBottomBar && scrolledPastHeader,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(Motion.standard)) +
                        slideInVertically(tween(Motion.standard)) { -it },
                exit = fadeOut(tween(Motion.fast)) +
                        slideOutVertically(tween(Motion.fast)) { -it },
            ) {
                ScrollTopBar(hazeState = hazeState, onAddWord = onAddWord)
            }
        }
    }
}

@Composable
private fun ScrollTopBar(
    hazeState: HazeState,
    onAddWord: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .hazeEffect(state = hazeState, style = frostStyle())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Placeholder logo: swap this Box for your own logo image.
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(NavPurpleOnDark, NavPurple))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "V",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "VocabForge",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onAddWord,
            colors = ButtonDefaults.buttonColors(
                containerColor = NavPurple,
                contentColor = Color.White,
            ),
            contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Add word")
        }
    }
}

/** Frosted glass: a strong blur with a light wash of the background color. */
@Composable
private fun frostStyle(): HazeStyle {
    val background = MaterialTheme.colorScheme.background
    return HazeStyle(
        backgroundColor = background,
        tints = listOf(HazeTint(background.copy(alpha = 0.55f))),
        blurRadius = 24.dp,
        noiseFactor = 0.08f,
    )
}

@Composable
private fun FloatingNavigationBar(
    selected: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
    hazeState: HazeState,
) {
    val frost = frostStyle()
    val haptics = LocalHapticFeedback.current
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = if (darkTheme) NavPurpleOnDark else NavPurple
    // The last destination gets its own round button; the rest share the pill.
    val sideDestination = TopLevelDestination.entries.last()
    val pillDestinations = TopLevelDestination.entries.dropLast(1)

    val select: (TopLevelDestination) -> Unit = { destination ->
        if (destination != selected) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onSelect(destination)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(BarHeight)
                .glass(darkTheme, hazeState, frost)
                .padding(4.dp),
        ) {
            val itemWidth = maxWidth / pillDestinations.size
            val selectedIndex = pillDestinations.indexOf(selected)
            val indicatorX by animateDpAsState(
                targetValue = itemWidth *
                        (if (selectedIndex >= 0) selectedIndex else pillDestinations.lastIndex),
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "navIndicatorX",
            )
            val indicatorAlpha by animateFloatAsState(
                targetValue = if (selectedIndex >= 0) 1f else 0f,
                animationSpec = tween(Motion.standard),
                label = "navIndicatorAlpha",
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(indicatorX.roundToPx(), 0) }
                    .width(itemWidth)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = indicatorAlpha }
                    .clip(CircleShape)
                    .background(selectionColor(darkTheme)),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                pillDestinations.forEach { destination ->
                    FloatingNavItem(
                        destination = destination,
                        selected = destination == selected,
                        accent = accent,
                        onClick = { select(destination) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }

        FloatingNavItem(
            destination = sideDestination,
            selected = sideDestination == selected,
            accent = accent,
            onClick = { select(sideDestination) },
            modifier = Modifier
                .size(BarHeight)
                .glass(darkTheme, hazeState, frost),
        )
    }
}

private fun selectionColor(darkTheme: Boolean): Color =
    if (darkTheme) Color.White.copy(alpha = 0.10f) else NavPurple.copy(alpha = 0.12f)

/** Translucent fill with a thin rim that is brightest along the top edge. */
private fun Modifier.glass(
    darkTheme: Boolean,
    hazeState: HazeState,
    frost: HazeStyle,
): Modifier {
    val rim = if (darkTheme) Color.White else NavPurple
    return clip(CircleShape)
        .hazeEffect(state = hazeState, style = frost)
        .border(
            width = 1.5.dp,
            brush = Brush.verticalGradient(
                listOf(rim.copy(alpha = 0.34f), rim.copy(alpha = 0.14f)),
            ),
            shape = CircleShape,
        )
}

@Composable
private fun FloatingNavItem(
    destination: TopLevelDestination,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "navPressScale",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(Motion.standard),
        label = "navContentColor",
    )

    Column(
        modifier = modifier
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = destination.icon,
            // The visible label already names the tab for screen readers.
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

fun NavHostController.navigateSingle(route: String) {
    navigate(route) {
        launchSingleTop = true
    }
}
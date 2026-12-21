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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawBehind
import com.vocabforge.ui.components.AppHeader
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vocabforge.ui.theme.Layout
import com.vocabforge.ui.theme.Motion
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay

private val BarHeight = 56.dp
private val HeaderGap = 4.dp

/** Height the floating bar claims on screen, including its outer margins. */
private val BarTotalHeight = BarHeight + 10.dp
private val NavPurple = Color(0xFF7650E8)
private val NavPurpleOnDark = Color(0xFFAD91FF)

/** Space the floating bar covers. Scrolling screens add it below their last item. */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

/** Space the floating header covers. Screens add it above their first item. */
val LocalTopBarPadding = compositionLocalOf { 0.dp }

@Composable
fun VocabForgeApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = remember(currentRoute) {
        TopLevelDestination.entries.firstOrNull { it.route == currentRoute }
            ?: TopLevelDestination.Home
    }
    val showBottomBar = remember(currentRoute) {
        TopLevelDestination.entries.any { it.route == currentRoute }
    }

    // Content that is blurred behind both bars.
    val hazeState = remember { HazeState() }

    val onAddWord: () -> Unit = remember(navController) {
        { navController.navigateSingle(AppRoutes.ADD_WORD) }
    }

    // Height of the floating header, measured so screens can start below it.
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }

    // Both bars float above the content instead of living in the Scaffold slots.
    // Scaffold slots are re-measured every frame while a bar slides, which would
    // re-pad (and therefore re-lay-out) the whole nav host mid-transition.
    val navigationBarInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val bottomBarSpace = if (showBottomBar) navigationBarInset + BarTotalHeight else 0.dp

    // The frost is the most expensive thing the shell draws: while content scrolls,
    // Haze records the whole screen into a graphics layer and blurs it for each bar,
    // every frame. That is what made long lists feel sluggish. While a list is
    // actually moving, the bars use Haze's cheap scrim instead, and the blur comes
    // back as soon as the scroll settles.
    val scrollTracker = remember { ScrollActivityTracker() }
    val scrollingState = remember { mutableStateOf(false) }
    LaunchedEffect(scrollingState.value) {
        if (!scrollingState.value) return@LaunchedEffect
        while (true) {
            delay(ScrollIdleCheckMillis)
            if (scrollTracker.idleMillis() > ScrollIdleMillis) {
                scrollingState.value = false
                return@LaunchedEffect
            }
        }
    }
    val scrollConnection = remember(scrollTracker, scrollingState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                scrollTracker.mark()
                if (!scrollingState.value) scrollingState.value = true
                return Offset.Zero
            }
        }
    }
    val frosted = !scrollingState.value

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomSystemInset = innerPadding.calculateBottomPadding()
        val topSystemInset = innerPadding.calculateTopPadding()

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollConnection)
                    .hazeSource(hazeState),
            ) {
                CompositionLocalProvider(
                    LocalBottomBarPadding provides bottomBarSpace,
                    LocalTopBarPadding provides if (showBottomBar) {
                        (headerHeight - topSystemInset).coerceAtLeast(0.dp) + HeaderGap
                    } else {
                        0.dp
                    },
                ) {
                    VocabForgeNavHost(
                        navController = navController,
                        // With the bar visible, screens extend behind it so it reads as glass.
                        modifier = Modifier.padding(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            top = topSystemInset,
                            end = innerPadding.calculateEndPadding(layoutDirection),
                            bottom = if (showBottomBar) 0.dp else bottomSystemInset,
                        ),
                    )
                }
            }

            // The top bar spans the full width and blurs whatever scrolls beneath it.
            AnimatedVisibility(
                visible = showBottomBar,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(Motion.standard)) +
                        slideInVertically(tween(Motion.standard)) { -it },
                exit = fadeOut(tween(Motion.fast)) +
                        slideOutVertically(tween(Motion.fast)) { -it },
            ) {
                AppTopBar(
                    hazeState = hazeState,
                    frosted = frosted,
                    onAddWord = onAddWord,
                    onMeasured = { headerHeightPx = it },
                )
            }

            AnimatedVisibility(
                visible = showBottomBar,
                modifier = Modifier.align(Alignment.BottomCenter),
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
                            top = 4.dp,
                            bottom = 6.dp,
                        ),
                ) {
                    FloatingNavigationBar(
                        selected = currentDestination,
                        hazeState = hazeState,
                        frosted = frosted,
                        onSelect = { navController.navigateToTopLevel(it) },
                    )
                }
            }
        }
    }
}

/** Full-width top app bar. It blurs the page that scrolls beneath it. */
@Composable
private fun AppTopBar(
    hazeState: HazeState,
    frosted: Boolean,
    onAddWord: () -> Unit,
    onMeasured: (Int) -> Unit,
) {
    val frost = rememberFrostStyle()
    val line = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { onMeasured(it.height) }
            .frostedGlass(hazeState = hazeState, style = frost, frosted = frosted)
            .drawBehind {
                drawLine(
                    color = line,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .statusBarsPadding()
            .padding(horizontal = Layout.navGutter, vertical = 8.dp),
    ) {
        AppHeader(onAddWord = onAddWord)
    }
}

/**
 * Frosted glass: a soft blur with a light wash of the background color.
 *
 * The style is remembered per theme because HazeStyle is an immutable description
 * that the blur render pass reads every frame; rebuilding it on each recomposition
 * (and the extra noise shader, which costs a per-pixel pass) is wasted work.
 */
@Composable
private fun rememberFrostStyle(): HazeStyle {
    val background = MaterialTheme.colorScheme.background
    return remember(background) {
        HazeStyle(
            backgroundColor = background,
            tints = listOf(HazeTint(background.copy(alpha = 0.62f))),
            blurRadius = 20.dp,
            noiseFactor = 0f,
            // Drawn while the blur is suspended for scrolling. Setting it keeps the
            // bar a light veil instead of the more opaque tint Haze boosts to by
            // default, so starting a scroll does not visibly darken the bars.
            fallbackTint = HazeTint(background.copy(alpha = 0.66f)),
        )
    }
}

@Composable
private fun FloatingNavigationBar(
    selected: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
    hazeState: HazeState,
    frosted: Boolean,
) {
    val frost = rememberFrostStyle()
    val haptics = LocalHapticFeedback.current
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = if (darkTheme) NavPurpleOnDark else NavPurple
    val destinations = TopLevelDestination.entries

    val select: (TopLevelDestination) -> Unit = { destination ->
        if (destination != selected) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onSelect(destination)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(BarHeight)
            .glass(darkTheme, hazeState, frost, frosted)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        val itemWidth = maxWidth / destinations.size
        val selectedIndex = destinations.indexOf(selected).coerceAtLeast(0)
        val indicatorX by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "navIndicatorX",
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(indicatorX.roundToPx(), 0) }
                .width(itemWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(selectionColor(darkTheme)),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            destinations.forEach { destination ->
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
}

private fun selectionColor(darkTheme: Boolean): Color =
    if (darkTheme) Color.White.copy(alpha = 0.10f) else NavPurple.copy(alpha = 0.12f)

/** Translucent fill with a thin rim that is brightest along the top edge. */
private fun Modifier.glass(
    darkTheme: Boolean,
    hazeState: HazeState,
    frost: HazeStyle,
    frosted: Boolean,
): Modifier {
    val rim = if (darkTheme) Color.White else NavPurple
    return clip(CircleShape)
        .frostedGlass(hazeState = hazeState, style = frost, frosted = frosted)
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
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = destination.icon,
            // The visible label already names the tab for screen readers.
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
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

/**
 * Frosted glass for the bars.
 *
 * [blurEnabled] is switched off while the user scrolls: Haze then draws its scrim
 * path, which skips the blur render pass entirely. The tint and the rim stay, so
 * the bar keeps reading as glass, and full frost returns when the scroll settles.
 * [HazeInputScale.Fixed] also renders the idle blur at 75 % of the bar size, which
 * cuts roughly 44 % of its pixel work with no visible difference behind a tint.
 */
@OptIn(ExperimentalHazeApi::class)
private fun Modifier.frostedGlass(
    hazeState: HazeState,
    style: HazeStyle,
    frosted: Boolean,
): Modifier = hazeEffect(state = hazeState, style = style) {
    blurEnabled = frosted
    inputScale = HazeInputScale.Fixed(0.75f)
}

/** Records scroll events without touching Compose state, so tracking costs nothing. */
private class ScrollActivityTracker {
    @Volatile
    private var lastEventNanos = 0L

    fun mark() {
        lastEventNanos = System.nanoTime()
    }

    fun idleMillis(): Long = (System.nanoTime() - lastEventNanos) / 1_000_000
}

/** A scroll counts as finished after this much silence. */
private const val ScrollIdleMillis = 140L

/** How often the idle check runs while a scroll is in progress. */
private const val ScrollIdleCheckMillis = 80L

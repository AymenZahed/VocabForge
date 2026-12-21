package com.vocabforge.feature.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.domain.model.ProgressOverview
import com.vocabforge.domain.model.WordSummary
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.IconBadge
import com.vocabforge.ui.components.MediaImage
import com.vocabforge.ui.components.PremiumCard
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.components.accentBrush
import com.vocabforge.ui.components.glassRim
import com.vocabforge.ui.components.violetGlow
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.SectionLabelStyle
import com.vocabforge.ui.theme.Space

private val HeroShape = RoundedCornerShape(32.dp)

@Composable
fun HomeScreen(
    onStartReview: () -> Unit,
    onAddWord: () -> Unit,
    onWordClick: (Long) -> Unit,
    onSeeAllWords: () -> Unit,
    onPractice: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val due by viewModel.dueSummary.collectAsStateWithLifecycle()
    val recent by viewModel.recentWords.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val overview by viewModel.overview.collectAsStateWithLifecycle()

    val goal = settings.dailyGoal.coerceAtLeast(1)
    val goalProgress = (due.reviewedToday.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    val hasWords = overview.totalWords > 0
    val hasDue = due.due > 0

    val primaryAction = when {
        hasDue -> onStartReview
        hasWords -> onPractice
        else -> onAddWord
    }
    val primaryLabel = when {
        hasDue -> "Start reviewing"
        hasWords -> "Start practice"
        else -> "Add your first word"
    }
    val primaryIcon = if (hasWords) {
        Icons.AutoMirrored.Filled.ArrowForward
    } else {
        Icons.Outlined.Add
    }
    val eyebrow = when {
        hasDue -> "UP NEXT"
        hasWords -> "ALL CAUGHT UP"
        else -> "START HERE"
    }
    val title = when {
        hasDue -> "Continue learning."
        hasWords -> "Practice what you know."
        else -> "Build your first word."
    }
    val body = when {
        hasDue -> {
            val ready = if (due.due == 1) "1 word is ready" else "${due.due} words are ready"
            val newWords = if (due.newCount > 0) {
                " ${due.newCount} new ${if (due.newCount == 1) "word is" else "words are"} included."
            } else {
                ""
            }
            "$ready for review.$newWords"
        }
        hasWords -> "Nothing is due right now. A short practice session keeps recall sharp."
        else -> "Add a word and VocabForge will build a review plan around it."
    }

    // The scaffold already leaves room for the floating navigation bar.
    StitchScaffold(
        modifier = modifier,
        topPadding = Space.xs,
        verticalArrangement = Arrangement.spacedBy(Space.xl),
    ) {
        LearningHero(
            eyebrow = eyebrow,
            title = title,
            body = body,
            actionLabel = primaryLabel,
            actionIcon = primaryIcon,
            onAction = primaryAction,
            showGoal = hasWords,
            goalProgress = goalProgress,
            reviewedToday = due.reviewedToday,
            goal = goal,
        )

        ProgressStrip(overview = overview)

        RecentlyAdded(
            words = recent,
            onWordClick = onWordClick,
            onSeeAllWords = onSeeAllWords,
            onAddWord = onAddWord,
        )

        LearningResourcesSection()
    }
}

@Composable
private fun LearningHero(
    eyebrow: String,
    title: String,
    body: String,
    actionLabel: String,
    actionIcon: ImageVector,
    onAction: () -> Unit,
    showGoal: Boolean,
    goalProgress: Float,
    reviewedToday: Int,
    goal: Int,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .violetGlow(HeroShape, elevation = 22.dp, alpha = 0.40f)
            .clip(HeroShape)
            .background(BrandDeep)
            .border(1.dp, Color.White.copy(alpha = 0.18f), HeroShape),
    ) {
        AnimatedHeroBackground()

        Column(
            modifier = Modifier.padding(Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = Space.md, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color.White, CircleShape),
                )
                Text(
                    text = eyebrow,
                    style = SectionLabelStyle,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.86f),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Space.xs)
                    .height(54.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onAction),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandDeep,
                )
                Spacer(Modifier.width(Space.sm))
                Icon(
                    imageVector = actionIcon,
                    contentDescription = null,
                    tint = BrandDeep,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (showGoal) {
                val animatedGoalProgress by animateFloatAsState(
                    targetValue = goalProgress,
                    animationSpec = tween(700),
                    label = "heroGoalProgress",
                )
                Column(
                    modifier = Modifier.padding(top = Space.xs),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Today's goal",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.80f),
                        )
                        Text(
                            text = "$reviewedToday / $goal reviews",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedGoalProgress)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(BrandBright, Color.White),
                                    ),
                                ),
                        )
                    }
                }
            }
        }
    }
}

private val HeroPalette = listOf(
    BrandDeep,
    Color(0xFF4A2FA8),
    Color(0xFF7650E8),
    Color(0xFF9A7BFF),
    BrandDeep,
)

/**
 * Animated violet wash behind the learning hero.
 *
 * The visual is the original design: a travelling three-stop gradient plus two
 * soft radial glows (200.dp at the top end, 170.dp at the bottom start) that drift
 * with the phase. Only the drawing strategy changed: the phase is read inside
 * drawBehind, so a frame invalidates the draw pass instead of recomposing the
 * whole hero every frame.
 */
@Composable
private fun AnimatedHeroBackground() {
    val transition = rememberInfiniteTransition(label = "heroBackground")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "heroColorPhase",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val progress = phase.value
                val palette = HeroPalette
                val scaled = progress * (palette.size - 1)
                val index = scaled.toInt().coerceAtMost(palette.size - 2)
                val fraction = scaled - index
                val startColor = lerp(palette[index], palette[index + 1], fraction)
                val endColor = lerp(
                    palette[index + 1],
                    palette[(index + 2).coerceAtMost(palette.lastIndex)],
                    fraction,
                )

                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(startColor, endColor, startColor),
                        start = Offset(
                            -size.width * 0.5f + size.width * 1.4f * progress,
                            -size.height * 0.2f,
                        ),
                        end = Offset(
                            size.width * 0.5f + size.width * 1.4f * progress,
                            size.height * 1.1f,
                        ),
                    ),
                )

                // Top-end glow: a 200.dp circle aligned to the top end and offset by
                // (42 + travel * 22, -92 + travel * 12) dp.
                val topRadius = 100.dp.toPx()
                val topCenter = Offset(
                    x = size.width + (42.dp + 22.dp * progress).toPx() - topRadius,
                    y = (-92.dp + 12.dp * progress).toPx() + topRadius,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(endColor.copy(alpha = 0.5f), Color.Transparent),
                        center = topCenter,
                        radius = topRadius,
                    ),
                    radius = topRadius,
                    center = topCenter,
                )

                // Bottom-start glow: a 170.dp circle aligned to the bottom start and
                // offset by (-72 + travel * 18, 76 - travel * 14) dp.
                val bottomRadius = 85.dp.toPx()
                val bottomCenter = Offset(
                    x = (-72.dp + 18.dp * progress).toPx() + bottomRadius,
                    y = size.height - (170.dp - 76.dp).toPx() + bottomRadius -
                        (14.dp * progress).toPx(),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(startColor.copy(alpha = 0.38f), Color.Transparent),
                        center = bottomCenter,
                        radius = bottomRadius,
                    ),
                    radius = bottomRadius,
                    center = bottomCenter,
                )
            },
    )
}

@Composable
private fun ProgressStrip(overview: ProgressOverview) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        MetricTile(
            icon = Icons.Outlined.School,
            value = overview.totalWords.toString(),
            label = "Words",
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            icon = Icons.Outlined.LocalFireDepartment,
            value = overview.streakDays.toString(),
            label = "Day streak",
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            icon = Icons.AutoMirrored.Outlined.TrendingUp,
            value = if (overview.totalReviews == 0) "—" else "${overview.accuracyPercent}%",
            label = "Accuracy",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    PremiumCard(modifier = modifier, shape = Radii.lg) {
        Column(
            modifier = Modifier.padding(Space.md),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            IconBadge(
                icon = icon,
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                tint = MaterialTheme.colorScheme.primary,
                size = 34.dp,
                shape = CircleShape,
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RecentlyAdded(
    words: List<WordSummary>,
    onWordClick: (Long) -> Unit,
    onSeeAllWords: () -> Unit,
    onAddWord: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        SectionHeader(
            title = stringResource(R.string.home_recent_words),
            actionText = "Library",
            onAction = onSeeAllWords,
        )
        if (words.isEmpty()) {
            EmptyHomeState(
                title = "Your library is waiting",
                body = "Add your first word and VocabForge will build the review plan around it.",
                onClick = onAddWord,
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                itemsIndexed(
                    items = words,
                    key = { _, word -> "${word.vocabularyId}-${word.meaningId}" },
                ) { _, word ->
                    RecentWordTile(
                        word = word,
                        onClick = { onWordClick(word.vocabularyId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentWordTile(
    word: WordSummary,
    onClick: () -> Unit,
) {
    PremiumCard(
        modifier = Modifier.width(132.dp),
        shape = Radii.lg,
        onClick = onClick,
    ) {
        if (word.imagePath.isNotBlank() || word.imageRemoteUrl.isNotBlank()) {
            MediaImage(
                localPath = word.imagePath,
                remoteUrl = word.imageRemoteUrl,
                fallbackText = word.word,
                height = 88.dp,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .background(Brush.linearGradient(listOf(BrandDeep, BrandBright))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = word.word.take(1).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = word.word,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (word.phonetic.isNotBlank()) {
                Text(
                    text = word.phonetic,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EmptyHomeState(
    title: String,
    body: String,
    onClick: () -> Unit,
) {
    PremiumCard(shape = Radii.lg, onClick = onClick) {
        Row(
            modifier = Modifier.padding(Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            IconBadge(
                icon = Icons.Outlined.Add,
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                tint = MaterialTheme.colorScheme.primary,
                size = 44.dp,
                shape = CircleShape,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private data class LearningResource(
    val title: String,
    val description: String,
    val category: String,
    val url: String,
    val icon: ImageVector,
)

private val learningResources = listOf(
    LearningResource(
        title = "BBC Learning English",
        description = "Short videos, audio lessons and step-by-step courses for everyday English.",
        category = "Videos · Listening · Courses",
        url = "https://www.bbc.co.uk/learningenglish",
        icon = Icons.Outlined.OndemandVideo,
    ),
    LearningResource(
        title = "Cambridge Dictionary",
        description = "Definitions, pronunciation and example sentences for words you meet.",
        category = "Vocabulary · Pronunciation",
        url = "https://dictionary.cambridge.org/",
        icon = Icons.AutoMirrored.Outlined.MenuBook,
    ),
    LearningResource(
        title = "British Council LearnEnglish",
        description = "Grammar explanations, exercises and skills practice for all levels.",
        category = "Grammar · Reading · Writing",
        url = "https://learnenglish.britishcouncil.org/",
        icon = Icons.Outlined.School,
    ),
    LearningResource(
        title = "VOA Learning English",
        description = "News-based lessons at a slower speed for listening and reading practice.",
        category = "Listening · Reading",
        url = "https://learningenglish.voanews.com/",
        icon = Icons.Outlined.Headphones,
    ),
    LearningResource(
        title = "TED-Ed",
        description = "Short animated lessons to spark curiosity and speaking ideas.",
        category = "Videos · Speaking ideas",
        url = "https://ed.ted.com/",
        icon = Icons.Outlined.RecordVoiceOver,
    ),
)

@Composable
private fun LearningResourcesSection() {
    val context = LocalContext.current
    fun openResource(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        SectionHeader(
            title = "Learning Resources",
            subtitle = "Small daily habits for stronger English",
        )

        learningResources.firstOrNull()?.let { featured ->
            val featuredShape = Radii.xl
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(featuredShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.26f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            ),
                        ),
                    )
                    .border(1.dp, glassRim(1.4f), featuredShape)
                    .clickable { openResource(featured.url) }
                    .padding(Space.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .violetGlow(CircleShape, elevation = 10.dp, alpha = 0.30f)
                        .clip(CircleShape)
                        .background(accentBrush()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = featured.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = featured.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = featured.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = featured.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        PremiumCard(shape = Radii.lg) {
            learningResources.drop(1).forEachIndexed { index, resource ->
                if (index > 0) {
                    Hairline(modifier = Modifier.padding(start = 74.dp))
                }
                LearningResourceRow(
                    resource = resource,
                    onClick = { openResource(resource.url) },
                )
            }
        }
    }
}

@Composable
private fun LearningResourceRow(
    resource: LearningResource,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.lg, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        IconBadge(
            icon = resource.icon,
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            tint = MaterialTheme.colorScheme.primary,
            size = 44.dp,
            shape = CircleShape,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = resource.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = resource.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = resource.category,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(12.dp),
        )
    }
}

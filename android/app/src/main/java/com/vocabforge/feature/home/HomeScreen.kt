package com.vocabforge.feature.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.domain.model.ProgressSummary
import com.vocabforge.domain.model.WordSummary
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.MediaImage
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.SectionLabelStyle
import com.vocabforge.ui.theme.Space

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
    val summary by viewModel.summary.collectAsStateWithLifecycle()

    val goal = settings.dailyGoal.coerceAtLeast(1)
    val goalProgress = (due.reviewedToday.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    val hasWords = summary.totalWords > 0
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

    Box(modifier = modifier.fillMaxSize()) {
        StitchScaffold(
            topPadding = Space.md,
            bottomPadding = 118.dp,
            verticalArrangement = Arrangement.spacedBy(Space.xl),
        ) {
            HomeHeader()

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

            ProgressStrip(summary = summary)

            RecentlyAdded(
                words = recent,
                onWordClick = onWordClick,
                onSeeAllWords = onSeeAllWords,
                onAddWord = onAddWord,
            )

            LearningResourcesSection()
        }

        AddWordFab(
            onClick = onAddWord,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = Space.screen, bottom = Space.lg),
        )
    }
}

@Composable
private fun HomeHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = Radii.sm,
            color = MaterialTheme.colorScheme.primary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "VocabForge",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "VOCABULARY STUDIO",
                style = SectionLabelStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
            .clip(Radii.xl)
            .background(BrandDeep),
    ) {
        AnimatedHeroBackground()

        Column(
            modifier = Modifier.padding(Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(BrandBright, CircleShape),
                )
                Text(
                    text = eyebrow,
                    style = SectionLabelStyle,
                    color = Color.White.copy(alpha = 0.62f),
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
                color = Color.White.copy(alpha = 0.72f),
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Space.xs)
                    .clip(Radii.md)
                    .clickable(onClick = onAction),
                shape = Radii.md,
                color = Color.White,
                contentColor = BrandDeep,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = Space.lg, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.width(Space.sm))
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            if (showGoal) {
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
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f),
                        )
                        Text(
                            text = "$reviewedToday / $goal reviews",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(goalProgress)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedHeroBackground() {
    val transition = rememberInfiniteTransition(label = "heroBackground")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "heroColorPhase",
    )

    val palette = listOf(
        BrandDeep,
        Color(0xFF263F8F),
        Color(0xFF4C2E9A),
        Color(0xFF136A67),
        BrandDeep,
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val scaled = phase * (palette.size - 1)
        val index = scaled.toInt().coerceAtMost(palette.size - 2)
        val fraction = scaled - index
        val startColor = lerp(palette[index], palette[index + 1], fraction)
        val endColor = lerp(
            palette[index + 1],
            palette[(index + 2).coerceAtMost(palette.lastIndex)],
            fraction,
        )
        val travel = phase
        val brush = Brush.linearGradient(
            colors = listOf(startColor, endColor, startColor),
            start = Offset(-widthPx * 0.5f + widthPx * 1.4f * travel, -heightPx * 0.2f),
            end = Offset(widthPx * 0.5f + widthPx * 1.4f * travel, heightPx * 1.1f),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (42 + travel * 22).dp, y = (-92 + travel * 12).dp)
                .size(200.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(endColor.copy(alpha = 0.5f), Color.Transparent),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-72 + travel * 18).dp, y = (76 - travel * 14).dp)
                .size(170.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(startColor.copy(alpha = 0.38f), Color.Transparent),
                    ),
                ),
        )
    }
}

@Composable
private fun ProgressStrip(summary: ProgressSummary) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(vertical = Space.md, horizontal = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactMetric(
                icon = Icons.Outlined.School,
                value = summary.totalWords.toString(),
                label = "words",
                modifier = Modifier.weight(1f),
            )
            MetricDivider()
            CompactMetric(
                icon = Icons.Outlined.LocalFireDepartment,
                value = summary.streakDays.toString(),
                label = "day streak",
                modifier = Modifier.weight(1f),
            )
            MetricDivider()
            CompactMetric(
                icon = Icons.AutoMirrored.Outlined.TrendingUp,
                value = if (summary.totalReviews == 0) "—" else "${summary.accuracyPercent}%",
                label = "accuracy",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CompactMetric(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    )
}

@Composable
private fun RecentlyAdded(
    words: List<WordSummary>,
    onWordClick: (Long) -> Unit,
    onSeeAllWords: () -> Unit,
    onAddWord: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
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
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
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
    Surface(
        modifier = Modifier
            .width(112.dp)
            .clickable(onClick = onClick),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Column {
            if (word.imagePath.isNotBlank() || word.imageRemoteUrl.isNotBlank()) {
                MediaImage(
                    localPath = word.imagePath,
                    remoteUrl = word.imageRemoteUrl,
                    fallbackText = word.word,
                    height = 74.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .background(
                            Brush.linearGradient(listOf(BrandDeep, BrandBright)),
                        ),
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
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = word.word,
                    style = MaterialTheme.typography.titleMedium,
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
}

@Composable
private fun EmptyHomeState(
    title: String,
    body: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Icon(
                Icons.Outlined.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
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
                modifier = Modifier.size(18.dp),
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
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Radii.xl)
                    .clickable { openResource(featured.url) },
                shape = Radii.xl,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.tertiaryContainer,
                                ),
                            ),
                        )
                        .padding(Space.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = featured.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = featured.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = featured.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                        )
                        Text(
                            text = featured.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.62f),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = Radii.lg,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
            ),
        ) {
            Column {
                learningResources.drop(1).forEachIndexed { index, resource ->
                    if (index > 0) {
                        Hairline(modifier = Modifier.padding(start = 68.dp))
                    }
                    LearningResourceRow(
                        resource = resource,
                        onClick = { openResource(resource.url) },
                    )
                }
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
            .padding(horizontal = Space.md, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, Radii.sm),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = resource.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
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
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(11.dp),
        )
    }
}

@Composable
private fun AddWordFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .size(58.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.34f),
        contentColor = BrandBright,
        border = BorderStroke(1.dp, BrandBright.copy(alpha = 0.62f)),
        shadowElevation = 12.dp,
        tonalElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                BrandBright.copy(alpha = 0.2f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Add Word",
                tint = BrandBright,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

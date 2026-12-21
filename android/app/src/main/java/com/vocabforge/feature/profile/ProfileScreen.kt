@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vocabforge.feature.profile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.data.backup.ImportResult
import com.vocabforge.domain.model.DictionarySource
import com.vocabforge.domain.model.PreferredAccent
import com.vocabforge.domain.model.ThemeMode
import com.vocabforge.feature.settings.SettingsViewModel
import com.vocabforge.ui.components.Hairline
import com.vocabforge.ui.components.ModernTextField
import com.vocabforge.ui.components.PageHeader
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.SectionLabel
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.theme.Radii
import com.vocabforge.ui.theme.Space
import com.vocabforge.ui.theme.Warning
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var backendUrl by remember(settings.backendUrl) { mutableStateOf(settings.backendUrl) }
    var aiBaseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var aiModel by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    var aiApiKey by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.setReminders(true)
    }

    val createJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = viewModel.exportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                }
            }
        }
    }

    val createZip = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = viewModel.exportZip()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
            }
        }
    }

    val createApkg = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.exportAnki()
                    .onSuccess { bytes ->
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        }
                        viewModel.importMessage("Anki deck exported.")
                    }
                    .onFailure { viewModel.importMessage("Anki export failed: ${it.message}") }
            }
        }
    }

    val createCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = viewModel.exportCsv()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                }
            }
        }
    }

    val openFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: return@launch
                val result = if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                    when (val imported = viewModel.importZip(bytes)) {
                        is ImportResult.Success ->
                            "Imported ${imported.words} words and ${imported.reviews} review records with media."
                        is ImportResult.Failure -> imported.reason
                    }
                } else {
                    val text = bytes.decodeToString()
                    if (text.trimStart().startsWith("{")) {
                        when (val imported = viewModel.importJson(text)) {
                            is ImportResult.Success ->
                                "Imported ${imported.words} words and ${imported.reviews} review records."
                            is ImportResult.Failure -> imported.reason
                        }
                    } else {
                        val count = viewModel.importCsv(text)
                        "Imported $count words from CSV."
                    }
                }
                viewModel.clearMessage()
                viewModel.rescheduleReminders(settings)
                viewModel.importMessage(result)
            }
        }
    }

    StitchScaffold(modifier = modifier, topPadding = Space.xs, bottomPadding = Space.xxl) {
        ProfileHeader()

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = Radii.lg,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(Space.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(Radii.sm)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        tint = Warning,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Daily goal", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${settings.dailyGoal} reviews · ${settings.sessionSize} per session",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SectionLabel("ACTIVE")
            }
        }

        SectionHeader(title = "Appearance")
        SettingsPanel {
            SettingsChoiceRow(
                icon = Icons.Outlined.Palette,
                title = "Theme",
                subtitle = "Follow the system or choose a fixed appearance.",
            ) {
                ThemeMode.entries.forEach { mode ->
                    StitchChip(
                        text = mode.displayName(),
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setTheme(mode) },
                    )
                }
            }
        }

        SectionHeader(title = "Study plan")
        SettingsPanel {
            SettingsChoiceRow(
                icon = Icons.Outlined.TrackChanges,
                title = "Daily goal",
                subtitle = "Reviews you aim to complete each day.",
                value = "${settings.dailyGoal}",
            ) {
                listOf(5, 10, 20, 30, 50).forEach { value ->
                    StitchChip(
                        text = value.toString(),
                        selected = settings.dailyGoal == value,
                        onClick = { viewModel.setDailyGoal(value) },
                    )
                }
            }
            Hairline()
            SettingsChoiceRow(
                icon = Icons.Outlined.Schedule,
                title = "Session size",
                subtitle = "Cards in a focused review session.",
                value = "${settings.sessionSize}",
            ) {
                listOf(10, 20, 30, 50).forEach { value ->
                    StitchChip(
                        text = value.toString(),
                        selected = settings.sessionSize == value,
                        onClick = { viewModel.setSessionSize(value) },
                    )
                }
            }
            Hairline()
            TwoValueRow(
                title = "Daily limits",
                leftLabel = "New cards",
                leftValue = settings.dailyNewLimit.toString(),
                rightLabel = "Reviews",
                rightValue = settings.dailyReviewLimit.toString(),
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.lg)
                    .padding(bottom = Space.md),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                listOf(0, 5, 10, 20, 30).forEach { value ->
                    StitchChip(
                        text = "New $value",
                        selected = settings.dailyNewLimit == value,
                        onClick = { viewModel.setDailyNewLimit(value) },
                    )
                }
                listOf(20, 50, 100, 200).forEach { value ->
                    StitchChip(
                        text = "Review $value",
                        selected = settings.dailyReviewLimit == value,
                        onClick = { viewModel.setDailyReviewLimit(value) },
                    )
                }
            }
        }

        SectionHeader(title = "Scheduling")
        SettingsPanel {
            SettingsChoiceRow(
                icon = Icons.Outlined.AutoAwesome,
                title = "Scheduler",
                subtitle = "Existing cards keep the algorithm recorded when they were created.",
                value = if (settings.schedulerType == "fsrs") "FSRS-6" else "SM-2",
            ) {
                StitchChip(
                    text = "FSRS-6",
                    selected = settings.schedulerType == "fsrs",
                    onClick = { viewModel.setSchedulerType("fsrs") },
                )
                StitchChip(
                    text = "SM-2",
                    selected = settings.schedulerType == "sm2",
                    onClick = { viewModel.setSchedulerType("sm2") },
                )
            }
            Hairline()
            SettingsChoiceRow(
                icon = Icons.Outlined.TrackChanges,
                title = "Desired retention",
                subtitle = "Higher retention means more frequent reviews.",
                value = "${(settings.desiredRetention * 100).toInt()}%",
            ) {
                listOf(0.80, 0.85, 0.90, 0.95).forEach { retention ->
                    StitchChip(
                        text = "${(retention * 100).toInt()}%",
                        selected = kotlin.math.abs(settings.desiredRetention - retention) < 0.001,
                        onClick = { viewModel.setDesiredRetention(retention) },
                    )
                }
            }
        }

        SectionHeader(title = "Reminders")
        SettingsPanel {
            SettingsToggleRow(
                icon = Icons.Outlined.Notifications,
                title = "Daily reminder",
                subtitle = "A notification when cards are due.",
                checked = settings.remindersEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.setReminders(enabled)
                    }
                },
            )
            if (settings.remindersEnabled) {
                Hairline()
                SettingsChoiceRow(
                    icon = Icons.Outlined.Schedule,
                    title = "Reminder time",
                    subtitle = "Local time for the daily nudge.",
                    value = "%02d:00".format(settings.reminderHour),
                ) {
                    listOf(7, 12, 18, 20, 21).forEach { hour ->
                        StitchChip(
                            text = "%02d:00".format(hour),
                            selected = settings.reminderHour == hour,
                            onClick = { viewModel.setReminderTime(hour, 0) },
                        )
                    }
                }
                Hairline()
            }
            SettingsToggleRow(
                icon = Icons.Outlined.Notifications,
                title = "Notify about due cards",
                subtitle = "Only remind when cards are due.",
                checked = settings.notifyDueCards,
                onCheckedChange = viewModel::setNotifyDueCards,
            )
            Hairline()
            SettingsToggleRow(
                icon = Icons.Outlined.LocalFireDepartment,
                title = "Streak encouragement",
                subtitle = "Include gentle encouragement in reminders.",
                checked = settings.notifyStreak,
                onCheckedChange = viewModel::setNotifyStreak,
            )
        }

        SectionHeader(title = "Audio and display")
        SettingsPanel {
            SettingsToggleRow(
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                title = "Auto-play audio",
                subtitle = "Play pronunciation automatically when available.",
                checked = settings.autoPlayAudio,
                onCheckedChange = viewModel::setAutoPlayAudio,
            )
            Hairline()
            SettingsToggleRow(
                icon = Icons.Outlined.DataObject,
                title = "Show translations",
                subtitle = "Display translations alongside definitions.",
                checked = settings.showTranslations,
                onCheckedChange = viewModel::setShowTranslations,
            )
            Hairline()
            SettingsToggleRow(
                icon = Icons.Outlined.Download,
                title = "Download media on save",
                subtitle = "Keep audio and images available offline.",
                checked = settings.autoDownloadMedia,
                onCheckedChange = viewModel::setAutoDownloadMedia,
            )
            Hairline()
            SettingsChoiceRow(
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                title = "Pronunciation accent",
                subtitle = "Preferred voice for model audio.",
                value = settings.preferredAccent.name,
            ) {
                PreferredAccent.entries.forEach { accent ->
                    StitchChip(
                        text = accent.name,
                        selected = settings.preferredAccent == accent,
                        onClick = { viewModel.setPreferredAccent(accent) },
                    )
                }
            }
        }

        SectionHeader(title = "Dictionary")
        SettingsPanel {
            SettingsChoiceRow(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "Default dictionary",
                subtitle = "Used by Dictionary and Lookup + AI in Add word.",
                value = settings.dictionarySource.displayName,
            ) {
                DictionarySource.entries.forEach { source ->
                    StitchChip(
                        text = source.displayName,
                        selected = settings.dictionarySource == source,
                        onClick = { viewModel.setDictionarySource(source) },
                    )
                }
            }
        }

        SectionHeader(title = "Advanced")
        SettingsPanel {
            SettingsNavigationRow(
                icon = Icons.Outlined.Cloud,
                title = "Backend and AI",
                subtitle = "Optional server, AI endpoint, model and key.",
                expanded = showAdvanced,
                onClick = { showAdvanced = !showAdvanced },
            )
            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Hairline()
                    Column(
                        modifier = Modifier.padding(horizontal = Space.lg),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        SectionLabel("OPTIONAL BACKEND")
                        PremiumField(
                            value = backendUrl,
                            onValueChange = { backendUrl = it },
                            label = "Server URL",
                            placeholder = "http://192.168.1.10:8000",
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            StitchChip(
                                text = "Save URL",
                                selected = false,
                                onClick = { viewModel.setBackendUrl(backendUrl) },
                            )
                            StitchChip(
                                text = "Clear",
                                selected = false,
                                onClick = { backendUrl = "" },
                            )
                        }
                        Text(
                            "Dictionary, audio and image lookup run on the device. AI can use the in-app settings below or an optional server.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Hairline()
                    Column(
                        modifier = Modifier.padding(horizontal = Space.lg),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        SectionLabel("AI ENRICHMENT")
                        PremiumField(
                            value = aiBaseUrl,
                            onValueChange = { aiBaseUrl = it },
                            label = "AI base URL",
                            placeholder = "https://api.openai.com/v1",
                        )
                        PremiumField(
                            value = aiModel,
                            onValueChange = { aiModel = it },
                            label = "Model",
                            placeholder = "gpt-4o-mini",
                        )
                        PremiumField(
                            value = aiApiKey,
                            onValueChange = { aiApiKey = it },
                            label = "API key",
                            password = true,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            StitchChip(
                                text = "Save AI settings",
                                selected = false,
                                onClick = {
                                    viewModel.setAiBaseUrl(aiBaseUrl)
                                    viewModel.setAiModel(aiModel)
                                    viewModel.setAiApiKey(aiApiKey)
                                },
                            )
                            StitchChip(
                                text = "Clear",
                                selected = false,
                                onClick = {
                                    aiBaseUrl = ""
                                    aiModel = ""
                                    aiApiKey = ""
                                    viewModel.setAiBaseUrl("")
                                    viewModel.setAiModel("")
                                    viewModel.setAiApiKey("")
                                },
                            )
                        }
                        Text(
                            "Used by Lookup + AI to fill examples, synonyms, antonyms, register, collocations, word forms and CEFR. The key stays in app preferences.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        SectionHeader(
            title = "Data",
            subtitle = if (settings.lastBackupAt > 0) {
                val formatted = Instant.ofEpochMilli(settings.lastBackupAt)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                "Last export $formatted"
            } else {
                "Backups never leave this device unless you share them."
            },
        )
        SettingsPanel {
            DataActionRow(
                icon = Icons.Outlined.Archive,
                title = "Full backup with media",
                subtitle = "Words, meanings, audio, images, collections and history.",
                onClick = { createZip.launch("vocabforge-backup.vocabforge.zip") },
            )
            Hairline()
            DataActionRow(
                icon = Icons.Outlined.FileDownload,
                title = "JSON backup",
                subtitle = "Portable text backup without media bytes.",
                onClick = { createJson.launch("vocabforge-backup.json") },
            )
            Hairline()
            DataActionRow(
                icon = Icons.Outlined.FileDownload,
                title = "Anki deck",
                subtitle = "Export a native .apkg package.",
                onClick = { createApkg.launch("vocabforge.apkg") },
            )
            Hairline()
            DataActionRow(
                icon = Icons.Outlined.DataObject,
                title = "CSV word list",
                subtitle = "One meaning per row for spreadsheets.",
                onClick = { createCsv.launch("vocabforge-words.csv") },
            )
            Hairline()
            DataActionRow(
                icon = Icons.Outlined.Upload,
                title = "Import backup",
                subtitle = "Restore a ZIP, JSON or CSV file.",
                onClick = {
                    openFile.launch(
                        arrayOf("application/zip", "application/json", "text/csv", "text/*"),
                    )
                },
            )
        }

        SectionHeader(title = "Privacy")
        SettingsPanel {
            Row(
                modifier = Modifier.padding(Space.lg),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    "VocabForge is local-first. Your vocabulary and review history stay in the app database on this device. Dictionary and image lookups go to public free sources; AI lookup is sent only to the endpoint you configure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionHeader(title = "Danger zone")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = Radii.lg,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
        ) {
            Column {
                DataActionRow(
                    icon = Icons.Outlined.Warning,
                    title = "Reset learning progress",
                    subtitle = "Clear review intervals, logs and skill accuracy. Words stay.",
                    onClick = { confirmReset = true },
                    destructive = true,
                )
                Hairline()
                DataActionRow(
                    icon = Icons.Outlined.Delete,
                    title = "Delete all data",
                    subtitle = "Permanently remove every word, collection and review record.",
                    onClick = { confirmDelete = true },
                    destructive = true,
                )
            }
        }

        message?.let {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = Radii.lg,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(Space.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::clearMessage) { Text("Dismiss") }
                }
            }
        }

        Spacer(Modifier.height(Space.sm))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset progress?") },
            text = { Text("Review intervals, logs and skill accuracy will be cleared. Words stay in your library.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    viewModel.resetProgress()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all data?") },
            text = { Text("This permanently removes every word, collection and review record from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteAllData()
                }) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ProfileHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        PageHeader(
            title = "Profile",
            subtitle = "Goals, sound, data and the details behind your study system.",
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun SettingsPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Radii.lg,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        ),
    ) {
        Column(content = content)
    }
}

@Composable
private fun SettingsChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: String? = null,
    content: @Composable FlowRowScope.() -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (value != null) {
                Text(
                    value,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
            content = content,
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.lg, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.lg, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun DataActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.lg, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (destructive) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.size(19.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TwoValueRow(
    title: String,
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.lg, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            "$leftLabel $leftValue",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(Space.md))
        Text(
            "$rightLabel $rightValue",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PremiumField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    password: Boolean = false,
) {
    ModernTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder.ifBlank { null },
        password = password,
    )
}

private fun ThemeMode.displayName(): String = when (this) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

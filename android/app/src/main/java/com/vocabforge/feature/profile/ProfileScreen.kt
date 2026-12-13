@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vocabforge.feature.profile

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.R
import com.vocabforge.data.backup.ImportResult
import com.vocabforge.domain.model.PreferredAccent
import com.vocabforge.domain.model.ThemeMode
import com.vocabforge.feature.settings.SettingsViewModel
import com.vocabforge.ui.components.GradientCard
import com.vocabforge.ui.components.SectionHeader
import com.vocabforge.ui.components.StitchCard
import com.vocabforge.ui.components.StitchChip
import com.vocabforge.ui.components.StitchIconButton
import com.vocabforge.ui.components.StitchPrimaryButton
import com.vocabforge.ui.components.StitchScaffold
import com.vocabforge.ui.components.StitchSecondaryButton
import com.vocabforge.ui.theme.BrandBright
import com.vocabforge.ui.theme.BrandDeep
import com.vocabforge.ui.theme.LightInversePrimary
import com.vocabforge.ui.theme.OnWarning
import com.vocabforge.ui.theme.WarningContainer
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

    StitchScaffold(modifier = modifier) {
        ProfileHeader()

        GradientCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(WarningContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = com.vocabforge.ui.theme.Warning,
                        )
                    }
                    Column {
                        Text(
                            "Daily Goal",
                            style = MaterialTheme.typography.bodySmall,
                            color = LightInversePrimary,
                        )
                        Text(
                            "${settings.dailyGoal} reviews",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                    }
                }
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = Color.White,
                )
            }
        }

        SectionHeader(title = "Appearance")
        SettingsGroup {
            Text(
                "Theme",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChipsRow {
                ThemeMode.entries.forEach { mode ->
                    StitchChip(
                        text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setTheme(mode) },
                    )
                }
            }
        }

        SectionHeader(title = "Learning goals")
        SettingsGroup {
            GoalRow("Daily goal", settings.dailyGoal, listOf(5, 10, 20, 30, 50)) {
                viewModel.setDailyGoal(it)
            }
            GoalRow("Session size", settings.sessionSize, listOf(10, 20, 30, 50)) {
                viewModel.setSessionSize(it)
            }
            GoalRow("New cards / day", settings.dailyNewLimit, listOf(0, 5, 10, 20, 30)) {
                viewModel.setDailyNewLimit(it)
            }
            GoalRow("Reviews / day", settings.dailyReviewLimit, listOf(20, 50, 100, 200)) {
                viewModel.setDailyReviewLimit(it)
            }
        }

        SectionHeader(title = "Scheduling")
        SettingsGroup {
            Text("Scheduler", style = MaterialTheme.typography.bodyMedium)
            ChipsRow {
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
            Text(
                "FSRS-6 is the default. Existing cards keep their recorded scheduler; " +
                    "reset progress to apply the selected algorithm to every card.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Desired retention: ${(settings.desiredRetention * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
            )
            ChipsRow {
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
        SettingsGroup {
            SettingSwitch(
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
                ChipsRow {
                    listOf(7, 12, 18, 20, 21).forEach { hour ->
                        StitchChip(
                            text = "%02d:00".format(hour),
                            selected = settings.reminderHour == hour,
                            onClick = { viewModel.setReminderTime(hour, 0) },
                        )
                    }
                }
            }
            SettingSwitch(
                title = "Notify about due cards",
                subtitle = "Only remind when cards are due.",
                checked = settings.notifyDueCards,
                onCheckedChange = viewModel::setNotifyDueCards,
            )
            SettingSwitch(
                title = "Streak encouragement",
                subtitle = "Include encouragement in reminders.",
                checked = settings.notifyStreak,
                onCheckedChange = viewModel::setNotifyStreak,
            )
        }

        SectionHeader(title = "Audio and display")
        SettingsGroup {
            SettingSwitch(
                title = "Auto-play audio",
                subtitle = "Play pronunciation automatically when available.",
                checked = settings.autoPlayAudio,
                onCheckedChange = viewModel::setAutoPlayAudio,
            )
            SettingSwitch(
                title = "Show translations",
                subtitle = "Display translations alongside definitions.",
                checked = settings.showTranslations,
                onCheckedChange = viewModel::setShowTranslations,
            )
            SettingSwitch(
                title = "Download media on save",
                subtitle = "Keep audio and images available offline.",
                checked = settings.autoDownloadMedia,
                onCheckedChange = viewModel::setAutoDownloadMedia,
            )
            Text("Pronunciation accent", style = MaterialTheme.typography.bodyMedium)
            ChipsRow {
                PreferredAccent.entries.forEach { accent ->
                    StitchChip(
                        text = accent.name,
                        selected = settings.preferredAccent == accent,
                        onClick = { viewModel.setPreferredAccent(accent) },
                    )
                }
            }
        }

        SectionHeader(title = "Backend (optional)")
        SettingsGroup {
            OutlinedTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it },
                label = { Text("Server URL") },
                placeholder = { Text("http://192.168.1.10:8000") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                "Dictionary, audio and image lookup run on the device. AI enrichment can use the in-app settings below or an optional server.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionHeader(title = "AI (optional)")
        SettingsGroup {
            OutlinedTextField(
                value = aiBaseUrl,
                onValueChange = { aiBaseUrl = it },
                label = { Text("AI base URL") },
                placeholder = { Text("https://api.openai.com/v1") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = aiModel,
                onValueChange = { aiModel = it },
                label = { Text("Model") },
                placeholder = { Text("gpt-4o-mini") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = aiApiKey,
                onValueChange = { aiApiKey = it },
                label = { Text("API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                "Used by Lookup + AI to fill examples, synonyms, antonyms, register, collocations, " +
                    "word forms and CEFR. The key is stored locally in app preferences.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionHeader(title = "Backup and data")
        SettingsGroup {
            if (settings.lastBackupAt > 0) {
                val formatted = Instant.ofEpochMilli(settings.lastBackupAt)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                Text(
                    "Last export: $formatted",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StitchSecondaryButton(
                text = "Export full backup with media (.zip)",
                onClick = { createZip.launch("vocabforge-backup.vocabforge.zip") },
            )
            StitchSecondaryButton(
                text = "Export JSON backup",
                onClick = { createJson.launch("vocabforge-backup.json") },
            )
            StitchSecondaryButton(
                text = "Export Anki deck (.apkg)",
                onClick = { createApkg.launch("vocabforge.apkg") },
            )
            StitchSecondaryButton(
                text = "Export words as CSV",
                onClick = { createCsv.launch("vocabforge-words.csv") },
            )
            StitchSecondaryButton(
                text = "Import backup (.zip), JSON or CSV",
                onClick = { openFile.launch(arrayOf("application/zip", "application/json", "text/csv", "text/*")) },
            )
            Text(
                "Full ZIP backups include words, meanings, audio/images, collections and review history. " +
                    "JSON backups omit media bytes; CSV import creates one meaning per row.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionHeader(title = "Danger zone")
        SettingsGroup {
            Button(
                onClick = { confirmReset = true },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Reset learning progress") }
            Button(
                onClick = { confirmDelete = true },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Delete all data") }
        }

        message?.let {
            StitchCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                Column(Modifier.padding(14.dp)) {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = viewModel::clearMessage) { Text("Dismiss") }
                }
            }
        }

        StitchCard(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Privacy", style = MaterialTheme.typography.titleMedium)
                Text(
                    "VocabForge is local-first. Your vocabulary and review history stay in the app database on this device. " +
                        "Dictionary and image lookups go to public free sources; AI lookup is sent only to the AI endpoint or backend you configure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(BrandDeep, BrandBright))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "VL",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
            }
            Column {
                Text(
                    "VocabForge Learner",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    "Local-first · Offline ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        StitchIconButton(
            icon = Icons.Filled.Edit,
            contentDescription = "Edit profile",
            onClick = {},
        )
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    StitchCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun ChipsRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun GoalRow(
    label: String,
    current: Int,
    options: List<Int>,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            current.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primaryContainer,
        )
    }
    ChipsRow {
        options.forEach { value ->
            StitchChip(
                text = value.toString(),
                selected = current == value,
                onClick = { onSelect(value) },
            )
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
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
                checkedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        )
    }
}

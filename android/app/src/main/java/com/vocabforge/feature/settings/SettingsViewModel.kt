package com.vocabforge.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vocabforge.data.backup.BackupRepository
import com.vocabforge.data.backup.ImportResult
import com.vocabforge.data.preferences.AppSettings
import com.vocabforge.data.preferences.SettingsRepository
import com.vocabforge.data.remote.BackendClient
import com.vocabforge.data.repository.StudyRepository
import com.vocabforge.data.repository.WordRepository
import com.vocabforge.domain.model.AddWordResult
import com.vocabforge.domain.model.DictionarySource
import com.vocabforge.domain.model.PreferredAccent
import com.vocabforge.domain.model.ThemeMode
import com.vocabforge.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val wordRepository: WordRepository,
    private val studyRepository: StudyRepository,
    private val backendClient: BackendClient,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDailyGoal(value: Int) {
        viewModelScope.launch { settingsRepository.setDailyGoal(value) }
    }

    fun setSessionSize(value: Int) {
        viewModelScope.launch { settingsRepository.setSessionSize(value) }
    }

    fun setPreferredAccent(accent: PreferredAccent) {
        viewModelScope.launch { settingsRepository.setPreferredAccent(accent) }
    }

    fun setDailyNewLimit(value: Int) {
        viewModelScope.launch { settingsRepository.setDailyNewLimit(value) }
    }

    fun setDailyReviewLimit(value: Int) {
        viewModelScope.launch { settingsRepository.setDailyReviewLimit(value) }
    }

    fun setDesiredRetention(value: Double) {
        viewModelScope.launch { settingsRepository.setDesiredRetention(value) }
    }

    fun setSchedulerType(value: String) {
        viewModelScope.launch { settingsRepository.setSchedulerType(value) }
    }

    fun setDictionarySource(value: DictionarySource) {
        viewModelScope.launch { settingsRepository.setDictionarySource(value) }
    }

    fun setNotifyDueCards(value: Boolean) {
        viewModelScope.launch { settingsRepository.setNotifyDueCards(value) }
    }

    fun setNotifyStreak(value: Boolean) {
        viewModelScope.launch { settingsRepository.setNotifyStreak(value) }
    }

    fun setReminders(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRemindersEnabled(enabled)
            val current = settingsRepository.settings.first()
            reminderScheduler.schedule(enabled, current.reminderHour, current.reminderMinute)
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setReminderTime(hour, minute)
            val current = settingsRepository.settings.first()
            if (current.remindersEnabled) {
                reminderScheduler.schedule(true, hour, minute)
            }
        }
    }

    fun setShowTranslations(value: Boolean) {
        viewModelScope.launch { settingsRepository.setShowTranslations(value) }
    }

    fun setAutoPlayAudio(value: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoPlayAudio(value) }
    }

    fun setAutoDownloadMedia(value: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoDownloadMedia(value) }
    }

    fun setBackendUrl(value: String) {
        viewModelScope.launch {
            settingsRepository.setBackendUrl(value)
            _message.value = if (value.isBlank()) {
                "Backend URL cleared."
            } else {
                "Backend URL saved."
            }
        }
    }

    fun setAiBaseUrl(value: String) {
        viewModelScope.launch {
            settingsRepository.setAiBaseUrl(value)
            _message.value = if (value.isBlank()) "AI base URL cleared." else "AI base URL saved."
        }
    }

    fun setAiApiKey(value: String) {
        viewModelScope.launch {
            settingsRepository.setAiApiKey(value)
            _message.value = if (value.isBlank()) "AI key cleared." else "AI key saved on this device."
        }
    }

    fun setAiModel(value: String) {
        viewModelScope.launch {
            settingsRepository.setAiModel(value)
            _message.value = if (value.isBlank()) "AI model cleared." else "AI model saved."
        }
    }

    fun rescheduleReminders(settings: AppSettings) {
        reminderScheduler.schedule(settings.remindersEnabled, settings.reminderHour, settings.reminderMinute)
    }

    suspend fun exportJson(): String {
        val text = backupRepository.exportJson()
        settingsRepository.setLastBackupAt(System.currentTimeMillis())
        return text
    }

    suspend fun exportZip(): ByteArray {
        val bytes = backupRepository.exportZip()
        settingsRepository.setLastBackupAt(System.currentTimeMillis())
        return bytes
    }

    suspend fun exportCsv(): String = backupRepository.exportCsv()

    suspend fun exportAnki(): Result<ByteArray> {
        val baseUrl = settingsRepository.settings.first().backendUrl
        return backendClient.exportAnki(baseUrl, backupRepository.exportAnkiWords())
    }

    suspend fun importZip(bytes: ByteArray): ImportResult = backupRepository.importZip(bytes)

    suspend fun importJson(text: String): ImportResult = backupRepository.importJson(text)

    suspend fun importCsv(text: String): Int {
        val inputs = backupRepository.parseCsv(text)
        var imported = 0
        inputs.forEach { input ->
            if (wordRepository.addWord(input) is AddWordResult.Added) imported++
        }
        return imported
    }

    fun resetProgress() {
        viewModelScope.launch {
            studyRepository.resetProgress()
            _message.value = "Learning progress reset. Your words and definitions were kept."
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            backupRepository.clearAll()
            _message.value = "All words and learning history were deleted."
        }
    }

    fun importMessage(text: String) {
        _message.value = text
    }

    fun clearMessage() {
        _message.value = null
    }
}

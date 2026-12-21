package com.vocabforge.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.vocabforge.domain.model.DictionarySource
import com.vocabforge.domain.model.PreferredAccent
import com.vocabforge.domain.model.ThemeMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val dailyGoal: Int = 10,
    val sessionSize: Int = 20,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showTranslations: Boolean = true,
    val autoPlayAudio: Boolean = true,
    val autoDownloadMedia: Boolean = true,
    val lastBackupAt: Long = 0,
    val schedulerType: String = "fsrs",
    val desiredRetention: Double = 0.9,
    val dailyNewLimit: Int = 10,
    val dailyReviewLimit: Int = 100,
    val preferredAccent: PreferredAccent = PreferredAccent.UK,
    val notifyDueCards: Boolean = true,
    val notifyStreak: Boolean = true,
    val backendUrl: String = "",
    val aiBaseUrl: String = "",
    val aiApiKey: String = "",
    val aiModel: String = "",
    val dictionarySource: DictionarySource = DictionarySource.CAMBRIDGE,
) {
    val aiConfigured: Boolean
        get() = aiBaseUrl.isNotBlank() && aiModel.isNotBlank()
}

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 10,
            sessionSize = prefs[Keys.SESSION_SIZE] ?: 20,
            remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 20,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            showTranslations = prefs[Keys.SHOW_TRANSLATIONS] ?: true,
            autoPlayAudio = prefs[Keys.AUTO_PLAY_AUDIO] ?: true,
            autoDownloadMedia = prefs[Keys.AUTO_DOWNLOAD_MEDIA] ?: true,
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0,
            schedulerType = prefs[Keys.SCHEDULER_TYPE] ?: "fsrs",
            desiredRetention = prefs[Keys.DESIRED_RETENTION] ?: 0.9,
            dailyNewLimit = prefs[Keys.DAILY_NEW_LIMIT] ?: 10,
            dailyReviewLimit = prefs[Keys.DAILY_REVIEW_LIMIT] ?: 100,
            preferredAccent = prefs[Keys.PREFERRED_ACCENT]?.let {
                runCatching { PreferredAccent.valueOf(it) }.getOrNull()
            } ?: PreferredAccent.UK,
            notifyDueCards = prefs[Keys.NOTIFY_DUE_CARDS] ?: true,
            notifyStreak = prefs[Keys.NOTIFY_STREAK] ?: true,
            backendUrl = prefs[Keys.BACKEND_URL] ?: "",
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: "",
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiModel = prefs[Keys.AI_MODEL] ?: "",
            dictionarySource = prefs[Keys.DICTIONARY_SOURCE]?.let {
                runCatching { DictionarySource.valueOf(it) }.getOrNull()
            } ?: DictionarySource.CAMBRIDGE,
        )
    }

    suspend fun setDailyGoal(value: Int) {
        dataStore.edit { it[Keys.DAILY_GOAL] = value.coerceIn(1, 200) }
    }

    suspend fun setSessionSize(value: Int) {
        dataStore.edit { it[Keys.SESSION_SIZE] = value.coerceIn(5, 100) }
    }

    suspend fun setRemindersEnabled(value: Boolean) {
        dataStore.edit { it[Keys.REMINDERS_ENABLED] = value }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setThemeMode(value: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = value.name }
    }

    suspend fun setShowTranslations(value: Boolean) {
        dataStore.edit { it[Keys.SHOW_TRANSLATIONS] = value }
    }

    suspend fun setAutoPlayAudio(value: Boolean) {
        dataStore.edit { it[Keys.AUTO_PLAY_AUDIO] = value }
    }

    suspend fun setAutoDownloadMedia(value: Boolean) {
        dataStore.edit { it[Keys.AUTO_DOWNLOAD_MEDIA] = value }
    }

    suspend fun setLastBackupAt(value: Long) {
        dataStore.edit { it[Keys.LAST_BACKUP_AT] = value }
    }

    suspend fun setSchedulerType(value: String) {
        dataStore.edit { it[Keys.SCHEDULER_TYPE] = value }
    }

    suspend fun setDesiredRetention(value: Double) {
        dataStore.edit { it[Keys.DESIRED_RETENTION] = value.coerceIn(0.7, 0.98) }
    }

    suspend fun setDailyNewLimit(value: Int) {
        dataStore.edit { it[Keys.DAILY_NEW_LIMIT] = value.coerceIn(0, 200) }
    }

    suspend fun setDailyReviewLimit(value: Int) {
        dataStore.edit { it[Keys.DAILY_REVIEW_LIMIT] = value.coerceIn(10, 1000) }
    }

    suspend fun setPreferredAccent(value: PreferredAccent) {
        dataStore.edit { it[Keys.PREFERRED_ACCENT] = value.name }
    }

    suspend fun setNotifyDueCards(value: Boolean) {
        dataStore.edit { it[Keys.NOTIFY_DUE_CARDS] = value }
    }

    suspend fun setNotifyStreak(value: Boolean) {
        dataStore.edit { it[Keys.NOTIFY_STREAK] = value }
    }

    suspend fun setBackendUrl(value: String) {
        dataStore.edit { it[Keys.BACKEND_URL] = value.trim().trimEnd('/') }
    }

    suspend fun setAiBaseUrl(value: String) {
        dataStore.edit { it[Keys.AI_BASE_URL] = value.trim().trimEnd('/') }
    }

    suspend fun setAiApiKey(value: String) {
        dataStore.edit { it[Keys.AI_API_KEY] = value.trim() }
    }

    suspend fun setAiModel(value: String) {
        dataStore.edit { it[Keys.AI_MODEL] = value.trim() }
    }

    suspend fun setDictionarySource(value: DictionarySource) {
        dataStore.edit { it[Keys.DICTIONARY_SOURCE] = value.name }
    }

    private object Keys {
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val SESSION_SIZE = intPreferencesKey("session_size")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHOW_TRANSLATIONS = booleanPreferencesKey("show_translations")
        val AUTO_PLAY_AUDIO = booleanPreferencesKey("auto_play_audio")
        val AUTO_DOWNLOAD_MEDIA = booleanPreferencesKey("auto_download_media")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val SCHEDULER_TYPE = stringPreferencesKey("scheduler_type")
        val DESIRED_RETENTION = doublePreferencesKey("desired_retention")
        val DAILY_NEW_LIMIT = intPreferencesKey("daily_new_limit")
        val DAILY_REVIEW_LIMIT = intPreferencesKey("daily_review_limit")
        val PREFERRED_ACCENT = stringPreferencesKey("preferred_accent")
        val NOTIFY_DUE_CARDS = booleanPreferencesKey("notify_due_cards")
        val NOTIFY_STREAK = booleanPreferencesKey("notify_streak")
        val BACKEND_URL = stringPreferencesKey("backend_url")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val DICTIONARY_SOURCE = stringPreferencesKey("dictionary_source")
    }
}

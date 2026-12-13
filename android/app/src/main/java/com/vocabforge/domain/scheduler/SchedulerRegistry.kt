package com.vocabforge.domain.scheduler

import com.vocabforge.data.preferences.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class SchedulerRegistry @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    private val sm2 = Sm2Scheduler()

    suspend fun active(): Scheduler {
        val settings = settingsRepository.settings.first()
        return forType(settings.schedulerType, settings.desiredRetention)
    }

    suspend fun forType(type: String, desiredRetention: Double? = null): Scheduler {
        val retention = desiredRetention
            ?: settingsRepository.settings.first().desiredRetention
        return when (type.lowercase()) {
            Sm2Scheduler.TYPE -> sm2
            else -> FsrsScheduler(desiredRetention = retention)
        }
    }

    suspend fun activeType(): String {
        val settings = settingsRepository.settings.first()
        return if (settings.schedulerType == Sm2Scheduler.TYPE) Sm2Scheduler.TYPE else FsrsScheduler.TYPE
    }
}

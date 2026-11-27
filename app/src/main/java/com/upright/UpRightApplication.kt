package com.upright

import android.app.Application
import com.upright.data.local.UpRightDatabase
import com.upright.data.preferences.UserPreferencesRepository
import com.upright.domain.DefaultDispatcherProvider
import com.upright.domain.DispatcherProvider
import com.upright.domain.PatternAnalyzer
import com.upright.service.AndroidSensorSampler

/**
 * Lightweight manual dependency container scoped to the application lifecycle.
 */
class AppContainer(application: Application) {
    val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
    val database: UpRightDatabase by lazy { UpRightDatabase.getInstance(application) }
    val postureEventDao by lazy { database.postureEventDao() }
    val pausePatternDao by lazy { database.pausePatternDao() }
    val dailySummaryDao by lazy { database.dailySummaryDao() }
    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }
    val sensorSampler: AndroidSensorSampler by lazy {
        AndroidSensorSampler(application)
    }
    val patternAnalyzer: PatternAnalyzer by lazy {
        PatternAnalyzer()
    }
}

class UpRightApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

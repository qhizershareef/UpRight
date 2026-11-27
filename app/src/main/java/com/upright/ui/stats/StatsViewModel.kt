package com.upright.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.upright.data.local.DailySummaryDao
import com.upright.data.local.DailySummaryEntity
import com.upright.data.local.PostureEventDao
import com.upright.data.local.PostureEventEntity
import com.upright.domain.DailyStatsSummary
import com.upright.domain.PostureDataExporter
import com.upright.domain.PostureEventTypes
import com.upright.domain.PostureStatsCalculator
import com.upright.service.MonitorStateHolder
import com.upright.ui.common.TimeFormatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

enum class EventFilterType(val label: String) {
    ALL("All"),
    ALERTS("Nudges"),
    CORRECTED("Fixed"),
    WALKS("Walks"),
    PAUSES("Pauses")
}

data class DayTrendPoint(
    val dayKey: Int,
    val shortLabel: String,
    val score: Int?,
    val comfortablePercent: Int?,
    val monitoringMinutes: Int
)

data class StatsUiState(
    val selectedDayKey: Int = TimeFormatters.dayKeyFor(),
    val selectedDayLabel: String = "Today",
    val selectedDaySummary: DailyStatsSummary = DailyStatsSummary(),
    val weeklyTrend: List<DayTrendPoint> = emptyList(),
    val selectedFilter: EventFilterType = EventFilterType.ALL,
    val showAllDaysEvents: Boolean = false,
    val filteredEvents: List<PostureEventEntity> = emptyList()
)

class StatsViewModel(
    private val postureEventDao: PostureEventDao,
    private val dailySummaryDao: DailySummaryDao,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val selectedDayKey = MutableStateFlow(TimeFormatters.dayKeyFor(timeProvider()))
    private val selectedFilter = MutableStateFlow(EventFilterType.ALL)
    private val showAllDaysEvents = MutableStateFlow(false)

    val uiState: StateFlow<StatsUiState> = combine(
        postureEventDao.observeRecentEvents(limit = 300),
        dailySummaryDao.observeRecentDays(limit = 14),
        MonitorStateHolder.state,
        selectedDayKey,
        combine(selectedFilter, showAllDaysEvents) { f, all -> f to all }
    ) { allEvents, recentSummaries, monitor, dayKey, (filter, allDays) ->
        val todayKey = TimeFormatters.dayKeyFor(timeProvider())
        val summaryByDay = recentSummaries.associateBy { it.dayKey }
        val eventsByDay = allEvents.groupBy { TimeFormatters.dayKeyFor(it.timestampMillis) }

        val last7Keys = lastNDaysKeys(n = 7, anchorMillis = timeProvider())
        val weeklyTrend = last7Keys.map { key ->
            val daySummary = summaryByDay[key]
            val dayEvents = eventsByDay[key].orEmpty()
            val computed = PostureStatsCalculator.computeDailyStats(
                eventsToday = dayEvents.map { it.toDomain() },
                currentActiveSessionMinutes = if (key == todayKey) monitor.currentActiveSessionMinutes else 0,
                summaryRecord = daySummary?.toDomain()
            )
            DayTrendPoint(
                dayKey = key,
                shortLabel = TimeFormatters.formatShortDayLabel(key),
                score = computed.upRightScore,
                comfortablePercent = computed.comfortablePercent,
                monitoringMinutes = computed.monitoringMinutes
            )
        }

        val selectedEvents = eventsByDay[dayKey].orEmpty()
        val selectedSummary = PostureStatsCalculator.computeDailyStats(
            eventsToday = selectedEvents.map { it.toDomain() },
            currentActiveSessionMinutes = if (dayKey == todayKey) monitor.currentActiveSessionMinutes else 0,
            summaryRecord = summaryByDay[dayKey]?.toDomain()
        )

        val baseEvents = if (allDays) allEvents else selectedEvents
        val filteredEvents = baseEvents.filter { event ->
            when (filter) {
                EventFilterType.ALL -> true
                EventFilterType.ALERTS -> event.eventType == PostureEventTypes.ALERT_TRIGGERED
                EventFilterType.CORRECTED -> event.eventType == PostureEventTypes.POSTURE_CORRECTED
                EventFilterType.WALKS ->
                    event.eventType == PostureEventTypes.WALK_BREAK_TRIGGERED ||
                        event.eventType == PostureEventTypes.WALK_BREAK_COMPLETED
                EventFilterType.PAUSES -> event.eventType == PostureEventTypes.LYING_DOWN_PAUSE
            }
        }

        StatsUiState(
            selectedDayKey = dayKey,
            selectedDayLabel = TimeFormatters.formatDayHeaderLabel(dayKey),
            selectedDaySummary = selectedSummary,
            weeklyTrend = weeklyTrend,
            selectedFilter = filter,
            showAllDaysEvents = allDays,
            filteredEvents = filteredEvents
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatsUiState()
    )

    fun selectDay(dayKey: Int) {
        selectedDayKey.value = dayKey
    }

    fun selectFilter(filter: EventFilterType) {
        selectedFilter.value = filter
    }

    fun toggleShowAllDays(showAll: Boolean) {
        showAllDaysEvents.value = showAll
    }

    suspend fun buildCsvExport(): String {
        val summaries = dailySummaryDao.getAllSummaries().map { it.toDomain() }
        return PostureDataExporter.formatSummariesCsv(summaries)
    }

    suspend fun buildJsonExport(): String {
        val summaries = dailySummaryDao.getAllSummaries().map { it.toDomain() }
        val events = postureEventDao.getRecentEventsSnapshot(limit = 2000).map { it.toDomain() }
        return PostureDataExporter.formatBackupJson(
            summaries = summaries,
            events = events,
            exportedAtMillis = timeProvider()
        )
    }

    private fun lastNDaysKeys(n: Int, anchorMillis: Long): List<Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = anchorMillis }
        val result = ArrayList<Int>(n)
        for (offset in (n - 1) downTo 0) {
            val dayCal = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            result += TimeFormatters.dayKeyFor(dayCal.timeInMillis)
        }
        return result
    }

    class Factory(
        private val postureEventDao: PostureEventDao,
        private val dailySummaryDao: DailySummaryDao
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(postureEventDao, dailySummaryDao) as T
        }
    }
}

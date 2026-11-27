package com.upright.service

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.upright.MainActivity
import com.upright.R
import com.upright.UpRightApplication
import com.upright.domain.EvaluatorState
import com.upright.domain.PostureStatsCalculator
import com.upright.ui.common.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Minimal glanceable home-screen widget displaying today's UpRight Score,
 * Daily Steps Accounted, and current monitoring status.
 */
class UpRightWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        refreshAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun refreshAll(
            context: Context,
            providedManager: AppWidgetManager? = null,
            providedIds: IntArray? = null
        ) {
            val appContext = context.applicationContext
            val manager = providedManager ?: AppWidgetManager.getInstance(appContext) ?: return
            val ids = providedIds ?: manager.getAppWidgetIds(
                ComponentName(appContext, UpRightWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return

            widgetScope.launch {
                val app = appContext as? UpRightApplication ?: return@launch
                val now = System.currentTimeMillis()
                val startOfDay = TimeFormatters.startOfTodayMillis(now)
                val dayKey = TimeFormatters.dayKeyFor(now)

                val summary = runCatching { app.container.dailySummaryDao.getForDay(dayKey) }.getOrNull()
                val eventsToday = runCatching {
                    app.container.postureEventDao.getRecentEventsSnapshot(limit = 300)
                        .filter { it.timestampMillis >= startOfDay }
                }.getOrDefault(emptyList())

                val snapshot = MonitorStateHolder.state.value
                val stats = PostureStatsCalculator.computeDailyStats(
                    eventsToday = eventsToday.map { it.toDomain() },
                    currentActiveSessionMinutes = snapshot.currentActiveSessionMinutes,
                    summaryRecord = summary?.toDomain()
                )

                val scoreText = stats.upRightScore?.let { "$it" } ?: "—"
                val stepsText = String.format(Locale.US, "%,d steps", stats.stepsObserved)
                val statusText = when {
                    !snapshot.isServiceRunning -> "Paused"
                    snapshot.isAutoPaused -> "Sleep Hours"
                    snapshot.evaluatorState == EvaluatorState.MANUAL_PAUSED -> "Relaxing"
                    else -> "Active"
                }

                val launchIntent = Intent(appContext, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    401,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )

                ids.forEach { appWidgetId ->
                    val views = RemoteViews(appContext.packageName, R.layout.widget_upright_summary).apply {
                        setTextViewText(R.id.widget_status, statusText)
                        setTextViewText(R.id.widget_score_value, scoreText)
                        setTextViewText(R.id.widget_steps_value, stepsText)
                        setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                    }
                    manager.updateAppWidget(appWidgetId, views)
                }
            }
        }
    }
}

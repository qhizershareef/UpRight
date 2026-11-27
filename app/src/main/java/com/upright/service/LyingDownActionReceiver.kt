package com.upright.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.upright.AppContainer
import com.upright.UpRightApplication
import com.upright.data.local.PausePatternEntity
import com.upright.data.local.PostureEventEntity
import com.upright.domain.PostureEventTypes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Handles the "Yes, pause for 1 hr" action from the lying-down prompt notification.
 */
class LyingDownActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_PAUSE_LYING_DOWN) return

        val app = context.applicationContext as? UpRightApplication ?: return
        val averagePitch = intent.getFloatExtra(EXTRA_AVERAGE_PITCH, 0f)
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                recordLyingDownPauseAndNotifyService(
                    context = context.applicationContext,
                    container = app.container,
                    averagePitchDegrees = averagePitch
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE_LYING_DOWN = "com.upright.action.PAUSE_LYING_DOWN"
        const val EXTRA_AVERAGE_PITCH = "extra_average_pitch"
        const val LYING_DOWN_PAUSE_MINUTES = 60

        suspend fun recordLyingDownPauseAndNotifyService(
            context: Context,
            container: AppContainer,
            averagePitchDegrees: Float,
            nowMillis: Long = System.currentTimeMillis()
        ) {
            val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) // 1..7
            val minuteOfDay =
                calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

            container.postureEventDao.insert(
                PostureEventEntity(
                    timestampMillis = nowMillis,
                    eventType = PostureEventTypes.LYING_DOWN_PAUSE,
                    averagePitchDegrees = averagePitchDegrees,
                    windowDurationSeconds = 0
                )
            )
            container.pausePatternDao.insert(
                PausePatternEntity(
                    timestampMillis = nowMillis,
                    dayOfWeek = dayOfWeek,
                    minuteOfDay = minuteOfDay,
                    pauseDurationMinutes = LYING_DOWN_PAUSE_MINUTES
                )
            )

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.cancel(OverlayToastManager.LYING_DOWN_NOTIFICATION_ID)

            PostureMonitorService.pauseForLyingDown(context)
        }
    }
}

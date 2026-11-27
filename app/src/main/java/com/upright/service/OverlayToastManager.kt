package com.upright.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.upright.MainActivity
import com.upright.R
import com.upright.data.preferences.NudgeDeliveryMode
import com.upright.domain.DefaultDispatcherProvider
import com.upright.domain.DispatcherProvider
import com.upright.domain.WalkBreakStretchGuide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Displays non-blocking floating posture pills via [WindowManager], notification fallbacks,
 * "Are you lying down?" prompts, and timed full-screen walk-break overlays for Medium/High strictness.
 */
class OverlayToastManager(
    private val context: Context,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    private var activeOverlayJob: Job? = null
    private var activeOverlayView: View? = null

    private var walkBreakOverlayView: View? = null
    private var walkBreakTimerView: TextView? = null
    private var walkBreakStepsView: TextView? = null
    private var walkBreakStretchTitleView: TextView? = null
    private var walkBreakStretchBodyView: TextView? = null
    private var walkBreakConfiguredHoldSeconds: Int? = null
    private var emergencyHoldJob: Job? = null

    init {
        ensureAlertChannel()
    }

    fun showPostureNudge(
        message: String = context.getString(R.string.nudge_posture_check),
        hapticsEnabled: Boolean = true,
        deliveryMode: NudgeDeliveryMode = NudgeDeliveryMode.AUTO_OVERLAY
    ) {
        val canOverlay = Settings.canDrawOverlays(context) && windowManager != null
        when (deliveryMode) {
            NudgeDeliveryMode.AUTO_OVERLAY -> {
                if (canOverlay) {
                    showFloatingPill(message, hapticsEnabled, alsoPostNotification = false)
                } else {
                    showFallbackNotification(message, hapticsEnabled)
                }
            }

            NudgeDeliveryMode.NOTIFICATION_ONLY -> {
                showFallbackNotification(message, hapticsEnabled)
            }

            NudgeDeliveryMode.OVERLAY_AND_NOTIFICATION -> {
                if (canOverlay) {
                    showFloatingPill(message, hapticsEnabled, alsoPostNotification = true)
                } else {
                    showFallbackNotification(message, hapticsEnabled)
                }
            }
        }
    }

    fun showWalkReminderNotification(hapticsEnabled: Boolean = true) {
        if (hapticsEnabled) {
            triggerGentleHaptic()
        }
        if (!hasNotificationPermission()) return

        val openAppIntent = PendingIntent.getActivity(
            context,
            302,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_upright)
            .setContentTitle(context.getString(R.string.notification_walk_title))
            .setContentText(context.getString(R.string.notification_walk_text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        notificationManager?.notify(WALK_REMINDER_NOTIFICATION_ID, notification)
    }

    fun showOrUpdateWalkBreakOverlay(
        remainingSeconds: Int,
        totalBreakSeconds: Int = remainingSeconds,
        stepsWalked: Int,
        stepGoal: Int,
        allowSnooze: Boolean,
        dismissHoldSeconds: Int = 5,
        hapticsEnabled: Boolean,
        onSnooze: () -> Unit,
        onEmergencyUnlock: () -> Unit
    ) {
        scope.launch(dispatchers.main) {
            if (!Settings.canDrawOverlays(context) || windowManager == null) {
                if (walkBreakOverlayView == null) {
                    showWalkReminderNotification(hapticsEnabled)
                }
                return@launch
            }

            val safeHoldSeconds = dismissHoldSeconds.coerceIn(0, 30)
            val existing = walkBreakOverlayView
            if (existing != null &&
                existing.isAttachedToWindow &&
                walkBreakConfiguredHoldSeconds == safeHoldSeconds
            ) {
                updateWalkBreakTexts(remainingSeconds, totalBreakSeconds, stepsWalked, stepGoal)
                return@launch
            }

            removeWalkBreakOverlaySafely()
            val overlay = createWalkBreakView(
                remainingSeconds = remainingSeconds,
                totalBreakSeconds = totalBreakSeconds,
                stepsWalked = stepsWalked,
                stepGoal = stepGoal,
                allowSnooze = allowSnooze,
                dismissHoldSeconds = safeHoldSeconds,
                onSnooze = onSnooze,
                onEmergencyUnlock = onEmergencyUnlock
            )
            walkBreakConfiguredHoldSeconds = safeHoldSeconds

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            val added = runCatching {
                windowManager.addView(overlay, params)
            }.isSuccess

            if (added) {
                walkBreakOverlayView = overlay
                if (hapticsEnabled) {
                    triggerGentleHaptic()
                }
            } else {
                showWalkReminderNotification(hapticsEnabled)
            }
        }
    }

    fun dismissWalkBreakOverlay() {
        emergencyHoldJob?.cancel()
        emergencyHoldJob = null
        scope.launch(dispatchers.main) {
            removeWalkBreakOverlaySafely()
        }
    }

    fun showLyingDownPromptNotification(averagePitchDegrees: Float) {
        if (!hasNotificationPermission()) return

        val pauseIntent = Intent(context, LyingDownActionReceiver::class.java).apply {
            action = LyingDownActionReceiver.ACTION_PAUSE_LYING_DOWN
            putExtra(LyingDownActionReceiver.EXTRA_AVERAGE_PITCH, averagePitchDegrees)
        }
        val pausePendingIntent = PendingIntent.getBroadcast(
            context,
            201,
            pauseIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_upright)
            .setContentTitle(context.getString(R.string.lying_down_prompt_title))
            .setContentText(context.getString(R.string.lying_down_prompt_text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setAutoCancel(true)
            .addAction(
                0,
                context.getString(R.string.lying_down_action_pause),
                pausePendingIntent
            )
            .build()

        notificationManager?.notify(LYING_DOWN_NOTIFICATION_ID, notification)
    }

    fun dismissLyingDownPromptNotification() {
        notificationManager?.cancel(LYING_DOWN_NOTIFICATION_ID)
    }

    private fun showFloatingPill(
        message: String,
        hapticsEnabled: Boolean,
        alsoPostNotification: Boolean
    ) {
        activeOverlayJob?.cancel()
        activeOverlayJob = scope.launch {
            var shownOverlay = false
            withContext(dispatchers.main) {
                removeCurrentOverlaySafely()

                if (!Settings.canDrawOverlays(context)) {
                    showFallbackNotification(message, hapticsEnabled)
                    return@withContext
                }

                val view = createPillView(message)
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = dpToPx(64)
                    alpha = 1.0f
                    windowAnimations = android.R.style.Animation_Toast
                }

                val added = runCatching {
                    windowManager?.addView(view, params)
                }.isSuccess

                if (!added) {
                    showFallbackNotification(message, hapticsEnabled)
                    return@withContext
                }

                shownOverlay = true
                activeOverlayView = view
                view.alpha = 1f
                if (hapticsEnabled) {
                    triggerGentleHaptic()
                }
                if (alsoPostNotification) {
                    postVisibleAlertNotification(message)
                }
            }

            if (!shownOverlay) return@launch

            delay(VISIBLE_DURATION_MS)

            withContext(dispatchers.main) {
                removeCurrentOverlaySafely()
            }
        }
    }

    private fun showFallbackNotification(message: String, hapticsEnabled: Boolean) {
        if (hapticsEnabled) {
            triggerGentleHaptic()
        }
        postVisibleAlertNotification(message)
    }

    private fun postVisibleAlertNotification(message: String) {
        if (!hasNotificationPermission()) return

        val openAppIntent = PendingIntent.getActivity(
            context,
            301,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_upright)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        notificationManager?.notify(ALERT_NOTIFICATION_ID, notification)
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun triggerGentleHaptic() {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager =
                context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        if (vibrator?.hasVibrator() == true) {
            val timings = longArrayOf(0L, 35L, 65L, 35L)
            val amplitudes = intArrayOf(0, 140, 0, 180)
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        }
    }

    private fun createPillView(message: String): View {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(18), dpToPx(12), dpToPx(18), dpToPx(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(26).toFloat()
                setColor(Color.argb(230, 15, 40, 38))
                setStroke(dpToPx(1), Color.argb(150, 94, 234, 212))
            }
            elevation = dpToPx(10).toFloat()
        }

        val badge = TextView(context).apply {
            text = "↑"
            setTextColor(Color.rgb(94, 234, 212))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, dpToPx(10), 0)
        }

        val textColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val titleView = TextView(context).apply {
            text = "UpRight"
            setTextColor(Color.rgb(94, 234, 212))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(null, Typeface.BOLD)
        }

        val messageView = TextView(context).apply {
            text = message
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }

        textColumn.addView(titleView)
        textColumn.addView(messageView)
        container.addView(badge)
        container.addView(textColumn)
        return container
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createWalkBreakView(
        remainingSeconds: Int,
        totalBreakSeconds: Int,
        stepsWalked: Int,
        stepGoal: Int,
        allowSnooze: Boolean,
        dismissHoldSeconds: Int,
        onSnooze: () -> Unit,
        onEmergencyUnlock: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(222, 8, 22, 21))
            setPadding(dpToPx(28), dpToPx(32), dpToPx(28), dpToPx(32))
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dpToPx(24), dpToPx(28), dpToPx(24), dpToPx(24))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(28).toFloat()
                setColor(Color.argb(232, 18, 42, 40))
                setStroke(dpToPx(1), Color.argb(155, 94, 234, 212))
            }
        }

        val badgeView = TextView(context).apply {
            text = "UPRIGHT • WALK BREAK"
            setTextColor(Color.rgb(94, 234, 212))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(null, Typeface.BOLD)
        }

        val headingView = TextView(context).apply {
            text = "Time to Get Up & Walk"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(10), 0, dpToPx(6))
        }

        val subtitleView = TextView(context).apply {
            text = "Take a short walk or stretch to reset your posture and circulation."
            setTextColor(Color.rgb(203, 225, 222))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dpToPx(18))
        }

        val timerView = TextView(context).apply {
            setTextColor(Color.rgb(94, 234, 212))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        walkBreakTimerView = timerView

        val stepsView = TextView(context).apply {
            setTextColor(Color.rgb(220, 238, 235))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(6), 0, dpToPx(14))
        }
        walkBreakStepsView = stepsView

        val stretchCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(16).toFloat()
                setColor(Color.argb(115, 13, 110, 102))
                setStroke(dpToPx(1), Color.argb(95, 94, 234, 212))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dpToPx(18)
            }
        }

        val stretchTitleView = TextView(context).apply {
            setTextColor(Color.rgb(153, 246, 228))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        walkBreakStretchTitleView = stretchTitleView

        val stretchBodyView = TextView(context).apply {
            setTextColor(Color.rgb(220, 238, 235))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(4), 0, 0)
        }
        walkBreakStretchBodyView = stretchBodyView

        stretchCard.addView(stretchTitleView)
        stretchCard.addView(stretchBodyView)

        updateWalkBreakTexts(remainingSeconds, totalBreakSeconds, stepsWalked, stepGoal)

        card.addView(badgeView)
        card.addView(headingView)
        card.addView(subtitleView)
        card.addView(timerView)
        card.addView(stepsView)
        card.addView(stretchCard)

        if (allowSnooze) {
            val snoozeButton = Button(context).apply {
                text = "Snooze 10 min"
                setTextColor(Color.rgb(4, 47, 46))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpToPx(16).toFloat()
                    setColor(Color.rgb(153, 246, 228))
                }
                setPadding(dpToPx(18), dpToPx(10), dpToPx(18), dpToPx(10))
                setOnClickListener {
                    dismissWalkBreakOverlay()
                    onSnooze()
                }
            }
            card.addView(snoozeButton)
        }

        val dismissButton = Button(context).apply {
            val defaultLabel = if (dismissHoldSeconds <= 0) {
                "Dismiss Break"
            } else {
                "Unlock Early (Hold ${dismissHoldSeconds}s)"
            }
            text = defaultLabel
            setTextColor(Color.rgb(203, 225, 222))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(16).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(dpToPx(1), Color.argb(120, 203, 225, 222))
            }
            setPadding(dpToPx(16), dpToPx(10), dpToPx(16), dpToPx(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(12)
            }

            if (dismissHoldSeconds <= 0) {
                setOnClickListener {
                    dismissWalkBreakOverlay()
                    onEmergencyUnlock()
                }
            } else {
                setOnTouchListener { view, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            emergencyHoldJob?.cancel()
                            emergencyHoldJob = scope.launch {
                                for (remainingHold in dismissHoldSeconds downTo 1) {
                                    (view as Button).text = "Keep holding (${remainingHold}s)..."
                                    delay(1_000L)
                                }
                                dismissWalkBreakOverlay()
                                onEmergencyUnlock()
                            }
                            true
                        }

                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            emergencyHoldJob?.cancel()
                            emergencyHoldJob = null
                            (view as Button).text = defaultLabel
                            true
                        }

                        else -> false
                    }
                }
            }
        }
        card.addView(dismissButton)

        root.addView(card)
        return root
    }

    private fun updateWalkBreakTexts(
        remainingSeconds: Int,
        totalBreakSeconds: Int,
        stepsWalked: Int,
        stepGoal: Int
    ) {
        val mins = remainingSeconds / 60
        val secs = remainingSeconds % 60
        walkBreakTimerView?.text = String.format(Locale.US, "%02d:%02d", mins, secs)
        walkBreakStepsView?.text = "Steps this break: $stepsWalked / $stepGoal (or wait out timer)"
        val elapsedSeconds = (totalBreakSeconds - remainingSeconds).coerceAtLeast(0)
        val cue = WalkBreakStretchGuide.cueForBreakProgress(elapsedSeconds)
        walkBreakStretchTitleView?.text = "Guided Reset: ${cue.title}"
        walkBreakStretchBodyView?.text = cue.instruction
    }

    private fun removeCurrentOverlaySafely() {
        val view = activeOverlayView ?: return
        activeOverlayView = null
        try {
            if (view.isAttachedToWindow) {
                windowManager?.removeView(view)
            }
        } catch (_: IllegalArgumentException) {
        } catch (_: IllegalStateException) {
        }
    }

    private fun removeWalkBreakOverlaySafely() {
        val view = walkBreakOverlayView ?: return
        walkBreakOverlayView = null
        walkBreakTimerView = null
        walkBreakStepsView = null
        walkBreakStretchTitleView = null
        walkBreakStretchBodyView = null
        walkBreakConfiguredHoldSeconds = null
        try {
            if (view.isAttachedToWindow) {
                windowManager?.removeView(view)
            }
        } catch (_: IllegalArgumentException) {
        } catch (_: IllegalStateException) {
        }
    }

    private fun ensureAlertChannel() {
        val manager = notificationManager ?: return
        if (manager.getNotificationChannel(ALERT_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                ALERT_CHANNEL_ID,
                context.getString(R.string.notification_channel_alerts_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_alerts_desc)
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun dpToPx(dp: Int): Int {
        val density = context.resources.displayMetrics.density
        return (dp * density).toInt()
    }

    fun cleanup() {
        activeOverlayJob?.cancel()
        activeOverlayJob = null
        emergencyHoldJob?.cancel()
        emergencyHoldJob = null
        scope.launch(dispatchers.main) {
            removeCurrentOverlaySafely()
            removeWalkBreakOverlaySafely()
            scope.cancel()
        }
    }

    companion object {
        const val ALERT_CHANNEL_ID = "upright_posture_nudges_v2"
        const val LYING_DOWN_NOTIFICATION_ID = 1003
        const val WALK_REMINDER_NOTIFICATION_ID = 1004
        private const val ALERT_NOTIFICATION_ID = 1002
        private const val VISIBLE_DURATION_MS = 3_200L
    }
}

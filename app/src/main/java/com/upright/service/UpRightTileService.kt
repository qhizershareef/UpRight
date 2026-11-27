package com.upright.service

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.upright.R
import com.upright.UpRightApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings tile allowing one-tap toggle of passive posture & mobility monitoring.
 */
class UpRightTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        tileScope.launch {
            val container = (application as UpRightApplication).container
            val prefsEnabled = runCatching {
                container.preferencesRepository.preferencesFlow.first().isMonitoringEnabled
            }.getOrDefault(false)
            val isActive = MonitorStateHolder.state.value.isServiceRunning || prefsEnabled
            updateTileUi(isActive)
        }
    }

    override fun onClick() {
        super.onClick()
        tileScope.launch {
            val container = (application as UpRightApplication).container
            val currentlyActive = MonitorStateHolder.state.value.isServiceRunning ||
                container.preferencesRepository.preferencesFlow.first().isMonitoringEnabled
            val nextEnabled = !currentlyActive
            container.preferencesRepository.setMonitoringEnabled(nextEnabled)

            if (nextEnabled) {
                PostureMonitorService.start(applicationContext)
            } else {
                PostureMonitorService.stop(applicationContext)
            }
            updateTileUi(nextEnabled)
            UpRightWidgetProvider.refreshAll(applicationContext)
        }
    }

    private fun updateTileUi(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_upright)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Active" else "Paused"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, UpRightTileService::class.java)
                )
            }
        }
    }
}

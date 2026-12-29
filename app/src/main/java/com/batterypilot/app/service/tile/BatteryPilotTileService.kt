package com.batterypilot.app.service.tile

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.batterypilot.app.BatteryPilotApp
import com.batterypilot.app.MainActivity
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.util.formatter.BatteryFormatters

/**
 * Lightweight Quick Settings Tile showing battery %, temperature, and charging status.
 * Tapping opens BatteryPilot directly.
 */
class BatteryPilotTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = android.app.PendingIntent.getActivity(
                this,
                0,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = applicationContext as? BatteryPilotApp ?: return
        val snapshot = app.container.batteryManagerReader.readSnapshot()
        val temp = BatteryFormatters.formatTemperature(snapshot.temperatureC, TemperatureUnit.CELSIUS)
        val isCharging = snapshot.status == BatteryChargeStatus.CHARGING

        tile.state = if (isCharging) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "${snapshot.levelPercent}% · $temp"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isCharging) "Charging" else "BatteryPilot"
        }
        tile.updateTile()
    }
}

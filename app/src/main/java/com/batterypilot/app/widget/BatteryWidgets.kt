package com.batterypilot.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.batterypilot.app.MainActivity
import com.batterypilot.app.R
import com.batterypilot.app.service.battery.BatteryManagerReader
import com.batterypilot.app.util.formatter.BatteryFormatters

object WidgetUpdateHelper {
    fun requestAllUpdates(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            BatteryPercentageWidgetProvider::class.java,
            BatteryTemperatureWidgetProvider::class.java,
            ChargingStatusWidgetProvider::class.java,
            BatteryHealthWidgetProvider::class.java
        )
        providers.forEach { cls ->
            val ids = manager.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    internal fun launchPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun bindMetricWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        label: String,
        value: String,
        subtitle: String
    ) {
        val pi = launchPendingIntent(context)
        widgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_battery_metric).apply {
                setTextViewText(R.id.widget_label, label)
                setTextViewText(R.id.widget_value, value)
                setTextViewText(R.id.widget_subtitle, subtitle)
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}

class BatteryPercentageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = BatteryManagerReader(context).readSnapshot()
        WidgetUpdateHelper.bindMetricWidget(
            context, manager, appWidgetIds,
            label = context.getString(R.string.widget_percentage_name),
            value = "${snapshot.levelPercent}%",
            subtitle = snapshot.status.name.lowercase().replaceFirstChar { it.uppercase() }
        )
    }
}

class BatteryTemperatureWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = BatteryManagerReader(context).readSnapshot()
        WidgetUpdateHelper.bindMetricWidget(
            context, manager, appWidgetIds,
            label = context.getString(R.string.widget_temperature_name),
            value = BatteryFormatters.formatTemperature(snapshot.temperatureC, com.batterypilot.app.domain.model.TemperatureUnit.CELSIUS),
            subtitle = BatteryFormatters.formatVoltage(snapshot.voltageMv)
        )
    }
}

class ChargingStatusWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = BatteryManagerReader(context).readSnapshot()
        val powerStr = snapshot.powerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: snapshot.plugType.name
        WidgetUpdateHelper.bindMetricWidget(
            context, manager, appWidgetIds,
            label = context.getString(R.string.widget_charging_name),
            value = snapshot.status.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() },
            subtitle = "${snapshot.levelPercent}% · $powerStr"
        )
    }
}

class BatteryHealthWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = BatteryManagerReader(context).readSnapshot()
        WidgetUpdateHelper.bindMetricWidget(
            context, manager, appWidgetIds,
            label = context.getString(R.string.widget_health_name),
            value = snapshot.systemHealthLabel,
            subtitle = snapshot.technology ?: "Open app for estimate"
        )
    }
}

package com.batterypilot.app.util.formatter

import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.util.calculator.BatteryCalculators
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object BatteryFormatters {

    fun formatTemperature(tempCelsius: Float?, unit: TemperatureUnit): String {
        if (tempCelsius == null) return "N/A"
        return when (unit) {
            TemperatureUnit.CELSIUS -> String.format(Locale.US, "%.1f °C", tempCelsius)
            TemperatureUnit.FAHRENHEIT -> String.format(
                Locale.US,
                "%.1f °F",
                BatteryCalculators.celsiusToFahrenheit(tempCelsius)
            )
        }
    }

    fun formatVoltage(voltageMv: Int?): String {
        if (voltageMv == null || voltageMv <= 0) return "N/A"
        return String.format(Locale.US, "%.3f V", voltageMv / 1000.0)
    }

    fun formatCurrentMa(currentMa: Double?): String {
        if (currentMa == null) return "N/A"
        val sign = if (currentMa > 0) "+" else if (currentMa < 0) "-" else ""
        return String.format(Locale.US, "%s%.0f mA", sign, abs(currentMa))
    }

    fun formatPowerWatts(powerWatts: Double?): String {
        if (powerWatts == null) return "N/A"
        return String.format(Locale.US, "%.2f W", powerWatts)
    }

    fun formatCapacityMah(capacityMah: Double?): String {
        if (capacityMah == null || capacityMah <= 0.0) return "N/A"
        return String.format(Locale.US, "%.0f mAh", capacityMah)
    }

    fun formatPercent(value: Double?, decimals: Int = 1): String {
        if (value == null) return "N/A"
        return String.format(Locale.US, "%.${decimals}f%%", value)
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0m"
        val totalMinutes = durationMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    fun formatTimestamp(epochMs: Long, pattern: String = "dd MMM yyyy, HH:mm"): String {
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochMs))
    }
}

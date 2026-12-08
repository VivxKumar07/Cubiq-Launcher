/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.utils.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import java.util.Locale

enum class ThermalLevel(val badge: String?) {
    NORMAL(null),
    WARM("WARM"),
    HOT("HOT"),
    CRITICAL("THROTTLE")
}

data class ThermalSnapshot(
    val batteryTempC: Float,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val level: ThermalLevel
) {
    fun formatHudText(): String {
        val tempStr = String.format(Locale.US, "%.1f°C", batteryTempC)
        val badge = level.badge?.let { " $it" } ?: ""
        return "$tempStr • $batteryPercent%$badge"
    }
}

object ThermalMonitor {

    fun classifyLevel(batteryTempC: Float, androidThermalStatus: Int? = null): ThermalLevel {
        if (androidThermalStatus != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when {
                androidThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE -> return ThermalLevel.CRITICAL
                androidThermalStatus == PowerManager.THERMAL_STATUS_MODERATE -> return ThermalLevel.HOT
                androidThermalStatus == PowerManager.THERMAL_STATUS_LIGHT -> return ThermalLevel.WARM
            }
        }
        return when {
            batteryTempC >= 45.5f -> ThermalLevel.CRITICAL
            batteryTempC >= 42.5f -> ThermalLevel.HOT
            batteryTempC >= 39.0f -> ThermalLevel.WARM
            else -> ThermalLevel.NORMAL
        }
    }

    fun read(context: Context): ThermalSnapshot {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempC = tempTenths / 10f

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val androidStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.currentThermalStatus
            }.getOrNull()
        } else {
            null
        }

        return ThermalSnapshot(
            batteryTempC = tempC,
            batteryPercent = pct,
            isCharging = isCharging,
            level = classifyLevel(tempC, androidStatus)
        )
    }
}

/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package me.kavishdevar.librepods.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import me.kavishdevar.librepods.R

internal class CaseBatteryAlert(
    private val context: Context,
    private val preferences: SharedPreferences,
) {
    private val notifications = context.getSystemService(NotificationManager::class.java)

    init {
        notifications.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.case_battery_alert_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
        )
    }

    @Synchronized
    fun onReading(deviceAddress: String, level: Int, charging: Boolean) {
        if (deviceAddress.isBlank() || level !in 0..100) return

        val preferenceKey = "case_battery_alert_sent_$deviceAddress"
        val alreadyWarned = preferences.getBoolean(preferenceKey, false)

        if (level >= REARM_LEVEL && alreadyWarned) {
            preferences.edit { remove(preferenceKey) }
            notifications.cancel(deviceAddress, NOTIFICATION_ID)
        }

        if (level > LOW_LEVEL || charging || alreadyWarned) return
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED || !notifications.areNotificationsEnabled() ||
            notifications.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return

        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
            PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.airpods)
            .setContentTitle(context.getString(R.string.case_battery_alert_title))
            .setContentText(context.getString(R.string.case_battery_alert_body, level))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        notifications.notify(deviceAddress, NOTIFICATION_ID, notification)
        preferences.edit { putBoolean(preferenceKey, true) }
    }

    private companion object {
        const val CHANNEL_ID = "airpods_case_battery_alerts"
        const val NOTIFICATION_ID = 4
        const val LOW_LEVEL = 20
        const val REARM_LEVEL = 30
    }
}

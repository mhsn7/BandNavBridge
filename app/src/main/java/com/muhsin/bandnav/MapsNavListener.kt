package com.muhsin.bandnav

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

class MapsNavListener : NotificationListenerService() {

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn?.packageName != MAPS_PACKAGE) return

        val info = NavParser.parse(sbn.notification.extras) ?: return
        val vibrate = NavParser.shouldVibrate(info.maneuver, info.distanceMeters)
        val channelId = if (vibrate) CHANNEL_ALERT else CHANNEL_SILENT

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(info.title)
            .setContentText(info.body)
            .setAutoCancel(false)
            .setPriority(
                if (vibrate) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_LOW
            )

        if (!vibrate) {
            builder.setOnlyAlertOnce(true)
        }

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn?.packageName != MAPS_PACKAGE) return

        NavParser.reset()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
    }

    companion object {
        const val MAPS_PACKAGE = "com.google.android.apps.maps"
        const val CHANNEL_ALERT = "nav_alert"
        const val CHANNEL_SILENT = "nav_silent"
        const val NOTIFICATION_ID = 1001

        fun createChannels(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val alertChannel = NotificationChannel(
                CHANNEL_ALERT,
                "Navigation Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
            }

            val silentChannel = NotificationChannel(
                CHANNEL_SILENT,
                "Navigation Updates",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                enableVibration(false)
                setSound(null, null)
            }

            manager.createNotificationChannel(alertChannel)
            manager.createNotificationChannel(silentChannel)
        }
    }
}

package com.music.bitchord.ui.screens

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.music.bitchord.R
import java.util.concurrent.atomic.AtomicInteger

/**
 * Posts the "Yo" notification triggered by the "AJSISNSOAJAOAOAPPPAPAPA"
 * setting item, handling Android 13+ notification permissions safely with a
 * Toast fallback if notifications are disabled.
 */
internal object YoNotification {

    private const val CHANNEL_ID = "melali_yo_alerts"
    private val nextId = AtomicInteger(90_000)

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    fun show(context: Context) {
        val message = context.getString(R.string.yo_notification_text)
        val appName = context.getString(R.string.app_name)
        val manager = NotificationManagerCompat.from(context)

        if (hasPermission(context) && manager.areNotificationsEnabled()) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.yo_notification_channel),
                    NotificationManager.IMPORTANCE_HIGH,
                )
                nm.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_logo)
                .setContentTitle(appName)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .build()
            try {
                manager.notify(nextId.incrementAndGet(), notification)
                return
            } catch (_: SecurityException) {
                // Fall through to Toast below.
            }
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

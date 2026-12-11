package com.xtremovibe.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Foreground service (mediaPlayback) that keeps the app process alive while
 * the music page is open in the background or the screen is off.
 *
 * Honest limit: this app has no native player, and the audio of the players
 * embedded in the WebView (Spotify / YouTube) cannot be controlled with a
 * MediaSession. This service keeps the app alive, but it does NOT promise
 * that the audio will keep playing with the screen off — that must be tested
 * on a real Android 17 phone. The "Abrir en Spotify" and "Abrir en YouTube"
 * buttons are the fallback for reliable playback in the native apps.
 * The notification therefore shows no play/pause controls: only "Abrir" and
 * "Detener".
 */
class AudioService : Service() {

    companion object {
        const val CHANNEL_ID = "xtremovibe_playback"
        const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "com.xtremovibe.music.ACTION_STOP"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, AudioService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AudioService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "XtremoVibe Music",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "XtremoVibe Music está abierta"
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    private fun actionIntent(action: String): PendingIntent {
        val intent = Intent(this, AudioService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("XtremoVibe Music")
            .setContentText("Luis Raúl Rodríguez · XtremoVibe")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                NotificationCompat.Action(
                    R.drawable.ic_notification,
                    "Abrir",
                    openIntent
                )
            )
            .addAction(
                NotificationCompat.Action(R.drawable.ic_stop, "Detener", actionIntent(ACTION_STOP))
            )
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

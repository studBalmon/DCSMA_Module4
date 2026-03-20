package com.example.myapplication6

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import android.util.Log

class TimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null
    private var remainingSeconds = 0

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        Log.d(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val seconds = intent?.getIntExtra(EXTRA_SECONDS, 0) ?: 0
        if (seconds <= 0) {
            stopSelf()
            return START_NOT_STICKY
        }

        remainingSeconds = seconds

        // Для Android 14+ указываем тип foreground-сервиса
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) { // Android 14
            startForeground(
                NOTIFICATION_ID, buildNotification(remainingSeconds),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST or ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification(remainingSeconds))
        }

        timerRunnable = object : Runnable {
            override fun run() {
                remainingSeconds--
                val manager = getSystemService(NotificationManager::class.java)

                if (remainingSeconds > 0) {
                    val notification = buildNotification(remainingSeconds)
                    manager.notify(NOTIFICATION_ID, notification)
                    handler.postDelayed(this, 1000)
                } else {
                    val completionNotification =
                        NotificationCompat.Builder(this@TimerService, CHANNEL_ID)
                            .setContentTitle("Таймер завершён!")
                            .setContentText("Время вышло")
                            .setSmallIcon(android.R.drawable.ic_dialog_info)
                            .setAutoCancel(true)
                            .build()

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        startForeground(
                            NOTIFICATION_ID, completionNotification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST or ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, completionNotification)
                    }

                    // даём системе время показать уведомление перед остановкой
                    handler.postDelayed({ stopSelf() }, 500)
                }
            }
        }
        handler.postDelayed(timerRunnable!!, 1000)

        Log.d(TAG, "Timer started for $seconds seconds")
        return START_NOT_STICKY
    }

    private fun buildNotification(seconds: Int): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Таймер работает")
            .setContentText("Осталось $seconds секунд")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun showCompletionNotification() {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Таймер завершён!")
            .setContentText("Время вышло")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Timer Channel",
                NotificationManager.IMPORTANCE_HIGH // было LOW → меняем на HIGH
            ).apply {
                description = "Канал для уведомлений таймера"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        timerRunnable?.let { handler.removeCallbacks(it) }
        super.onDestroy()
        Log.d(TAG, "Service destroyed")
    }

    companion object {
        const val TAG = "TimerService"
        const val CHANNEL_ID = "timer_channel"
        const val NOTIFICATION_ID = 1
        const val EXTRA_SECONDS = "extra_seconds"
    }
}
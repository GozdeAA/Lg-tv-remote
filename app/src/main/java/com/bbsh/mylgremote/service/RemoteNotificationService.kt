package com.bbsh.mylgremote.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.bbsh.mylgremote.MainActivity
import com.bbsh.mylgremote.R
import com.bbsh.mylgremote.container
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Ongoing notification with power and volume keys. Keeps the TV connection open while running. */
class RemoteNotificationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
        )
        container.repository.acquire()
        _running.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (val action = intent?.action) {
            ACTION_STOP -> stopSelf()
            null -> Unit
            else -> runCatching { QuickCommand.valueOf(action) }.getOrNull()?.let { cmd ->
                val c = container
                c.scope.launch { c.repository.run(cmd, c.scope) }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        container.repository.release()
        _running.value = false
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun commandIntent(cmd: QuickCommand): PendingIntent = PendingIntent.getService(
        this, cmd.ordinal,
        Intent(this, RemoteNotificationService::class.java).setAction(cmd.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_tv)
        .setContentTitle(getString(R.string.app_name))
        .setOngoing(true)
        .setSilent(true)
        .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        .setCustomContentView(
            RemoteViews(packageName, R.layout.notification_remote).apply {
                setOnClickPendingIntent(R.id.btn_power, commandIntent(QuickCommand.POWER))
                setOnClickPendingIntent(R.id.btn_vol_down, commandIntent(QuickCommand.VOLUME_DOWN))
                setOnClickPendingIntent(R.id.btn_mute, commandIntent(QuickCommand.MUTE))
                setOnClickPendingIntent(R.id.btn_vol_up, commandIntent(QuickCommand.VOLUME_UP))
            },
        )
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        .build()

    companion object {
        private const val CHANNEL_ID = "remote"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "STOP"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, RemoteNotificationService::class.java))

        fun stop(context: Context) {
            context.stopService(Intent(context, RemoteNotificationService::class.java))
        }
    }
}

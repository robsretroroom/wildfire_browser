package app.hearth.wildfire

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/** While something loads, Android keeps Wildfire going in the background, and a notification says so. It ends by itself when nothing loads any more. */
class DownloadService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val look = object : Runnable {
        override fun run() {
            if (!Downloads.busy) { end(); return }
            runCatching { getSystemService(NotificationManager::class.java)?.notify(ID, notice(this@DownloadService)) }
            main.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android wants the notification at once, also when the download ended in the meantime
        runCatching { ServiceCompat.startForeground(this, ID, notice(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) }
        main.removeCallbacks(look)
        look.run()
        return START_NOT_STICKY
    }

    /** Android 15 ends it after six hours a day: what is loaded stays, and "Continue" goes on. */
    override fun onTimeout(startId: Int, fgsType: Int) { Downloads.pauseAll(Prefs(this)); end() }

    override fun onDestroy() { main.removeCallbacks(look); super.onDestroy() }

    private fun end() {
        main.removeCallbacks(look)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ID = 41
        private const val CHANNEL = "downloads"

        /** From the background Android may refuse: then the download goes on as long as Wildfire does. */
        fun start(ctx: Context) { runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, DownloadService::class.java)) } }

        /** One notification for all: the file and how far it is, or how many load. */
        fun notice(ctx: Context): Notification {
            ctx.getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW))
            val list = Downloads.items.filter { it.state == DState.RUNNING || it.state == DState.WAITING }
            val one = list.singleOrNull()
            val known = list.isNotEmpty() && list.all { it.total > 0 }
            val part = if (known) (list.sumOf { it.done } * 100 / list.sumOf { it.total }).toInt().coerceIn(0, 100) else 0
            val open = PendingIntent.getActivity(
                ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            return NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(one?.name ?: if (list.isEmpty()) "Downloads" else "${list.size} downloads")
                .setContentText(one?.line ?: if (list.isNotEmpty() && list.all { it.state == DState.WAITING }) "Waiting for the connection" else if (known) "$part%" else "")
                .setProgress(100, part, !known).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).build()
        }
    }
}

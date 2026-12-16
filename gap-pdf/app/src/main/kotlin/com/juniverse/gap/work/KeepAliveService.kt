package com.juniverse.gap.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.juniverse.gap.MainActivity
import com.juniverse.gap.R
import java.util.concurrent.atomic.AtomicInteger

/**
 * Keeps the app alive while a long operation (for example, the OCR of a big document) runs: a foreground service
 * with a notification and a partial wake lock, so Android does not kill the process or pause the CPU when the user
 * leaves the app or the screen turns off. The work itself keeps running where it was; this service only protects it.
 *
 * Use [begin] when an operation starts and [end] when it finishes, whatever the result.
 *
 * @author Java Universe
 */
class KeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    /**
     * Nothing binds to this service.
     *
     * @param intent the intent used to bind
     * @return always null
     */
    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Shows the notification, which turns the service into a foreground service, and takes the wake lock.
     *
     * @param intent carries the name of the operation
     * @param flags the delivery flags
     * @param startId the identifier of this start request
     * @return [START_NOT_STICKY]: if the process dies the operation is lost anyway, so it is not restarted
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val operation = intent?.getStringExtra(EXTRA_OPERATION).orEmpty()
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(operation), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (wakeLock == null) {
            val power = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gap:keep-alive")
                .apply { acquire(WAKE_LOCK_TIMEOUT_MS) }
        }
        return START_NOT_STICKY
    }

    /**
     * Android 15 limits how long a data-sync foreground service may run; when the limit is reached it must stop.
     *
     * @param startId the identifier of the start request
     * @param fgsType the type of the foreground service
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    /** Releases the wake lock. */
    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        super.onDestroy()
    }

    /**
     * Builds the notification, creating its channel the first time.
     *
     * @param operation the name of the running operation
     * @return the notification
     */
    private fun buildNotification(operation: String): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.processing_channel_name), NotificationManager.IMPORTANCE_LOW)
                .apply { description = getString(R.string.processing_channel_description) },
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.processing_title))
            .setContentText(getString(R.string.processing_text, operation))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(0, 0, true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "processing"
        private const val NOTIFICATION_ID = 1001
        private const val EXTRA_OPERATION = "operation"

        /** The wake lock is released by itself after this time, even if [end] is never called. */
        private const val WAKE_LOCK_TIMEOUT_MS = 2L * 60 * 60 * 1000

        /** Operations in progress; the service stops when the last one ends. */
        private val running = AtomicInteger()

        /**
         * Starts protecting an operation. It never fails: if Android refuses to start the service, the operation
         * simply runs without protection.
         *
         * @param context any context
         * @param operation the name shown in the notification
         */
        fun begin(context: Context, operation: String) {
            running.incrementAndGet()
            runCatching {
                val intent = Intent(context, KeepAliveService::class.java).putExtra(EXTRA_OPERATION, operation)
                ContextCompat.startForegroundService(context, intent)
            }
        }

        /**
         * Stops protecting an operation; the service stops when no operation is left.
         *
         * @param context any context
         */
        fun end(context: Context) {
            if (running.updateAndGet { (it - 1).coerceAtLeast(0) } == 0) {
                context.stopService(Intent(context, KeepAliveService::class.java))
            }
        }
    }
}

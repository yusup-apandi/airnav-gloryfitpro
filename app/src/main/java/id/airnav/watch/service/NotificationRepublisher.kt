package id.airnav.watch.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.airnav.watch.R
import id.airnav.watch.model.ArrowStyle
import id.airnav.watch.model.FormattedNotification
import id.airnav.watch.model.Maneuver
import id.airnav.watch.ui.MainActivity

/**
 * Publishes regular (non-ongoing) high-importance notifications with rotating tags
 * so companion apps like GloryFitPro treat every new maneuver as a fresh watch alert.
 */
object NotificationRepublisher {
    const val CHANNEL_ID = "airnav_turns_v1"
    private const val NOTIFICATION_ID = 4201
    private var lastPostedTag: String? = null
    private var manualCounter = 0

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Petunjuk Arah Navigasi",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi belokan Google Maps untuk diteruskan ke smartwatch melalui GloryFitPro."
                    enableVibration(true)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasPostPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun publish(
        context: Context,
        formatted: FormattedNotification,
        tagIndex: Int,
        cancelPrevious: Boolean
    ): Boolean {
        if (!hasPostPermission(context)) return false
        ensureChannel(context)

        val nm = NotificationManagerCompat.from(context)
        if (cancelPrevious) {
            lastPostedTag?.let { oldTag ->
                nm.cancel(oldTag, NOTIFICATION_ID)
            }
        }

        val freshTag = "airnav-$tagIndex"
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nav_notification)
            .setContentTitle(formatted.title)
            .setContentText(formatted.body.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(formatted.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setOngoing(false)
            .setOnlyAlertOnce(false)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            nm.notify(freshTag, NOTIFICATION_ID, notification)
            lastPostedTag = freshTag
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun sendTestProbe(context: Context, style: ArrowStyle, cancelPrevious: Boolean): FormattedNotification? {
        manualCounter += 1
        val glyph = Maneuver.TURN_RIGHT.glyphFor(style)
        val formatted = FormattedNotification(
            title = "$glyph 200 m",
            body = "Sudirman (Tes AirNav)\n12 mnt • Tiba 14:25",
            maneuver = Maneuver.TURN_RIGHT,
            reason = "Tes notifikasi"
        )
        val ok = publish(context, formatted, 10_000 + manualCounter, cancelPrevious)
        return if (ok) formatted else null
    }

    fun sendGlyphMatrixTest(context: Context, style: ArrowStyle, cancelPrevious: Boolean): FormattedNotification? {
        manualCounter += 1
        val line1 = when (style) {
            ArrowStyle.EMOJI -> "⬆ ↗ ↖ ➡ ⬅ ⬇"
            ArrowStyle.UNICODE -> "↑ ↗ ↖ → ← ↺"
            ArrowStyle.TEXT -> "[LURUS] [KANAN] [KIRI]"
        }
        val line2 = "Cek font di Citijungle GPS Air"
        val formatted = FormattedNotification(
            title = "Tes Panah (${style.label})",
            body = "$line1\n$line2",
            maneuver = Maneuver.STRAIGHT,
            reason = "Tes glyph"
        )
        val ok = publish(context, formatted, 20_000 + manualCounter, cancelPrevious)
        return if (ok) formatted else null
    }

    fun cancelAll(context: Context) {
        val nm = NotificationManagerCompat.from(context)
        lastPostedTag?.let { nm.cancel(it, NOTIFICATION_ID) }
        nm.cancelAll()
        lastPostedTag = null
    }
}

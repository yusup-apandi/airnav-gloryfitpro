package id.airnav.watch.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import id.airnav.watch.R
import id.airnav.watch.core.NotificationFormatter
import id.airnav.watch.data.RelayState
import id.airnav.watch.model.ArrowStyle
import id.airnav.watch.model.Maneuver
import id.airnav.watch.model.NavSettings
import id.airnav.watch.model.ParsedNavigation
import id.airnav.watch.ui.MainActivity

/**
 * Publishes live turn-by-turn guidance as active MediaSession metadata ("Now Playing")
 * so Citijungle GPS Air's Music Control screen stays on standby permanently with zero buzz spam.
 */
object MediaBridge {
    private const val CHANNEL_ID = "airnav_media_silent_v1"
    private const val MEDIA_NOTIFICATION_ID = 4202
    private const val MIN_DISTANCE_UPDATE_MS = 1_500L

    private var mediaSession: MediaSession? = null
    private var lastTitle: String? = null
    private var lastArtist: String? = null
    private var lastManeuverKey: String? = null
    private var lastUpdateMs: Long = 0L
    private var testIndex: Int = 0
    private var isActiveSession: Boolean = false

    fun isActive(): Boolean = isActiveSession

    fun updateNavigation(
        context: Context,
        nav: ParsedNavigation,
        settings: NavSettings
    ) {
        if (!settings.enabled || !settings.musicModeEnabled) {
            if (isActiveSession) clear(context)
            return
        }

        val (title, artist) = NotificationFormatter.formatMusic(nav, settings)
        val now = SystemClock.elapsedRealtime()
        val maneuverChanged = nav.maneuverKey != lastManeuverKey

        if (!maneuverChanged && title == lastTitle && artist == lastArtist) return
        if (!maneuverChanged && (now - lastUpdateMs) < MIN_DISTANCE_UPDATE_MS) return

        publish(context, title, artist)
        lastTitle = title
        lastArtist = artist
        lastManeuverKey = nav.maneuverKey
        lastUpdateMs = now
        RelayState.onMusicUpdated(title, artist)
    }

    fun sendTestSample(context: Context, style: ArrowStyle): Pair<String, String> {
        val samples = listOf(
            Maneuver.TURN_RIGHT to ("200 m • Sudirman" to "12 mnt • 14:25"),
            Maneuver.TURN_LEFT to ("80 m • Thamrin" to "10 mnt • 14:25"),
            Maneuver.U_TURN to ("50 m • Putar balik" to "8 mnt • 14:25"),
            Maneuver.STRAIGHT to ("1,2 km • Gatot Subroto" to "6 mnt • 14:25")
        )
        val (maneuver, pair) = samples[testIndex % samples.size]
        testIndex += 1
        val title = "${maneuver.glyphFor(style)} ${pair.first}"
        val artist = pair.second
        publish(context, title, artist)
        lastTitle = title
        lastArtist = artist
        lastManeuverKey = "TEST|$testIndex"
        lastUpdateMs = SystemClock.elapsedRealtime()
        RelayState.onMusicUpdated(title, artist)
        return title to artist
    }

    private fun publish(context: Context, title: String, artist: String) {
        val appContext = context.applicationContext
        ensureSilentChannel(appContext)

        val session = mediaSession ?: MediaSession(appContext, "AirNavMedia").also { created ->
            created.setCallback(object : MediaSession.Callback() {
                override fun onSkipToNext() {
                    // Allow tapping Next on watch to cycle sample during testing
                    val lastT = lastTitle ?: return
                    val lastA = lastArtist ?: ""
                    setMetadataAndState(created, lastT, lastA)
                }

                override fun onPause() {
                    // Keep session alive unless user explicitly stops from app or ends navigation
                    val lastT = lastTitle ?: return
                    val lastA = lastArtist ?: ""
                    setMetadataAndState(created, lastT, lastA)
                }

                override fun onPlay() {
                    val lastT = lastTitle ?: return
                    val lastA = lastArtist ?: ""
                    setMetadataAndState(created, lastT, lastA)
                }
            })
            mediaSession = created
        }

        setMetadataAndState(session, title, artist)
        session.isActive = true
        isActiveSession = true
        postSilentMediaNotification(appContext, session, title, artist)
    }

    private fun setMetadataAndState(session: MediaSession, title: String, artist: String) {
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "AirNav")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, 60_000L)
            .build()
        session.setMetadata(metadata)

        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS

        val state = PlaybackState.Builder()
            .setActions(actions)
            .setState(PlaybackState.STATE_PLAYING, 0L, 1.0f, SystemClock.elapsedRealtime())
            .build()
        session.setPlaybackState(state)
    }

    private fun ensureSilentChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "AirNav Mode Layar Musik",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Menjaga sesi media aktif agar layar Musik di smartwatch menampilkan arah navigasi."
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun postSilentMediaNotification(
        context: Context,
        session: MediaSession,
        title: String,
        artist: String
    ) {
        if (!NotificationRepublisher.hasPostPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nav_notification)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken))
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(MEDIA_NOTIFICATION_ID, notification)
        }
    }

    fun clear(context: Context) {
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        isActiveSession = false
        lastTitle = null
        lastArtist = null
        lastManeuverKey = null
        lastUpdateMs = 0L
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(MEDIA_NOTIFICATION_ID)
        }
        RelayState.onMusicCleared()
    }
}

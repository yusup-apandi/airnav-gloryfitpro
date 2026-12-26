package id.airnav.watch.service

import android.app.Notification
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import id.airnav.watch.core.MapsNotificationParser
import id.airnav.watch.core.NavigationRelayEngine
import id.airnav.watch.data.RelayState
import id.airnav.watch.data.SettingsStore
import id.airnav.watch.model.ParsedNavigation
import id.airnav.watch.model.RawMapsNotification
import id.airnav.watch.model.RelayDecision

class MapsNotificationListener : NotificationListenerService() {

    private val engine = NavigationRelayEngine()
    private val refreshHandler = Handler(Looper.getMainLooper())
    private var lastActiveNavigation: ParsedNavigation? = null

    private val standbyTick = object : Runnable {
        override fun run() {
            val activeNav = lastActiveNavigation ?: return
            val settings = SettingsStore.settings.value
            if (settings.enabled && settings.notificationModeEnabled && settings.standbyRefreshSeconds > 0) {
                val refreshedNav = activeNav.copy(timestampMs = System.currentTimeMillis())
                val decision = engine.triggerStandbyRefresh(refreshedNav, settings)
                if (decision != null) {
                    val posted = NotificationRepublisher.publish(
                        context = this@MapsNotificationListener,
                        formatted = decision.notification,
                        tagIndex = decision.tagIndex,
                        cancelPrevious = settings.cancelPreviousNotification
                    )
                    if (posted) {
                        RelayState.onPublished(decision.notification, decision.notification.reason)
                    }
                }
            }
            refreshHandler.postDelayed(this, STANDBY_CHECK_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        SettingsStore.init(this)
        NotificationRepublisher.ensureChannel(this)
    }

    override fun onDestroy() {
        stopStandbyLoop()
        MediaBridge.clear(this)
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        SettingsStore.init(this)
        RelayState.setListenerConnected(true)
        // Check if Google Maps is already navigating when listener connects
        runCatching {
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName == MapsNotificationParser.GOOGLE_MAPS_PACKAGE) {
                    handleNotification(sbn)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        stopStandbyLoop()
        MediaBridge.clear(this)
        RelayState.setListenerConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName != MapsNotificationParser.GOOGLE_MAPS_PACKAGE) return
        handleNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName != MapsNotificationParser.GOOGLE_MAPS_PACKAGE) return
        val category = sbn.notification?.category?.lowercase().orEmpty()
        val channel = sbn.notification?.channelId?.lowercase().orEmpty()
        if (category == "navigation" || channel.contains("foreground") || channel.contains("navigation")) {
            stopStandbyLoop()
            MediaBridge.clear(this)
            engine.reset()
            RelayState.onNavigationEnded()
        }
    }

    private fun startStandbyLoop() {
        refreshHandler.removeCallbacks(standbyTick)
        refreshHandler.postDelayed(standbyTick, STANDBY_CHECK_INTERVAL_MS)
    }

    private fun stopStandbyLoop() {
        lastActiveNavigation = null
        refreshHandler.removeCallbacks(standbyTick)
    }

    private fun handleNotification(sbn: StatusBarNotification) {
        SettingsStore.init(this)
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: Bundle.EMPTY

        val (firstSegLen, totalSegLen) = extractProgressSegments(extras)
        val progress = if (extras.containsKey(Notification.EXTRA_PROGRESS)) {
            extras.getInt(Notification.EXTRA_PROGRESS, -1).takeIf { it >= 0 }
        } else {
            null
        }

        val raw = RawMapsNotification(
            packageName = sbn.packageName,
            channelId = notification.channelId,
            category = notification.category,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString(),
            isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0,
            progress = progress,
            firstSegmentLength = firstSegLen,
            totalSegmentLength = totalSegLen,
            timestampMs = System.currentTimeMillis()
        )

        if (!MapsNotificationParser.isMapsNavigationNotification(raw)) return

        val settings = SettingsStore.settings.value
        val parsed = MapsNotificationParser.parse(raw, settings)
        if (parsed == null) {
            if (settings.includeDebugLog) {
                RelayState.log(
                    "RAW",
                    "Notif Maps diabaikan",
                    "title=${raw.title} | text=${raw.text} | sub=${raw.subText}"
                )
            }
            return
        }

        val wasInactive = lastActiveNavigation == null
        lastActiveNavigation = parsed
        if (wasInactive) startStandbyLoop()

        RelayState.onNavigationParsed(parsed)

        // Update Music Control screen (standby mode) silently in real time
        MediaBridge.updateNavigation(this, parsed, settings)

        if (!settings.notificationModeEnabled) {
            return
        }

        val rawSummary = "ch=${raw.channelId} prog=${raw.progress}/${raw.firstSegmentLength} | " +
            "t='${raw.title}' x='${raw.text}' sub='${raw.subText}'"

        when (val decision = engine.evaluate(parsed, settings)) {
            is RelayDecision.Publish -> {
                val posted = NotificationRepublisher.publish(
                    context = this,
                    formatted = decision.notification,
                    tagIndex = decision.tagIndex,
                    cancelPrevious = settings.cancelPreviousNotification
                )
                if (posted) {
                    RelayState.onPublished(decision.notification, "${decision.notification.reason} | $rawSummary")
                } else {
                    RelayState.log("WARN", "Gagal kirim notif (cek izin POST_NOTIFICATIONS)")
                }
            }
            is RelayDecision.Suppress -> {
                RelayState.onSuppressed(decision.reason, rawSummary)
            }
            RelayDecision.Ignore -> Unit
        }
    }

    /**
     * Android 16 ProgressStyle stores route segment lengths in "android.progressSegments"
     * as Bundle/Parcelable objects exposing getLength(). Safe across Android 8–16 via reflection.
     */
    private fun extractProgressSegments(extras: Bundle): Pair<Int?, Int?> {
        return try {
            @Suppress("DEPRECATION")
            val rawObj = extras.get("android.progressSegments") ?: return null to null
            val list: List<*> = when (rawObj) {
                is List<*> -> rawObj
                is Array<*> -> rawObj.toList()
                else -> return null to null
            }
            if (list.isEmpty()) return null to null

            val lengths = list.mapNotNull { item ->
                when (item) {
                    is Bundle -> item.getInt("length", -1).takeIf { it >= 0 }
                    null -> null
                    else -> {
                        val method = item.javaClass.methods.firstOrNull {
                            it.name == "getLength" && it.parameterCount == 0
                        }
                        val value = method?.invoke(item)
                        when (value) {
                            is Int -> value.takeIf { it >= 0 }
                            is Long -> value.toInt().takeIf { it >= 0 }
                            else -> null
                        }
                    }
                }
            }
            if (lengths.isEmpty()) null to null
            else lengths.first() to lengths.sum()
        } catch (_: Throwable) {
            null to null
        }
    }

    companion object {
        private const val STANDBY_CHECK_INTERVAL_MS = 2_000L
    }
}

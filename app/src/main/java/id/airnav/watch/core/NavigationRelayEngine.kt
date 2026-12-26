package id.airnav.watch.core

import id.airnav.watch.model.Maneuver
import id.airnav.watch.model.NavSettings
import id.airnav.watch.model.ParsedNavigation
import id.airnav.watch.model.RelayDecision

/**
 * Pure state machine that filters noisy Google Maps updates so GloryFitPro
 * forwards crisp, actionable turn notifications without buzzing every second.
 */
class NavigationRelayEngine {

    private var lastPublishedKey: String? = null
    private var lastDistanceMeters: Int? = null
    private var preTurnAlertSentForKey: String? = null
    private var arrivingSent: Boolean = false
    private var tagCounter: Int = 0
    private var lastPublishTimeMs: Long = 0L

    fun evaluate(nav: ParsedNavigation, settings: NavSettings): RelayDecision {
        if (!settings.enabled) {
            return RelayDecision.Suppress("Relay nonaktif", nav)
        }

        // Guard against Google Maps emitting fake "Arriving" cards at route start
        if (nav.maneuver == Maneuver.ARRIVING) {
            val routeLeft = nav.remainingRouteMeters
            val turnLeft = nav.distanceToTurnMeters
            val tooFarForArrival =
                (routeLeft != null && routeLeft > ARRIVAL_MAX_ROUTE_METERS) ||
                    (turnLeft != null && turnLeft > ARRIVAL_MAX_TURN_METERS)
            if (tooFarForArrival) {
                return RelayDecision.Suppress(
                    "Sinyal tiba palsu (sisa ${routeLeft ?: turnLeft} m)",
                    nav
                )
            }
            if (arrivingSent) {
                return RelayDecision.Suppress("Notifikasi tiba sudah dikirim", nav)
            }
            arrivingSent = true
            return publish(nav, settings, "Tiba di tujuan")
        } else {
            arrivingSent = false
        }

        val currentKey = nav.maneuverKey
        val dist = nav.distanceToTurnMeters

        // New maneuver or street change -> always notify immediately (with tiny duplicate cooldown)
        if (currentKey != lastPublishedKey) {
            val isVeryQuickFlip = (nav.timestampMs - lastPublishTimeMs) in 0 until MIN_MANEUVER_COOLDOWN_MS &&
                lastPublishedKey != null
            if (isVeryQuickFlip) {
                return RelayDecision.Suppress("Jeda anti-spam (<1.2 dtk)", nav)
            }

            // If this maneuver already started inside the pre-turn window, mark pre-turn as sent
            // so we don't fire twice in a row.
            preTurnAlertSentForKey = if (
                settings.preTurnAlertMeters > 0 &&
                dist != null &&
                dist <= settings.preTurnAlertMeters
            ) {
                currentKey
            } else {
                null
            }

            return publish(nav, settings, "Manuver baru")
        }

        // Same maneuver: apply anti-jitter filter for sudden absurd GPS distance spikes
        val prevDist = lastDistanceMeters
        if (prevDist != null && dist != null) {
            if (prevDist < 500 && dist > 2000 && dist > prevDist * 8) {
                return RelayDecision.Suppress("Filter jitter (${prevDist}m → ${dist}m)", nav)
            }
        }

        // Single pre-turn milestone ping (e.g., entering <= 150 m)
        val threshold = settings.preTurnAlertMeters
        if (
            threshold > 0 &&
            dist != null &&
            dist <= threshold &&
            preTurnAlertSentForKey != currentKey
        ) {
            preTurnAlertSentForKey = currentKey
            return publish(nav, settings, "Pra-belok ≤${threshold} m")
        }

        // Optional standby auto-refresh: re-pop the current instruction so it stays visible longer
        // on RTOS watches whose notification popup times out after a few seconds.
        val refreshSec = settings.standbyRefreshSeconds
        if (refreshSec > 0 && lastPublishTimeMs > 0L) {
            val elapsedMs = nav.timestampMs - lastPublishTimeMs
            if (elapsedMs >= refreshSec * 1000L) {
                return publish(nav, settings, "Standby refresh (${refreshSec}s)")
            }
        }

        // Keep last observed distance without triggering a buzz
        if (dist != null) {
            lastDistanceMeters = dist
        }

        return RelayDecision.Suppress("Update jarak saja (tanpa getar)", nav)
    }

    fun triggerStandbyRefresh(nav: ParsedNavigation, settings: NavSettings): RelayDecision.Publish? {
        if (!settings.enabled || settings.standbyRefreshSeconds <= 0) return null
        val elapsedMs = nav.timestampMs - lastPublishTimeMs
        if (elapsedMs < settings.standbyRefreshSeconds * 1000L) return null
        return publish(nav, settings, "Standby refresh (${settings.standbyRefreshSeconds}s)")
    }

    fun reset() {
        lastPublishedKey = null
        lastDistanceMeters = null
        preTurnAlertSentForKey = null
        arrivingSent = false
        lastPublishTimeMs = 0L
    }

    private fun publish(
        nav: ParsedNavigation,
        settings: NavSettings,
        reason: String
    ): RelayDecision.Publish {
        lastPublishedKey = nav.maneuverKey
        lastDistanceMeters = nav.distanceToTurnMeters
        lastPublishTimeMs = nav.timestampMs
        tagCounter += 1
        val formatted = NotificationFormatter.format(nav, settings, reason)
        return RelayDecision.Publish(
            notification = formatted,
            navigation = nav,
            tagIndex = tagCounter
        )
    }

    companion object {
        const val ARRIVAL_MAX_ROUTE_METERS = 120
        const val ARRIVAL_MAX_TURN_METERS = 80
        const val MIN_MANEUVER_COOLDOWN_MS = 1200L
    }
}

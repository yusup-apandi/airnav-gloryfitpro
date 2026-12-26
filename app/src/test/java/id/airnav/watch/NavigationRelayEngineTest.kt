package id.airnav.watch

import id.airnav.watch.core.NavigationRelayEngine
import id.airnav.watch.model.Maneuver
import id.airnav.watch.model.NavSettings
import id.airnav.watch.model.ParsedNavigation
import id.airnav.watch.model.RelayDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRelayEngineTest {

    private fun sampleNav(
        maneuver: Maneuver = Maneuver.TURN_RIGHT,
        street: String = "Sudirman",
        dist: Int? = 500,
        remaining: Int? = 3000,
        ts: Long = 10_000L
    ) = ParsedNavigation(
        maneuver = maneuver,
        rawInstruction = "$maneuver $street",
        streetName = street,
        distanceToTurnMeters = dist,
        remainingRouteMeters = remaining,
        etaText = "12 mnt • Tiba 14:25",
        timestampMs = ts
    )

    @Test
    fun publishesNewManeuverAndSuppressesRoutineDistanceTicks() {
        val engine = NavigationRelayEngine()
        val settings = NavSettings(preTurnAlertMeters = 150)

        val d1 = engine.evaluate(sampleNav(dist = 600, ts = 1_000), settings)
        assertTrue(d1 is RelayDecision.Publish)
        assertEquals(1, (d1 as RelayDecision.Publish).tagIndex)

        val d2 = engine.evaluate(sampleNav(dist = 520, ts = 3_000), settings)
        assertTrue(d2 is RelayDecision.Suppress)

        val d3 = engine.evaluate(sampleNav(dist = 310, ts = 5_000), settings)
        assertTrue(d3 is RelayDecision.Suppress)
    }

    @Test
    fun firesSinglePreTurnAlertWhenCrossingThreshold() {
        val engine = NavigationRelayEngine()
        val settings = NavSettings(preTurnAlertMeters = 150)

        assertTrue(engine.evaluate(sampleNav(dist = 400, ts = 1_000), settings) is RelayDecision.Publish)
        assertTrue(engine.evaluate(sampleNav(dist = 200, ts = 3_000), settings) is RelayDecision.Suppress)

        val preTurn = engine.evaluate(sampleNav(dist = 140, ts = 5_000), settings)
        assertTrue(preTurn is RelayDecision.Publish)
        assertEquals("Pra-belok ≤150 m", (preTurn as RelayDecision.Publish).notification.reason)

        // Should NOT fire again for the same maneuver
        assertTrue(engine.evaluate(sampleNav(dist = 80, ts = 7_000), settings) is RelayDecision.Suppress)
    }

    @Test
    fun doesNotDoubleBuzzWhenManeuverStartsInsidePreTurnWindow() {
        val engine = NavigationRelayEngine()
        val settings = NavSettings(preTurnAlertMeters = 150)

        assertTrue(engine.evaluate(sampleNav(dist = 100, ts = 1_000), settings) is RelayDecision.Publish)
        assertTrue(engine.evaluate(sampleNav(dist = 60, ts = 3_000), settings) is RelayDecision.Suppress)
    }

    @Test
    fun blocksFakeArrivingAlertAtRouteStart() {
        val engine = NavigationRelayEngine()
        val settings = NavSettings()

        val fake = engine.evaluate(
            sampleNav(maneuver = Maneuver.ARRIVING, street = "Tujuan", dist = 40, remaining = 5_000, ts = 1_000),
            settings
        )
        assertTrue(fake is RelayDecision.Suppress)

        val real = engine.evaluate(
            sampleNav(maneuver = Maneuver.ARRIVING, street = "Tujuan", dist = 30, remaining = 45, ts = 5_000),
            settings
        )
        assertTrue(real is RelayDecision.Publish)
    }

    @Test
    fun filtersSuddenGpsDistanceJitter() {
        val engine = NavigationRelayEngine()
        val settings = NavSettings(preTurnAlertMeters = 150)

        assertTrue(engine.evaluate(sampleNav(dist = 180, ts = 1_000), settings) is RelayDecision.Publish)
        val glitch = engine.evaluate(sampleNav(dist = 42_000, ts = 3_000), settings)
        assertTrue(glitch is RelayDecision.Suppress)
        assertTrue((glitch as RelayDecision.Suppress).reason.contains("jitter"))
    }

    @Test
    fun standbyRefreshRePublishesAfterInterval() {
        val engine = NavigationRelayEngine()
        val settings = NavSettings(preTurnAlertMeters = 0, standbyRefreshSeconds = 15)

        assertTrue(engine.evaluate(sampleNav(dist = 600, ts = 1_000), settings) is RelayDecision.Publish)
        // Too early (10s elapsed)
        assertTrue(engine.triggerStandbyRefresh(sampleNav(dist = 600, ts = 11_000), settings) == null)
        // Elapsed 15s -> triggers refresh
        val refresh = engine.triggerStandbyRefresh(sampleNav(dist = 600, ts = 16_000), settings)
        assertTrue(refresh != null)
        assertEquals("Standby refresh (15s)", refresh!!.notification.reason)
        // Also works via evaluate()
        assertTrue(engine.evaluate(sampleNav(dist = 500, ts = 20_000), settings) is RelayDecision.Suppress)
        assertTrue(engine.evaluate(sampleNav(dist = 450, ts = 31_000), settings) is RelayDecision.Publish)
    }
}

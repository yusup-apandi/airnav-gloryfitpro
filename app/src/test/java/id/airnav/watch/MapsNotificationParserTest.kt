package id.airnav.watch

import id.airnav.watch.core.ManeuverClassifier
import id.airnav.watch.core.MapsNotificationParser
import id.airnav.watch.core.NotificationFormatter
import id.airnav.watch.model.ArrowStyle
import id.airnav.watch.model.Maneuver
import id.airnav.watch.model.NavSettings
import id.airnav.watch.model.RawMapsNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MapsNotificationParserTest {

    @Test
    fun parsesIndonesianClassicTurnRightNotification() {
        val raw = RawMapsNotification(
            packageName = MapsNotificationParser.GOOGLE_MAPS_PACKAGE,
            channelId = "1_foreground_1",
            category = "navigation",
            title = "200 m - Belok kanan ke Jl. Jend. Sudirman",
            text = null,
            bigText = null,
            subText = "12 mnt • 4,2 km • Tiba 14:25",
            infoText = null,
            isOngoing = true
        )

        val parsed = MapsNotificationParser.parse(raw, NavSettings(stripJalanPrefix = true))
        assertNotNull(parsed)
        assertEquals(Maneuver.TURN_RIGHT, parsed!!.maneuver)
        assertEquals(200, parsed.distanceToTurnMeters)
        assertEquals("Jend. Sudirman", parsed.streetName)
        assertEquals(4200, parsed.remainingRouteMeters)
        assertEquals("12 mnt • Tiba 14:25", parsed.etaText)
    }

    @Test
    fun parsesAndroid16ProgressStyleDistance() {
        val raw = RawMapsNotification(
            packageName = MapsNotificationParser.GOOGLE_MAPS_PACKAGE,
            channelId = "1_foreground_1",
            category = "navigation",
            title = "Belok kiri ke Jl. Thamrin",
            text = null,
            bigText = null,
            subText = "8 mnt • Tiba 09:42",
            infoText = null,
            isOngoing = true,
            progress = 350,
            firstSegmentLength = 500,
            totalSegmentLength = 2500
        )

        val parsed = MapsNotificationParser.parse(raw, NavSettings())
        assertNotNull(parsed)
        assertEquals(Maneuver.TURN_LEFT, parsed!!.maneuver)
        assertEquals(150, parsed.distanceToTurnMeters)
        assertEquals(2150, parsed.remainingRouteMeters)
        assertEquals("Thamrin", parsed.streetName)
    }

    @Test
    fun parsesEnglishDistanceAndStreetInSeparateFields() {
        val raw = RawMapsNotification(
            packageName = MapsNotificationParser.GOOGLE_MAPS_PACKAGE,
            channelId = "navigation",
            category = "navigation",
            title = "1.2 km",
            text = "Turn left onto Main Street",
            bigText = null,
            subText = "15 min · 3.4 km · 2:10 PM ETA",
            infoText = null,
            isOngoing = true
        )

        val parsed = MapsNotificationParser.parse(raw, NavSettings())
        assertNotNull(parsed)
        assertEquals(Maneuver.TURN_LEFT, parsed!!.maneuver)
        assertEquals(1200, parsed.distanceToTurnMeters)
        assertEquals("Main Street", parsed.streetName)
    }

    @Test
    fun classifiesIndonesianAndEnglishManeuvers() {
        assertEquals(Maneuver.U_TURN, ManeuverClassifier.classify("Putar balik di Jl. Gatot Subroto"))
        assertEquals(Maneuver.U_TURN, ManeuverClassifier.classify("Make a U-turn"))
        assertEquals(Maneuver.ROUNDABOUT, ManeuverClassifier.classify("Di bundaran, ambil jalan keluar ke-2"))
        assertEquals(Maneuver.SHARP_RIGHT, ManeuverClassifier.classify("Belok tajam ke kanan ke Jl. Braga"))
        assertEquals(Maneuver.SLIGHT_LEFT, ManeuverClassifier.classify("Agak ke kiri ke Jl. Asia Afrika"))
        assertEquals(Maneuver.STRAIGHT, ManeuverClassifier.classify("Lurus terus ke Jl. Dago"))
        assertEquals(Maneuver.ARRIVING, ManeuverClassifier.classify("Tujuan Anda ada di sebelah kiri"))
    }

    @Test
    fun ignoresNonNavigationNotifications() {
        val raw = RawMapsNotification(
            packageName = "com.whatsapp",
            channelId = "messages",
            category = "msg",
            title = "Budi",
            text = "Belok kanan di depan ya",
            bigText = null,
            subText = null,
            infoText = null,
            isOngoing = false
        )
        assertNull(MapsNotificationParser.parse(raw))
    }

    @Test
    fun formatsForAllArrowStyles() {
        val raw = RawMapsNotification(
            packageName = MapsNotificationParser.GOOGLE_MAPS_PACKAGE,
            channelId = "1_foreground_1",
            category = "navigation",
            title = "200 m - Belok kanan ke Jl. Sudirman",
            text = null,
            bigText = null,
            subText = "12 mnt • Tiba 14:25",
            infoText = null,
            isOngoing = true
        )
        val parsed = MapsNotificationParser.parse(raw)!!

        val unicodeFmt = NotificationFormatter.format(parsed, NavSettings(arrowStyle = ArrowStyle.UNICODE), "Manuver baru")
        assertEquals("→ 200 m", unicodeFmt.title)

        val emojiFmt = NotificationFormatter.format(parsed, NavSettings(arrowStyle = ArrowStyle.EMOJI), "Manuver baru")
        assertEquals("➡ 200 m", emojiFmt.title)

        val textFmt = NotificationFormatter.format(parsed, NavSettings(arrowStyle = ArrowStyle.TEXT), "Manuver baru")
        assertEquals("[KANAN] 200 m", textFmt.title)
    }

    @Test
    fun formatsMusicTitleWithArrowDistanceAndStreet() {
        val raw = RawMapsNotification(
            packageName = MapsNotificationParser.GOOGLE_MAPS_PACKAGE,
            channelId = "1_foreground_1",
            category = "navigation",
            title = "200 m - Belok kanan ke Jl. Sudirman",
            text = null,
            bigText = null,
            subText = "12 mnt • Tiba 14:25",
            infoText = null,
            isOngoing = true
        )
        val parsed = MapsNotificationParser.parse(raw)!!
        val (title, artist) = NotificationFormatter.formatMusic(parsed, NavSettings(arrowStyle = ArrowStyle.UNICODE))
        assertEquals("→ 200 m • Sudirman", title)
        assertEquals("12 mnt • Tiba 14:25", artist)
    }
}

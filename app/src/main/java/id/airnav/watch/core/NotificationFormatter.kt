package id.airnav.watch.core

import id.airnav.watch.model.FormattedNotification
import id.airnav.watch.model.Maneuver
import id.airnav.watch.model.NavSettings
import id.airnav.watch.model.ParsedNavigation

object NotificationFormatter {

    fun format(
        nav: ParsedNavigation,
        settings: NavSettings,
        reason: String
    ): FormattedNotification {
        val glyph = nav.maneuver.glyphFor(settings.arrowStyle)
        val distanceText = MapsNotificationParser.formatDistance(nav.distanceToTurnMeters)

        // Keep watch title compact for 1.32" round AMOLED bezel
        val title = when {
            nav.maneuver == Maneuver.ARRIVING -> "$glyph Tiba di tujuan"
            distanceText.isNotEmpty() -> "$glyph $distanceText"
            else -> "$glyph ${nav.maneuver.displayNameId}"
        }.take(24)

        val bodyParts = mutableListOf<String>()
        if (nav.streetName.isNotBlank()) {
            bodyParts.add(nav.streetName)
        } else if (nav.maneuver != Maneuver.ARRIVING) {
            bodyParts.add(nav.maneuver.displayNameId)
        }

        if (settings.showEtaInBody && !nav.etaText.isNullOrBlank()) {
            bodyParts.add(nav.etaText)
        }

        // GloryFitPro only forwards EXTRA_TEXT (single line) as "Title: Text",
        // ignoring lines after '\n' / BigTextStyle on Citijungle GPS Air.
        val body = bodyParts.joinToString(" • ").ifBlank { nav.rawInstruction }

        return FormattedNotification(
            title = title,
            body = body,
            maneuver = nav.maneuver,
            reason = reason
        )
    }

    /**
     * Formats turn guidance for the smartwatch Music Control screen:
     * - TITLE (bright white on Citijungle GPS Air): Arrow + distance + short street name
     * - ARTIST (dimmer line underneath): ETA / maneuver hint
     */
    fun formatMusic(nav: ParsedNavigation, settings: NavSettings): Pair<String, String> {
        val glyph = nav.maneuver.glyphFor(settings.arrowStyle)
        val distanceText = MapsNotificationParser.formatDistance(nav.distanceToTurnMeters)
        val street = nav.streetName.ifBlank { nav.maneuver.displayNameId }

        val title = when {
            nav.maneuver == Maneuver.ARRIVING -> "$glyph Tiba di tujuan"
            distanceText.isNotEmpty() -> "$glyph $distanceText • $street"
            else -> "$glyph $street"
        }.let { raw ->
            if (raw.length <= 28) raw else raw.take(27).trimEnd() + "…"
        }

        val artist = when {
            settings.showEtaInBody && !nav.etaText.isNullOrBlank() -> nav.etaText
            else -> nav.maneuver.displayNameId
        }

        return title to artist
    }
}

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
}

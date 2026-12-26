package id.airnav.watch.core

import id.airnav.watch.model.Maneuver
import id.airnav.watch.model.NavSettings
import id.airnav.watch.model.ParsedNavigation
import id.airnav.watch.model.RawMapsNotification
import kotlin.math.roundToInt

object MapsNotificationParser {

    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

    // Matches: "200 m", "1,2 km", "1.5 km", "850m", "350 ft", "0.4 mi"
    private val DISTANCE_REGEX = Regex(
        """(?i)\b(\d+(?:[.,]\d+)?)\s*(km|m|mi|ft)\b"""
    )

    // Matches leading distance prefix like "200 m - " or "1,2 km · "
    private val LEADING_DISTANCE_REGEX = Regex(
        """(?i)^\s*\d+(?:[.,]\d+)?\s*(?:km|m|mi|ft)\s*[-–—·•:]?\s*"""
    )

    // Matches ETA patterns in Indonesian & English subText
    private val ETA_REGEX = Regex(
        """(?i)(?:tiba|eta|arrive(?:\s+at)?)\s*:?\s*(\d{1,2}[:.]\d{2}(?:\s*[ap]m)?)|\b(\d{1,2}[:.]\d{2}\s*(?:am|pm))\b"""
    )

    // Matches duration like "12 mnt", "1 j 5 mnt", "12 min", "1 hr 5 min"
    private val DURATION_REGEX = Regex(
        """(?i)(\d+\s*(?:j|jam|h|hr|hrs)\s*)?\d+\s*(?:mnt|menit|min|mins)"""
    )

    // Matches street extraction markers (longest/most specific first)
    private val STREET_MARKER_REGEX = Regex(
        """(?i)\b(?:keluar\s+di|masuk\s+ke|belok\s+tajam\s+ke\s+(?:kanan|kiri)\s+ke|belok\s+(?:kanan|kiri)\s+ke|agak\s+ke\s+(?:kanan|kiri)\s+ke|menuju\s+ke|lanjut\s+ke|terus\s+ke|lurus\s+ke|tetap\s+di|menuju|onto|toward|towards|into|via|on|ke|di)\s+(.+)$"""
    )

    private val JALAN_PREFIX_REGEX = Regex("""(?i)^\s*(?:jl\.?|jalan)\s+""")

    fun isMapsNavigationNotification(raw: RawMapsNotification): Boolean {
        if (raw.packageName != GOOGLE_MAPS_PACKAGE) return false
        val category = raw.category?.lowercase().orEmpty()
        val channel = raw.channelId?.lowercase().orEmpty()
        if (category == "navigation") return true
        if (channel.contains("foreground") || channel.contains("navigation")) return true

        // Fallback heuristic if Google Maps changes channel IDs
        val combined = listOfNotNull(raw.title, raw.text, raw.bigText).joinToString(" ")
        if (raw.isOngoing && combined.isNotBlank()) {
            val classified = ManeuverClassifier.classify(combined)
            if (classified != Maneuver.UNKNOWN) return true
        }
        return false
    }

    fun parse(raw: RawMapsNotification, settings: NavSettings = NavSettings()): ParsedNavigation? {
        if (!isMapsNavigationNotification(raw)) return null

        val title = raw.title?.trim().orEmpty()
        val text = raw.text?.trim().orEmpty()
        val bigText = raw.bigText?.trim().orEmpty()
        val subText = raw.subText?.trim().orEmpty()
        val infoText = raw.infoText?.trim().orEmpty()

        val primaryInstruction = when {
            title.isNotEmpty() -> title
            text.isNotEmpty() -> text
            bigText.isNotEmpty() -> bigText.lineSequence().firstOrNull().orEmpty().trim()
            else -> return null
        }

        // Ignore generic non-navigation Maps foreground status texts
        val lowerPrimary = primaryInstruction.lowercase()
        if (lowerPrimary == "google maps" || lowerPrimary == "mencari gps" || lowerPrimary == "searching for gps") {
            return null
        }

        val instructionBody = when {
            text.isNotEmpty() && !DISTANCE_REGEX.matches(text) -> text
            bigText.isNotEmpty() -> bigText.replace('\n', ' ').trim()
            else -> primaryInstruction
        }

        val combinedForManeuver = if (LEADING_DISTANCE_REGEX.replace(primaryInstruction, "").isBlank()) {
            instructionBody
        } else {
            primaryInstruction
        }

        val maneuver = ManeuverClassifier.classify(combinedForManeuver)

        // 1) Distance to next turn: prefer Android 16 ProgressStyle segment math
        val segmentDistance = computeSegmentDistance(raw.progress, raw.firstSegmentLength)
        val distanceToTurn = segmentDistance
            ?: extractDistanceMeters(title)
            ?: extractDistanceMeters(text)
            ?: extractDistanceMeters(bigText)

        // 2) Remaining route distance
        val segmentRemaining = computeSegmentDistance(raw.progress, raw.totalSegmentLength)
        val remainingRoute = segmentRemaining
            ?: extractDistanceMeters(subText)
            ?: extractDistanceMeters(infoText)

        // 3) Street name
        val rawStreetSource = if (text.isNotEmpty() && isLikelyStreetName(text, primaryInstruction)) {
            text
        } else {
            combinedForManeuver
        }
        val cleanedStreet = cleanStreetName(
            raw = rawStreetSource,
            stripJalan = settings.stripJalanPrefix,
            maxChars = settings.maxStreetChars
        )

        // 4) ETA / Duration summary
        val etaText = extractEtaSummary(subText.ifBlank { infoText })

        return ParsedNavigation(
            maneuver = maneuver,
            rawInstruction = combinedForManeuver,
            streetName = cleanedStreet,
            distanceToTurnMeters = distanceToTurn,
            remainingRouteMeters = remainingRoute,
            etaText = etaText,
            timestampMs = raw.timestampMs
        )
    }

    private fun computeSegmentDistance(progress: Int?, segmentLength: Int?): Int? {
        if (progress == null || segmentLength == null) return null
        if (segmentLength <= 0 || progress < 0) return null
        val diff = segmentLength - progress
        return if (diff in 0..500_000) diff else null
    }

    internal fun extractDistanceMeters(input: String?): Int? {
        if (input.isNullOrBlank()) return null
        val match = DISTANCE_REGEX.find(input) ?: return null
        val rawNum = match.groupValues[1].replace(',', '.')
        val value = rawNum.toDoubleOrNull() ?: return null
        val unit = match.groupValues[2].lowercase()
        val meters = when (unit) {
            "km" -> value * 1000.0
            "m" -> value
            "mi" -> value * 1609.34
            "ft" -> value * 0.3048
            else -> return null
        }
        return meters.roundToInt().coerceAtLeast(0)
    }

    internal fun extractEtaSummary(meta: String): String? {
        if (meta.isBlank()) return null
        val parts = mutableListOf<String>()

        DURATION_REGEX.find(meta)?.value?.trim()?.let { parts.add(it) }

        val etaMatch = ETA_REGEX.find(meta)
        val clock = etaMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            ?: etaMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }
        if (clock != null) {
            parts.add("Tiba ${clock.replace('.', ':')}")
        } else {
            // Bare clock like "14:25" in subText
            Regex("""\b(\d{1,2}:\d{2})\b""").find(meta)?.groupValues?.get(1)?.let {
                parts.add("Tiba $it")
            }
        }

        return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }

    private fun isLikelyStreetName(text: String, title: String): Boolean {
        if (text == title) return false
        if (DISTANCE_REGEX.matches(text.trim())) return false
        val lower = text.lowercase()
        if (lower.startsWith("eta") || lower.contains("mnt") && lower.contains("km")) return false
        return true
    }

    internal fun cleanStreetName(raw: String, stripJalan: Boolean, maxChars: Int): String {
        var cleaned = LEADING_DISTANCE_REGEX.replace(raw.trim(), "").trim()

        // Pull street after preposition marker when instruction contains a turn phrase
        val markerMatch = STREET_MARKER_REGEX.find(cleaned)
        if (markerMatch != null) {
            cleaned = markerMatch.groupValues[1].trim()
        }

        // Remove trailing clause like ", lalu ..." or " — ..."
        cleaned = cleaned
            .substringBefore('\n')
            .substringBefore(" · ")
            .substringBefore(" • ")
            .trim()
            .trimEnd('.', ',', ';', ':')

        if (stripJalan) {
            cleaned = JALAN_PREFIX_REGEX.replace(cleaned, "").trim()
        }

        // Strip trailing redundant city/direction hint in parentheses if too long
        if (cleaned.length > maxChars && cleaned.contains(" (")) {
            cleaned = cleaned.substringBefore(" (").trim()
        }

        return truncate(cleaned, maxChars)
    }

    private fun truncate(text: String, maxChars: Int): String {
        val safeMax = maxChars.coerceAtLeast(8)
        return if (text.length <= safeMax) {
            text
        } else {
            text.take(safeMax - 1).trimEnd() + "…"
        }
    }

    fun formatDistance(meters: Int?): String {
        if (meters == null) return ""
        return when {
            meters < 1000 -> "${roundDisplayMeters(meters)} m"
            meters < 10_000 -> {
                val km = meters / 1000.0
                String.format(java.util.Locale("id", "ID"), "%.1f km", km)
            }
            else -> "${(meters / 1000.0).roundToInt()} km"
        }
    }

    private fun roundDisplayMeters(meters: Int): Int = when {
        meters <= 20 -> meters.coerceAtLeast(0)
        meters < 100 -> ((meters + 2) / 5) * 5
        else -> ((meters + 5) / 10) * 10
    }
}

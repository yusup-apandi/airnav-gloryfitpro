package id.airnav.watch.model

enum class Maneuver(
    val emojiArrow: String,
    val unicodeArrow: String,
    val shortLabel: String,
    val displayNameId: String
) {
    STRAIGHT("⬆", "↑", "LURUS", "Lurus"),
    SLIGHT_RIGHT("↗", "↗", "AGAK KANAN", "Agak kanan"),
    SLIGHT_LEFT("↖", "↖", "AGAK KIRI", "Agak kiri"),
    TURN_RIGHT("➡", "→", "KANAN", "Belok kanan"),
    TURN_LEFT("⬅", "←", "KIRI", "Belok kiri"),
    SHARP_RIGHT("⤴", "→", "TAJAM KANAN", "Belok tajam kanan"),
    SHARP_LEFT("⤵", "←", "TAJAM KIRI", "Belok tajam kiri"),
    U_TURN("⬇", "↓", "PUTAR BALIK", "Putar balik"),
    ROUNDABOUT("🔄", "↗", "BUNDARAN", "Bundaran"),
    EXIT_RIGHT("↗", "↗", "KELUAR KANAN", "Keluar kanan"),
    EXIT_LEFT("↖", "↖", "KELUAR KIRI", "Keluar kiri"),
    ARRIVING("🏁", "↑", "TIBA", "Tiba di tujuan"),
    UNKNOWN("⬆", "↑", "ARAH", "Ikuti rute");

    fun glyphFor(style: ArrowStyle): String = when (style) {
        ArrowStyle.EMOJI -> emojiArrow
        ArrowStyle.UNICODE -> unicodeArrow
        ArrowStyle.TEXT -> "[$shortLabel]"
    }
}

enum class ArrowStyle(val label: String, val example: String) {
    EMOJI("Emoji Panah", "➡ 200 m"),
    UNICODE("Simbol Panah", "→ 200 m"),
    TEXT("Teks Pendek", "[KANAN] 200 m")
}

data class RawMapsNotification(
    val packageName: String,
    val channelId: String?,
    val category: String?,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val infoText: String?,
    val isOngoing: Boolean,
    val progress: Int? = null,
    val firstSegmentLength: Int? = null,
    val totalSegmentLength: Int? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ParsedNavigation(
    val maneuver: Maneuver,
    val rawInstruction: String,
    val streetName: String,
    val distanceToTurnMeters: Int?,
    val remainingRouteMeters: Int?,
    val etaText: String?,
    val timestampMs: Long
) {
    val maneuverKey: String
        get() = "${maneuver.name}|${streetName.lowercase().trim()}"
}

data class FormattedNotification(
    val title: String,
    val body: String,
    val maneuver: Maneuver,
    val reason: String
)

data class NavSettings(
    val enabled: Boolean = true,
    val notificationModeEnabled: Boolean = true,
    val musicModeEnabled: Boolean = true,
    val arrowStyle: ArrowStyle = ArrowStyle.UNICODE,
    val preTurnAlertMeters: Int = 150,
    val standbyRefreshSeconds: Int = 0,
    val maxStreetChars: Int = 24,
    val cancelPreviousNotification: Boolean = true,
    val stripJalanPrefix: Boolean = true,
    val showEtaInBody: Boolean = true,
    val includeDebugLog: Boolean = true
)

sealed class RelayDecision {
    data class Publish(
        val notification: FormattedNotification,
        val navigation: ParsedNavigation,
        val tagIndex: Int
    ) : RelayDecision()

    data class Suppress(val reason: String, val navigation: ParsedNavigation) : RelayDecision()

    data object Ignore : RelayDecision()
}

data class LogEntry(
    val timeText: String,
    val kind: String,
    val summary: String,
    val detail: String = ""
)

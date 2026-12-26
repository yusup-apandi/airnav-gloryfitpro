package id.airnav.watch.core

import id.airnav.watch.model.Maneuver

object ManeuverClassifier {

    fun classify(rawText: String): Maneuver {
        val text = rawText.lowercase().trim()
        if (text.isEmpty()) return Maneuver.UNKNOWN

        // Check destination / arrival first
        if (containsAny(
                text,
                "tujuan anda",
                "tujuan ada di",
                "telah tiba",
                "tiba di",
                "sampai di",
                "your destination",
                "destination is",
                "arriving",
                "arrived",
                "arrive at"
            )
        ) {
            return Maneuver.ARRIVING
        }

        // U-turn (ID + EN)
        if (containsAny(
                text,
                "putar balik",
                "balik arah",
                "u-turn",
                "u turn",
                "uturn"
            )
        ) {
            return Maneuver.U_TURN
        }

        // Roundabout
        if (containsAny(
                text,
                "bundaran",
                "roundabout",
                "traffic circle",
                "rotary"
            )
        ) {
            return Maneuver.ROUNDABOUT
        }

        // Sharp turns
        if (containsAny(text, "belok tajam ke kanan", "belok tajam kanan", "sharp right")) {
            return Maneuver.SHARP_RIGHT
        }
        if (containsAny(text, "belok tajam ke kiri", "belok tajam kiri", "sharp left")) {
            return Maneuver.SHARP_LEFT
        }

        // Exit / ramp
        if (containsAny(text, "ambil jalan keluar", "keluar di", "take exit", "exit ") &&
            containsAny(text, "kanan", "right")
        ) {
            return Maneuver.EXIT_RIGHT
        }
        if (containsAny(text, "ambil jalan keluar", "keluar di", "take exit", "exit ") &&
            containsAny(text, "kiri", "left")
        ) {
            return Maneuver.EXIT_LEFT
        }

        // Slight / keep turns
        if (containsAny(
                text,
                "agak ke kanan",
                "agak kanan",
                "tetap di kanan",
                "tetap di jalur kanan",
                "ambil jalur kanan",
                "slight right",
                "keep right",
                "bear right"
            )
        ) {
            return Maneuver.SLIGHT_RIGHT
        }
        if (containsAny(
                text,
                "agak ke kiri",
                "agak kiri",
                "tetap di kiri",
                "tetap di jalur kiri",
                "ambil jalur kiri",
                "slight left",
                "keep left",
                "bear left"
            )
        ) {
            return Maneuver.SLIGHT_LEFT
        }

        // Standard turns
        if (containsAny(
                text,
                "belok kanan",
                "belok ke kanan",
                "ambil kanan",
                "turn right",
                "right onto",
                "right toward",
                "right on"
            )
        ) {
            return Maneuver.TURN_RIGHT
        }
        if (containsAny(
                text,
                "belok kiri",
                "belok ke kiri",
                "ambil kiri",
                "turn left",
                "left onto",
                "left toward",
                "left on"
            )
        ) {
            return Maneuver.TURN_LEFT
        }

        // Straight / continue
        if (containsAny(
                text,
                "lurus",
                "terus ke",
                "tetap di",
                "lanjut",
                "menuju",
                "arah ke",
                "continue",
                "head ",
                "straight",
                "go straight"
            )
        ) {
            return Maneuver.STRAIGHT
        }

        // Fallback single-direction hints
        if (text.contains("kanan") || text.contains("right")) return Maneuver.TURN_RIGHT
        if (text.contains("kiri") || text.contains("left")) return Maneuver.TURN_LEFT

        return Maneuver.UNKNOWN
    }

    private fun containsAny(text: String, vararg phrases: String): Boolean {
        return phrases.any { text.contains(it) }
    }
}

package com.example.timer.model

/**
 * Supported WCA speedcubing events mapped to official TNoodle PuzzleRegistry names.
 * Verification of runtime support occurs dynamically via ScrambleService.
 */
enum class CubeEvent(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val tnoodlePuzzleName: String,
    val isBld: Boolean = false,
) {
    THREE("333", "3×3×3", "3×3", "THREE"),
    TWO("222", "2×2×2", "2×2", "TWO"),
    FOUR("444", "4×4×4", "4×4", "FOUR"),
    FIVE("555", "5×5×5", "5×5", "FIVE"),
    SIX("666", "6×6×6", "6×6", "SIX"),
    SEVEN("777", "7×7×7", "7×7", "SEVEN"),
    THREE_OH("333oh", "3×3×3 One-Handed", "3×3 OH", "THREE"),
    THREE_BLD("333bf", "3×3×3 Blindfolded", "3×3 BLD", "THREE_NI", isBld = true),
    MEGAMINX("minx", "Megaminx", "Mega", "MEGA"),
    PYRAMINX("pyram", "Pyraminx", "Pyra", "PYRA"),
    SKEWB("skewb", "Skewb", "Skewb", "SKEWB"),
    SQUARE_1("sq1", "Square-1", "Sq-1", "SQ1"),
    CLOCK("clock", "Clock", "Clock", "CLOCK"),
    ;

    companion object {
        fun fromId(id: String?): CubeEvent =
            entries.firstOrNull { it.id == id } ?: THREE

        fun fromDisplayLabel(label: String?): CubeEvent = when (label) {
            "2×2×2" -> TWO
            "3×3×3" -> THREE
            "4×4×4" -> FOUR
            "5×5×5" -> FIVE
            "6×6×6" -> SIX
            "7×7×7" -> SEVEN
            "3×3×3 OH" -> THREE_OH
            "3×3×3 BLD" -> THREE_BLD
            "Megaminx" -> MEGAMINX
            "Pyraminx" -> PYRAMINX
            "Skewb" -> SKEWB
            "Square-1" -> SQUARE_1
            "Clock" -> CLOCK
            else -> fromId(label)
        }
    }
}

package com.example.model

object CubingDefaults {
    val supportedEvents: List<String> = listOf(
        "3×3×3",
        "2×2×2",
        "4×4×4",
        "5×5×5",
        "3×3×3 OH",
        "Pyraminx",
        "Megaminx",
        "Skewb",
        "Square-1",
    )

    val supportedMethods: List<String> = listOf(
        "Beginner",
        "CFOP",
        "Roux",
        "ZZ",
        "Petrus",
    )

    const val DEFAULT_EVENT = "3×3×3"
    const val DEFAULT_METHOD = "Beginner"
}

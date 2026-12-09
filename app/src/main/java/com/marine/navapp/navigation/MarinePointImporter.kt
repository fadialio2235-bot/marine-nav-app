package com.marine.navapp.navigation

import com.marine.navapp.model.MarinePoint
import com.marine.navapp.model.MarinePointType
import java.io.File

data class ImportResult(
    val points: List<MarinePoint>,
    val skippedLines: Int
)

object MarinePointImporter {

    fun parseLines(
        rawText: String,
        defaultType: MarinePointType = MarinePointType.FISHING_SPOT
    ): ImportResult {
        val parsed = mutableListOf<MarinePoint>()
        var skipped = 0

        rawText.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                return@forEach
            }
            if (line.startsWith("lat", ignoreCase = true) && line.contains(",")) {
                return@forEach
            }

            val parts = line.split(",").map { it.trim() }
            if (parts.size < 2) {
                skipped++
                return@forEach
            }

            val lat = parts[0].toDoubleOrNull()
            val lon = parts[1].toDoubleOrNull()

            if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                skipped++
                return@forEach
            }

            val type = parts.getOrNull(2)?.takeIf { it.isNotBlank() }
                ?.let { parseType(it) } ?: defaultType

            val title = parts.getOrNull(3)?.takeIf { it.isNotBlank() }
                ?: type.arabicLabel

            val depth = parts.getOrNull(4)?.takeIf { it.isNotBlank() }
                ?.toDoubleOrNull()

            val notes = parts.getOrNull(5)?.takeIf { it.isNotBlank() } ?: ""

            parsed.add(
                MarinePoint(
                    title = title,
                    type = type,
                    latitude = lat,
                    longitude = lon,
                    depthMeters = depth,
                    notes = notes
                )
            )
        }

        return ImportResult(points = parsed, skippedLines = skipped)
    }

    fun readCsvFileIfExists(path: String = "/sdcard/Download/marine_points.csv"): String? {
        val file = File(path)
        return if (file.exists() && file.canRead()) file.readText() else null
    }

    private fun parseType(token: String): MarinePointType {
        val normalized = token.trim().uppercase()
        return when {
            normalized == "FISHING_SPOT" || token.contains("صيد") -> MarinePointType.FISHING_SPOT
            normalized == "WRECK" || token.contains("حطام") || token.contains("غارق") -> MarinePointType.WRECK
            normalized == "ISLAND" || token.contains("جزير") -> MarinePointType.ISLAND
            normalized == "ROUTE_WAYPOINT" || token.contains("طريق") || token.contains("ممر") -> MarinePointType.ROUTE_WAYPOINT
            normalized == "OTHER" -> MarinePointType.OTHER
            else -> runCatching { MarinePointType.valueOf(normalized) }.getOrDefault(MarinePointType.OTHER)
        }
    }
}

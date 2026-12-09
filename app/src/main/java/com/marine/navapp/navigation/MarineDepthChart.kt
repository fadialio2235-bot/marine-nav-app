package com.marine.navapp.navigation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class DepthSample(
    val latitude: Double,
    val longitude: Double,
    val depthMeters: Double,
    val label: String = ""
)

data class DepthContourLine(
    val depthMeters: Double,
    val points: List<Pair<Double, Double>>
)

data class MarineDepthDataset(
    val samples: List<DepthSample> = emptyList(),
    val contours: List<DepthContourLine> = emptyList()
)

object MarineDepthChart {

    fun loadDataset(context: Context): MarineDepthDataset {
        val candidates = listOf(
            File(context.getExternalFilesDir(null), "marine_depths.geojson"),
            File("/sdcard/Download/marine_depths.geojson"),
            File("/sdcard/marine_nav/marine_depths.geojson")
        )

        val existingFile = candidates.firstOrNull { it.exists() && it.canRead() }
        if (existingFile != null) {
            return runCatching { parseGeoJson(existingFile.readText()) }
                .getOrElse { defaultSamples() }
        }

        return defaultSamples()
    }

    fun estimateDepthMeters(
        dataset: MarineDepthDataset,
        latitude: Double?,
        longitude: Double?,
        maxRadiusNm: Double = 1.5
    ): Double? {
        if (latitude == null || longitude == null) return null

        var bestDepth: Double? = null
        var bestDistNm = Double.MAX_VALUE

        for (sample in dataset.samples) {
            val d = MarineMath.distanceInNauticalMiles(
                latitude, longitude, sample.latitude, sample.longitude
            )
            if (d <= maxRadiusNm && d < bestDistNm) {
                bestDistNm = d
                bestDepth = sample.depthMeters
            }
        }

        if (bestDepth != null) return bestDepth

        for (contour in dataset.contours) {
            for ((pLat, pLon) in contour.points) {
                val d = MarineMath.distanceInNauticalMiles(latitude, longitude, pLat, pLon)
                if (d <= maxRadiusNm && d < bestDistNm) {
                    bestDistNm = d
                    bestDepth = contour.depthMeters
                }
            }
        }

        return bestDepth
    }

    private fun parseGeoJson(raw: String): MarineDepthDataset {
        val root = JSONObject(raw)
        val features = root.optJSONArray("features") ?: JSONArray()

        val samples = mutableListOf<DepthSample>()
        val contours = mutableListOf<DepthContourLine>()

        for (i in 0 until features.length()) {
            val feat = features.optJSONObject(i) ?: continue
            val props = feat.optJSONObject("properties") ?: JSONObject()
            val geom = feat.optJSONObject("geometry") ?: continue
            val type = geom.optString("type")
            val depth = if (props.has("depth")) {
                props.optDouble("depth", Double.NaN)
            } else {
                props.optDouble("depth_m", Double.NaN)
            }
            if (depth.isNaN()) continue

            val label = props.optString("name", props.optString("label", ""))

            when (type) {
                "Point" -> {
                    val coords = geom.optJSONArray("coordinates") ?: continue
                    if (coords.length() >= 2) {
                        val lon = coords.optDouble(0)
                        val lat = coords.optDouble(1)
                        samples.add(DepthSample(lat, lon, depth, label))
                    }
                }
                "LineString" -> {
                    val coords = geom.optJSONArray("coordinates") ?: continue
                    val pts = mutableListOf<Pair<Double, Double>>()
                    for (j in 0 until coords.length()) {
                        val pair = coords.optJSONArray(j) ?: continue
                        if (pair.length() >= 2) {
                            pts.add(pair.optDouble(1) to pair.optDouble(0))
                        }
                    }
                    if (pts.size >= 2) {
                        contours.add(DepthContourLine(depth, pts))
                    }
                }
            }
        }

        return MarineDepthDataset(samples = samples, contours = contours)
    }

    private fun defaultSamples(): MarineDepthDataset {
        return MarineDepthDataset(
            samples = listOf(
                DepthSample(14.705, 43.215, 6.5, "شعاب قريبة"),
                DepthSample(14.715, 43.195, 14.0, "ممر متوسط"),
                DepthSample(14.725, 43.165, 28.5, "عمق بحري")
            ),
            contours = listOf(
                DepthContourLine(
                    depthMeters = 10.0,
                    points = listOf(
                        14.695 to 43.225,
                        14.705 to 43.205,
                        14.715 to 43.185
                    )
                ),
                DepthContourLine(
                    depthMeters = 20.0,
                    points = listOf(
                        14.710 to 43.190,
                        14.720 to 43.170,
                        14.730 to 43.150
                    )
                )
            )
        )
    }
}

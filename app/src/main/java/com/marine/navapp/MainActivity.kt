package com.marine.navapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.marine.navapp.data.MarineDatabase
import com.marine.navapp.location.CompassTracker
import com.marine.navapp.location.LocationTracker
import com.marine.navapp.model.MarinePoint
import com.marine.navapp.model.MarinePointType
import com.marine.navapp.model.NavigationTrack
import com.marine.navapp.model.TrackPoint
import com.marine.navapp.navigation.MarineMath
import com.marine.navapp.ui.MapScreen
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var hasLocationPermission by mutableStateOf(false)

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
            val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            hasLocationPermission = fineGranted || coarseGranted
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Configuration.getInstance().userAgentValue = packageName

        hasLocationPermission = checkLocationGranted()
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }

        val db = MarineDatabase.getInstance(applicationContext)
        val pointDao = db.marinePointDao()
        val trackDao = db.trackDao()
        val locationTracker = LocationTracker(applicationContext)
        val compassTracker = CompassTracker(applicationContext)

        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()

                val locationData by remember(hasLocationPermission) {
                    if (hasLocationPermission) {
                        locationTracker.observeLocation()
                    } else {
                        kotlinx.coroutines.flow.emptyFlow()
                    }
                }.collectAsState(initial = null)

                val compassAzimuth by compassTracker
                    .observeAzimuthDegrees()
                    .collectAsState(initial = null)

                val savedPoints by pointDao
                    .observeAllPoints()
                    .collectAsState(initial = emptyList())

                val savedTracks by trackDao
                    .observeAllTracks()
                    .collectAsState(initial = emptyList())

                var activeTrackId by remember { mutableStateOf<Long?>(null) }
                var activeTrackStart by remember { mutableStateOf<Long?>(null) }
                var activeTrackDistanceNm by remember { mutableStateOf(0.0) }
                var lastRecordedLatLon by remember { mutableStateOf<Pair<Double, Double>?>(null) }
                var selectedTrack by remember { mutableStateOf<NavigationTrack?>(null) }
                var centerTrigger by remember { mutableIntStateOf(0) }

                val selectedTrackPoints by remember(selectedTrack?.id) {
                    val tid = selectedTrack?.id
                    if (tid != null) trackDao.observeTrackPoints(tid)
                    else kotlinx.coroutines.flow.emptyFlow()
                }.collectAsState(initial = emptyList())

                LaunchedEffect(locationData?.latitude, locationData?.longitude, activeTrackId) {
                    val loc = locationData ?: return@LaunchedEffect
                    val trackId = activeTrackId ?: return@LaunchedEffect

                    val prev = lastRecordedLatLon
                    if (prev != null) {
                        val segmentNm = MarineMath.distanceInNauticalMiles(
                            prev.first, prev.second, loc.latitude, loc.longitude
                        )
                        if (segmentNm >= 0.002) {
                            activeTrackDistanceNm += segmentNm
                            lastRecordedLatLon = loc.latitude to loc.longitude
                            trackDao.insertTrackPoint(
                                TrackPoint(
                                    trackId = trackId,
                                    latitude = loc.latitude,
                                    longitude = loc.longitude,
                                    speedKnots = loc.speedKnots,
                                    recordedAtMillis = loc.timestampMillis
                                )
                            )
                        }
                    } else {
                        lastRecordedLatLon = loc.latitude to loc.longitude
                        trackDao.insertTrackPoint(
                            TrackPoint(
                                trackId = trackId,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                speedKnots = loc.speedKnots,
                                recordedAtMillis = loc.timestampMillis
                            )
                        )
                    }
                }

                MapScreen(
                    locationData = locationData,
                    compassAzimuth = compassAzimuth,
                    mapEstimatedDepthMeters = null,
                    savedPoints = savedPoints,
                    savedTracks = savedTracks,
                    isRecordingTrack = activeTrackId != null,
                    activeTrackDistanceNm = activeTrackDistanceNm,
                    onCenterOnBoat = { centerTrigger += 1 },
                    onToggleTrackRecording = {
                        val currentTrackId = activeTrackId
                        if (currentTrackId == null) {
                            val now = System.currentTimeMillis()
                            val stamp = SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(now))
                            scope.launch {
                                val newId = trackDao.insertTrack(
                                    NavigationTrack(
                                        name = "مسار $stamp",
                                        startTimeMillis = now,
                                        distanceNauticalMiles = 0.0
                                    )
                                )
                                activeTrackId = newId
                                activeTrackStart = now
                                activeTrackDistanceNm = 0.0
                                lastRecordedLatLon = locationData?.let { it.latitude to it.longitude }
                            }
                        } else {
                            val startMs = activeTrackStart ?: System.currentTimeMillis()
                            val endMs = System.currentTimeMillis()
                            val finalDist = activeTrackDistanceNm
                            scope.launch {
                                val existing = savedTracks.find { it.id == currentTrackId }
                                if (existing != null) {
                                    trackDao.updateTrack(
                                        existing.copy(
                                            startTimeMillis = startMs,
                                            endTimeMillis = endMs,
                                            distanceNauticalMiles = finalDist
                                        )
                                    )
                                }
                                activeTrackId = null
                                activeTrackStart = null
                                activeTrackDistanceNm = 0.0
                                lastRecordedLatLon = null
                            }
                        }
                    },
                    onSelectTrack = { track ->
                        selectedTrack = track
                    },
                    onDeleteTrack = { track ->
                        scope.launch {
                            if (selectedTrack?.id == track.id) {
                                selectedTrack = null
                            }
                            trackDao.deleteTrackPoints(track.id)
                            trackDao.deleteTrack(track)
                        }
                    },
                    onImportPoints = { importedList ->
                        scope.launch {
                            importedList.forEach { pt ->
                                pointDao.insertPoint(pt)
                            }
                        }
                    },
                    onSavePoint = { title, type, depth, notes ->
                        val lat = locationData?.latitude ?: 0.0
                        val lon = locationData?.longitude ?: 0.0
                        scope.launch {
                            pointDao.insertPoint(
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
                    },
                    onDeletePoint = { point ->
                        scope.launch {
                            pointDao.deletePoint(point)
                        }
                    },
                    mapCanvasContent = {
                        OsmMarineMapLayer(
                            currentLat = locationData?.latitude,
                            currentLon = locationData?.longitude,
                            centerTrigger = centerTrigger,
                            points = savedPoints,
                            trackPoints = selectedTrackPoints
                        )
                    }
                )
            }
        }
    }

    private fun checkLocationGranted(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }
}

private fun createPointIcon(context: Context, type: MarinePointType): Drawable {
    val sizePx = 44
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val fillColor = when (type) {
        MarinePointType.FISHING_SPOT -> AndroidColor.parseColor("#0288D1")
        MarinePointType.WRECK -> AndroidColor.parseColor("#E64A19")
        MarinePointType.ISLAND -> AndroidColor.parseColor("#FBC02D")
        MarinePointType.ROUTE_WAYPOINT -> AndroidColor.parseColor("#2E7D32")
        MarinePointType.OTHER -> AndroidColor.parseColor("#CFD8DC")
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    val center = sizePx / 2f
    val radius = (sizePx / 2f) - 5f
    canvas.drawCircle(center, center, radius, fillPaint)
    canvas.drawCircle(center, center, radius, borderPaint)

    return BitmapDrawable(context.resources, bitmap)
}

@Composable
private fun OsmMarineMapLayer(
    currentLat: Double?,
    currentLon: Double?,
    centerTrigger: Int,
    points: List<MarinePoint>,
    trackPoints: List<TrackPoint>
) {
    var centeredOnce by remember { mutableStateOf(false) }
    var lastHandledTrigger by remember { mutableIntStateOf(0) }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(12.0)
                controller.setCenter(GeoPoint(14.70, 43.22))
            }
        },
        update = { mapView ->
            if (currentLat != null && currentLon != null) {
                if (!centeredOnce) {
                    mapView.controller.animateTo(GeoPoint(currentLat, currentLon))
                    centeredOnce = true
                } else if (centerTrigger != lastHandledTrigger) {
                    mapView.controller.animateTo(GeoPoint(currentLat, currentLon))
                    lastHandledTrigger = centerTrigger
                }
            }

            mapView.overlays.clear()

            if (currentLat != null && currentLon != null) {
                val meMarker = Marker(mapView).apply {
                    position = GeoPoint(currentLat, currentLon)
                    title = "موقعي الحالي"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                mapView.overlays.add(meMarker)
            }

            points.forEach { pt ->
                val marker = Marker(mapView).apply {
                    position = GeoPoint(pt.latitude, pt.longitude)
                    title = "${pt.title} (${pt.type.arabicLabel})"
                    snippet = buildString {
                        pt.depthMeters?.let { append("عمق: ${it}م ") }
                        if (pt.notes.isNotBlank()) append(pt.notes)
                    }
                    icon = createPointIcon(mapView.context, pt.type)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                mapView.overlays.add(marker)
            }

            if (trackPoints.size >= 2) {
                val line = Polyline().apply {
                    setPoints(trackPoints.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = AndroidColor.CYAN
                    outlinePaint.strokeWidth = 8f
                }
                mapView.overlays.add(line)
            }

            mapView.invalidate()
        }
    )
}

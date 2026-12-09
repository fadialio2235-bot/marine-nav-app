package com.marine.navapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marine.navapp.location.MarineLocationData
import com.marine.navapp.model.MarinePoint
import com.marine.navapp.model.MarinePointType
import com.marine.navapp.model.NavigationTrack
import com.marine.navapp.navigation.MarineMath
import com.marine.navapp.navigation.MarinePointImporter
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun MapScreen(
    locationData: MarineLocationData?,
    compassAzimuth: Float?,
    mapEstimatedDepthMeters: Double?,
    savedPoints: List<MarinePoint>,
    savedTracks: List<NavigationTrack> = emptyList(),
    isRecordingTrack: Boolean = false,
    activeTrackDistanceNm: Double = 0.0,
    onCenterOnBoat: () -> Unit = {},
    onToggleTrackRecording: () -> Unit = {},
    onSelectTrack: (NavigationTrack) -> Unit = {},
    onDeleteTrack: (NavigationTrack) -> Unit = {},
    onSavePoint: (title: String, type: MarinePointType, depthMeters: Double?, notes: String) -> Unit,
    onImportPoints: (List<MarinePoint>) -> Unit = {},
    onDeletePoint: (MarinePoint) -> Unit,
    mapCanvasContent: @Composable BoxScope.() -> Unit = {}
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showPointsSheet by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf<MarinePointType?>(MarinePointType.FISHING_SPOT) }
    var targetPoint by remember { mutableStateOf<MarinePoint?>(null) }

    val activeLat = locationData?.latitude ?: 0.0
    val activeLon = locationData?.longitude ?: 0.0
    val currentHeading = compassAzimuth ?: locationData?.courseDegrees ?: 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E2433))
    ) {
        mapCanvasContent()

        // الشريط العلوي: السرعة بالعقدة، البوصلة، والعمق من الخريطة
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xCC102A3C)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryItem(
                    label = "السرعة",
                    value = String.format(Locale.US, "%.1f عقدة", locationData?.speedKnots ?: 0.0)
                )
                TelemetryItem(
                    label = "البوصلة",
                    value = String.format(Locale.US, "%.0f°", currentHeading)
                )
                TelemetryItem(
                    label = "عمق الخريطة",
                    value = mapEstimatedDepthMeters?.let { String.format(Locale.US, "%.1f م", it) } ?: "من الخريطة"
                )
            }
        }

        // شريط الهدف المختار مع سهم الاتجاه النسبي نحو الوجهة
        targetPoint?.let { goal ->
            val distNm = MarineMath.distanceInNauticalMiles(
                activeLat, activeLon, goal.latitude, goal.longitude
            )
            val brg = MarineMath.bearingDegrees(
                activeLat, activeLon, goal.latitude, goal.longitude
            ).toFloat()
            val relativeAngle = ((brg - currentHeading) + 360f) % 360f

            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp, start = 12.dp, end = 12.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xE6163B50)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .rotate(relativeAngle),
                        shape = CircleShape,
                        color = Color(0xFF0288D1)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("↑", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الوجهة: ${goal.title} (${goal.type.arabicLabel})",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "المسافة: %.2f ميل بحري | الاتجاه: %.0f°",
                                distNm,
                                brg
                            ),
                            color = Color(0xFFBDE8FF),
                            fontSize = 12.sp
                        )
                    }

                    TextButton(onClick = { targetPoint = null }) {
                        Text("إلغاء", color = Color(0xFFFFB4A2))
                    }
                }
            }
        }

        // الأزرار الجانبية اليسرى: إضافة نقطة (+)، استيراد نقاط، قائمة النقاط، وقائمة المسارات
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = Color(0xFF1E88E5),
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Text("+", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }

            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { showImportDialog = true },
                shape = CircleShape,
                color = Color(0xDD102A3C)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("⤓", color = Color(0xFF80DEEA), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { showPointsSheet = true },
                shape = CircleShape,
                color = Color(0xDD102A3C)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("☰", color = Color.White, fontSize = 20.sp)
                }
            }

            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { showTracksSheet = true },
                shape = CircleShape,
                color = if (isRecordingTrack) Color(0xDDE53935) else Color(0xDD102A3C)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("⇄", color = Color.White, fontSize = 19.sp)
                }
            }
        }

        // زر التمركز الفوري على القارب
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 76.dp, end = 12.dp)
                .size(44.dp)
                .clip(CircleShape)
                .clickable { onCenterOnBoat() },
            shape = CircleShape,
            color = Color(0xDD102A3C)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("◎", color = Color(0xFF4FC3F7), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        // الشريط السفلي: الإحداثيات الحية
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xCC102A3C)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = String.format(Locale.US, "LAT: %.6f°", activeLat),
                    color = Color.White,
                    fontSize = 12.sp
                )
                Text(
                    text = String.format(Locale.US, "LON: %.6f°", activeLon),
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showAddDialog) {
        AddMarinePointDialog(
            defaultDepth = mapEstimatedDepthMeters,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, type, depth, notes ->
                onSavePoint(title, type, depth, notes)
                showAddDialog = false
            }
        )
    }

    if (showImportDialog) {
        QuickImportPointsDialog(
            onDismiss = { showImportDialog = false },
            onImport = { imported ->
                onImportPoints(imported)
                showImportDialog = false
            }
        )
    }

    if (showPointsSheet) {
        SavedPointsDialog(
            points = savedPoints,
            selectedFilter = selectedFilter,
            currentLat = activeLat,
            currentLon = activeLon,
            onSelectFilter = { selectedFilter = it },
            onNavigateToPoint = { point ->
                targetPoint = point
                showPointsSheet = false
            },
            onDeletePoint = onDeletePoint,
            onDismiss = { showPointsSheet = false }
        )
    }

    if (showTracksSheet) {
        SavedTracksDialog(
            tracks = savedTracks,
            isRecording = isRecordingTrack,
            activeDistanceNm = activeTrackDistanceNm,
            onToggleRecording = onToggleTrackRecording,
            onSelectTrack = { track ->
                onSelectTrack(track)
                showTracksSheet = false
            },
            onDeleteTrack = onDeleteTrack,
            onDismiss = { showTracksSheet = false }
        )
    }
}

@Composable
private fun QuickImportPointsDialog(
    onDismiss: () -> Unit,
    onImport: (List<MarinePoint>) -> Unit
) {
    var rawInput by remember { mutableStateOf("") }
    var defaultType by remember { mutableStateOf(MarinePointType.FISHING_SPOT) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("استيراد سريع (إحداثيات أو CSV)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "صيغة السطر: lat,lon,type,title,depth,notes\nمثال: 14.705,43.215,FISHING_SPOT,مصيدة,12,صباح",
                    fontSize = 11.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MarinePointType.entries) { type ->
                        FilterChip(
                            selected = defaultType == type,
                            onClick = { defaultType = type },
                            label = { Text(type.arabicLabel, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val fileText = MarinePointImporter.readCsvFileIfExists()
                        if (fileText != null) {
                            rawInput = fileText
                            statusMessage = "تم تحميل /sdcard/Download/marine_points.csv"
                        } else {
                            statusMessage = "الملف /sdcard/Download/marine_points.csv غير موجود"
                        }
                    }
                ) {
                    Text("تحميل من CSV (/sdcard/Download/marine_points.csv)", fontSize = 11.sp)
                }
                OutlinedTextField(
                    value = rawInput,
                    onValueChange = {
                        rawInput = it
                        statusMessage = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    label = { Text("الصق الإحداثيات أو أسطر CSV هنا") }
                )
                statusMessage?.let { msg ->
                    Text(msg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = MarinePointImporter.parseLines(rawInput, defaultType)
                    if (result.points.isEmpty()) {
                        statusMessage = "لم يتم العثور على إحداثيات صحيحة (${result.skippedLines} سطر تم تجاهله)"
                    } else {
                        onImport(result.points)
                    }
                }
            ) {
                Text("استيراد")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun TelemetryItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Color(0xFF9AC5DC), fontSize = 11.sp)
        Text(
            text = value,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun AddMarinePointDialog(
    defaultDepth: Double?,
    onDismiss: () -> Unit,
    onConfirm: (String, MarinePointType, Double?, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(MarinePointType.FISHING_SPOT) }
    var depthText by remember { mutableStateOf(defaultDepth?.toString() ?: "") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حفظ نقطة بحرية") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("الاسم (مثال: مصيدة الشعاب / حطام)") },
                    singleLine = true
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MarinePointType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.arabicLabel, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = depthText,
                    onValueChange = { depthText = it },
                    label = { Text("العمق من الخريطة (متر - اختياري)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (نوع الصيد، الوقت، الممر...)") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim().ifEmpty { selectedType.arabicLabel }
                    val parsedDepth = depthText.trim().toDoubleOrNull()
                    onConfirm(cleanTitle, selectedType, parsedDepth, notes.trim())
                }
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun SavedPointsDialog(
    points: List<MarinePoint>,
    selectedFilter: MarinePointType?,
    currentLat: Double,
    currentLon: Double,
    onSelectFilter: (MarinePointType?) -> Unit,
    onNavigateToPoint: (MarinePoint) -> Unit,
    onDeletePoint: (MarinePoint) -> Unit,
    onDismiss: () -> Unit
) {
    val filtered = remember(points, selectedFilter) {
        if (selectedFilter == null) points else points.filter { it.type == selectedFilter }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("النقاط المحفوظة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedFilter == null,
                            onClick = { onSelectFilter(null) },
                            label = { Text("الكل", fontSize = 11.sp) }
                        )
                    }
                    items(MarinePointType.entries) { type ->
                        FilterChip(
                            selected = selectedFilter == type,
                            onClick = { onSelectFilter(type) },
                            label = { Text(type.arabicLabel, fontSize = 11.sp) }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    Text("لا توجد نقاط محفوظة في هذا التصنيف بعد.")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            val dist = MarineMath.distanceInNauticalMiles(
                                currentLat, currentLon, item.latitude, item.longitude
                            )
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        text = "${item.type.arabicLabel} • ${String.format(Locale.US, "%.2f ميل بحري", dist)}" +
                                            (item.depthMeters?.let { " • عمق ${it}م" } ?: ""),
                                        fontSize = 12.sp
                                    )
                                    if (item.notes.isNotBlank()) {
                                        Text(item.notes, fontSize = 11.sp)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { onDeletePoint(item) }) {
                                            Text("حذف", color = Color.Red)
                                        }
                                        Button(onClick = { onNavigateToPoint(item) }) {
                                            Text("اتجه إليها")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun SavedTracksDialog(
    tracks: List<NavigationTrack>,
    isRecording: Boolean,
    activeDistanceNm: Double,
    onToggleRecording: () -> Unit,
    onSelectTrack: (NavigationTrack) -> Unit,
    onDeleteTrack: (NavigationTrack) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("المسارات المحفوظة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isRecording) "جاري تسجيل المسار الآن..." else "تسجيل مسار جديد",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        if (isRecording) {
                            Text(
                                text = String.format(Locale.US, "المسافة المسجلة: %.2f ميل بحري", activeDistanceNm),
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onToggleRecording,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) Color(0xFFD32F2F) else Color(0xFF1E88E5)
                            )
                        ) {
                            Text(if (isRecording) "إيقاف وحفظ المسار" else "بدء تسجيل مسار")
                        }
                    }
                }

                if (tracks.isEmpty()) {
                    Text("لا توجد مسارات محفوظة بعد.")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(tracks, key = { it.id }) { track ->
                            val durationText = track.endTimeMillis?.let { end ->
                                val mins = TimeUnit.MILLISECONDS.toMinutes((end - track.startTimeMillis).coerceAtLeast(0L))
                                "$mins د"
                            } ?: "نشط"

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(track.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "المسافة: %.2f ميل بحري • المدة: %s",
                                            track.distanceNauticalMiles,
                                            durationText
                                        ),
                                        fontSize = 12.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { onDeleteTrack(track) }) {
                                            Text("حذف", color = Color.Red)
                                        }
                                        Button(onClick = { onSelectTrack(track) }) {
                                            Text("عرض")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

package com.binolus.mideaacmonitor.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.binolus.mideaacmonitor.MainViewModel
import com.binolus.mideaacmonitor.UiState
import com.binolus.mideaacmonitor.data.MIN_ACTIVE_HOUR_KWH
import com.binolus.mideaacmonitor.i18n.L10n
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ChartsTab(ui: UiState, vm: MainViewModel) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val hist = ui.history
    val tariff = hist?.tariffIdr ?: ui.status?.tariffIdr ?: 1444.70

    var selectedIdx by remember(ui.chartTab, ui.liveRangeMin) { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ExpressiveCard(cornerRadius = ExpressiveShape.ExtraLarge, contentPadding = 18.dp) {
            SectionLabel(if (en) "Charts & Telemetry" else "Grafik & Telemetri")

            val tabs = listOf(
                "live" to "Live",
                "hourly" to (if (en) "Hourly" else "Per Jam"),
                "daily" to (if (en) "30 Days" else "30 Hari")
            )
            ExpressiveConnectedGroup(
                options = tabs.map { ConnectedOption(it.second, ui.chartTab == it.first) }
            ) { idx ->
                vm.setChartTab(tabs[idx].first)
                selectedIdx = null
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (ui.chartTab == "live") {
                    val ranges = listOf(30 to "30m", 60 to (if (en) "1h" else "1j"), 240 to (if (en) "4h" else "4j"))
                    Box(modifier = Modifier.weight(1.2f)) {
                        ExpressiveConnectedGroup(
                            options = ranges.map { ConnectedOption(it.second, ui.liveRangeMin == it.first) },
                            compact = true
                        ) { i ->
                            vm.setLiveRange(ranges[i].first)
                            selectedIdx = null
                        }
                    }
                }
                val zooms = listOf(1 to "1x", 2 to "2x", 3 to "3x")
                Box(modifier = Modifier.weight(1f)) {
                    ExpressiveConnectedGroup(
                        options = zooms.map { ConnectedOption(it.second, ui.chartZoom == it.first) },
                        compact = true
                    ) { i -> vm.setChartZoom(zooms[i].first) }
                }
            }

            val hint = when {
                ui.chartTab == "live" && ui.chartZoom == 1 ->
                    if (en) "Drag across chart to inspect values (2x/3x to pan)"
                    else "Seret jari di grafik untuk baca angka (Zoom 2x/3x untuk geser)"
                ui.chartTab == "live" ->
                    if (en) "Swipe horizontally to pan, tap any point to inspect"
                    else "Geser kanan-kiri untuk jelajah, ketuk titik untuk baca angka"
                ui.chartTab == "hourly" ->
                    if (en) "Today's hourly electricity usage (drag or tap any bar)"
                    else "Konsumsi listrik per jam hari ini (seret atau ketuk batang)"
                else ->
                    if (en) "Daily kWh for last 30 days (drag or tap any bar)"
                    else "Ringkasan kWh 30 hari terakhir (seret atau ketuk batang)"
            }
            Text(hint, color = c.inkMuted, fontSize = 12.sp)

            if (hist == null) {
                Text(
                    text = if (en) "Loading telemetry history..." else "Memuat riwayat telemetri...",
                    color = c.inkMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                when (ui.chartTab) {
                    "live" -> LiveChartBody(ui, selectedIdx) { selectedIdx = it }
                    "hourly" -> HourlyChartBody(ui, tariff, selectedIdx) { selectedIdx = it }
                    else -> DailyChartBody(ui, tariff, selectedIdx) { selectedIdx = it }
                }
            }
        }

        if (hist != null) {
            ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
                when (ui.chartTab) {
                    "live" -> LiveDataTable(ui)
                    "hourly" -> HourlyDataTable(ui, tariff)
                    else -> DailyDataTable(ui, tariff)
                }
            }
        }
    }
}

@Composable
private fun LegendRow(items: List<Pair<String, Color>>) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
                Text(label, color = c.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LiveChartBody(ui: UiState, selectedIdx: Int?, onSelect: (Int) -> Unit) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val rawPts = (ui.history?.live ?: emptyList()).filter { it.indoorTemp > 0.0 && it.targetTemp >= 16.0 }
    val latestTs = rawPts.lastOrNull()?.ts ?: (System.currentTimeMillis() / 1000L)
    val pts = rawPts.filter { it.ts >= latestTs - ui.liveRangeMin * 60L }
    val hasWatt = pts.any { it.estimatedWatt != null }

    LegendRow(
        buildList {
            add((if (en) "Room (°C)" else "Ruang (°C)") to c.accent)
            add("Target" to c.thermal)
            add("Hz" to c.powerOn)
            if (hasWatt) add("Watt" to c.ink)
        }
    )

    if (pts.size < 2) {
        Text(
            text = if (en) "Collecting telemetry samples (${pts.size}). Wait 10-20s."
            else "Baru terkumpul ${pts.size} sampel valid. Tunggu 10-20 detik.",
            color = c.inkMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 20.dp)
        )
        return
    }

    val idx = selectedIdx?.coerceIn(0, pts.lastIndex) ?: pts.lastIndex
    val density = LocalDensity.current
    val hScroll = rememberScrollState()
    LaunchedEffect(ui.chartZoom) {
        if (ui.chartZoom > 1) {
            val target = snapshotFlow { hScroll.maxValue }.first { it > 0 }
            hScroll.scrollTo(target)
        } else {
            hScroll.scrollTo(0)
        }
    }

    val temps = pts.flatMap { listOf(it.indoorTemp, it.targetTemp) }
    val minT = floor(min(temps.minOrNull() ?: 18.0, 18.0) - 1.0)
    val maxT = ceil(max(temps.maxOrNull() ?: 30.0, 30.0) + 1.0)
    val spanT = max(2.0, maxT - minT)
    val maxW = max(800.0, pts.mapNotNull { it.estimatedWatt }.maxOrNull() ?: 800.0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.surfaceLow)
            .padding(vertical = 6.dp)
    ) {
        val canvasWidth = maxWidth * ui.chartZoom
        val padL = with(density) { 40.dp.toPx() }
        val padR = with(density) { 48.dp.toPx() }
        val padT = with(density) { 14.dp.toPx() }
        val padB = with(density) { 26.dp.toPx() }

        fun pickByX(xPx: Float, totalW: Float) {
            val plotW = (totalW - padL - padR).coerceAtLeast(1f)
            val rel = ((xPx - padL) / plotW).coerceIn(0f, 1f)
            onSelect((rel * (pts.size - 1)).roundToInt())
        }

        val scrubMod = if (ui.chartZoom == 1) {
            Modifier
                .pointerInput(pts.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        pickByX(change.position.x, size.width.toFloat())
                    }
                }
                .detectUnconsumedTap(pts.size, ui.chartZoom) { pos, w -> pickByX(pos.x, w) }
        } else {
            Modifier.detectUnconsumedTap(pts.size, ui.chartZoom) { pos, w -> pickByX(pos.x, w) }
        }

        Box(modifier = Modifier.fillMaxWidth().horizontalScroll(hScroll, enabled = ui.chartZoom > 1)) {
            Canvas(
                modifier = Modifier
                    .width(canvasWidth)
                    .height(235.dp)
                    .then(scrubMod)
            ) {
                val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                val plotH = (size.height - padT - padB).coerceAtLeast(1f)
                fun xFor(i: Int) = padL + (i.toFloat() / (pts.size - 1)) * plotW
                fun yTemp(t: Double) = padT + plotH - (((t - minT) / spanT).toFloat() * plotH)
                fun yHz(hz: Int) = padT + plotH - ((min(90, hz) / 90f) * plotH)
                fun yWatt(w: Double) = padT + plotH - ((w.coerceIn(0.0, maxW) / maxW).toFloat() * plotH)

                val textPaintL = Paint().apply {
                    color = c.inkMuted.toArgb()
                    textSize = with(density) { 10.sp.toPx() }
                    isAntiAlias = true
                    textAlign = Paint.Align.RIGHT
                }
                val textPaintR = Paint(textPaintL).apply { textAlign = Paint.Align.LEFT }
                val textPaintC = Paint(textPaintL).apply { textAlign = Paint.Align.CENTER }

                for (k in 0..4) {
                    val y = padT + (k / 4f) * plotH
                    drawLine(c.border, Offset(padL, y), Offset(size.width - padR, y), strokeWidth = 1.2f)
                    val tLbl = "%.0f°".format(maxT - (k / 4.0) * spanT)
                    val hLbl = "%dHz".format((90 - (k / 4f) * 90).roundToInt())
                    drawContext.canvas.nativeCanvas.drawText(tLbl, padL - 6f, y + 8f, textPaintL)
                    drawContext.canvas.nativeCanvas.drawText(hLbl, size.width - padR + 6f, y + 8f, textPaintR)
                }

                // Soft vertical gradient fill under T1 curve
                val areaPath = Path().apply {
                    moveTo(xFor(0), padT + plotH)
                    pts.forEachIndexed { i, p -> lineTo(xFor(i), yTemp(p.indoorTemp)) }
                    lineTo(xFor(pts.lastIndex), padT + plotH)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(c.accent.copy(alpha = 0.24f), Color.Transparent),
                        startY = padT,
                        endY = padT + plotH
                    )
                )

                if (hasWatt) {
                    val wPath = Path()
                    var open = false
                    pts.forEachIndexed { i, p ->
                        val w = p.estimatedWatt
                        if (w != null) {
                            if (!open) { wPath.moveTo(xFor(i), yWatt(w)); open = true }
                            else wPath.lineTo(xFor(i), yWatt(w))
                        } else open = false
                    }
                    drawPath(
                        wPath,
                        color = c.ink.copy(alpha = 0.55f),
                        style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f)))
                    )
                }

                val hzPath = Path()
                val tgtPath = Path()
                val t1Path = Path()
                pts.forEachIndexed { i, p ->
                    val x = xFor(i)
                    if (i == 0) {
                        hzPath.moveTo(x, yHz(p.compressorFreq))
                        tgtPath.moveTo(x, yTemp(p.targetTemp))
                        t1Path.moveTo(x, yTemp(p.indoorTemp))
                    } else {
                        hzPath.lineTo(x, yHz(p.compressorFreq))
                        tgtPath.lineTo(x, yTemp(p.targetTemp))
                        t1Path.lineTo(x, yTemp(p.indoorTemp))
                    }
                }
                drawPath(hzPath, color = c.powerOn, style = Stroke(width = 3.5f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))))
                drawPath(tgtPath, color = c.thermal, style = Stroke(width = 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(t1Path, color = c.accent, style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

                val sx = xFor(idx)
                val sy = yTemp(pts[idx].indoorTemp)
                drawLine(c.accent.copy(alpha = 0.5f), Offset(sx, padT), Offset(sx, padT + plotH), strokeWidth = 2.5f)
                drawCircle(c.surfaceLowest, radius = 12f, center = Offset(sx, sy))
                drawCircle(c.accent, radius = 8f, center = Offset(sx, sy))

                val labelCount = max(3, 2 * ui.chartZoom + 1)
                val tf = DateTimeFormatter.ofPattern("HH:mm")
                for (t in 0 until labelCount) {
                    val pi = ((t.toFloat() / (labelCount - 1)) * (pts.size - 1)).roundToInt()
                    val lbl = Instant.ofEpochSecond(pts[pi].ts).atZone(ZoneId.systemDefault()).format(tf)
                    drawContext.canvas.nativeCanvas.drawText(lbl, xFor(pi), size.height - 6f, textPaintC)
                }
            }
        }
    }

    val sel = pts[idx]
    val selTime = Instant.ofEpochSecond(sel.ts).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    val wPart = sel.estimatedWatt?.let {
        if (en) " • ${it.roundToInt()} W" else " • ${it.roundToInt()} W"
    } ?: ""
    val readout = if (en) {
        "$selTime  |  Room ${L10n.fmtNum(lang, sel.indoorTemp, 1)}°  •  Set ${L10n.fmtNum(lang, sel.targetTemp, 1)}°  •  ${sel.compressorFreq} Hz$wPart"
    } else {
        "$selTime  |  Ruang ${L10n.fmtNum(lang, sel.indoorTemp, 1)}°  •  Set ${L10n.fmtNum(lang, sel.targetTemp, 1)}°  •  ${sel.compressorFreq} Hz$wPart"
    }
    ReadoutPill(readout)
}

@Composable
private fun HourlyChartBody(ui: UiState, tariff: Double, selectedIdx: Int?, onSelect: (Int) -> Unit) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val hours = (ui.history?.todayHours ?: emptyList()).let { list ->
        if (list.size >= 24) list.take(24) else list + List(24 - list.size) { 0.0 }
    }.map { if (it >= MIN_ACTIVE_HOUR_KWH) it else 0.0 }
    LegendRow(listOf((if (en) "Hourly Energy (kWh)" else "Energi per Jam (kWh)") to c.accent))

    if ((hours.maxOrNull() ?: 0.0) <= 0.0) {
        Text(
            text = if (en) "No kWh usage recorded today yet." else "Belum ada penambahan kWh tercatat hari ini.",
            color = c.inkMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 20.dp)
        )
        return
    }

    BarChartCanvas(
        values = hours,
        labels = (0..23).map { "%02d".format(it) },
        labelStep = if (ui.chartZoom == 1) 4 else 2,
        zoom = ui.chartZoom,
        selectedIdx = selectedIdx,
        onSelect = onSelect
    )

    val txt = if (selectedIdx != null && selectedIdx in 0..23) {
        val v = hours[selectedIdx]
        if (en) "Hour %02d:00  |  %s kWh (%s)".format(selectedIdx, L10n.fmtNum(lang, v, 2), L10n.fmtIdr(lang, v * tariff))
        else "Jam %02d:00 WIB  |  %s kWh (%s)".format(selectedIdx, L10n.fmtNum(lang, v, 2), L10n.fmtIdr(lang, v * tariff))
    } else {
        val tot = hours.sum()
        if (en) "Today total: ${L10n.fmtNum(lang, tot, 2)} kWh (${L10n.fmtIdr(lang, tot * tariff)})"
        else "Total hari ini: ${L10n.fmtNum(lang, tot, 2)} kWh (${L10n.fmtIdr(lang, tot * tariff)})"
    }
    ReadoutPill(txt)
}

@Composable
private fun DailyChartBody(ui: UiState, tariff: Double, selectedIdx: Int?, onSelect: (Int) -> Unit) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val daily = (ui.history?.daily ?: emptyList()).takeLast(30)
    LegendRow(listOf((if (en) "Daily Energy (kWh)" else "Energi Harian (kWh)") to c.accent))

    if (daily.isEmpty()) {
        Text(
            text = if (en) "No daily records stored on router yet." else "Belum ada catatan harian tersimpan di router.",
            color = c.inkMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 20.dp)
        )
        return
    }

    BarChartCanvas(
        values = daily.map { it.usedKwh },
        labels = daily.map { it.date.takeLast(5) },
        labelStep = if (daily.size > 10) 5 else 1,
        zoom = ui.chartZoom,
        selectedIdx = selectedIdx,
        onSelect = onSelect
    )

    val txt = if (selectedIdx != null && selectedIdx in daily.indices) {
        val d = daily[selectedIdx]
        if (en) "${d.date}  |  ${L10n.fmtNum(lang, d.usedKwh, 2)} kWh (${L10n.fmtIdr(lang, d.usedKwh * tariff)})"
        else "${d.date}  |  ${L10n.fmtNum(lang, d.usedKwh, 2)} kWh (${L10n.fmtIdr(lang, d.usedKwh * tariff)})"
    } else {
        val tot = daily.sumOf { it.usedKwh }
        if (en) "${daily.size} days  |  ${L10n.fmtNum(lang, tot, 2)} kWh (${L10n.fmtIdr(lang, tot * tariff)})"
        else "${daily.size} hari  |  ${L10n.fmtNum(lang, tot, 2)} kWh (${L10n.fmtIdr(lang, tot * tariff)})"
    }
    ReadoutPill(txt)
}

@Composable
private fun BarChartCanvas(
    values: List<Double>,
    labels: List<String>,
    labelStep: Int,
    zoom: Int,
    selectedIdx: Int?,
    onSelect: (Int) -> Unit
) {
    val c = LocalAppColors.current
    val density = LocalDensity.current
    val hScroll = rememberScrollState()
    LaunchedEffect(zoom) {
        if (zoom > 1) {
            val target = snapshotFlow { hScroll.maxValue }.first { it > 0 }
            hScroll.scrollTo(target)
        } else {
            hScroll.scrollTo(0)
        }
    }
    val slots = max(values.size, 7)
    val cap = max(0.1, ceil((values.maxOrNull() ?: 0.1) * 10.0) / 10.0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.surfaceLow)
            .padding(vertical = 6.dp)
    ) {
        val canvasW = maxWidth * zoom
        val padL = with(density) { 38.dp.toPx() }
        val padR = with(density) { 14.dp.toPx() }
        val padT = with(density) { 12.dp.toPx() }
        val padB = with(density) { 26.dp.toPx() }

        fun pickByX(xPx: Float, totalW: Float) {
            val plotW = (totalW - padL - padR).coerceAtLeast(1f)
            val rel = ((xPx - padL) / plotW).coerceIn(0f, 0.9999f)
            val idx = floor(rel * slots).toInt().coerceIn(0, values.lastIndex)
            onSelect(idx)
        }

        val gestureMod = if (zoom == 1) {
            Modifier
                .pointerInput(values.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        pickByX(change.position.x, size.width.toFloat())
                    }
                }
                .detectUnconsumedTap(values.size, zoom) { pos, w -> pickByX(pos.x, w) }
        } else {
            Modifier.detectUnconsumedTap(values.size, zoom) { pos, w -> pickByX(pos.x, w) }
        }

        Box(modifier = Modifier.fillMaxWidth().horizontalScroll(hScroll, enabled = zoom > 1)) {
            Canvas(
                modifier = Modifier
                    .width(canvasW)
                    .height(225.dp)
                    .then(gestureMod)
            ) {
                val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                val plotH = (size.height - padT - padB).coerceAtLeast(1f)
                val textPaintL = Paint().apply {
                    color = c.inkMuted.toArgb()
                    textSize = with(density) { 10.sp.toPx() }
                    isAntiAlias = true
                    textAlign = Paint.Align.RIGHT
                }
                val textPaintC = Paint(textPaintL).apply { textAlign = Paint.Align.CENTER }

                for (k in 0..4) {
                    val y = padT + (k / 4f) * plotH
                    drawLine(c.border, Offset(padL, y), Offset(size.width - padR, y), strokeWidth = 1.2f)
                    val vLbl = "%.2f".format(cap - (k / 4.0) * cap)
                    drawContext.canvas.nativeCanvas.drawText(vLbl, padL - 6f, y + 8f, textPaintL)
                }

                val slotW = plotW / slots
                val barW = (slotW - 8f).coerceIn(10f, 44f)
                val radius = barW / 2.2f
                values.forEachIndexed { i, v ->
                    val bh = ((v / cap).toFloat() * plotH).coerceAtLeast(6f)
                    val bx = padL + i * slotW + (slotW - barW) / 2f
                    val by = padT + plotH - bh
                    val col = when {
                        selectedIdx == i -> c.thermal
                        v > 0 -> c.accent
                        else -> c.surfaceHighest
                    }
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(bx, by),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    if (i % labelStep == 0 || i == values.lastIndex) {
                        drawContext.canvas.nativeCanvas.drawText(labels[i], bx + barW / 2f, size.height - 6f, textPaintC)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadoutPill(text: String) {
    val c = LocalAppColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.accentTint.copy(alpha = if (c.isDark) 0.4f else 0.55f))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(text, color = c.accentTintInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LiveDataTable(ui: UiState) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val rawPts = (ui.history?.live ?: emptyList()).filter { it.indoorTemp > 0.0 && it.targetTemp >= 16.0 }
    val latestTs = rawPts.lastOrNull()?.ts ?: (System.currentTimeMillis() / 1000L)
    val pts = rawPts.filter { it.ts >= latestTs - ui.liveRangeMin * 60L }
    val step = max(1, pts.size / 20)
    val rows = buildList {
        var i = pts.lastIndex
        while (i >= 0 && size < 24) {
            add(pts[i])
            i -= step
        }
    }

    SectionLabel(if (en) "Telemetry Log (${rows.size} latest)" else "Tabel Telemetri (${rows.size} terbaru)")
    TableHeader(listOf(if (en) "Time" else "Waktu", "T1", "Set", "Hz", "W"))
    val tf = DateTimeFormatter.ofPattern("HH:mm:ss")
    rows.forEach { p ->
        val tm = Instant.ofEpochSecond(p.ts).atZone(ZoneId.systemDefault()).format(tf)
        val w = p.estimatedWatt?.let { "${it.roundToInt()}" } ?: "--"
        TableRow(listOf(tm, L10n.fmtNum(lang, p.indoorTemp, 1) + "°", L10n.fmtNum(lang, p.targetTemp, 1) + "°", "${p.compressorFreq}", w))
    }
}

@Composable
private fun HourlyDataTable(ui: UiState, tariff: Double) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val hours = ui.history?.todayHours ?: emptyList()
    val active = (hours.lastIndex downTo 0).mapNotNull { h -> if (hours[h] >= MIN_ACTIVE_HOUR_KWH) h to hours[h] else null }

    SectionLabel(if (en) "Today's Hourly Table (${active.size} hrs)" else "Tabel Per Jam Hari Ini (${active.size} jam)")
    if (active.isEmpty()) {
        Text(if (en) "No usage recorded today yet." else "Belum ada pemakaian hari ini.", color = c.inkMuted, fontSize = 12.sp)
        return
    }
    TableHeader(listOf(if (en) "Hour" else "Jam", "kWh", if (en) "Est. Cost" else "Biaya"))
    active.forEach { (h, v) ->
        TableRow(listOf("%02d:00 - %02d:59".format(h, h), L10n.fmtNum(lang, v, 2), L10n.fmtIdr(lang, v * tariff)))
    }
}

@Composable
private fun DailyDataTable(ui: UiState, tariff: Double) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val daily = (ui.history?.daily ?: emptyList()).takeLast(30).reversed()

    SectionLabel(if (en) "Daily Summary (Last 30 Days)" else "Ringkasan Harian (30 Hari)")
    if (daily.isEmpty()) {
        Text(if (en) "No daily records stored yet." else "Belum ada data harian tersimpan.", color = c.inkMuted, fontSize = 12.sp)
        return
    }
    TableHeader(listOf(if (en) "Date" else "Tanggal", "kWh", if (en) "Est. Cost" else "Biaya"))
    daily.forEach { d ->
        TableRow(listOf(d.date, L10n.fmtNum(lang, d.usedKwh, 2), L10n.fmtIdr(lang, d.usedKwh * tariff)))
    }
}

@Composable
private fun TableHeader(cols: List<String>) {
    val c = LocalAppColors.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        cols.forEachIndexed { i, t ->
            Text(
                text = t,
                modifier = Modifier.weight(if (i == 0) 1.3f else 1f),
                color = c.inkMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End
            )
        }
    }
    HorizontalDivider(color = c.border)
}

@Composable
private fun TableRow(cols: List<String>) {
    val c = LocalAppColors.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        cols.forEachIndexed { i, t ->
            Text(
                text = t,
                modifier = Modifier.weight(if (i == 0) 1.3f else 1f),
                color = c.ink,
                fontSize = 12.sp,
                fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Medium,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End
            )
        }
    }
    HorizontalDivider(color = c.border.copy(alpha = 0.4f))
}

// Does not consume pointer DOWN so parent horizontalScroll and verticalScroll remain responsive.
private fun Modifier.detectUnconsumedTap(
    key1: Any?,
    key2: Any?,
    onTap: (Offset, Float) -> Unit
): Modifier = pointerInput(key1, key2) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        val up = waitForUpOrCancellation()
        if (up != null && !up.isConsumed) {
            onTap(up.position, size.width.toFloat())
        }
    }
}

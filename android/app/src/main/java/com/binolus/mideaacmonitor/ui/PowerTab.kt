package com.binolus.mideaacmonitor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.binolus.mideaacmonitor.MainViewModel
import com.binolus.mideaacmonitor.UiState
import com.binolus.mideaacmonitor.i18n.L10n
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PowerTab(ui: UiState, vm: MainViewModel) {
    val c = LocalAppColors.current
    val haptic = LocalHapticFeedback.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val loc = L10n.locale(lang)
    val status = ui.status ?: return
    val st = status.state
    val tariff = ui.history?.tariffIdr ?: status.tariffIdr

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. HERO POWER & COST CARD
        ExpressiveCard(
            containerColor = c.surface,
            cornerRadius = ExpressiveShape.ExtraLarge,
            contentPadding = 20.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(if (en) "Live Power & Cost" else "Daya & Biaya Listrik")
                StatusPill(
                    text = "Rp ${L10n.fmtNum(lang, status.tariffIdr, 0)}/kWh",
                    bg = c.surfaceHigh,
                    fg = c.inkMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    val wTxt = status.estimatedWatt?.let { "${it.roundToInt()}" } ?: "--"
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = wTxt,
                            color = c.ink,
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1.5).sp
                        )
                        Text(
                            text = " W",
                            color = c.inkMuted,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 7.dp)
                        )
                    }
                    val srcNote = when (status.wattSource) {
                        "direct" -> if (en) "Direct wattage sensor" else "Sensor watt langsung"
                        "standby" -> if (en) "Standby / compressor idle" else "Standby / kompresor diam"
                        "delta" -> if (en) "+0.01 kWh tick (${status.wattWaitSec}s ago)" else "Laju +0,01 kWh (${status.wattWaitSec} dtk lalu)"
                        else -> if (en) "Waiting +0.01 kWh tick (${status.wattWaitSec}s)" else "Menunggu +0,01 kWh (${status.wattWaitSec} dtk)"
                    }
                    Text(srcNote, color = c.inkMuted, fontSize = 12.sp)
                }

                val rateTxt = status.costPerHourIdr?.let {
                    "~" + L10n.fmtIdr(lang, it) + (if (en) "/hr" else "/jam")
                } ?: "--"
                StatusPill(
                    text = rateTxt,
                    bg = c.accentTint,
                    fg = c.accentTintInk,
                    icon = Icons.Rounded.Bolt
                )
            }

            // Expressive thick capsule progress bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (en) "Compressor Load" else "Beban Kompresor", color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${st.compressorFreq} Hz / 90 Hz", color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                LinearProgressIndicator(
                    progress = { (st.compressorFreq / 90f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(ExpressiveShape.Pill),
                    color = c.accent,
                    trackColor = c.surfaceHighest,
                    strokeCap = StrokeCap.Round
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CostBentoTile(
                    label = if (en) "Today" else "Hari Ini",
                    primary = L10n.fmtIdr(lang, status.todayCostIdr),
                    sub = L10n.fmtNum(lang, status.todayKwh, 2) + " kWh",
                    bg = c.accentTint.copy(alpha = if (c.isDark) 0.4f else 0.55f),
                    modifier = Modifier.weight(1f)
                )
                CostBentoTile(
                    label = if (en) "Month" else "Bulan Ini",
                    primary = L10n.fmtIdr(lang, status.monthCostIdr),
                    sub = L10n.fmtNum(lang, status.monthKwh, 2) + " kWh",
                    bg = c.surfaceHigh,
                    modifier = Modifier.weight(1f)
                )
                val updTime = if (status.lastUpdated > 0) {
                    Instant.ofEpochSecond(status.lastUpdated)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                } else "--"
                CostBentoTile(
                    label = if (en) "Total Meter" else "Total AC",
                    primary = L10n.fmtNum(lang, st.totalEnergyKwh, 1) + " kWh",
                    sub = updTime,
                    bg = c.surfaceHigh,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. 10-YEAR MONTHLY POWER & COST CALENDAR
        ExpressiveCard(cornerRadius = ExpressiveShape.ExtraLarge, contentPadding = 18.dp) {
            val dailyMap = (ui.history?.daily ?: emptyList()).associateBy { it.date }
            val ym = ui.calMonth
            val monthName = ym.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", loc))
            val today = LocalDate.now()

            var monthKwh = 0.0
            var activeDays = 0
            var maxDayKwh = 0.0
            for (d in 1..ym.lengthOfMonth()) {
                val rec = dailyMap[ym.atDay(d).toString()]
                if (rec != null && rec.usedKwh > 0) {
                    monthKwh += rec.usedKwh
                    activeDays++
                    if (rec.usedKwh > maxDayKwh) maxDayKwh = rec.usedKwh
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionLabel(if (en) "10-Year Cost Calendar" else "Kalender Daya & Biaya")
                Text(
                    text = if (activeDays > 0) {
                        if (en) "$monthName: ${L10n.fmtNum(lang, monthKwh, 2)} kWh (${L10n.fmtIdr(lang, monthKwh * tariff)})"
                        else "$monthName: ${L10n.fmtNum(lang, monthKwh, 2)} kWh (${L10n.fmtIdr(lang, monthKwh * tariff)})"
                    } else {
                        if (en) "No usage records in $monthName" else "Belum ada catatan di $monthName"
                    },
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Expressive Pill Month Navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(c.surfaceHigh)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.prevMonth()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev", tint = c.ink)
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(c.surfaceHigh)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.nextMonth()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = c.ink)
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(ExpressiveShape.Pill)
                        .background(c.accentTint)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.jumpToday()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(if (en) "Today" else "Hari Ini", color = c.accentTintInk, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                L10n.weekdays(lang).forEach { wd ->
                    Text(
                        text = wd,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        color = c.inkMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            val startPad = ym.atDay(1).dayOfWeek.value - 1
            val rowCount = (startPad + ym.lengthOfMonth() + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (r in 0 until rowCount) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (col in 0 until 7) {
                            val dayNum = r * 7 + col - startPad + 1
                            if (dayNum !in 1..ym.lengthOfMonth()) {
                                Spacer(Modifier.weight(1f).height(48.dp))
                            } else {
                                val dateObj = ym.atDay(dayNum)
                                val rec = dailyMap[dateObj.toString()]
                                val kwh = rec?.usedKwh ?: 0.0
                                val isSel = dateObj == ui.selectedDate
                                val isToday = dateObj == today

                                val targetBg = when {
                                    isSel -> c.accent
                                    kwh <= 0 -> c.surfaceLow
                                    kwh >= max(4.0, maxDayKwh * 0.7) -> c.warnBg
                                    else -> c.accentTint
                                }
                                val targetFg = when {
                                    isSel -> c.accentInk
                                    kwh <= 0 -> c.inkMuted
                                    kwh >= max(4.0, maxDayKwh * 0.7) -> c.warnInk
                                    else -> c.accentTintInk
                                }
                                val bg by animateColorAsState(targetBg, label = "calBg")
                                val fg by animateColorAsState(targetFg, label = "calFg")
                                val rad by animateDpAsState(
                                    targetValue = if (isSel) 22.dp else 12.dp,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                    label = "calRad"
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(rad))
                                        .background(bg)
                                        .then(
                                            if (isToday && !isSel) Modifier.border(2.dp, c.accent, RoundedCornerShape(rad))
                                            else Modifier
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            vm.selectDate(dateObj)
                                        }
                                        .padding(2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(dayNum.toString(), color = fg, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        text = if (kwh > 0) L10n.fmtNum(lang, kwh, 1) + "k" else "-",
                                        color = fg.copy(alpha = 0.85f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Selected Date Detail Sheet
            val selRec = dailyMap[ui.selectedDate.toString()]
            val dateHeading = ui.selectedDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(loc))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.surfaceHigh)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(dateHeading, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                if (selRec == null || (selRec.usedKwh <= 0 && selRec.hours.none { it > 0 })) {
                    Text(
                        text = if (en) "No usage data recorded on this date." else "Tidak ada data pemakaian tercatat pada tanggal ini.",
                        color = c.inkMuted,
                        fontSize = 12.sp
                    )
                } else {
                    if (selRec.startKwh > 0) {
                        Text(
                            text = (if (en) "Meter: " else "Meteran: ") +
                                "${L10n.fmtNum(lang, selRec.startKwh, 2)} -> ${L10n.fmtNum(lang, selRec.endKwh, 2)} kWh",
                            color = c.inkMuted,
                            fontSize = 12.sp
                        )
                    }
                    val activeHours = selRec.hours.mapIndexedNotNull { h, v -> if (v > 0) h to v else null }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CostBentoTile(if (en) "Energy" else "Energi", L10n.fmtNum(lang, selRec.usedKwh, 2) + " kWh", "", c.surfaceLowest, Modifier.weight(1f))
                        CostBentoTile(if (en) "Est. Cost" else "Biaya", L10n.fmtIdr(lang, selRec.usedKwh * tariff), "", c.surfaceLowest, Modifier.weight(1f))
                        CostBentoTile(if (en) "Active" else "Aktif", "${activeHours.size} ${if (en) "hrs" else "jam"}", "", c.surfaceLowest, Modifier.weight(1f))
                    }
                    if (activeHours.isNotEmpty()) {
                        Text(
                            text = if (en) "Hourly breakdown:" else "Rincian per jam:",
                            color = c.inkMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeHours.forEach { (h, kwh) ->
                                Box(
                                    modifier = Modifier
                                        .clip(ExpressiveShape.Pill)
                                        .background(c.surfaceLowest)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "%02d:00  %s kWh".format(h, L10n.fmtNum(lang, kwh, 2)),
                                        color = c.ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. 6-SENSOR BENTO GRID
        ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
            SectionLabel(if (en) "PCB Hardware Sensors" else "Sensor Suhu & Mekanik PCB")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorBentoTile(if (en) "Room T1" else "Ruang T1", L10n.fmtNum(lang, st.indoorTemp, 1) + " °C", c.ink, Modifier.weight(1f))
                SensorBentoTile("Evap T2", L10n.fmtNum(lang, st.indoorCoilTemp, 1) + " °C", c.accent, Modifier.weight(1f))
                SensorBentoTile(if (en) "Cond T3" else "Koil T3", L10n.fmtNum(lang, st.outdoorCoilTemp, 1) + " °C", c.thermal, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorBentoTile(if (en) "Out T4" else "Luar T4", L10n.fmtNum(lang, st.outdoorTemp, 1) + " °C", c.thermal, Modifier.weight(1f))
                SensorBentoTile(if (en) "Comp" else "Kompresor", "${st.compressorFreq} Hz", c.ink, Modifier.weight(1f))
                SensorBentoTile(if (en) "Fan" else "Kipas", "${st.indoorFanRpm} RPM", c.ink, Modifier.weight(1f))
            }
        }

        // 4. COHESIVE INVERTER DIAGNOSTICS CARD (unified tonal surface, crisp semantic pill)
        val dg = status.diagnosis
        val dText = L10n.diagText(lang, dg.code, dg.title, dg.summary, dg.hint)
        val (badgeBg, badgeFg, badgeTxt) = when (dg.tone) {
            "warn" -> Triple(c.warnBg, c.warnInk, if (en) "Attention" else "Perhatian")
            "cool" -> Triple(c.accentTint, c.accentTintInk, "Normal")
            else -> Triple(c.surfaceHigh, c.inkMuted, "Standby")
        }
        val tipIconColor = if (dg.tone == "warn") c.thermal else c.accent

        ExpressiveCard(containerColor = c.surface, cornerRadius = ExpressiveShape.Large, contentPadding = 18.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(if (en) "Inverter Diagnostics" else "Diagnosa Kerja AC")
                StatusPill(badgeTxt, badgeBg, badgeFg)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.surfaceLow)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(dText.title, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text(dText.summary, color = c.inkMuted, fontSize = 13.sp, lineHeight = 19.sp)
                if (dText.hint.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.surfaceHigh)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TipsAndUpdates,
                            contentDescription = null,
                            tint = tipIconColor,
                            modifier = Modifier.padding(top = 1.dp).size(16.dp)
                        )
                        Text(
                            text = (if (en) "Tip: " else "Saran: ") + dText.hint,
                            color = c.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            fun signed(v: Double) = (if (v > 0) "+" else "") + L10n.fmtNum(lang, v, 1) + " °C"
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorBentoTile("T1 - Set", signed(dg.deltaTarget), c.ink, Modifier.weight(1f), c.surfaceHigh)
                SensorBentoTile("T1 - T2", "${L10n.fmtNum(lang, dg.deltaCoil, 1)}° (${L10n.coilHealth(lang, dg.coilHealth)})", c.ink, Modifier.weight(1f), c.surfaceHigh)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorBentoTile("T3 - T4", signed(dg.deltaOutdoor), c.ink, Modifier.weight(1f), c.surfaceHigh)
                val tLbl = L10n.trendLabel(lang, dg.trendLabel)
                val trendTxt = if (dg.trendLabel == "Mengamati") tLbl else "$tLbl (${signed(dg.trendDelta10m)})"
                SensorBentoTile(if (en) "10-Min Trend" else "Tren 10 Mnt", trendTxt, c.ink, Modifier.weight(1f), c.surfaceHigh)
            }
        }
    }
}

@Composable
private fun CostBentoTile(label: String, primary: String, sub: String, bg: Color, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = c.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(primary, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub.isNotBlank()) {
            Text(sub, color = c.inkMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SensorBentoTile(
    label: String,
    value: String,
    valColor: Color,
    modifier: Modifier = Modifier,
    bg: Color = LocalAppColors.current.surfaceHigh
) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, color = c.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = valColor, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

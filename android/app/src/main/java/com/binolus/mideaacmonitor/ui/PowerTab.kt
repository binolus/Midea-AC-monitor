package com.binolus.mideaacmonitor.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: Power & Cost Hero
        PanelCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (en) "Power & Electricity Cost" else "Daya dan Biaya Listrik",
                        color = c.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val srcNote = when (status.wattSource) {
                        "direct" -> if (en) "Direct wattage sensor from AC" else "Pembacaan sensor watt langsung"
                        "standby" -> if (en) "AC off / compressor idle (standby)" else "AC mati / kompresor diam (standby)"
                        "delta" -> if (en) "Derived from +0.01 kWh tick (${status.wattWaitSec}s ago)" else "Dari laju +0,01 kWh (${status.wattWaitSec} dtk lalu)"
                        else -> if (en) "Waiting for first +0.01 kWh tick (${status.wattWaitSec}s)" else "Menunggu +0,01 kWh pertama (${status.wattWaitSec} dtk)"
                    }
                    Text(srcNote, color = c.inkMuted, fontSize = 12.sp)
                }
                StatusPill(
                    text = "Rp ${L10n.fmtNum(lang, status.tariffIdr, 0)}/kWh",
                    bg = c.surfaceAlt,
                    fg = c.inkMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = if (en) "Estimated Current Power" else "Estimasi Daya Saat Ini",
                        color = c.inkMuted,
                        fontSize = 12.sp
                    )
                    val wTxt = status.estimatedWatt?.let { "${it.roundToInt()} W" } ?: "-- W"
                    Text(wTxt, color = c.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
                val rateTxt = status.costPerHourIdr?.let {
                    "~" + L10n.fmtIdr(lang, it) + (if (en) " / hr" else " / jam")
                } ?: (if (en) "Waiting..." else "Menunggu...")
                Text(rateTxt, color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (en) "Compressor Load" else "Beban Kompresor", color = c.inkMuted, fontSize = 12.sp)
                    Text("${st.compressorFreq} Hz", color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { (st.compressorFreq / 90f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = c.accent,
                    trackColor = c.surfaceAlt
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CostStatBox(
                    label = if (en) "Today" else "Hari Ini",
                    primary = L10n.fmtIdr(lang, status.todayCostIdr),
                    sub = L10n.fmtNum(lang, status.todayKwh, 2) + " kWh",
                    modifier = Modifier.weight(1f)
                )
                CostStatBox(
                    label = if (en) "This Month" else "Bulan Ini",
                    primary = L10n.fmtIdr(lang, status.monthCostIdr),
                    sub = L10n.fmtNum(lang, status.monthKwh, 2) + " kWh",
                    modifier = Modifier.weight(1f)
                )
                val updTime = if (status.lastUpdated > 0) {
                    Instant.ofEpochSecond(status.lastUpdated)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                } else "--"
                CostStatBox(
                    label = if (en) "Total Meter" else "Meteran Total",
                    primary = L10n.fmtNum(lang, st.totalEnergyKwh, 2) + " kWh",
                    sub = updTime,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Card 2: 10-Year Monthly Power & Cost Calendar
        PanelCard {
            val dailyMap = (ui.history?.daily ?: emptyList()).associateBy { it.date }
            val ym = ui.calMonth
            val monthName = ym.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", loc))
            val today = LocalDate.now()

            var monthKwh = 0.0
            var activeDays = 0
            var maxDayKwh = 0.0
            for (d in 1..ym.lengthOfMonth()) {
                val key = ym.atDay(d).toString()
                val rec = dailyMap[key]
                if (rec != null && rec.usedKwh > 0) {
                    monthKwh += rec.usedKwh
                    activeDays++
                    if (rec.usedKwh > maxDayKwh) maxDayKwh = rec.usedKwh
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (en) "Power & Cost Calendar" else "Kalender Daya & Biaya",
                        color = c.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (activeDays > 0) {
                            if (en) "$monthName: ${L10n.fmtNum(lang, monthKwh, 2)} kWh (${L10n.fmtIdr(lang, monthKwh * tariff)}) across $activeDays days"
                            else "Total $monthName: ${L10n.fmtNum(lang, monthKwh, 2)} kWh (${L10n.fmtIdr(lang, monthKwh * tariff)}) di $activeDays hari"
                        } else {
                            if (en) "No records in $monthName" else "Belum ada catatan di $monthName"
                        },
                        color = c.inkMuted,
                        fontSize = 12.sp
                    )
                }
            }

            // Month navigation bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.prevMonth() }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev", tint = c.ink)
                }
                Text(monthName, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.nextMonth() }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = c.ink)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.surfaceAlt)
                            .border(1.dp, c.border, RoundedCornerShape(8.dp))
                            .clickable { vm.jumpToday() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (en) "Today" else "Hari Ini", color = c.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Weekdays header (Mon..Sun)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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

            // Calendar rows
            val startPad = ym.atDay(1).dayOfWeek.value - 1 // Mon=1 -> 0
            val totalCells = startPad + ym.lengthOfMonth()
            val rowCount = (totalCells + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 0 until rowCount) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0 until 7) {
                            val cellIdx = r * 7 + col
                            val dayNum = cellIdx - startPad + 1
                            if (dayNum !in 1..ym.lengthOfMonth()) {
                                Spacer(Modifier.weight(1f).height(48.dp))
                            } else {
                                val dateObj = ym.atDay(dayNum)
                                val rec = dailyMap[dateObj.toString()]
                                val kwh = rec?.usedKwh ?: 0.0
                                val isSel = dateObj == ui.selectedDate
                                val isToday = dateObj == today

                                val bg = when {
                                    isSel -> c.accent
                                    kwh <= 0 -> c.surfaceAlt
                                    kwh >= max(4.0, maxDayKwh * 0.7) -> c.warnBg
                                    else -> c.accentTint
                                }
                                val fg = when {
                                    isSel -> c.accentInk
                                    kwh <= 0 -> c.inkMuted
                                    kwh >= max(4.0, maxDayKwh * 0.7) -> c.warnInk
                                    else -> c.accentTintInk
                                }
                                val borderColor = when {
                                    isSel -> c.accent
                                    isToday -> c.accent
                                    else -> c.border
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .border(if (isToday) 2.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
                                        .clickable { vm.selectDate(dateObj) }
                                        .padding(2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(dayNum.toString(), color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (kwh > 0) L10n.fmtNum(lang, kwh, 1) + "k" else "-",
                                        color = fg,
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

            // Selected date detail card
            val selRec = dailyMap[ui.selectedDate.toString()]
            val dateHeading = ui.selectedDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(loc))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surfaceAlt)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(dateHeading, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
                        CostStatBox(
                            label = if (en) "Total Energy" else "Total Energi",
                            primary = L10n.fmtNum(lang, selRec.usedKwh, 2) + " kWh",
                            sub = "",
                            modifier = Modifier.weight(1f)
                        )
                        CostStatBox(
                            label = if (en) "Est. Cost" else "Estimasi Biaya",
                            primary = L10n.fmtIdr(lang, selRec.usedKwh * tariff),
                            sub = "",
                            modifier = Modifier.weight(1f)
                        )
                        CostStatBox(
                            label = if (en) "Active Hrs" else "Jam Aktif",
                            primary = "${activeHours.size} ${if (en) "hrs" else "jam"}",
                            sub = "",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (activeHours.isNotEmpty()) {
                        Text(
                            text = if (en) "Hourly breakdown:" else "Rincian per jam:",
                            color = c.inkMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeHours.forEach { (h, kwh) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(c.surface)
                                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "%02d:00  %s kWh".format(h, L10n.fmtNum(lang, kwh, 2)),
                                        color = c.ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 3: 6-Sensor Hardware Strip
        PanelCard {
            Text(
                text = if (en) "Temperature & Hardware Sensors" else "Sensor Suhu dan Mekanik Unit",
                color = c.ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorTile(if (en) "Room (T1)" else "Ruang (T1)", L10n.fmtNum(lang, st.indoorTemp, 1) + " °C", c.ink, Modifier.weight(1f))
                SensorTile(if (en) "Evap (T2)" else "Evap (T2)", L10n.fmtNum(lang, st.indoorCoilTemp, 1) + " °C", c.accent, Modifier.weight(1f))
                SensorTile(if (en) "Cond (T3)" else "Koil Out (T3)", L10n.fmtNum(lang, st.outdoorCoilTemp, 1) + " °C", c.thermal, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorTile(if (en) "Outdoor (T4)" else "Luar (T4)", L10n.fmtNum(lang, st.outdoorTemp, 1) + " °C", c.thermal, Modifier.weight(1f))
                SensorTile(if (en) "Compressor" else "Kompresor", "${st.compressorFreq} Hz", c.ink, Modifier.weight(1f))
                SensorTile(if (en) "Indoor Fan" else "Kipas Indoor", "${st.indoorFanRpm} RPM", c.ink, Modifier.weight(1f))
            }
        }

        // Card 4: Inverter Diagnostics
        val dg = status.diagnosis
        PanelCard {
            val dText = L10n.diagText(lang, dg.code, dg.title, dg.summary, dg.hint)
            val (badgeBg, badgeFg, badgeTxt) = when (dg.tone) {
                "warn" -> Triple(c.warnBg, c.warnInk, if (en) "Attention" else "Perhatian")
                "cool" -> Triple(c.accentTint, c.accentTintInk, "Normal")
                else -> Triple(c.surfaceAlt, c.inkMuted, "Standby")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (en) "Inverter Diagnostics" else "Diagnosa Kerja AC",
                    color = c.ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                StatusPill(badgeTxt, badgeBg, badgeFg)
            }

            Text(dText.title, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(dText.summary, color = c.inkMuted, fontSize = 13.sp)
            if (dText.hint.isNotBlank()) {
                Text(
                    text = (if (en) "Tip: " else "Saran: ") + dText.hint,
                    color = c.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            fun signed(v: Double) = (if (v > 0) "+" else "") + L10n.fmtNum(lang, v, 1) + " °C"
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorTile("T1 - Set", signed(dg.deltaTarget), c.ink, Modifier.weight(1f))
                SensorTile("T1 - T2", "${L10n.fmtNum(lang, dg.deltaCoil, 1)}° (${L10n.coilHealth(lang, dg.coilHealth)})", c.ink, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorTile("T3 - T4", signed(dg.deltaOutdoor), c.ink, Modifier.weight(1f))
                val tLbl = L10n.trendLabel(lang, dg.trendLabel)
                val trendTxt = if (dg.trendLabel == "Mengamati") tLbl else "$tLbl (${signed(dg.trendDelta10m)})"
                SensorTile(if (en) "10-Min Trend" else "Tren 10 Mnt", trendTxt, c.ink, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CostStatBox(label: String, primary: String, sub: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceAlt)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = c.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(primary, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub.isNotBlank()) {
            Text(sub, color = c.inkMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SensorTile(label: String, value: String, valColor: Color, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceAlt)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, color = c.inkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = valColor, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

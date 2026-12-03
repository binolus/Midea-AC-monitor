package com.binolus.mideaacmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.binolus.mideaacmonitor.UiState
import com.binolus.mideaacmonitor.i18n.L10n

@Composable
fun SensorTab(ui: UiState) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val status = ui.status ?: return
    val st = status.state
    val roomTemp = status.displayRoomTemp()
    val roomSub = if (st.followMe) "Remote (Follow Me)" else (if (en) "AC (Ceiling)" else "Sensor AC")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
            SectionLabel(if (en) "PCB Hardware Sensors" else "Sensor Suhu & Mekanik PCB")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorBentoTile(
                    label = if (en) "Room T1" else "Ruang T1",
                    value = L10n.fmtNum(lang, roomTemp, 1) + " °C",
                    valColor = c.ink,
                    modifier = Modifier.weight(1f),
                    sub = roomSub
                )
                SensorBentoTile("Evap T2", L10n.fmtNum(lang, st.indoorCoilTemp, 1) + " °C", c.accent, Modifier.weight(1f))
                SensorBentoTile(if (en) "Cond T3" else "Koil T3", L10n.fmtNum(lang, st.outdoorCoilTemp, 1) + " °C", c.thermal, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorBentoTile(if (en) "Out T4" else "Luar T4", L10n.fmtNum(lang, st.outdoorTemp, 1) + " °C", c.thermal, Modifier.weight(1f))
                SensorBentoTile(if (en) "Comp" else "Kompresor", "${st.compressorFreq} Hz", c.ink, Modifier.weight(1f))
                SensorBentoTile(if (en) "Fan" else "Kipas", "${st.indoorFanRpm} RPM", c.ink, Modifier.weight(1f))
            }
        }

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
private fun SensorBentoTile(
    label: String,
    value: String,
    valColor: Color,
    modifier: Modifier = Modifier,
    bg: Color = LocalAppColors.current.surfaceHigh,
    sub: String = ""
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
        if (sub.isNotBlank()) {
            Text(sub, color = c.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

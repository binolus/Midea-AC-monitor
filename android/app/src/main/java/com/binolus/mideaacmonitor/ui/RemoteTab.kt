package com.binolus.mideaacmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.binolus.mideaacmonitor.MainViewModel
import com.binolus.mideaacmonitor.UiState
import com.binolus.mideaacmonitor.data.ControlRequest
import com.binolus.mideaacmonitor.i18n.L10n
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun RemoteTab(ui: UiState, vm: MainViewModel) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val status = ui.status ?: return
    val st = status.state
    val focusMgr = LocalFocusManager.current

    var typedTemp by remember { mutableStateOf("") }
    var tempDirty by remember { mutableStateOf(false) }

    LaunchedEffect(st.targetTemp) {
        if (!tempDirty) {
            typedTemp = if (st.targetTemp >= 16.0) {
                val r = (st.targetTemp * 10).roundToInt() / 10.0
                if (r % 1.0 == 0.0) r.toInt().toString() else r.toString()
            } else ""
        }
    }

    // 1-second tick for timer countdown
    var nowEpoch by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(status.timerOffAt) {
        while (status.timerOffAt > 0) {
            nowEpoch = System.currentTimeMillis() / 1000L
            delay(1000L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: Thermostat & Controls
        PanelCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (en) "Temperature Control" else "Kontrol Suhu",
                        color = c.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = (if (en) "Room (T1): " else "Ruang (T1): ") +
                                L10n.fmtNum(lang, st.indoorTemp, 1) + " °C",
                            color = c.inkMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusPill(
                            text = if (st.followMe) "Follow Me" else (if (en) "AC Sensor" else "Sensor AC"),
                            bg = if (st.followMe) c.accentTint else c.surfaceAlt,
                            fg = if (st.followMe) c.accentTintInk else c.inkMuted
                        )
                    }
                }

                val pwrBg = if (st.power) c.powerOn else c.surfaceAlt
                val pwrFg = if (st.power) c.powerOnInk else c.ink
                Button(
                    onClick = {
                        val next = !st.power
                        vm.sendControl(
                            ControlRequest(power = next),
                            if (next) "AC turned on" else "AC turned off",
                            if (next) "AC dinyalakan" else "AC dimatikan"
                        )
                    },
                    enabled = !ui.isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pwrBg, contentColor = pwrFg)
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (st.power) (if (en) "On" else "Nyala") else (if (en) "Off" else "Mati"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Target temp stepper + typable input
            fun commitTypedTemp() {
                val v = typedTemp.replace(",", ".").trim().toDoubleOrNull()
                if (v != null && v in 16.0..30.0) {
                    val rounded = (v * 2.0).roundToInt() / 2.0
                    tempDirty = false
                    focusMgr.clearFocus()
                    vm.sendControl(
                        ControlRequest(targetTemp = rounded),
                        "Target temp set to ${L10n.fmtNum("en", rounded, 1)} °C",
                        "Target suhu ${L10n.fmtNum("id", rounded, 1)} °C"
                    )
                } else {
                    tempDirty = false
                    typedTemp = st.targetTemp.toString()
                    focusMgr.clearFocus()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceAlt)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .clickable(enabled = !ui.isBusy) {
                            val next = (st.targetTemp - 0.5).coerceAtLeast(16.0)
                            vm.sendControl(
                                ControlRequest(targetTemp = next),
                                "Target temp set to ${L10n.fmtNum("en", next, 1)} °C",
                                "Target suhu ${L10n.fmtNum("id", next, 1)} °C"
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (en) "-0.5" else "-0,5", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (en) "Target Temp (16-30 °C)" else "Target Suhu (16-30 °C)",
                        color = c.inkMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = typedTemp,
                        onValueChange = {
                            typedTemp = it.take(5)
                            tempDirty = true
                        },
                        singleLine = true,
                        enabled = !ui.isBusy,
                        textStyle = TextStyle(
                            color = c.ink,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        ),
                        suffix = { Text("°C", color = c.inkMuted, fontWeight = FontWeight.Bold) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { commitTypedTemp() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (tempDirty) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { commitTypedTemp() },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk)
                        ) {
                            Text(if (en) "Apply Temp" else "Terapkan Suhu", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceAlt)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .clickable(enabled = !ui.isBusy) {
                            val next = (st.targetTemp + 0.5).coerceAtMost(30.0)
                            vm.sendControl(
                                ControlRequest(targetTemp = next),
                                "Target temp set to ${L10n.fmtNum("en", next, 1)} °C",
                                "Target suhu ${L10n.fmtNum("id", next, 1)} °C"
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (en) "+0.5" else "+0,5", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Mode
            Text(if (en) "Operating Mode" else "Mode Operasi", color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val modes = listOf("Cool" to 2, "Dry" to 3, "Fan" to 5, "Auto" to 1)
            SegmentedChoiceRow(
                options = modes.map { it.first to (st.mode == it.second) },
                enabled = !ui.isBusy
            ) { idx ->
                val (lbl, v) = modes[idx]
                vm.sendControl(ControlRequest(mode = v), "$lbl selected", "$lbl dipilih")
            }

            // Fan Speed
            Text(if (en) "Fan Speed" else "Kecepatan Kipas", color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val fans = listOf(
                Triple("Auto", 102, st.fanSpeed == 102),
                Triple("Low", 40, st.fanSpeed in 1..40),
                Triple("Med", 60, st.fanSpeed in 41..60),
                Triple("High", 80, st.fanSpeed in 61..100)
            )
            SegmentedChoiceRow(
                options = fans.map { it.first to it.third },
                enabled = !ui.isBusy
            ) { idx ->
                val (lbl, v, _) = fans[idx]
                vm.sendControl(ControlRequest(fanSpeed = v), "Fan $lbl", "Kipas $lbl")
            }

            // Swing (2 buttons: Off / Vertical)
            Text(if (en) "Swing" else "Arah Swing", color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val swingVert = (st.swingMode and 12) != 0
            SegmentedChoiceRow(
                options = listOf(
                    (if (en) "Off" else "Mati") to !swingVert,
                    (if (en) "Vertical" else "Vertikal") to swingVert
                ),
                enabled = !ui.isBusy
            ) { idx ->
                val v = if (idx == 1) 12 else 0
                vm.sendControl(
                    ControlRequest(swingMode = v),
                    if (v == 12) "Vertical swing on" else "Swing off",
                    if (v == 12) "Swing Vertikal aktif" else "Swing mati"
                )
            }

            // Extra features
            Text(if (en) "Extra Features" else "Fitur Tambahan", color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeatureToggleTile("ECO", active = st.eco, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    val n = !st.eco
                    vm.sendControl(ControlRequest(eco = n), if (n) "ECO on" else "ECO off", if (n) "Mode ECO aktif" else "Mode ECO mati")
                }
                FeatureToggleTile("Turbo", active = st.turbo, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    val n = !st.turbo
                    vm.sendControl(ControlRequest(turbo = n), if (n) "Turbo on" else "Turbo off", if (n) "Mode Turbo aktif" else "Mode Turbo mati")
                }
                FeatureToggleTile("Sleep", active = st.sleep, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    val n = !st.sleep
                    vm.sendControl(ControlRequest(sleep = n), if (n) "Sleep on" else "Sleep off", if (n) "Mode Sleep aktif" else "Mode Sleep mati")
                }
                FeatureToggleTile(if (en) "LED" else "Layar", active = st.displayOn, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    vm.toggleDisplay()
                }
            }
        }

        // Card 2: Router Automation & Auto-Off Timer
        PanelCard {
            val au = status.automation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (en) "Router Automation & Timer" else "Otomasi & Timer Router",
                        color = c.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (en) "Runs 24/7 on OpenWrt even when phone is off" else "Berjalan 24/7 di OpenWrt meski HP ditutup",
                        color = c.inkMuted,
                        fontSize = 12.sp
                    )
                }
                val badgeText = when {
                    au.activeAction == "boost" -> if (en) "Boost Active" else "Boost Aktif"
                    au.activeAction == "guard" -> if (en) "Guard Active" else "Guard Aktif"
                    au.antiBego || au.antiOvercool -> if (en) "Standby" else "Siaga"
                    else -> "Manual"
                }
                val activeAny = au.antiBego || au.antiOvercool || au.activeAction.isNotBlank()
                StatusPill(
                    text = badgeText,
                    bg = if (activeAny) c.accentTint else c.surfaceAlt,
                    fg = if (activeAny) c.accentTintInk else c.inkMuted
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeatureToggleTile(
                    title = "Anti-Bego",
                    subtitle = if (en) "Auto-Turbo if stalled" else "Auto-Turbo jika tertahan",
                    active = au.antiBego,
                    modifier = Modifier.weight(1f)
                ) { vm.toggleAutomation(antiBego = !au.antiBego) }

                FeatureToggleTile(
                    title = "Anti-Overcool",
                    subtitle = if (en) "Shift +1°C when cold" else "Geser +1°C saat dingin",
                    active = au.antiOvercool,
                    modifier = Modifier.weight(1f)
                ) { vm.toggleAutomation(antiOvercool = !au.antiOvercool) }
            }

            Text(
                text = L10n.autoNote(lang, au.note),
                color = c.inkMuted,
                fontSize = 12.sp
            )

            // Auto-off Timer
            val remSec = (status.timerOffAt - nowEpoch).coerceAtLeast(0L)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (en) "Auto-Off Timer" else "Timer Mati Otomatis",
                    color = c.inkMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                val timerText = if (remSec > 0) {
                    val h = remSec / 3600
                    val m = (remSec % 3600) / 60
                    val s = remSec % 60
                    val offAt = Instant.ofEpochSecond(status.timerOffAt)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                    val prefix = if (en) "Off in" else "Mati dalam"
                    "$prefix %02d:%02d:%02d ($offAt)".format(h, m, s)
                } else {
                    if (en) "Off" else "Nonaktif"
                }
                Text(
                    text = timerText,
                    color = if (remSec > 0) c.accent else c.inkMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            val presets = listOf(60, 120, 240, 360)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { mins ->
                    val hrs = mins / 60
                    val lbl = if (en) "${hrs}h" else "$hrs Jam"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surfaceAlt)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .clickable { vm.setTimer(mins) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (remSec > 0) {
                OutlinedButton(
                    onClick = { vm.setTimer(0) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (en) "Cancel Auto-Off Timer" else "Batalkan Timer Mati", color = c.errInk, fontWeight = FontWeight.Bold)
                }
            }

            // Follow Me info card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surfaceAlt)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (en) "Room Sensor Source (T1)" else "Status Sensor Suhu Ruang (T1)",
                        color = c.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = if (st.followMe) "Follow Me" else (if (en) "AC Sensor" else "Sensor AC"),
                        bg = if (st.followMe) c.accentTint else c.surface,
                        fg = if (st.followMe) c.accentTintInk else c.inkMuted
                    )
                }
                Text(
                    text = if (st.followMe) {
                        if (en) "Follow Me ACTIVE. T1 is read from the remote/external sensor instead of the ceiling unit."
                        else "Mode Follow Me AKTIF. Suhu T1 dibaca dari sensor remote/eksternal, bukan dari unit AC di plafon."
                    } else {
                        if (en) "Follow Me off. T1 is read from the built-in indoor ceiling sensor."
                        else "Mode Follow Me mati. Suhu T1 dibaca dari sensor bawaan unit indoor di plafon."
                    },
                    color = c.inkMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

package com.binolus.mideaacmonitor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteTab(ui: UiState, vm: MainViewModel) {
    val c = LocalAppColors.current
    val haptic = LocalHapticFeedback.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val status = ui.status ?: return
    val st = status.state

    var showTempDialog by remember { mutableStateOf(false) }
    var draftTemp by remember { mutableStateOf("") }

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
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(if (en) "Room Sensor (T1)" else "Sensor Suhu Ruang (T1)")
                StatusPill(
                    text = if (st.followMe) "Follow Me" else (if (en) "AC Sensor" else "Sensor AC"),
                    bg = if (st.followMe) c.powerOnBg else c.surfaceHigh,
                    fg = if (st.followMe) c.powerOn else c.inkMuted
                )
            }

            Text(
                text = if (st.followMe) {
                    if (en) "Follow Me ACTIVE. T1 is read from the external sensor instead of the ceiling indoor unit."
                    else "Mode Follow Me AKTIF. Suhu T1 dibaca dari sensor eksternal, bukan dari unit AC di plafon."
                } else {
                    if (en) "Follow Me is off. T1 is read from the built-in indoor unit ceiling sensor."
                    else "Mode Follow Me mati. Suhu T1 dibaca dari sensor bawaan unit indoor di plafon."
                },
                color = c.inkMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            val hum = status.freshHumidity()
            if (hum != null) {
                Text(
                    text = if (en) "Sensor humidity: ${L10n.fmtNum(lang, hum, 1)} %RH"
                    else "Kelembapan sensor: ${L10n.fmtNum(lang, hum, 1)} %RH",
                    color = c.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = if (status.followMeEspOnline) "ESP32: Online" else "ESP32: Offline",
                    bg = if (status.followMeEspOnline) c.powerOnBg else c.surfaceHigh,
                    fg = if (status.followMeEspOnline) c.powerOn else c.inkMuted
                )
                val xiaomiBase = if (status.followMeSensorOnline) {
                    if (en) "Xiaomi: Connected" else "Xiaomi: Terhubung"
                } else {
                    if (en) "Xiaomi: Disconnected" else "Xiaomi: Terputus"
                }
                val xiaomiText = if (status.followMeSensorOnline && status.followMeBattery > 0.0) {
                    "$xiaomiBase • ${status.followMeBattery.roundToInt()}%"
                } else {
                    xiaomiBase
                }
                StatusPill(
                    text = xiaomiText,
                    bg = if (status.followMeSensorOnline) c.powerOnBg else c.surfaceHigh,
                    fg = if (status.followMeSensorOnline) c.powerOn else c.inkMuted
                )
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    vm.toggleFollowMe()
                },
                enabled = !ui.isBusy,
                shape = ExpressiveShape.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (st.followMe) c.surfaceHigh else c.accent,
                    contentColor = if (st.followMe) c.ink else c.accentInk
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (st.followMe) {
                        if (en) "Turn Follow Me Off" else "Matikan Follow Me"
                    } else {
                        if (en) "Turn Follow Me On" else "Aktifkan Follow Me"
                    },
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // 1. HERO THERMOSTAT CARD (Expressive 28dp rounded tonal surface)
        val heroBg by animateColorAsState(
            targetValue = if (st.power) c.accentTint.copy(alpha = if (c.isDark) 0.36f else 0.52f) else c.surface,
            label = "heroBg"
        )
        ExpressiveCard(containerColor = heroBg, cornerRadius = ExpressiveShape.ExtraLarge, contentPadding = 20.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = if (st.power) "${st.modeName} • ${st.compressorFreq} Hz" else (if (en) "Standby" else "Mati"),
                            bg = if (st.power) c.accent else c.surfaceHighest,
                            fg = if (st.power) c.accentInk else c.inkMuted,
                            icon = if (st.power) Icons.Rounded.AcUnit else Icons.Rounded.PowerSettingsNew
                        )
                        StatusPill(
                            text = if (st.followMe) "Follow Me" else (if (en) "AC Sensor" else "Sensor AC"),
                            bg = if (st.followMe) c.powerOnBg else c.surfaceHigh,
                            fg = if (st.followMe) c.powerOn else c.inkMuted
                        )
                    }
                }

                // Morphing Expressive Power Capsule
                val pwrRadius by animateDpAsState(
                    targetValue = if (st.power) 28.dp else 16.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "pwrRad"
                )
                val pwrBg by animateColorAsState(
                    targetValue = if (st.power) c.powerOn else c.surfaceHighest,
                    label = "pwrBg"
                )
                val pwrFg by animateColorAsState(
                    targetValue = if (st.power) c.powerOnInk else c.ink,
                    label = "pwrFg"
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(pwrRadius))
                        .background(pwrBg)
                        .clickable(enabled = !ui.isBusy) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val next = !st.power
                            vm.sendControl(
                                ControlRequest(power = next),
                                if (next) "AC turned on" else "AC turned off",
                                if (next) "AC dinyalakan" else "AC dimatikan"
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = pwrFg, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (st.power) (if (en) "On" else "Nyala") else (if (en) "Off" else "Mati"),
                        color = pwrFg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Center Expressive Target Dial + Tactile -0.5 / +0.5 Pill Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 64.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(c.surfaceLowest)
                        .clickable(enabled = !ui.isBusy) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = (st.targetTemp - 0.5).coerceAtLeast(16.0)
                            vm.sendControl(
                                ControlRequest(targetTemp = next),
                                "Target temp ${L10n.fmtNum("en", next, 1)} °C",
                                "Target suhu ${L10n.fmtNum("id", next, 1)} °C"
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "-0.5", tint = c.ink, modifier = Modifier.size(28.dp))
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(enabled = !ui.isBusy) {
                            val r = (st.targetTemp * 10).roundToInt() / 10.0
                            draftTemp = if (r % 1.0 == 0.0) r.toInt().toString() else r.toString()
                            showTempDialog = true
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = L10n.fmtNum(lang, st.targetTemp, 1),
                            color = c.ink,
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-2).sp
                        )
                        Text(
                            text = "°C",
                            color = c.inkMuted,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 10.dp, start = 2.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = c.accent, modifier = Modifier.size(12.dp))
                        Text(
                            text = if (en) "Tap to type 16-30°" else "Ketuk untuk ketik 16-30°",
                            color = c.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 64.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(c.surfaceLowest)
                        .clickable(enabled = !ui.isBusy) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = (st.targetTemp + 0.5).coerceAtMost(30.0)
                            vm.sendControl(
                                ControlRequest(targetTemp = next),
                                "Target temp ${L10n.fmtNum("en", next, 1)} °C",
                                "Target suhu ${L10n.fmtNum("id", next, 1)} °C"
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "+0.5", tint = c.ink, modifier = Modifier.size(28.dp))
                }
            }

            // Room Temperature & Delta Banner
            val roomTemp = status.displayRoomTemp()
            val delta = roomTemp - st.targetTemp
            val deltaSign = if (delta > 0) "+" else ""
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.surfaceLowest.copy(alpha = 0.85f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Thermostat, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = (if (en) "Room T1 " else "Ruang T1 ") + L10n.fmtNum(lang, roomTemp, 1) + " °C",
                        color = c.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "$deltaSign${L10n.fmtNum(lang, delta, 1)} °C",
                    color = if (delta > 1.0) c.thermal else c.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // 2. EXPRESSIVE CONTROLS DECK
        ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
            SectionLabel(if (en) "Operating Mode" else "Mode Operasi")
            val modes = listOf(
                Triple("Cool", 2, Icons.Rounded.AcUnit),
                Triple("Dry", 3, Icons.Rounded.WaterDrop),
                Triple("Fan", 5, Icons.Rounded.Air),
                Triple("Auto", 1, Icons.Rounded.AutoAwesome)
            )
            ExpressiveConnectedGroup(
                options = modes.map { ConnectedOption(it.first, st.mode == it.second, it.third) },
                enabled = !ui.isBusy
            ) { idx ->
                val (lbl, v, _) = modes[idx]
                vm.sendControl(ControlRequest(mode = v), "$lbl selected", "$lbl dipilih")
            }

            SectionLabel(if (en) "Fan Speed" else "Kecepatan Kipas")
            val fans = listOf(
                Triple("Auto", 102, st.fanSpeed == 102),
                Triple("Low", 40, st.fanSpeed in 1..40),
                Triple("Med", 60, st.fanSpeed in 41..60),
                Triple("High", 80, st.fanSpeed in 61..100)
            )
            ExpressiveConnectedGroup(
                options = fans.map { ConnectedOption(it.first, it.third) },
                enabled = !ui.isBusy
            ) { idx ->
                val (lbl, v, _) = fans[idx]
                vm.sendControl(ControlRequest(fanSpeed = v), "Fan $lbl", "Kipas $lbl")
            }

            SectionLabel(if (en) "Swing" else "Arah Swing")
            val swingVert = (st.swingMode and 12) != 0
            ExpressiveConnectedGroup(
                options = listOf(
                    ConnectedOption(if (en) "Off" else "Mati", !swingVert),
                    ConnectedOption(if (en) "Vertical" else "Vertikal", swingVert, Icons.Rounded.SwapVert)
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

            SectionLabel(if (en) "Quick Features" else "Fitur Tambahan")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveToggleChip("ECO", icon = Icons.Rounded.Eco, active = st.eco, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    val n = !st.eco
                    vm.sendControl(ControlRequest(eco = n), if (n) "ECO on" else "ECO off", if (n) "Mode ECO aktif" else "Mode ECO mati")
                }
                ExpressiveToggleChip("Turbo", icon = Icons.Rounded.Bolt, active = st.turbo, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    val n = !st.turbo
                    vm.sendControl(ControlRequest(turbo = n), if (n) "Turbo on" else "Turbo off", if (n) "Mode Turbo aktif" else "Mode Turbo mati")
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveToggleChip("Sleep", icon = Icons.Rounded.Bedtime, active = st.sleep, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    val n = !st.sleep
                    vm.sendControl(ControlRequest(sleep = n), if (n) "Sleep on" else "Sleep off", if (n) "Mode Sleep aktif" else "Mode Sleep mati")
                }
                ExpressiveToggleChip(if (en) "LED Display" else "Layar LED", icon = Icons.Rounded.LightMode, active = st.displayOn, enabled = !ui.isBusy, modifier = Modifier.weight(1f)) {
                    vm.toggleDisplay()
                }
            }
        }

        // 3. ROUTER AUTOMATION & TIMER DECK
        ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
            val au = status.automation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (en) "Router Automation" else "Otomasi Router 24/7",
                        color = c.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = L10n.autoNote(lang, au.note),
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
                    bg = if (activeAny) c.accentTint else c.surfaceHigh,
                    fg = if (activeAny) c.accentTintInk else c.inkMuted
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveToggleChip(
                    title = "Anti-Bego",
                    subtitle = if (en) "Auto-Turbo if stalled" else "Auto-Turbo jika tertahan",
                    active = au.antiBego,
                    modifier = Modifier.weight(1f)
                ) { vm.toggleAutomation(antiBego = !au.antiBego) }

                ExpressiveToggleChip(
                    title = "Anti-Overcool",
                    subtitle = if (en) "Shift +1°C when cold" else "Geser +1°C saat dingin",
                    active = au.antiOvercool,
                    modifier = Modifier.weight(1f)
                ) { vm.toggleAutomation(antiOvercool = !au.antiOvercool) }
            }

            // Auto-Off Timer
            val remSec = (status.timerOffAt - nowEpoch).coerceAtLeast(0L)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                    SectionLabel(if (en) "Auto-Off Timer" else "Timer Mati Otomatis")
                }
                val timerText = if (remSec > 0) {
                    val h = remSec / 3600
                    val m = (remSec % 3600) / 60
                    val s = remSec % 60
                    val offAt = Instant.ofEpochSecond(status.timerOffAt)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                    "%02d:%02d:%02d ($offAt)".format(h, m, s)
                } else {
                    if (en) "Off" else "Nonaktif"
                }
                StatusPill(
                    text = timerText,
                    bg = if (remSec > 0) c.accentTint else c.surfaceHigh,
                    fg = if (remSec > 0) c.accentTintInk else c.inkMuted
                )
            }

            val presets = listOf(60, 120, 240, 360)
            ExpressiveConnectedGroup(
                options = presets.map { mins ->
                    val hrs = mins / 60
                    ConnectedOption(if (en) "${hrs}h" else "$hrs Jam", false)
                },
                compact = true
            ) { idx -> vm.setTimer(presets[idx]) }

            if (remSec > 0) {
                OutlinedButton(
                    onClick = { vm.setTimer(0) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveShape.Pill,
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    Text(if (en) "Cancel Auto-Off Timer" else "Batalkan Timer Mati", color = c.errInk, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Expressive numeric input dialog when tapping the big target temperature
    if (showTempDialog) {
        fun submit() {
            val v = draftTemp.replace(",", ".").trim().toDoubleOrNull()
            if (v != null && v in 16.0..30.0) {
                val rounded = (v * 2.0).roundToInt() / 2.0
                vm.sendControl(
                    ControlRequest(targetTemp = rounded),
                    "Target temp set to ${L10n.fmtNum("en", rounded, 1)} °C",
                    "Target suhu ${L10n.fmtNum("id", rounded, 1)} °C"
                )
            }
            showTempDialog = false
        }

        AlertDialog(
            onDismissRequest = { showTempDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = c.surface,
            title = {
                Text(
                    text = if (en) "Set Target Temperature" else "Ketik Target Suhu",
                    color = c.ink,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                OutlinedTextField(
                    value = draftTemp,
                    onValueChange = { draftTemp = it.take(5) },
                    singleLine = true,
                    label = { Text("16 - 30 °C") },
                    suffix = { Text("°C") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { submit() },
                    shape = ExpressiveShape.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk)
                ) {
                    Text(if (en) "Apply" else "Terapkan", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTempDialog = false }) {
                    Text(if (en) "Cancel" else "Batal")
                }
            }
        )
    }
}

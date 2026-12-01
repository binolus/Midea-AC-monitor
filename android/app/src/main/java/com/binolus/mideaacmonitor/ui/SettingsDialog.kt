package com.binolus.mideaacmonitor.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.binolus.mideaacmonitor.BuildConfig
import com.binolus.mideaacmonitor.MainViewModel
import com.binolus.mideaacmonitor.UiState
import com.binolus.mideaacmonitor.i18n.L10n

@Composable
fun SettingsDialog(ui: UiState, vm: MainViewModel) {
    val c = LocalAppColors.current
    var primaryUrl by remember { mutableStateOf(ui.prefs.primaryUrl) }
    var fallbackUrl by remember { mutableStateOf(ui.prefs.fallbackUrl) }
    var lang by remember { mutableStateOf(ui.prefs.lang) }
    var themeMode by remember { mutableStateOf(ui.prefs.themeMode) }
    var dynamicColor by remember { mutableStateOf(ui.prefs.dynamicColor) }
    var strip by remember { mutableStateOf(ui.prefs.strip) }
    var tariffStr by remember { mutableStateOf((ui.status?.tariffIdr ?: 1444.70).toString()) }
    var beepOn by remember { mutableStateOf(ui.status?.beepOn ?: false) }
    val en = L10n.isEn(lang)

    Dialog(
        onDismissRequest = { vm.setSettingsOpen(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 22.dp),
            shape = RoundedCornerShape(28.dp),
            color = c.bg,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (en) "Settings" else "Pengaturan",
                            color = c.ink,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black
                        )
                        StatusPill(
                            text = "v${BuildConfig.VERSION_NAME}",
                            bg = c.accentTint,
                            fg = c.accentTintInk
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(c.surfaceHigh)
                            .clickable { vm.setSettingsOpen(false) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.ink, modifier = Modifier.size(18.dp))
                    }
                }

                // 1. Router Connection Card
                ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
                    SectionLabel(if (en) "Router Connection (Auto LAN -> Tailscale)" else "Koneksi Router (Otomatis LAN -> Tailscale)")
                    OutlinedTextField(
                        value = primaryUrl,
                        onValueChange = { primaryUrl = it },
                        label = { Text(if (en) "Primary LAN URL" else "Alamat LAN Utama") },
                        placeholder = { Text("http://192.168.11.1:14123") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fallbackUrl,
                        onValueChange = { fallbackUrl = it },
                        label = { Text(if (en) "Fallback Tailscale URL (optional)" else "Alamat Tailscale Cadangan (opsional)") },
                        placeholder = { Text("http://100.x.y.z:14123") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2. Appearance Card (Language + Theme + Material You Dynamic Color)
                ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
                    SectionLabel(if (en) "Appearance & Language" else "Tampilan & Bahasa")
                    ExpressiveConnectedGroup(
                        options = listOf(
                            ConnectedOption("Indonesia", lang == "id"),
                            ConnectedOption("English", lang == "en")
                        ),
                        compact = true
                    ) { idx ->
                        val nextLang = if (idx == 1) "en" else "id"
                        lang = nextLang
                        vm.updateAppearance(lang = nextLang)
                    }

                    ExpressiveConnectedGroup(
                        options = listOf(
                            ConnectedOption(if (en) "System" else "Sistem", themeMode == "system"),
                            ConnectedOption(if (en) "Light" else "Terang", themeMode == "light"),
                            ConnectedOption(if (en) "Dark" else "Gelap", themeMode == "dark")
                        ),
                        compact = true
                    ) { idx ->
                        val nextTheme = listOf("system", "light", "dark")[idx]
                        themeMode = nextTheme
                        vm.updateAppearance(themeMode = nextTheme)
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.surfaceHigh)
                                .clickable {
                                    val nextDyn = !dynamicColor
                                    dynamicColor = nextDyn
                                    vm.updateAppearance(dynamicColor = nextDyn)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = if (en) "Material You Dynamic Color" else "Warna Dinamis Material You",
                                        color = c.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (en) "Match app accents to your wallpaper" else "Sesuaikan aksen warna dengan wallpaper HP",
                                        color = c.inkMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Switch(
                                checked = dynamicColor,
                                onCheckedChange = {
                                    dynamicColor = it
                                    vm.updateAppearance(dynamicColor = it)
                                }
                            )
                        }
                    }
                }

                // 3. Expressive Grouped Stack: Top Status Bar Items
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)) {
                        SectionLabel(if (en) "Top Status Bar Metrics" else "Metrik Bar Status Atas")
                    }
                    fun setStrip(next: com.binolus.mideaacmonitor.data.StripPrefs) {
                        strip = next
                        vm.updateAppearance(strip = next)
                    }
                    val stripItems = listOf(
                        Triple(if (en) "Room Temp (T1)" else "Suhu Ruang (T1)", strip.showT1) { v: Boolean -> setStrip(strip.copy(showT1 = v)) },
                        Triple(if (en) "Target Temp" else "Target Suhu", strip.showTarget) { v: Boolean -> setStrip(strip.copy(showTarget = v)) },
                        Triple(if (en) "Power (Watt)" else "Daya (Watt)", strip.showWatt) { v: Boolean -> setStrip(strip.copy(showWatt = v)) },
                        Triple(if (en) "Compressor (Hz)" else "Kompresor (Hz)", strip.showHz) { v: Boolean -> setStrip(strip.copy(showHz = v)) },
                        Triple(if (en) "Indoor Fan (RPM)" else "Kipas Indoor (RPM)", strip.showRpm) { v: Boolean -> setStrip(strip.copy(showRpm = v)) }
                    )
                    stripItems.forEachIndexed { idx, (label, checked, onChange) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(groupedItemShape(idx, stripItems.size))
                                .background(c.surface)
                                .clickable { onChange(!checked) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Switch(checked = checked, onCheckedChange = onChange)
                        }
                    }
                }

                // 4. Router Tariff & AC Beep
                ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 16.dp) {
                    SectionLabel(if (en) "Electricity Tariff & Unit Sound" else "Tarif PLN & Suara Unit AC")
                    OutlinedTextField(
                        value = tariffStr,
                        onValueChange = { tariffStr = it },
                        label = { Text(if (en) "Tariff (Rp / kWh)" else "Tarif Listrik (Rp / kWh)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExpressiveConnectedGroup(
                        options = listOf(
                            ConnectedOption("R1 1.444,70", tariffStr.startsWith("1444")),
                            ConnectedOption("R2 1.699,53", tariffStr.startsWith("1699"))
                        ),
                        compact = true
                    ) { idx ->
                        tariffStr = if (idx == 0) "1444.70" else "1699.53"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.surfaceHigh)
                            .clickable { beepOn = !beepOn }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (en) "AC beep sound on commands" else "Bunyi beep unit AC saat perintah dikirim",
                            color = c.ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = beepOn, onCheckedChange = { beepOn = it })
                    }
                }

                if (ui.status != null) {
                    ExpressiveCard(cornerRadius = ExpressiveShape.Large, contentPadding = 14.dp) {
                        SectionLabel(if (en) "Device Info" else "Informasi Perangkat")
                        Text(
                            text = "${ui.status.deviceName.ifBlank { "Midea AC" }} • IP: ${ui.status.deviceIp.ifBlank { "--" }} • SN: ${ui.status.deviceSn.ifBlank { "--" }}",
                            color = c.inkMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { vm.setSettingsOpen(false) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = ExpressiveShape.Pill
                    ) {
                        Text(if (en) "Cancel" else "Batal", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val tVal = tariffStr.replace(",", ".").toDoubleOrNull()
                            vm.saveSettings(
                                primaryUrl = primaryUrl,
                                fallbackUrl = fallbackUrl,
                                lang = lang,
                                themeMode = themeMode,
                                dynamicColor = dynamicColor,
                                strip = strip,
                                tariffIdr = if (ui.status != null) tVal else null,
                                beepOn = if (ui.status != null) beepOn else null
                            )
                        },
                        modifier = Modifier.weight(1.4f).height(48.dp),
                        shape = ExpressiveShape.Pill,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk)
                    ) {
                        Text(if (en) "Save" else "Simpan", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

package com.binolus.mideaacmonitor.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.binolus.mideaacmonitor.BuildConfig
import com.binolus.mideaacmonitor.MainViewModel
import com.binolus.mideaacmonitor.UiState
import com.binolus.mideaacmonitor.data.StripPrefs
import com.binolus.mideaacmonitor.i18n.L10n

@Composable
fun SettingsDialog(ui: UiState, vm: MainViewModel) {
    val c = LocalAppColors.current
    var primaryUrl by remember { mutableStateOf(ui.prefs.primaryUrl) }
    var fallbackUrl by remember { mutableStateOf(ui.prefs.fallbackUrl) }
    var lang by remember { mutableStateOf(ui.prefs.lang) }
    var themeMode by remember { mutableStateOf(ui.prefs.themeMode) }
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
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(16.dp),
            color = c.surface,
            border = BorderStroke(1.dp, c.border)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (en) "Settings (v${BuildConfig.VERSION_NAME})" else "Pengaturan (v${BuildConfig.VERSION_NAME})",
                        color = c.ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { vm.setSettingsOpen(false) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.ink)
                    }
                }

                // Router URLs
                Text(
                    text = if (en) "Router Connection (Auto LAN -> Tailscale)" else "Koneksi Router (Otomatis LAN -> Tailscale)",
                    color = c.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = primaryUrl,
                    onValueChange = { primaryUrl = it },
                    label = { Text(if (en) "Primary LAN URL" else "Alamat LAN Utama") },
                    placeholder = { Text("http://192.168.11.1:14123") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fallbackUrl,
                    onValueChange = { fallbackUrl = it },
                    label = { Text(if (en) "Fallback Tailscale URL (optional)" else "Alamat Tailscale Cadangan (opsional)") },
                    placeholder = { Text("http://100.x.y.z:14123") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = c.border)

                // Language
                Text(
                    text = if (en) "Language / Bahasa" else "Bahasa Tampilan / Language",
                    color = c.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                SegmentedChoiceRow(
                    options = listOf(
                        "Bahasa Indonesia" to (lang == "id"),
                        "English" to (lang == "en")
                    )
                ) { idx -> lang = if (idx == 1) "en" else "id" }

                // Theme
                Text(
                    text = if (en) "Theme" else "Tema Tampilan",
                    color = c.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                SegmentedChoiceRow(
                    options = listOf(
                        (if (en) "System" else "Sistem") to (themeMode == "system"),
                        (if (en) "Light" else "Terang") to (themeMode == "light"),
                        (if (en) "Dark" else "Gelap") to (themeMode == "dark")
                    )
                ) { idx -> themeMode = listOf("system", "light", "dark")[idx] }

                HorizontalDivider(color = c.border)

                // Top Status Bar toggles
                Text(
                    text = if (en) "Top Status Bar Items" else "Item Bar Status Atas",
                    color = c.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                StripCheckRow(if (en) "Room Temp (T1)" else "Suhu Ruang (T1)", strip.showT1) {
                    strip = strip.copy(showT1 = it)
                }
                StripCheckRow(if (en) "Target Temp" else "Target Suhu", strip.showTarget) {
                    strip = strip.copy(showTarget = it)
                }
                StripCheckRow(if (en) "Power (Watt)" else "Daya (Watt)", strip.showWatt) {
                    strip = strip.copy(showWatt = it)
                }
                StripCheckRow(if (en) "Compressor (Hz)" else "Kompresor (Hz)", strip.showHz) {
                    strip = strip.copy(showHz = it)
                }
                StripCheckRow(if (en) "Indoor Fan (RPM)" else "Kipas Indoor (RPM)", strip.showRpm) {
                    strip = strip.copy(showRpm = it)
                }

                HorizontalDivider(color = c.border)

                // Router tariff & beep
                Text(
                    text = if (en) "Electricity Tariff (Rp / kWh)" else "Tarif Listrik PLN (Rp / kWh)",
                    color = c.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = tariffStr,
                    onValueChange = { tariffStr = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { tariffStr = "1444.70" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("R1 1.444,70", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { tariffStr = "1699.53" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("R2 1.699,53", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (en) "AC beep sound on commands" else "Bunyi beep unit AC saat perintah dikirim",
                        color = c.ink,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = beepOn, onCheckedChange = { beepOn = it })
                }

                if (ui.status != null) {
                    HorizontalDivider(color = c.border)
                    Text(
                        text = if (en) "Device Info" else "Informasi Perangkat",
                        color = c.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${ui.status.deviceName.ifBlank { "Midea AC" }} • IP: ${ui.status.deviceIp.ifBlank { "--" }} • SN: ${ui.status.deviceSn.ifBlank { "--" }}",
                        color = c.inkMuted,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { vm.setSettingsOpen(false) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (en) "Cancel" else "Batal")
                    }
                    Button(
                        onClick = {
                            val tVal = tariffStr.replace(",", ".").toDoubleOrNull()
                            vm.saveSettings(
                                primaryUrl = primaryUrl,
                                fallbackUrl = fallbackUrl,
                                lang = lang,
                                themeMode = themeMode,
                                strip = strip,
                                tariffIdr = if (ui.status != null) tVal else null,
                                beepOn = if (ui.status != null) beepOn else null
                            )
                        },
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk)
                    ) {
                        Text(if (en) "Save" else "Simpan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StripCheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, color = c.ink, fontSize = 13.sp)
    }
}

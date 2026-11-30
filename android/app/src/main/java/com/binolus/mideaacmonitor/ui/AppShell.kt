package com.binolus.mideaacmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.binolus.mideaacmonitor.MainViewModel
import com.binolus.mideaacmonitor.UiState
import com.binolus.mideaacmonitor.i18n.L10n
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(vm: MainViewModel) {
    val ui by vm.ui.collectAsState()
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(ui.toastMsg) {
        val m = ui.toastMsg
        if (!m.isNullOrBlank()) {
            snackbarHost.showSnackbar(m)
            vm.consumeToast()
        }
    }

    Scaffold(
        containerColor = c.bg,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = c.surface,
                    titleContentColor = c.ink
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Midea AC", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        val online = ui.status?.online == true
                        val badgeText = when {
                            online && ui.activeRoute.isNotBlank() -> ui.activeRoute
                            online -> if (en) "Online" else "Terhubung"
                            else -> "Offline"
                        }
                        StatusPill(
                            text = badgeText,
                            bg = if (online) c.accentTint else c.errBg,
                            fg = if (online) c.accentTintInk else c.errInk
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { vm.forceRefresh() }, enabled = !ui.isBusy) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = c.ink)
                    }
                    IconButton(onClick = { vm.setSettingsOpen(true) }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = c.ink)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = c.surface) {
                NavigationBarItem(
                    selected = ui.activeNav == 0,
                    onClick = { vm.setNav(0) },
                    icon = { Icon(Icons.Rounded.SettingsRemote, contentDescription = null) },
                    label = { Text("Remote", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = ui.activeNav == 1,
                    onClick = { vm.setNav(1) },
                    icon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                    label = { Text(if (en) "Power & Cost" else "Daya & Biaya", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = ui.activeNav == 2,
                    onClick = { vm.setNav(2) },
                    icon = { Icon(Icons.Rounded.ShowChart, contentDescription = null) },
                    label = { Text(if (en) "Charts" else "Grafik", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Error banner if connection failed
            if (!ui.errorMsg.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.errBg)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ui.errorMsg ?: "",
                        color = c.errInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(onClick = { vm.fetchAll(false) }) {
                        Text(if (en) "Retry" else "Coba Lagi", fontSize = 12.sp, color = c.errInk)
                    }
                }
            }

            // Quick customizable status strip (5 toggleable items)
            if (ui.status != null) {
                QuickStatusStrip(ui)
            }

            // Main content area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    ui.isLoading && ui.status == null -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = c.accent, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (en) "Connecting to OpenWrt router..." else "Menghubungkan ke router OpenWrt...",
                                color = c.inkMuted,
                                fontSize = 13.sp
                            )
                        }
                    }
                    ui.status == null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (en) "Unable to reach router" else "Router tidak terjangkau",
                                color = c.ink,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (en) "Set your OpenWrt LAN IP and optional Tailscale IP in Settings."
                                else "Masukkan alamat IP LAN OpenWrt (dan Tailscale opsional) di Pengaturan.",
                                color = c.inkMuted,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { vm.setSettingsOpen(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk)
                            ) {
                                Text(if (en) "Open Settings" else "Buka Pengaturan", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    else -> {
                        when (ui.activeNav) {
                            0 -> RemoteTab(ui, vm)
                            1 -> PowerTab(ui, vm)
                            else -> ChartsTab(ui, vm)
                        }
                    }
                }
            }
        }
    }

    if (ui.showSettings) {
        SettingsDialog(ui, vm)
    }
}

@Composable
private fun QuickStatusStrip(ui: UiState) {
    val c = LocalAppColors.current
    val lang = ui.prefs.lang
    val en = L10n.isEn(lang)
    val st = ui.status ?: return
    val p = ui.prefs.strip

    val items = buildList {
        if (p.showT1) {
            val tag = if (st.state.followMe) "T1 (FM)" else "T1"
            add(tag to (L10n.fmtNum(lang, st.state.indoorTemp, 1) + "°"))
        }
        if (p.showTarget) add("Set" to (L10n.fmtNum(lang, st.state.targetTemp, 1) + "°"))
        if (p.showWatt) {
            val w = st.estimatedWatt?.let { "${it.roundToInt()}W" } ?: "--W"
            add((if (en) "Power" else "Daya") to w)
        }
        if (p.showHz) add("Comp" to "${st.state.compressorFreq}Hz")
        if (p.showRpm) add((if (en) "Fan" else "Kipas") to "${st.state.indoorFanRpm}")
    }
    if (items.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (lbl, valTxt) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(lbl, color = c.inkMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(valTxt, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

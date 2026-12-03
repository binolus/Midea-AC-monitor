package com.binolus.mideaacmonitor.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlin.math.roundToInt

@Composable
fun AppShell(vm: MainViewModel) {
    val ui by vm.ui.collectAsState()
    val c = LocalAppColors.current
    val haptic = LocalHapticFeedback.current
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Expressive Tonal Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Midea AC",
                            color = c.ink,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.5).sp
                        )
                        val online = ui.status?.online == true
                        val badgeText = when {
                            online && ui.activeRoute.isNotBlank() -> ui.activeRoute
                            online -> if (en) "Online" else "Terhubung"
                            else -> "Offline"
                        }
                        val badgeIcon = when {
                            !online -> Icons.Rounded.WifiOff
                            ui.activeRoute.equals("Tailscale", ignoreCase = true) -> Icons.Rounded.Cloud
                            else -> Icons.Rounded.Wifi
                        }
                        StatusPill(
                            text = badgeText,
                            bg = if (online) c.accentTint else c.errBg,
                            fg = if (online) c.accentTintInk else c.errInk,
                            icon = badgeIcon
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(c.surfaceHigh)
                                .clickable(enabled = !ui.isBusy) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.forceRefresh()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = c.ink, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(c.surfaceHigh)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.setSettingsOpen(true)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = c.ink, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // Error banner (expressive rounded card)
                if (!ui.errorMsg.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(c.errBg)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { vm.fetchAll(false) },
                            shape = ExpressiveShape.Pill
                        ) {
                            Text(if (en) "Retry" else "Coba Lagi", fontSize = 12.sp, color = c.errInk, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Quick customizable status strip (5 expressive bento chips)
                if (ui.status != null) {
                    QuickStatusStrip(ui)
                }

                // Main content area with smooth Expressive transitions
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        ui.isLoading && ui.status == null -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = c.accent, strokeWidth = 4.dp, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (en) "Connecting to OpenWrt router..." else "Menghubungkan ke router OpenWrt...",
                                    color = c.inkMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        ui.status == null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                ExpressiveCard(
                                    containerColor = c.surface,
                                    cornerRadius = ExpressiveShape.ExtraLarge,
                                    contentPadding = 24.dp
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(c.accentTint),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Router, contentDescription = null, tint = c.accentTintInk, modifier = Modifier.size(28.dp))
                                    }
                                    Text(
                                        text = if (en) "Connect to OpenWrt Router" else "Hubungkan ke Router OpenWrt",
                                        color = c.ink,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (en) "Enter your local LAN IP and optional Tailscale fallback URL in Settings."
                                        else "Masukkan alamat IP LAN OpenWrt (dan Tailscale cadangan opsional) di Pengaturan.",
                                        color = c.inkMuted,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp
                                    )
                                    Button(
                                        onClick = { vm.setSettingsOpen(true) },
                                        shape = ExpressiveShape.Pill,
                                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (en) "Open Settings" else "Buka Pengaturan", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                        else -> {
                            AnimatedContent(
                                targetState = ui.activeNav,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                                },
                                label = "tabSwitch"
                            ) { nav ->
                                when (nav) {
                                    0 -> RemoteTab(ui, vm)
                                    1 -> PowerTab(ui, vm)
                                    2 -> SensorTab(ui)
                                    else -> ChartsTab(ui, vm)
                                }
                            }
                        }
                    }
                }
            }

            // Floating Snackbar above dock
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 92.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = ExpressiveShape.Pill,
                    containerColor = c.ink,
                    contentColor = c.bg
                )
            }

            // Floating Expressive Pill Bottom Navigation Dock (Morphe / M3 Expressive style)
            FloatingExpressiveDock(
                activeNav = ui.activeNav,
                en = en,
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    vm.setNav(idx)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }
    }

    if (ui.showSettings) {
        SettingsDialog(ui, vm)
    }
}

private data class DockItem(
    val label: String,
    val icon: ImageVector
)

@Composable
private fun FloatingExpressiveDock(
    activeNav: Int,
    en: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalAppColors.current
    val items = listOf(
        DockItem("Remote", Icons.Rounded.SettingsRemote),
        DockItem(if (en) "Power" else "Daya", Icons.Rounded.Bolt),
        DockItem("Sensor", Icons.Rounded.Thermostat),
        DockItem(if (en) "Charts" else "Grafik", Icons.Rounded.ShowChart)
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = c.surfaceHigh,
        shadowElevation = 8.dp,
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                val selected = activeNav == idx
                val pillBg by animateColorAsState(
                    targetValue = if (selected) c.accent else c.surfaceHigh,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dockBg"
                )
                val contentCol by animateColorAsState(
                    targetValue = if (selected) c.accentInk else c.inkMuted,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dockFg"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(ExpressiveShape.Pill)
                        .background(pillBg)
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = contentCol,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        color = contentCol,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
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
            val tag = if (st.state.followMe) "T1 FM" else "T1"
            add(Triple(tag, L10n.fmtNum(lang, st.displayRoomTemp(), 1) + "°", true))
        }
        if (p.showTarget) add(Triple("Set", L10n.fmtNum(lang, st.state.targetTemp, 1) + "°", false))
        if (p.showWatt) {
            val w = st.estimatedWatt?.let { "${it.roundToInt()}W" } ?: "--W"
            add(Triple(if (en) "Power" else "Daya", w, false))
        }
        if (p.showHz) add(Triple("Comp", "${st.state.compressorFreq}Hz", false))
        if (p.showRpm) add(Triple(if (en) "Fan" else "Kipas", "${st.state.indoorFanRpm}", false))
    }
    if (items.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (lbl, valTxt, highlight) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (highlight) c.accentTint.copy(alpha = if (c.isDark) 0.45f else 0.65f) else c.surface)
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = lbl,
                    color = if (highlight) c.accentTintInk.copy(alpha = 0.8f) else c.inkMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = valTxt,
                    color = if (highlight) c.accentTintInk else c.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

package com.binolus.mideaacmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.binolus.mideaacmonitor.ui.AppShell
import com.binolus.mideaacmonitor.ui.MideaMonitorTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ui by vm.ui.collectAsState()
            MideaMonitorTheme(
                themeMode = ui.prefs.themeMode,
                dynamicColor = ui.prefs.dynamicColor
            ) {
                AppShell(vm)
            }
        }
    }
}

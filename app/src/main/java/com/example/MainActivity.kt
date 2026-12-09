package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ui.GrosirPosApp
import com.example.ui.theme.GrosirPOSTheme
import com.example.util.LowStockNotifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LowStockNotifier.ensureChannel(this)
        setContent {
            GrosirPOSTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GrosirPosApp()
                }
            }
        }
    }
}

package com.mindspark.compose

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.mindspark.compose.ui.theme.MsColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(MsColors.Bg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(MsColors.Bg.toArgb()),
        )
        setContent {
            MindSparkApp()
        }
    }
}

package com.clashvoid.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.clashvoid.app.lab.EngineLabScreen
import com.clashvoid.app.ui.theme.ClashVoidTheme

/**
 * The app's single Activity. In a Compose app the Activity is only a host: it prepares the
 * window, then hands everything to composable functions via setContent { }.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // draw behind the status and navigation bars; Scaffold adds the padding
        setContent {
            ClashVoidTheme {
                EngineLabScreen()
            }
        }
    }
}

package com.samfoundsus.splitbuddy

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samfoundsus.splitbuddy.ui.SplitBuddyNavHost
import com.samfoundsus.splitbuddy.ui.theme.SplitBuddyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        val app = application as SplitBuddyApp
        setContent {
            val contrastLevel by app.preferences.contrastLevel.collectAsStateWithLifecycle()
            val darkTheme = isSystemInDarkTheme()

            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
                )
            }

            SplitBuddyTheme(
                darkTheme = darkTheme,
                contrastLevel = contrastLevel
            ) {
                SplitBuddyNavHost(
                    repository = app.repository,
                    preferences = app.preferences
                )
            }
        }
    }
}

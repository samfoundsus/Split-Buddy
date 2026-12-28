package com.samfoundsus.splitbuddy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.samfoundsus.splitbuddy.ui.SplitBuddyNavHost
import com.samfoundsus.splitbuddy.ui.theme.SplitBuddyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as SplitBuddyApp).repository
        setContent {
            SplitBuddyTheme {
                SplitBuddyNavHost(repository = repository)
            }
        }
    }
}

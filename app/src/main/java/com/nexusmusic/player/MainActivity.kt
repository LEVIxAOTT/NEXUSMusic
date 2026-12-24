package com.nexusmusic.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nexusmusic.player.ui.home.HomeScreen
import com.nexusmusic.player.ui.theme.NEXUSMusicTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            NEXUSMusicTheme {
                HomeScreen()
            }
        }
    }
}
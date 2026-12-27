package com.nexusmusic.player

import android.os.Bundle

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.CompositionLocalProvider

import com.nexusmusic.player.app.NexusMusicApp
import com.nexusmusic.player.feature.playback.LocalPlaybackViewModel
import com.nexusmusic.player.feature.playback.PlaybackViewModel
import com.nexusmusic.player.ui.theme.NEXUSMusicTheme

class MainActivity : ComponentActivity() {

    private lateinit var playbackViewModel: PlaybackViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize the activity-scoped playback ViewModel.
        playbackViewModel = ViewModelProvider(this)[
            PlaybackViewModel::class.java
        ]

        enableEdgeToEdge()

        setContent {

            NEXUSMusicTheme {

                // Make playback state accessible throughout the app.
                CompositionLocalProvider(
                    LocalPlaybackViewModel provides playbackViewModel
                ) {

                    NexusMusicApp()
                }
            }
        }
    }
}
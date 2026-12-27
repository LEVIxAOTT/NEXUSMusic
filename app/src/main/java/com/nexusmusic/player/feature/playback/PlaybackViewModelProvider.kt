package com.nexusmusic.player.feature.playback

import androidx.compose.runtime.staticCompositionLocalOf

val LocalPlaybackViewModel =
    staticCompositionLocalOf<PlaybackViewModel> {

        error(
            "PlaybackViewModel was not provided to the Compose hierarchy."
        )
    }
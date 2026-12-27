package com.nexusmusic.player.feature.library.permission

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * NEXUS Music runtime audio permission requester.
 *
 * Uses Android Activity Result API to request access
 * to the user's local audio library.
 */
@Composable
fun rememberAudioPermissionRequester(
    onPermissionResult: (Boolean) -> Unit
): () -> Unit {

    val context = LocalContext.current

    val permissionHandler = remember(context) {
        AudioPermissionHandler(context)
    }

    // Always use the latest callback after recomposition.
    val currentCallback = rememberUpdatedState(onPermissionResult)

    // Register the Android permission request launcher.
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->

        currentCallback.value(isGranted)
    }

    // Return a function that can be called from a button.
    return remember(permissionLauncher, permissionHandler) {

        {

            if (permissionHandler.hasAudioPermission()) {

                // Permission was already granted.
                currentCallback.value(true)

            } else {

                // Request the appropriate Android permission.
                permissionLauncher.launch(
                    permissionHandler.getRequiredPermission()
                )
            }
        }
    }
}
package com.nexusmusic.player.feature.library.permission

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * NEXUS Music audio permission manager.
 *
 * Supports Android 8 through Android 17.
 *
 * Android 13+:
 * READ_MEDIA_AUDIO
 *
 * Android 12 and below:
 * READ_EXTERNAL_STORAGE
 */
class AudioPermissionHandler(
    private val context: Context
) {

    /**
     * Returns the correct permission for the Android version.
     */
    fun getRequiredPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    /**
     * Checks whether NEXUS Music has permission
     * to access the device's audio library.
     */
    fun hasAudioPermission(): Boolean {

        val permission = getRequiredPermission()

        return ContextCompat.checkSelfPermission(
            context,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Checks whether Android recommends showing
     * an explanation before requesting permission again.
     */
    fun shouldShowPermissionRationale(
        activity: Activity
    ): Boolean {

        return ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            getRequiredPermission()
        )
    }

    /**
     * Returns the current Android SDK version.
     */
    fun getAndroidVersion(): Int {
        return Build.VERSION.SDK_INT
    }
}
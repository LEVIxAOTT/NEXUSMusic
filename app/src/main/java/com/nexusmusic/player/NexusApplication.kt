package com.nexusmusic.player

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.nexusmusic.player.data.update.AppUpdateRepository

/**
 * Checks for updates when the user opens the app. Nothing runs when only
 * the playback service is started, and there is no background scheduling.
 */
class NexusApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) {
                    // Throttled inside the repository.
                    AppUpdateRepository.get(this@NexusApplication)
                        .checkForUpdates()
                }

                override fun onActivityCreated(a: Activity, state: Bundle?) = Unit
                override fun onActivityResumed(a: Activity) = Unit
                override fun onActivityPaused(a: Activity) = Unit
                override fun onActivityStopped(a: Activity) = Unit
                override fun onActivitySaveInstanceState(a: Activity, out: Bundle) = Unit
                override fun onActivityDestroyed(a: Activity) = Unit
            }
        )
    }
}
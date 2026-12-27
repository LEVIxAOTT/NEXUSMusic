package com.nexusmusic.player.data.update

/** Every state the update card can be in. */
enum class UpdateStatus(val message: String) {
    IDLE("Tap to check for updates."),
    CHECKING("Checking for updates..."),
    UP_TO_DATE("You're using the latest version."),
    AVAILABLE("Update available."),
    DOWNLOADING("Downloading update..."),
    VERIFYING("Download completed. Verifying..."),
    READY("Ready to install."),
    CHECK_FAILED("Update check failed."),
    DOWNLOAD_FAILED("Download failed.")
}

data class UpdateUiState(
    val status: UpdateStatus = UpdateStatus.IDLE,
    val installedVersion: String = "",
    val release: ReleaseInfo? = null,
    val lastCheckedMillis: Long = 0L,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    /** Extra explanation for errors or pauses. */
    val detail: String? = null,
    val isConfigured: Boolean = true
)
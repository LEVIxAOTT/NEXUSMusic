package com.nexusmusic.player.data.update

import android.app.DownloadManager
import android.content.Context
import android.os.Build
import com.nexusmusic.player.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Single source of truth for app updates.
 *
 * All public functions must be called on the main thread. Network and
 * file work moves to Dispatchers.IO internally.
 */
class AppUpdateRepository private constructor(private val context: Context) {

    private val owner = BuildConfig.GITHUB_OWNER.trim()
    private val repo = BuildConfig.GITHUB_REPO.trim()
    private val includePreReleases = BuildConfig.UPDATE_INCLUDE_PRERELEASES

    private val downloads = UpdateDownloadManager(context)
    private val prefs =
        context.getSharedPreferences("app_update", Context.MODE_PRIVATE)
    private val scope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    private val installedVersion: String = runCatching {
        context.packageManager
            .getPackageInfo(context.packageName, 0)
            .versionName
    }.getOrNull().orEmpty()

    private val _state = MutableStateFlow(
        UpdateUiState(
            installedVersion = installedVersion,
            lastCheckedMillis = prefs.getLong(KEY_LAST_CHECK, 0L),
            isConfigured = owner.isNotEmpty() && repo.isNotEmpty()
        )
    )
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    init {
        restore()
    }

    // ---------------------------------------------------------
    // CHECK
    // ---------------------------------------------------------

    /**
     * @param force true for the manual button; automatic checks are
     * limited to one every six hours.
     */
    fun checkForUpdates(force: Boolean = false) {
        val current = _state.value

        if (!current.isConfigured) return
        if (checkJob?.isActive == true) return
        if (current.status == UpdateStatus.DOWNLOADING ||
            current.status == UpdateStatus.VERIFYING
        ) return

        val sinceAttempt =
            System.currentTimeMillis() - prefs.getLong(KEY_LAST_ATTEMPT, 0L)
        if (!force && sinceAttempt in 0 until AUTO_CHECK_INTERVAL) return

        val before = current.status
        _state.update {
            it.copy(status = UpdateStatus.CHECKING, detail = null)
        }

        checkJob = scope.launch {
            prefs.edit()
                .putLong(KEY_LAST_ATTEMPT, System.currentTimeMillis())
                .apply()

            try {
                val release = withContext(Dispatchers.IO) { fetchNewest() }
                onChecked(release)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = when (e) {
                    is JSONException -> "GitHub sent an unreadable response."
                    is IllegalStateException -> e.message
                    is IOException ->
                        e.message?.takeIf { it.startsWith("GitHub") }
                            ?: "Check your internet connection."
                    else -> "Something went wrong."
                }

                _state.update {
                    // A known update stays usable while offline.
                    val keep = before == UpdateStatus.READY ||
                            before == UpdateStatus.AVAILABLE
                    it.copy(
                        status = if (keep) before else UpdateStatus.CHECK_FAILED,
                        detail = if (keep) "Update check failed. $reason" else reason
                    )
                }
            }
        }
    }

    private fun fetchNewest(): ReleaseInfo? {
        val url = URL(
            "https://api.github.com/repos/$owner/$repo/releases?per_page=30"
        )
        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "NEXUS-Music-Updater")

            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                403, 429 -> throw IOException(
                    "GitHub rate limit reached. Try again later."
                )
                404 -> throw IOException(
                    "GitHub repository not found. It must be public."
                )
                else -> throw IOException("GitHub returned error $code.")
            }

            val body = connection.inputStream.bufferedReader().use {
                it.readText()
            }

            return GitHubReleaseParser.parseNewest(
                json = body,
                owner = owner,
                repo = repo,
                includePreReleases = includePreReleases,
                deviceAbis = Build.SUPPORTED_ABIS.toList()
            )
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun onChecked(release: ReleaseInfo?) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_LAST_CHECK, now)
            .putString(KEY_RELEASE, release?.toJson())
            .apply()

        val newer = release?.takeIf { isNewer(it) }

        val ready = newer != null && withContext(Dispatchers.IO) {
            downloads.verify(downloads.verifiedApk(), newer) == null
        }

        if (newer == null) {
            withContext(Dispatchers.IO) { downloads.deleteFiles() }
        }

        _state.update {
            it.copy(
                status = when {
                    newer == null -> UpdateStatus.UP_TO_DATE
                    ready -> UpdateStatus.READY
                    else -> UpdateStatus.AVAILABLE
                },
                release = release,
                lastCheckedMillis = now,
                detail = null
            )
        }
    }

    private fun isNewer(release: ReleaseInfo) =
        VersionComparator.compare(release.tag, installedVersion) > 0

    // ---------------------------------------------------------
    // RESTORE AFTER AN APP RESTART
    // ---------------------------------------------------------

    private fun restore() {
        val release = prefs.getString(KEY_RELEASE, null)
            ?.let(ReleaseInfo::fromJson)
            // Ignore a cache that belongs to another configured repository.
            ?.takeIf {
                GitHubReleaseParser.isTrustedUrl(it.apkUrl, owner, repo)
            }
            ?: return

        if (!isNewer(release)) {
            // The update has been installed: clean up.
            prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
            downloads.deleteFiles()
            _state.update {
                it.copy(status = UpdateStatus.UP_TO_DATE, release = release)
            }
            return
        }

        _state.update {
            it.copy(status = UpdateStatus.AVAILABLE, release = release)
        }

        val downloadId = prefs.getLong(KEY_DOWNLOAD_ID, -1L)

        if (downloadId >= 0) {
            _state.update { it.copy(status = UpdateStatus.DOWNLOADING) }
            monitor(downloadId, release)
        } else if (downloads.verifiedApk().exists()) {
            _state.update { it.copy(status = UpdateStatus.VERIFYING) }
            downloadJob = scope.launch {
                val problem = withContext(Dispatchers.IO) {
                    downloads.verify(downloads.verifiedApk(), release)
                }
                _state.update {
                    it.copy(
                        status = if (problem == null) {
                            UpdateStatus.READY
                        } else {
                            UpdateStatus.AVAILABLE
                        }
                    )
                }
            }
        }
    }

    // ---------------------------------------------------------
    // DOWNLOAD
    // ---------------------------------------------------------

    fun download() {
        val release = _state.value.release ?: return

        if (!isNewer(release)) return
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return
        if (!GitHubReleaseParser.isTrustedUrl(release.apkUrl, owner, repo)) {
            fail("The download link is not from your repository.")
            return
        }

        _state.update {
            it.copy(
                status = UpdateStatus.DOWNLOADING,
                downloadedBytes = 0,
                totalBytes = release.apkSize,
                detail = null
            )
        }

        try {
            if (!downloads.hasSpaceFor(release.apkSize)) {
                fail("Not enough storage. Free some space and try again.")
                return
            }

            val id = downloads.start(release)
            prefs.edit().putLong(KEY_DOWNLOAD_ID, id).apply()
            monitor(id, release)
        } catch (e: Exception) {
            // Thrown if the system download service is disabled.
            fail("Could not start the download.")
        }
    }

    private fun monitor(id: Long, release: ReleaseInfo) {
        downloadJob = scope.launch {
            while (true) {
                val snapshot = withContext(Dispatchers.IO) {
                    runCatching { downloads.query(id) }.getOrNull()
                }

                if (snapshot == null) {
                    finishDownload(id)
                    _state.update {
                        it.copy(
                            status = UpdateStatus.AVAILABLE,
                            detail = "The download was cancelled."
                        )
                    }
                    return@launch
                }

                when (snapshot.status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        complete(id, release)
                        return@launch
                    }

                    DownloadManager.STATUS_FAILED -> {
                        finishDownload(id)
                        fail(failureText(snapshot.reason))
                        return@launch
                    }

                    else -> _state.update {
                        it.copy(
                            downloadedBytes = snapshot.downloadedBytes,
                            totalBytes = snapshot.totalBytes
                                .takeIf { size -> size > 0 }
                                ?: release.apkSize,
                            detail = pauseText(snapshot)
                        )
                    }
                }

                delay(500)
            }
        }
    }

    private suspend fun complete(id: Long, release: ReleaseInfo) {
        _state.update {
            it.copy(status = UpdateStatus.VERIFYING, detail = null)
        }

        val problem = withContext(Dispatchers.IO) {
            runCatching { downloads.promoteAndVerify(release) }
                .getOrElse { "Could not save the update. Check free space." }
        }

        finishDownload(id)

        if (problem == null) {
            _state.update { it.copy(status = UpdateStatus.READY) }
        } else {
            fail(problem)
        }
    }

    /** Forgets the DownloadManager job and removes its temporary file. */
    private fun finishDownload(id: Long) {
        prefs.edit().remove(KEY_DOWNLOAD_ID).apply()
        downloads.remove(id)
    }

    fun cancelDownload() {
        if (_state.value.status != UpdateStatus.DOWNLOADING) return

        downloadJob?.cancel()
        val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (id >= 0) finishDownload(id)
        downloads.deleteFiles()

        _state.update {
            it.copy(
                status = UpdateStatus.AVAILABLE,
                downloadedBytes = 0,
                detail = null
            )
        }
    }

    // ---------------------------------------------------------
    // INSTALL
    // ---------------------------------------------------------

    /** Re-verifies the file, then hands it to [onVerified]. */
    fun prepareInstall(onVerified: (java.io.File) -> Unit) {
        val release = _state.value.release ?: return
        if (_state.value.status != UpdateStatus.READY) return
        if (downloadJob?.isActive == true) return

        downloadJob = scope.launch {
            val apk = downloads.verifiedApk()
            val problem = withContext(Dispatchers.IO) {
                downloads.verify(apk, release)
            }

            if (problem == null) {
                onVerified(apk)
            } else {
                downloads.deleteFiles()
                fail(problem)
            }
        }
    }

    fun showDetail(text: String) {
        _state.update { it.copy(detail = text) }
    }

    // ---------------------------------------------------------
    // HELPERS
    // ---------------------------------------------------------

    private fun fail(reason: String) {
        _state.update {
            it.copy(status = UpdateStatus.DOWNLOAD_FAILED, detail = reason)
        }
    }

    private fun pauseText(snapshot: DownloadSnapshot): String? {
        if (snapshot.status != DownloadManager.STATUS_PAUSED) return null

        return when (snapshot.reason) {
            DownloadManager.PAUSED_WAITING_FOR_NETWORK ->
                "Waiting for a connection..."
            DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "Waiting for Wi-Fi..."
            DownloadManager.PAUSED_WAITING_TO_RETRY ->
                "Connection interrupted. Retrying..."
            else -> "Download paused."
        }
    }

    private fun failureText(reason: Int): String = when (reason) {
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough storage."
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Storage is not available."
        DownloadManager.ERROR_HTTP_DATA_ERROR,
        DownloadManager.ERROR_CANNOT_RESUME -> "The connection was interrupted."
        in 400..599 -> "The server returned error $reason."
        else -> "The download could not be completed."
    }

    companion object {
        private const val KEY_LAST_CHECK = "last_check"
        private const val KEY_LAST_ATTEMPT = "last_attempt"
        private const val KEY_RELEASE = "release"
        private const val KEY_DOWNLOAD_ID = "download_id"
        private const val AUTO_CHECK_INTERVAL = 6 * 60 * 60 * 1000L

        @Volatile
        private var instance: AppUpdateRepository? = null

        fun get(context: Context): AppUpdateRepository =
            instance ?: synchronized(this) {
                instance ?: AppUpdateRepository(context.applicationContext)
                    .also { instance = it }
            }
    }
}
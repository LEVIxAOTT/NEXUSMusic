package com.nexusmusic.player.data.update

import android.app.DownloadManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.security.MessageDigest

/** A snapshot of one DownloadManager job. */
data class DownloadSnapshot(
    val status: Int,
    val reason: Int,
    val downloadedBytes: Long,
    val totalBytes: Long
)

/**
 * Downloads, stores and verifies update APKs.
 *
 * DownloadManager writes to the app's external folder. The finished file
 * is moved into private storage BEFORE it is checked, so no other app can
 * swap it between verification and installation.
 */
class UpdateDownloadManager(private val context: Context) {

    private val downloadManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val privateDir: File
        get() = File(context.filesDir, "updates").apply { mkdirs() }

    fun verifiedApk(): File = File(privateDir, "nexus-update.apk")

    private fun stagingFile(): File? =
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?.let { File(it, "nexus-update.apk") }

    /** Room is needed for the download and the private copy. */
    fun hasSpaceFor(bytes: Long): Boolean {
        val external = stagingFile()?.parentFile ?: return false
        val margin = 50L * 1024 * 1024

        return StatFs(external.path).availableBytes > bytes + margin &&
                StatFs(context.filesDir.path).availableBytes > bytes * 2 + margin
    }

    fun start(release: ReleaseInfo): Long {
        deleteFiles()

        val staging = checkNotNull(stagingFile()) { "Storage is not available." }

        val request = DownloadManager.Request(Uri.parse(release.apkUrl))
            .setTitle("NEXUS Music ${release.versionName}")
            .setDescription("Downloading update")
            .setMimeType(APK_MIME)
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE
            )
            .setDestinationUri(Uri.fromFile(staging))

        return downloadManager.enqueue(request)
    }

    /** Null when the job no longer exists (for example, cancelled outside). */
    fun query(id: Long): DownloadSnapshot? {
        val cursor = downloadManager.query(
            DownloadManager.Query().setFilterById(id)
        ) ?: return null

        cursor.use {
            if (!it.moveToFirst()) return null

            fun long(column: String) =
                it.getLong(it.getColumnIndexOrThrow(column))

            return DownloadSnapshot(
                status = long(DownloadManager.COLUMN_STATUS).toInt(),
                reason = long(DownloadManager.COLUMN_REASON).toInt(),
                downloadedBytes =
                    long(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
                totalBytes = long(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            )
        }
    }

    fun remove(id: Long) {
        downloadManager.remove(id)
    }

    fun deleteFiles() {
        stagingFile()?.delete()
        verifiedApk().delete()
    }

    /**
     * Moves the download into private storage and verifies it.
     * Returns null on success, or the reason it was rejected.
     */
    fun promoteAndVerify(release: ReleaseInfo): String? {
        val staging = stagingFile()
        val target = verifiedApk()

        if (staging == null || !staging.exists()) {
            return "The downloaded file is missing."
        }

        staging.copyTo(target, overwrite = true)
        staging.delete()

        return verify(target, release).also { problem ->
            if (problem != null) target.delete()
        }
    }

    /** Returns null when the APK is safe to offer for installation. */
    fun verify(apk: File, release: ReleaseInfo): String? {
        if (!apk.exists()) return "The downloaded file is missing."

        if (release.apkSize > 0 && apk.length() != release.apkSize) {
            return "The download is incomplete."
        }

        if (release.sha256 != null && sha256(apk) != release.sha256) {
            return "The file checksum does not match GitHub."
        }

        val manager = context.packageManager
        val downloaded = packageInfo {
            manager.getPackageArchiveInfo(apk.absolutePath, it)
        } ?: return "The file is not a valid APK."

        val installed = packageInfo {
            manager.getPackageInfo(context.packageName, it)
        } ?: return "Could not read the installed app."

        if (downloaded.packageName != context.packageName) {
            return "The APK belongs to a different app."
        }

        if (versionCodeOf(downloaded) <= versionCodeOf(installed)) {
            return "The APK's versionCode is not higher than the installed one."
        }

        if (!sameSigner(installed, downloaded)) {
            return "The APK is signed with a different key."
        }

        return null
    }

    @Suppress("DEPRECATION")
    private fun packageInfo(load: (Int) -> PackageInfo?): PackageInfo? {
        // GET_SIGNATURES is kept as a fallback: some Android 9 devices
        // return no signingInfo for APK files.
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES or
                    PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }

        return runCatching { load(flags) }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }

    @Suppress("DEPRECATION")
    private fun currentSigners(info: PackageInfo): Set<Signature> {
        val modern = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            null
        }

        return (modern ?: info.signatures)?.toSet().orEmpty()
    }

    private fun sameSigner(installed: PackageInfo, apk: PackageInfo): Boolean {
        val mine = currentSigners(installed)
        val theirs = currentSigners(apk)

        if (mine.isEmpty() || theirs.isEmpty()) return false
        if (mine == theirs) return true

        // Allow an official key rotation that still proves the old key.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && mine.size == 1) {
            val history = apk.signingInfo?.signingCertificateHistory
            return history != null && mine.first() in history
        }

        return false
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")

        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }

        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val APK_MIME = "application/vnd.android.package-archive"
    }
}
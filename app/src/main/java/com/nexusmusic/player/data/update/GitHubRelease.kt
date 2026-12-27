package com.nexusmusic.player.data.update

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** The one release the app cares about. */
data class ReleaseInfo(
    val tag: String,
    val title: String,
    val notes: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    /** Lower-case SHA-256 from GitHub, when the API provides it. */
    val sha256: String?
) {
    val versionName: String get() = tag.removePrefix("v").removePrefix("V")

    fun toJson(): String = JSONObject()
        .put("tag", tag)
        .put("title", title)
        .put("notes", notes)
        .put("apkName", apkName)
        .put("apkUrl", apkUrl)
        .put("apkSize", apkSize)
        .put("sha256", sha256.orEmpty())
        .toString()

    companion object {
        fun fromJson(json: String): ReleaseInfo? = runCatching {
            val o = JSONObject(json)
            ReleaseInfo(
                tag = o.getString("tag"),
                title = o.getString("title"),
                notes = o.getString("notes"),
                apkName = o.getString("apkName"),
                apkUrl = o.getString("apkUrl"),
                apkSize = o.getLong("apkSize"),
                sha256 = o.getString("sha256").ifEmpty { null }
            )
        }.getOrNull()
    }
}

/** Turns the GitHub "list releases" response into a [ReleaseInfo]. */
object GitHubReleaseParser {

    /**
     * Returns the newest acceptable release, or null when nothing is
     * published yet.
     *
     * @throws org.json.JSONException for an unreadable response.
     * @throws IllegalStateException when the newest release has no usable APK.
     */
    fun parseNewest(
        json: String,
        owner: String,
        repo: String,
        includePreReleases: Boolean,
        deviceAbis: List<String>
    ): ReleaseInfo? {
        val array = JSONArray(json)

        val newest = (0 until array.length())
            .map { array.getJSONObject(it) }
            .filter { !it.optBoolean("draft") }
            .filter { includePreReleases || !it.optBoolean("prerelease") }
            .filter { VersionComparator.isValid(it.optString("tag_name")) }
            .maxWithOrNull { a, b ->
                VersionComparator.compare(
                    a.getString("tag_name"),
                    b.getString("tag_name")
                )
            }
            ?: return null

        val tag = newest.getString("tag_name")
        val asset = pickApk(newest.optJSONArray("assets"), deviceAbis)
            ?: error("Release $tag has no suitable APK attached.")

        val url = asset.getString("browser_download_url")
        check(isTrustedUrl(url, owner, repo)) {
            "Release $tag has a download link outside your repository."
        }

        return ReleaseInfo(
            tag = tag,
            title = newest.text("name").ifBlank { tag },
            notes = newest.text("body").trim(),
            apkName = asset.getString("name"),
            apkUrl = url,
            apkSize = asset.optLong("size"),
            sha256 = asset.text("digest")
                .takeIf { it.startsWith("sha256:") }
                ?.removePrefix("sha256:")
                ?.lowercase()
        )
    }

    /** HTTPS asset links of the configured repository only. */
    fun isTrustedUrl(url: String, owner: String, repo: String): Boolean {
        val uri = Uri.parse(url)
        val path = uri.pathSegments

        return uri.scheme == "https" &&
                uri.authority.equals("github.com", ignoreCase = true) &&
                path.size >= 6 &&
                path[0].equals(owner, ignoreCase = true) &&
                path[1].equals(repo, ignoreCase = true) &&
                path[2] == "releases" &&
                path[3] == "download" &&
                path.none { it == ".." }
    }

    private fun pickApk(assets: JSONArray?, abis: List<String>): JSONObject? {
        if (assets == null) return null

        val apks = (0 until assets.length())
            .map { assets.getJSONObject(it) }
            .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
            .filter { it.optString("state", "uploaded") == "uploaded" }

        if (apks.size <= 1) return apks.firstOrNull()

        // Several APKs: match this phone's processor, else the universal build.
        return abis.firstNotNullOfOrNull { abi ->
            apks.firstOrNull { it.getString("name").contains(abi, ignoreCase = true) }
        } ?: apks.firstOrNull {
            it.getString("name").contains("universal", ignoreCase = true)
        }
    }

    // optString returns the word "null" for JSON null, so check first.
    private fun JSONObject.text(key: String): String =
        if (isNull(key)) "" else optString(key)
}
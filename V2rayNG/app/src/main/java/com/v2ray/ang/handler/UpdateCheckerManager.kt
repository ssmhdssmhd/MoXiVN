package com.v2ray.ang.handler

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.dto.GitHubRelease
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.extension.concatUrl
import com.v2ray.ang.util.HttpUtil
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

object UpdateCheckerManager {
    /** A candidate delivering less than this over [STALL_WINDOW_MS] is abandoned for the next one. */
    private const val STALL_WINDOW_MS = 8_000L
    private const val MIN_BYTES_PER_SECOND = 24_000L

    /** 128 KB is enough to separate a fast mirror from a throttled one on a mobile connection. */
    private const val PROBE_SAMPLE_BYTES = 131_072

    suspend fun checkForUpdate(includePreRelease: Boolean = false): CheckUpdateResult = withContext(Dispatchers.IO) {
        val proxyUsername = SettingsManager.getSocksUsername()
        val proxyPassword = SettingsManager.getSocksPassword()
        val httpPort = SettingsManager.getHttpPort()

        // /releases/latest excludes pre-releases and answers 404 while the repository has no stable
        // release, so fall back to the release list and take the newest version from it.
        val stableRelease = if (includePreRelease) {
            null
        } else {
            fetchReleaseJson(
                AppConfig.APP_API_URL.concatUrl("latest"),
                httpPort,
                proxyUsername,
                proxyPassword
            )?.let { JsonUtil.fromJsonSafe(it, GitHubRelease::class.java) }
        }

        val latestRelease = stableRelease ?: run {
            val listJson = fetchReleaseJson(
                AppConfig.APP_API_URL,
                httpPort,
                proxyUsername,
                proxyPassword
            ) ?: throw IllegalStateException("Failed to get response")
            val releases = JsonUtil.fromJsonSafe(listJson, Array<GitHubRelease>::class.java)
                ?.filter { it.tagName.isNotBlank() }
                .orEmpty()
            releases.maxWithOrNull { first, second ->
                compareVersions(first.tagName.removePrefix("v"), second.tagName.removePrefix("v"))
            } ?: return@withContext CheckUpdateResult(hasUpdate = false)
        }

        val latestVersion = latestRelease.tagName.removePrefix("v")
        LogUtil.i(
            AppConfig.TAG,
            "Found new version: $latestVersion (current: ${BuildConfig.VERSION_NAME})"
        )

        return@withContext if (compareVersions(latestVersion, BuildConfig.VERSION_NAME) > 0) {
            val downloadUrl = getDownloadUrl(latestRelease, Build.SUPPORTED_ABIS[0])
            CheckUpdateResult(
                hasUpdate = true,
                latestVersion = latestVersion,
                releaseNotes = latestRelease.body,
                downloadUrl = downloadUrl,
                isPreRelease = latestRelease.prerelease
            )
        } else {
            CheckUpdateResult(hasUpdate = false)
        }
    }

    /**
     * Fetches a release API document directly and through the configured mirrors.
     *
     * @return The response body, or null when every candidate failed.
     */
    private suspend fun fetchReleaseJson(
        url: String,
        httpPort: Int,
        proxyUsername: String?,
        proxyPassword: String?
    ): String? {
        val candidates = listOf(url) + AppConfig.GITHUB_MIRRORS.map { "$it$url" }
        for (candidate in candidates) {
            val response = HttpUtil.getUrlContent(UrlContentRequest(url = candidate, timeout = 6000))
            if (!response.isNullOrEmpty()) return response
        }
        // When the VPN is on, local traffic may only be reachable through the app's proxy port.
        for (candidate in candidates) {
            val response = HttpUtil.getUrlContent(
                UrlContentRequest(
                    url = candidate,
                    timeout = 6000,
                    httpPort = httpPort,
                    proxyUsername = proxyUsername,
                    proxyPassword = proxyPassword
                )
            )
            if (!response.isNullOrEmpty()) return response
        }
        return null
    }

    private fun compareVersions(version1: String, version2: String): Int {
        val v1 = version1.split(".")
        val v2 = version2.split(".")

        for (i in 0 until maxOf(v1.size, v2.size)) {
            val num1 = if (i < v1.size) v1[i].toInt() else 0
            val num2 = if (i < v2.size) v2[i].toInt() else 0
            if (num1 != num2) return num1 - num2
        }
        return 0
    }

    private fun getDownloadUrl(release: GitHubRelease, abi: String): String {
        val fDroid = "fdroid"

        val assetsByAbi = release.assets.filter {
            (it.name.contains(abi, true))
        }

        val asset = if (BuildConfig.APPLICATION_ID.contains(fDroid, ignoreCase = true)) {
            assetsByAbi.firstOrNull { it.name.contains(fDroid) }
        } else {
            assetsByAbi.firstOrNull { !it.name.contains(fDroid) }
        }

        return asset?.browserDownloadUrl
            ?: throw IllegalStateException("No compatible APK found")
    }

    /**
     * Downloads the release APK into the app cache so it can be installed in place.
     * A previously completed download for the same version is reused.
     */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        version: String,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val updateDir = File(context.cacheDir, "update").apply { mkdirs() }
        val apkFile = File(updateDir, "MoXiVN-$version.apk")
        updateDir.listFiles()?.forEach { if (it.name != apkFile.name) it.delete() }
        if (apkFile.exists() && apkFile.length() > 0L) {
            return@withContext apkFile
        }

        val proxyUsername = SettingsManager.getSocksUsername()
        val proxyPassword = SettingsManager.getSocksPassword()
        val httpPort = SettingsManager.getHttpPort()
        val candidates = AppConfig.GITHUB_MIRRORS.map { "$it$downloadUrl" } + downloadUrl

        var ordered = rankDownloadCandidates(candidates, false, httpPort, proxyUsername, proxyPassword)
        if (ordered.isEmpty()) {
            ordered = rankDownloadCandidates(candidates, true, httpPort, proxyUsername, proxyPassword)
        }
        if (ordered.isEmpty()) {
            ordered = candidates
        }

        var downloaded = false
        for (candidate in ordered) {
            val watchdog = DownloadWatchdog()
            downloaded = HttpUtil.downloadToFile(
                UrlContentRequest(url = candidate, timeout = 30000),
                apkFile,
                onProgress = { bytesRead, totalBytes ->
                    // A throttled mirror answers the probe quickly and then crawls; aborting lets the
                    // loop move on to the next candidate instead of stalling for minutes.
                    if (watchdog.isStalled(bytesRead)) throw IOException("stalled download")
                    onProgress(bytesRead, totalBytes)
                }
            )
            if (downloaded) break
            apkFile.delete()
        }
        if (!downloaded) {
            for (candidate in ordered) {
                val watchdog = DownloadWatchdog()
                downloaded = HttpUtil.downloadToFile(
                    UrlContentRequest(
                        url = candidate,
                        timeout = 30000,
                        httpPort = httpPort,
                        proxyUsername = proxyUsername,
                        proxyPassword = proxyPassword
                    ),
                    apkFile,
                    onProgress = { bytesRead, totalBytes ->
                        if (watchdog.isStalled(bytesRead)) throw IOException("stalled download")
                        onProgress(bytesRead, totalBytes)
                    }
                )
                if (downloaded) break
                apkFile.delete()
            }
        }

        if (downloaded) apkFile else {
            apkFile.delete()
            null
        }
    }

    /**
     * Probes every mirror in parallel and returns the reachable ones ordered by measured download
     * speed, falling back to latency when no mirror served the sample.
     */
    private suspend fun rankDownloadCandidates(
        candidates: List<String>,
        useProxy: Boolean,
        httpPort: Int,
        proxyUsername: String?,
        proxyPassword: String?
    ): List<String> {
        val measured = coroutineScope {
            candidates.map { candidate ->
                async(Dispatchers.IO) {
                    val request = UrlContentRequest(
                        url = candidate,
                        timeout = 8000,
                        httpPort = if (useProxy) httpPort else 0,
                        proxyUsername = if (useProxy) proxyUsername else null,
                        proxyPassword = if (useProxy) proxyPassword else null
                    )
                    candidate to HttpUtil.probeDownloadSpeed(request, PROBE_SAMPLE_BYTES)
                }
            }.awaitAll()
        }.filter { it.second != null }
            .sortedByDescending { it.second ?: 0L }
            .map { it.first }
        if (measured.isNotEmpty()) return measured

        return coroutineScope {
            candidates.map { candidate ->
                async(Dispatchers.IO) {
                    val elapsed = HttpUtil.probeUrl(
                        UrlContentRequest(
                            url = candidate,
                            timeout = 5000,
                            httpPort = if (useProxy) httpPort else 0,
                            proxyUsername = if (useProxy) proxyUsername else null,
                            proxyPassword = if (useProxy) proxyPassword else null
                        )
                    )
                    candidate to elapsed
                }
            }.awaitAll()
                .filter { it.second != null }
                .sortedBy { it.second ?: Long.MAX_VALUE }
                .map { it.first }
        }
    }

    /** Fails a candidate that keeps the connection open while delivering almost no bytes. */
    private class DownloadWatchdog {
        private var lastBytes = 0L
        private var lastAt = System.currentTimeMillis()

        fun isStalled(bytesRead: Long): Boolean {
            val now = System.currentTimeMillis()
            val elapsed = now - lastAt
            if (elapsed < STALL_WINDOW_MS) return false
            val delta = bytesRead - lastBytes
            lastBytes = bytesRead
            lastAt = now
            return delta * 1000L / elapsed < MIN_BYTES_PER_SECOND
        }
    }

    /**
     * Rejects files that are not the expected package/version before handing them to the installer.
     */
    fun isDownloadedApkValid(context: Context, apkFile: File, expectedVersion: String?): Boolean {
        val archiveInfo = context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            ?: return false
        if (archiveInfo.packageName != BuildConfig.APPLICATION_ID) return false
        return expectedVersion.isNullOrBlank() || archiveInfo.versionName == expectedVersion
    }

    fun canInstallPackages(context: Context): Boolean {
        // API 26 introduced per-app "install unknown apps"; older releases install without this gate.
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun installApk(context: Context, apkFile: File) {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.cache",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(apkUri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

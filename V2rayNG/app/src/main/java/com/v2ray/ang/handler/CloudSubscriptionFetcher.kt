package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.util.HttpUtil
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fetches the built-in cloud subscriptions with the full fallback chain: direct, GitHub mirrors,
 * then the local proxy. The updater and the settings fetch test share this so both report the same
 * capability and a single blocked route never hides a working one.
 */
object CloudSubscriptionFetcher {

    private const val RAW_GITHUB_PREFIX = "https://raw.githubusercontent.com/"
    private const val RETRY_DELAY_MS = 400L
    private const val ATTEMPTS = 2

    enum class Route { NONE, DIRECT, MIRROR, PROXY }

    enum class Failure { NONE, NETWORK, EMPTY }

    data class Source(val remarks: String, val url: String)

    data class Fetched(val body: String, val route: Route, val detail: String = "")

    data class Result(
        val source: Source,
        val success: Boolean,
        val linkCount: Int,
        val durationMs: Long,
        val route: Route,
        val failure: Failure,
    )

    /** Built-in clouds in display order; the URLs are shared with the subscription entries. */
    val sources: List<Source> = listOf(
        Source(AppConfig.CLOUD_SUB_REMARKS, AppConfig.CLOUD_SUB_URL),
        Source(AppConfig.CLOUD_SUB_REMARKS_2, AppConfig.CLOUD_SUB_URL_2),
        Source(AppConfig.CLOUD_SUB_REMARKS_3, AppConfig.CLOUD_SUB_URL_3),
        Source(AppConfig.CLOUD_SUB_REMARKS_4, AppConfig.CLOUD_SUB_URL_4),
        Source(AppConfig.CLOUD_SUB_REMARKS_5, AppConfig.CLOUD_SUB_URL_5),
        Source(AppConfig.CLOUD_SUB_REMARKS_6, AppConfig.CLOUD_SUB_URL_6),
        Source(AppConfig.CLOUD_SUB_REMARKS_7, AppConfig.CLOUD_SUB_URL_7),
        Source(AppConfig.CLOUD_SUB_REMARKS_8, AppConfig.CLOUD_SUB_URL_8),
        Source(AppConfig.CLOUD_SUB_REMARKS_9, AppConfig.CLOUD_SUB_URL_9),
    )

    suspend fun fetch(source: Source, timeoutMs: Int = 8000): Result =
        withContext(Dispatchers.IO) {
            val startedAt = System.currentTimeMillis()
            val fetched = try {
                fetchTextBlocking(source.url, timeoutMs)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            val durationMs = System.currentTimeMillis() - startedAt
            if (fetched == null) {
                return@withContext Result(source, false, 0, durationMs, Route.NONE, Failure.NETWORK)
            }
            val linkCount = countLinks(fetched.body)
            Result(
                source = source,
                success = linkCount > 0,
                linkCount = linkCount,
                durationMs = durationMs,
                route = fetched.route,
                failure = if (linkCount > 0) Failure.NONE else Failure.EMPTY
            )
        }

    /**
     * Blocking fetch used by [AngConfigManager] on its IO worker.
     *
     * @param includeDirect false when the caller already tried a direct request, so only the
     *   mirror and local-proxy routes are attempted.
     */
    fun fetchTextBlocking(
        url: String,
        timeoutMs: Int = 10000,
        includeDirect: Boolean = true
    ): Fetched? {
        if (includeDirect) {
            request(url, timeoutMs)?.let { return Fetched(it, Route.DIRECT) }
        }
        if (url.startsWith(RAW_GITHUB_PREFIX)) {
            for (prefix in AppConfig.GITHUB_MIRRORS) {
                request(prefix + url, timeoutMs)?.let { return Fetched(it, Route.MIRROR, prefix) }
            }
        }
        // Last resort: the local proxy only answers while a node is connected.
        val httpPort = SettingsManager.getHttpPort()
        if (httpPort > 0) {
            request(url, timeoutMs, httpPort)?.let { return Fetched(it, Route.PROXY) }
        }
        return null
    }

    private fun request(url: String, timeoutMs: Int, httpPort: Int = 0): String? {
        repeat(ATTEMPTS) { attempt ->
            val body = try {
                HttpUtil.getUrlContent(
                    UrlContentRequest(url = url, timeout = timeoutMs, httpPort = httpPort)
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            if (!body.isNullOrBlank()) return body
            if (attempt < ATTEMPTS - 1) runCatching { Thread.sleep(RETRY_DELAY_MS) }
        }
        return null
    }

    /** Counts share links in a plain, base64 or AutoScrape JSON body. */
    private fun countLinks(body: String): Int {
        if (body.trimStart().startsWith("{")) {
            return Regex("\"link\"\\s*:").findAll(body).count()
        }
        return Utils.decode(body).lineSequence().count { it.contains("://") }
    }
}

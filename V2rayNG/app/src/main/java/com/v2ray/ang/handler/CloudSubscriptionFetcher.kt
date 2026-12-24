package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.util.HttpUtil
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fetches the built-in cloud subscriptions with the full fallback chain: direct, jsDelivr, GitHub
 * mirrors, then the local proxy. A body only counts when it really contains share links, so an
 * HTML error page served with HTTP 200 no longer hides a working route.
 */
object CloudSubscriptionFetcher {

    private const val RAW_GITHUB_PREFIX = "https://raw.githubusercontent.com/"
    private const val JSDELIVR_PREFIX = "https://cdn.jsdelivr.net/gh/"
    private const val MIRROR_TIMEOUT_MS = 5000
    private const val USER_AGENT = "v2rayNG"

    enum class Route { NONE, DIRECT, JSDELIVR, MIRROR, PROXY }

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
        Source(AppConfig.CLOUD_SUB_REMARKS_10, AppConfig.CLOUD_SUB_URL_10),
        Source(AppConfig.CLOUD_SUB_REMARKS_11, AppConfig.CLOUD_SUB_URL_11),
        Source(AppConfig.CLOUD_SUB_REMARKS_12, AppConfig.CLOUD_SUB_URL_12),
        Source(AppConfig.CLOUD_SUB_REMARKS_13, AppConfig.CLOUD_SUB_URL_13),
        Source(AppConfig.CLOUD_SUB_REMARKS_14, AppConfig.CLOUD_SUB_URL_14),
    )

    private data class Outcome(val fetched: Fetched?, val responded: Boolean)

    suspend fun fetch(source: Source, timeoutMs: Int = 6000): Result =
        withContext(Dispatchers.IO) {
            val startedAt = System.currentTimeMillis()
            val outcome = try {
                fetchOutcome(source.url, timeoutMs)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Outcome(null, false)
            }
            val durationMs = System.currentTimeMillis() - startedAt
            val fetched = outcome.fetched
                ?: return@withContext Result(
                    source = source,
                    success = false,
                    linkCount = 0,
                    durationMs = durationMs,
                    route = Route.NONE,
                    failure = if (outcome.responded) Failure.EMPTY else Failure.NETWORK
                )
            val linkCount = countLinks(fetched.body) + countExtraLinks(source.url, timeoutMs)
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
     *   jsDelivr, mirror and local-proxy routes are attempted.
     */
    fun fetchTextBlocking(
        url: String,
        timeoutMs: Int = 8000,
        includeDirect: Boolean = true
    ): Fetched? = fetchOutcome(url, timeoutMs, includeDirect).fetched

    /** Node count of the extra endpoints that make up a multi-source cloud. */
    private fun countExtraLinks(primaryUrl: String, timeoutMs: Int): Int =
        AppConfig.cloudSubscriptionExtraUrls(primaryUrl).sumOf { extra ->
            try {
                countLinks(fetchOutcome(extra, timeoutMs).fetched?.body.orEmpty())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                0
            }
        }

    /**
     * Joins the endpoints of a multi-source cloud into one share-link document.
     *
     * The primary body is already downloaded by the caller; the extra endpoints are fetched with
     * the same route fallback chain. Every body is normalised to plain share links so the parser
     * receives a single document instead of several base64 blobs.
     *
     * @param primaryUrl the primary URL whose body is [primaryBody].
     * @param primaryBody the downloaded body of [primaryUrl].
     * @return newline separated share links, or [primaryBody] when the cloud has a single source.
     */
    /**
     * Joins the endpoints of a cloud into one share-link document.
     *
     * The primary body is already downloaded by the caller; the extra endpoints are fetched with
     * the same route fallback chain. Every body is normalised to plain share links, so an HTML
     * index page and a base64 subscription reach the parser in the same shape.
     *
     * @param primaryUrl the primary URL whose body is [primaryBody].
     * @param primaryBody the downloaded body of [primaryUrl].
     * @return newline separated share links, or [primaryBody] when nothing could be normalised.
     */
    fun mergeExtraSources(
        primaryUrl: String,
        primaryBody: String,
        timeoutMs: Int = 8000
    ): String {
        val extras = AppConfig.cloudSubscriptionExtraUrls(primaryUrl)
        val primaryText = normalizeLinks(primaryBody)
        if (extras.isEmpty()) return primaryText.ifEmpty { primaryBody }
        val parts = mutableListOf<String>()
        primaryText.takeIf { it.isNotEmpty() }?.let(parts::add)
        extras.forEach { extra ->
            val body = fetchAnyBlocking(extra, timeoutMs) ?: return@forEach
            normalizeLinks(body).takeIf { it.isNotEmpty() }?.let(parts::add)
        }
        if (parts.isEmpty()) return primaryBody
        LogUtil.i(
            AppConfig.TAG,
            "Cloud merge: ${parts.size}/${extras.size + 1} sources, " +
                    "${parts.sumOf { LINK_REGEX.findAll(it).count() }} links"
        )
        return parts.joinToString("\n")
    }

    /** Converts a plain or base64 subscription body into newline separated share links. */
    private fun normalizeLinks(body: String): String {
        val trimmed = body.trimStart()
        if (trimmed.startsWith("{")) return ""
        if (trimmed.startsWith("<")) return extractHtmlLinks(body)
        val decoded = Utils.decode(body)
        if (decoded != body && LINK_REGEX.containsMatchIn(decoded)) return decoded
        if (LINK_REGEX.containsMatchIn(body)) return body
        // Base64 blobs pasted with line breaks only decode after the whitespace is removed.
        val compact = Utils.decode(body.filterNot { it.isWhitespace() })
        return if (compact != body && LINK_REGEX.containsMatchIn(compact)) compact else ""
    }

    /**
     * Pulls share links out of an HTML page. Node posts embed the links directly, so the newest
     * dated post is followed once when the landing page itself carries none.
     */
    private fun extractHtmlLinks(body: String): String {
        val direct = HTML_LINK_REGEX.findAll(body).map { it.value }.joinToString("\n")
        if (direct.isNotEmpty()) return direct
        val newest = DATED_POST_REGEX.findAll(body)
            .maxByOrNull { it.groupValues[1] }
            ?.value
            ?: return ""
        val post = fetchAnyBlocking(newest, 8000) ?: return ""
        LogUtil.i(AppConfig.TAG, "Cloud merge: followed newest post $newest")
        return HTML_LINK_REGEX.findAll(post).map { it.value }.joinToString("\n")
    }

    /**
     * Blocking fetch that accepts any non-empty body. Index pages carry no share links themselves,
     * so link validation is deferred to [normalizeLinks].
     */
    private fun fetchAnyBlocking(url: String, timeoutMs: Int): String? = try {
        fetchOutcome(url, timeoutMs, requireLinks = false).fetched?.body
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        null
    }

    private fun fetchOutcome(
        url: String,
        timeoutMs: Int = 8000,
        includeDirect: Boolean = true,
        requireLinks: Boolean = true
    ): Outcome {
        var responded = false

        fun attempt(
            candidate: String,
            route: Route,
            timeout: Int,
            detail: String = "",
            httpPort: Int = 0
        ): Fetched? {
            val body = request(candidate, timeout, httpPort) ?: return null
            responded = true
            // A 200 page without share links is an error page, not a usable subscription.
            if (requireLinks && countLinks(body) <= 0) return null
            return Fetched(body, route, detail)
        }

        if (includeDirect) {
            attempt(url, Route.DIRECT, timeoutMs)?.let { return Outcome(it, true) }
        }
        if (url.startsWith(RAW_GITHUB_PREFIX)) {
            jsDelivrUrl(url)?.let { fallback ->
                attempt(fallback, Route.JSDELIVR, timeoutMs)?.let { return Outcome(it, true) }
            }
            for (prefix in AppConfig.GITHUB_MIRRORS) {
                attempt(
                    candidate = prefix + url,
                    route = Route.MIRROR,
                    timeout = minOf(MIRROR_TIMEOUT_MS, timeoutMs),
                    detail = prefix
                )?.let { return Outcome(it, true) }
            }
        }
        // Last resort: the local proxy only answers while a node is connected.
        val httpPort = SettingsManager.getHttpPort()
        if (httpPort > 0) {
            attempt(url, Route.PROXY, timeoutMs, httpPort = httpPort)
                ?.let { return Outcome(it, true) }
        }
        return Outcome(null, responded)
    }

    private fun request(url: String, timeoutMs: Int, httpPort: Int = 0): String? = try {
        HttpUtil.getUrlContentWithUserAgent(
            UrlContentRequest(
                url = url,
                timeout = timeoutMs,
                httpPort = httpPort,
                userAgent = USER_AGENT
            )
        ).ifBlank { null }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        null
    }

    /** Maps a raw.githubusercontent URL onto the jsDelivr CDN, which mainland users can reach. */
    private fun jsDelivrUrl(url: String): String? {
        val rest = url.removePrefix(RAW_GITHUB_PREFIX)
        val parts = rest.split('/', limit = 4)
        if (parts.size < 4 || parts.any { it.isBlank() }) return null
        return "$JSDELIVR_PREFIX${parts[0]}/${parts[1]}@${parts[2]}/${parts[3]}"
    }

    private val LINK_REGEX =
        Regex("(?:ss|ssr|vmess|vless|trojan|hysteria2?|hy2|tuic|anytls)://")

    /** Whole share links inside an HTML page, where the markup terminates them. */
    private val HTML_LINK_REGEX =
        Regex("""(?:ss|ssr|vmess|vless|trojan|hysteria2?|hy2|tuic|anytls)://[^\s"'<>\\]+""")

    /** Dated post links such as `clashnode-20261224.html`, used to open the newest node post. */
    private val DATED_POST_REGEX = Regex("""https?://[^\s"'<>]*?-(\d{8})\.html""")

    /** Counts share links in a plain, base64 or AutoScrape JSON body. */
    private fun countLinks(body: String): Int {
        val trimmed = body.trimStart()
        if (trimmed.startsWith("{")) {
            return Regex("\"link\"\\s*:").findAll(body).count()
        }
        // Node posts on the free-node sites embed the links in HTML.
        if (trimmed.startsWith("<")) {
            return HTML_LINK_REGEX.findAll(body).count()
        }
        val decoded = Utils.decode(body)
        if (decoded != body && LINK_REGEX.containsMatchIn(decoded)) {
            return LINK_REGEX.findAll(decoded).count()
        }
        if (LINK_REGEX.containsMatchIn(body)) {
            return LINK_REGEX.findAll(body).count()
        }
        // Base64 blobs pasted with line breaks only decode after the whitespace is removed.
        val compact = Utils.decode(body.filterNot { it.isWhitespace() })
        return if (compact != body && LINK_REGEX.containsMatchIn(compact)) {
            LINK_REGEX.findAll(compact).count()
        } else {
            0
        }
    }
}

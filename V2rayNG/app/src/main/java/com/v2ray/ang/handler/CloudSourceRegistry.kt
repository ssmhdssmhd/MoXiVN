package com.v2ray.ang.handler

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.v2ray.ang.AppConfig
import com.v2ray.ang.util.LogUtil

/**
 * Cloud source registry: which endpoints make up each built-in cloud.
 *
 * The manifest published in the repository can replace a primary URL and its extra endpoints, so a
 * source that dies is fixed by editing that document instead of shipping a new release. The
 * compiled-in list in [AppConfig] stays the offline fallback, and a stored subscription whose URL
 * appears in [Cloud.previous] is repointed to [Cloud.url] by [SettingsManager].
 */
object CloudSourceRegistry {

    /** One cloud: its primary URL plus the endpoints merged into it and the URLs it replaced. */
    data class Cloud(
        val remarks: String,
        val url: String,
        val extra: List<String> = emptyList(),
        val previous: List<String> = emptyList(),
    )

    private const val CACHE_KEY = "pref_cloud_sources_cache"

    /** Upper bound accepted from the manifest, so a runaway document cannot replace the list. */
    private const val MAX_CLOUDS = 32

    /** Cloud updates arrive per subscription; one manifest fetch per window is enough. */
    private const val REFRESH_INTERVAL_MS = 6 * 60 * 60 * 1000L

    private val builtin: List<Cloud> = listOf(
        Cloud(AppConfig.CLOUD_SUB_REMARKS, AppConfig.CLOUD_SUB_URL),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_2, AppConfig.CLOUD_SUB_URL_2),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_3, AppConfig.CLOUD_SUB_URL_3),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_4, AppConfig.CLOUD_SUB_URL_4),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_5, AppConfig.CLOUD_SUB_URL_5),
        Cloud(
            AppConfig.CLOUD_SUB_REMARKS_6,
            AppConfig.CLOUD_SUB_URL_6,
            extrasOf(AppConfig.CLOUD_SUB_URL_6),
            listOf(AppConfig.CLOUD_SUB_URL_6_LEGACY),
        ),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_7, AppConfig.CLOUD_SUB_URL_7),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_8, AppConfig.CLOUD_SUB_URL_8),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_9, AppConfig.CLOUD_SUB_URL_9, extrasOf(AppConfig.CLOUD_SUB_URL_9)),
        Cloud(
            AppConfig.CLOUD_SUB_REMARKS_10,
            AppConfig.CLOUD_SUB_URL_10,
            extrasOf(AppConfig.CLOUD_SUB_URL_10),
            listOf(AppConfig.CLOUD_SUB_URL_10_LEGACY),
        ),
        Cloud(AppConfig.CLOUD_SUB_REMARKS_11, AppConfig.CLOUD_SUB_URL_11),
        Cloud(
            AppConfig.CLOUD_SUB_REMARKS_12,
            AppConfig.CLOUD_SUB_URL_12,
            extrasOf(AppConfig.CLOUD_SUB_URL_12),
            listOf(AppConfig.CLOUD_SUB_URL_12_LEGACY),
        ),
        Cloud(
            AppConfig.CLOUD_SUB_REMARKS_13,
            AppConfig.CLOUD_SUB_URL_13,
            extrasOf(AppConfig.CLOUD_SUB_URL_13),
            listOf(AppConfig.CLOUD_SUB_URL_13_STANDBY),
        ),
        Cloud(
            AppConfig.CLOUD_SUB_REMARKS_14,
            AppConfig.CLOUD_SUB_URL_14,
            previous = listOf(AppConfig.CLOUD_SUB_URL_14_LEGACY),
        ),
    )

    @Volatile
    private var manifest: List<Cloud>? = null

    @Volatile
    private var knownUrls: Set<String> = urlsOf(builtin)

    @Volatile
    private var lastRefreshAt: Long = 0L

    /** Clouds in display order: the manifest once one is stored, the packaged list otherwise. */
    fun clouds(): List<Cloud> = manifest ?: builtin

    /** True for the primary and retired URL of any known cloud, manifest included. */
    fun isBuiltinUrl(url: String): Boolean = url in knownUrls

    /** Extra endpoints merged into the cloud whose primary URL is [url]. */
    fun extraUrls(url: String): List<String> =
        (clouds().firstOrNull { it.url == url } ?: builtin.firstOrNull { it.url == url })?.extra.orEmpty()

    /** The URL a stored subscription should use now, or null when the cloud is unknown. */
    fun currentUrl(url: String): String? =
        clouds().firstOrNull { url == it.url || url in it.previous }?.url

    /** Loads the stored manifest; called once during app initialization, before any cloud sync. */
    fun init() {
        load(MmkvManager.decodeSettingsString(CACHE_KEY))
    }

    /**
     * Downloads the published manifest and replaces the stored one. Call from an IO worker; a
     * missing or malformed document just leaves the packaged list in place.
     */
    fun refreshBlocking() {
        val now = System.currentTimeMillis()
        if (now - lastRefreshAt < REFRESH_INTERVAL_MS) return
        lastRefreshAt = now
        val json = AppConfig.CLOUD_SOURCE_MANIFEST_URLS
            .firstNotNullOfOrNull { url ->
                CloudSubscriptionFetcher.fetchDocumentBlocking(url)?.takeIf { parseManifest(it) != null }
            }
            ?: return
        if (load(json)) {
            MmkvManager.encodeSettings(CACHE_KEY, json)
            LogUtil.i(AppConfig.TAG, "Cloud source manifest applied: ${clouds().size} clouds")
        }
    }

    private fun load(json: String?): Boolean {
        val parsed = parseManifest(json) ?: return false
        manifest = parsed
        knownUrls = urlsOf(builtin + parsed)
        return true
    }

    private fun extrasOf(url: String): List<String> = AppConfig.cloudSubscriptionExtraUrls(url)

    private fun urlsOf(clouds: List<Cloud>): Set<String> =
        clouds.flatMap { listOf(it.url) + it.previous }.toSet()

    /**
     * Parses a manifest document. Entries without a label, with a non-HTTP URL, or with a duplicate
     * primary URL are dropped, and a document without a usable entry is rejected as a whole.
     */
    internal fun parseManifest(json: String?): List<Cloud>? {
        if (json.isNullOrBlank()) return null
        val root = runCatching { JsonParser.parseString(json) }.getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return null
        val array = root.get("clouds")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
        val clouds = array.mapNotNull { element ->
            val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val remarks = obj.string("remarks")
            val url = obj.string("url")
            if (remarks.isEmpty() || !isHttpUrl(url)) return@mapNotNull null
            Cloud(remarks, url, obj.strings("extra"), obj.strings("previous"))
        }
        if (clouds.isEmpty() || clouds.size > MAX_CLOUDS) return null
        if (clouds.map { it.url }.distinct().size != clouds.size) return null
        return clouds
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("https://") || url.startsWith("http://")

    private fun JsonObject.string(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString?.trim().orEmpty()

    private fun JsonObject.strings(key: String): List<String> {
        val array = get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            element.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString?.trim()
                ?.takeIf { it.isNotEmpty() }
        }
    }
}

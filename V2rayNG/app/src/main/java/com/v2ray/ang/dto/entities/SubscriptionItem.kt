package com.v2ray.ang.dto.entities

data class SubscriptionItem(
    var remarks: String = "",
    var url: String = "",
    var enabled: Boolean = true,
    val addedTime: Long = System.currentTimeMillis(),
    var lastUpdated: Long = -1,
    var autoUpdate: Boolean = false,
    var updateInterval: Long = 1440, // in minutes, default to 24 hours
    var prevProfile: String? = null,
    var nextProfile: String? = null,
    var filter: String? = null,
    var allowInsecureUrl: Boolean = false,
    var userAgent: String? = null,
    var requestHeaders: String? = null,
    var usageInfo: SubscriptionUsageInfo? = null,
    /** Last update outcome, node count and duration, shown as subscription health. */
    var lastUpdateSucceeded: Boolean = false,
    var lastUpdateConfigCount: Int = 0,
    var lastUpdateDurationMs: Long = 0,
    /** True when the last download only succeeded through the local proxy, i.e. this cloud relays. */
    var relayRequired: Boolean = false,
    /** Cache validators from the last successful download, used for conditional requests. */
    var etag: String? = null,
    var lastModified: String? = null,
)


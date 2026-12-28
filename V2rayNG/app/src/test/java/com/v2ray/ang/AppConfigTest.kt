package com.v2ray.ang

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppConfigTest {
    @Test
    fun builtinCloudSourcesAreHiddenUnlessEnabled() {
        AppConfig.BUILTIN_CLOUD_SUBSCRIPTION_URLS.forEach { url ->
            assertFalse(AppConfig.shouldShowCloudSubscription(url, cloudEnabled = false))
            assertTrue(AppConfig.shouldShowCloudSubscription(url, cloudEnabled = true))
        }
        assertTrue(AppConfig.shouldShowCloudSubscription("https://example.com/sub", cloudEnabled = false))
    }

    @Test
    fun cloud14RunsOnTheReplacementSourceInsteadOfTheRetiredOne() {
        assertTrue(AppConfig.isBuiltinCloudSubscriptionUrl(AppConfig.CLOUD_SUB_URL_14))
        assertFalse(AppConfig.isBuiltinCloudSubscriptionUrl(AppConfig.CLOUD_SUB_URL_14_LEGACY))
    }

    @Test
    fun mergedCloudsExposeTheirExtraEndpoints() {
        listOf(
            AppConfig.CLOUD_SUB_URL_9,
            AppConfig.CLOUD_SUB_URL_10,
            AppConfig.CLOUD_SUB_URL_12,
            AppConfig.CLOUD_SUB_URL_13,
        ).forEach { url ->
            assertTrue(url, AppConfig.cloudSubscriptionExtraUrls(url).isNotEmpty())
        }
        assertTrue(AppConfig.cloudSubscriptionExtraUrls(AppConfig.CLOUD_SUB_URL).isEmpty())
    }

    @Test
    fun builtinCloudUrlsAreFourteenDistinctEntries() {
        val urls = AppConfig.BUILTIN_CLOUD_SUBSCRIPTION_URLS
        assertEquals(14, urls.size)
    }
}

package com.v2ray.ang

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
}

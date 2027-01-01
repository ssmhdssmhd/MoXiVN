package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSourceRegistryTest {

    @Test
    fun packagedListCoversEveryCloud() {
        val clouds = CloudSourceRegistry.clouds()
        assertEquals(14, clouds.size)
        assertTrue(clouds.all { it.url.startsWith("https://") })
        assertTrue(clouds.all { it.remarks.startsWith("云端 ") })
    }

    @Test
    fun parseManifestReadsEndpointsAndReplacements() {
        val clouds = CloudSourceRegistry.parseManifest(
            """
            {
              "clouds": [
                {
                  "remarks": "云端 1",
                  "url": "https://example.com/a",
                  "extra": ["https://example.com/a-extra"],
                  "previous": ["https://example.com/a-old"]
                },
                {"remarks": "云端 2", "url": "https://example.com/b"}
              ]
            }
            """.trimIndent()
        )

        assertEquals(2, clouds?.size)
        assertEquals(listOf("https://example.com/a-extra"), clouds?.get(0)?.extra)
        assertEquals(listOf("https://example.com/a-old"), clouds?.get(0)?.previous)
        assertTrue(clouds?.get(1)?.extra?.isEmpty() == true)
    }

    @Test
    fun parseManifestDropsUnusableEntries() {
        val clouds = CloudSourceRegistry.parseManifest(
            """
            {
              "clouds": [
                {"remarks": "", "url": "https://example.com/a"},
                {"remarks": "云端 2", "url": "ftp://example.com/b"},
                {"remarks": "云端 3", "url": "https://example.com/c"},
                {"remarks": "云端 4", "url": "https://example.com/c"}
              ]
            }
            """.trimIndent()
        )

        assertNull(clouds)
    }

    @Test
    fun parseManifestRejectsDocumentsWithoutClouds() {
        assertNull(CloudSourceRegistry.parseManifest(null))
        assertNull(CloudSourceRegistry.parseManifest(""))
        assertNull(CloudSourceRegistry.parseManifest("not json"))
        assertNull(CloudSourceRegistry.parseManifest("""{"clouds": []}"""))
        assertNull(CloudSourceRegistry.parseManifest("""{"master": []}"""))
    }

    @Test
    fun parseManifestKeepsSingleUsableCloud() {
        val clouds = CloudSourceRegistry.parseManifest(
            """{"clouds": [{"remarks": "云端 5", "url": "https://example.com/e"}]}"""
        )

        assertEquals(1, clouds?.size)
        assertEquals("https://example.com/e", clouds?.get(0)?.url)
    }

    @Test
    fun packagedCloudSixMergesItsRetiredSource() {
        val cloudSix = CloudSourceRegistry.clouds().single { it.remarks == "云端 6" }

        assertTrue(cloudSix.extra.contains(AppConfig.CLOUD_SUB_URL_6_LEGACY))
        assertTrue(cloudSix.previous.contains(AppConfig.CLOUD_SUB_URL_6_LEGACY))
    }
}

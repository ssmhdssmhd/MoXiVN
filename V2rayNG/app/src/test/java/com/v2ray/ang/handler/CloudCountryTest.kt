package com.v2ray.ang.handler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CloudCountryTest {
    @Test
    fun detectsCountryFromNodeNameAndFlag() {
        assertEquals("JP", CloudCountryClassifier.codeFromNodeName("Japan Tokyo"))
        assertEquals("SG", CloudCountryClassifier.codeFromNodeName("🇸🇬 premium node"))
        assertEquals("US", CloudCountryClassifier.codeFromNodeName("New York (US)"))
        assertTrue(CloudCountryClassifier.matchesCountry("🇯🇵 Tokyo", "JP"))
        assertFalse(CloudCountryClassifier.matchesCountry("🇯🇵 Tokyo", "US"))
    }

    @Test
    fun ignoresUnknownCountryTokensAndDeduplicatesCategories() {
        assertNull(CloudCountryClassifier.codeFromNodeName("VMess TLS node"))
        assertEquals(
            listOf("Japan", "Singapore"),
            CloudCountryClassifier.countriesFromNodeNames(
                listOf("🇸🇬 one", "Singapore 02", "Japan Tokyo"),
                Locale.ENGLISH,
            ).map { it.name },
        )
    }
}

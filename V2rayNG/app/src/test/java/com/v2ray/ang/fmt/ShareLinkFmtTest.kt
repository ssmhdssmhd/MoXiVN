package com.v2ray.ang.fmt

import com.v2ray.ang.enums.EConfigType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

/**
 * Synthetic share links only: no real server addresses or credentials are involved.
 */
class ShareLinkFmtTest {

    @Test
    fun parsesVlessShareLink() {
        val profile = VlessFmt.parse(
            "vless://00000000-0000-4000-8000-000000000000@vl.example.test:443" +
                "?encryption=none&security=tls&type=tcp#VL-Test"
        )

        assertNotNull(profile)
        assertEquals(EConfigType.VLESS, profile!!.configType)
        assertEquals("vl.example.test", profile.server)
        assertEquals("443", profile.serverPort)
        assertEquals("00000000-0000-4000-8000-000000000000", profile.password)
        assertEquals("VL-Test", profile.remarks)
    }

    @Test
    fun parsesTrojanShareLink() {
        val profile = TrojanFmt.parse(
            "trojan://synthetic-pass@tr.example.test:443" +
                "?security=tls&type=tcp#TR-Test"
        )

        assertEquals(EConfigType.TROJAN, profile.configType)
        assertEquals("tr.example.test", profile.server)
        assertEquals("443", profile.serverPort)
        assertEquals("synthetic-pass", profile.password)
        assertEquals("TR-Test", profile.remarks)
    }
}

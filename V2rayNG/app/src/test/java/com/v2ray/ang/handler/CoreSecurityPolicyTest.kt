package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreSecurityPolicyTest {

    private fun profile(
        type: EConfigType,
        security: String? = null,
        pinnedCA256: String? = null,
    ) = ProfileItem.create(type).apply {
        this.security = security
        this.pinnedCA256 = pinnedCA256
    }

    @Test
    fun plaintextVlessIsRejected() {
        assertTrue(CoreSecurityPolicy.isRejectedByCore(profile(EConfigType.VLESS)))
        assertTrue(CoreSecurityPolicy.isRejectedByCore(profile(EConfigType.VLESS, "none")))
    }

    @Test
    fun tlsAndRealityVlessAreAccepted() {
        assertFalse(CoreSecurityPolicy.isRejectedByCore(profile(EConfigType.VLESS, "tls")))
        assertFalse(CoreSecurityPolicy.isRejectedByCore(profile(EConfigType.VLESS, "REALITY")))
    }

    @Test
    fun pinnedCertificateAcceptsPlaintextTransport() {
        assertFalse(
            CoreSecurityPolicy.isRejectedByCore(
                profile(EConfigType.VMESS, pinnedCA256 = "abc123")
            )
        )
    }

    @Test
    fun encryptedProtocolsAreAlwaysAccepted() {
        assertFalse(CoreSecurityPolicy.isRejectedByCore(profile(EConfigType.SHADOWSOCKS)))
        assertFalse(CoreSecurityPolicy.isRejectedByCore(profile(EConfigType.HYSTERIA2)))
        assertFalse(CoreSecurityPolicy.isRejectedByCore(profile(EConfigType.WIREGUARD)))
    }
}

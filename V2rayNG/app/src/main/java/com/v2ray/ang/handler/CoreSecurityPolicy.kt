package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import java.util.Locale

/**
 * Mirrors the outbound rule Xray 26.2.6+ enforces: VMess, VLESS and Trojan are refused unless the
 * transport is encrypted (TLS, REALITY, XTLS) or the server certificate is pinned.
 *
 * Plaintext nodes are hidden from the list and skipped by tests instead of failing every probe.
 */
internal object CoreSecurityPolicy {

    /** Transports that the core refuses when they carry no encryption. */
    private val transportSecuredTypes = setOf(
        EConfigType.VMESS,
        EConfigType.VLESS,
        EConfigType.TROJAN,
    )

    private val securedTransports = setOf("tls", "reality", "xtls")

    /** @return true when the running core rejects this profile for using a plaintext connection. */
    fun isRejectedByCore(profile: ProfileItem): Boolean {
        if (profile.configType !in transportSecuredTypes) return false
        val security = profile.security?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (security in securedTransports) return false
        return profile.pinnedCA256.isNullOrBlank()
    }
}

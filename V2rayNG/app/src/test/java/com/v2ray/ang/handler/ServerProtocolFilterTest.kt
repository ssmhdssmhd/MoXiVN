package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.enums.EConfigType
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerProtocolFilterTest {
    private fun server(guid: String, type: EConfigType) = ServersCache(
        guid = guid,
        profile = ProfileItem.create(type),
    )

    @Test
    fun blankFilterKeepsEveryServer() {
        val servers = listOf(
            server("a", EConfigType.VMESS),
            server("b", EConfigType.TROJAN),
        )

        assertEquals(servers, ServerProtocolFilter.apply(servers, ""))
    }

    @Test
    fun filterKeepsOnlyTheRequestedProtocol() {
        val servers = listOf(
            server("vmess", EConfigType.VMESS),
            server("trojan", EConfigType.TROJAN),
            server("vless", EConfigType.VLESS),
        )

        assertEquals(
            listOf("vmess"),
            ServerProtocolFilter.apply(servers, "VMESS").map { it.guid }
        )
    }
}

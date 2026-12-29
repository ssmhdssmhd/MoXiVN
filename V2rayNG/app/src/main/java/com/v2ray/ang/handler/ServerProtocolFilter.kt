package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ServersCache

/**
 * Filters a group by protocol name so mixed subscriptions can be narrowed to one protocol.
 */
internal object ServerProtocolFilter {
    /**
     * @param servers The servers of one group.
     * @param protocol The protocol name to keep, or blank to keep every server.
     */
    fun apply(servers: List<ServersCache>, protocol: String): List<ServersCache> {
        if (protocol.isBlank()) return servers
        return servers.filter { it.profile.configType.name.equals(protocol, ignoreCase = true) }
    }
}

package com.v2ray.ang.handler

/**
 * Orders server GUIDs by measured download speed. Servers without a speed measurement stay
 * below measured ones, then fall back to latency so unusable results remain last.
 */
internal object ServerTestOrder {
    data class Stat(
        val guid: String,
        val delayMillis: Long,
        val speedBytesPerSecond: Long,
    )

    fun bySpeed(stats: List<Stat>): List<String> = stats
        .sortedWith(
            compareByDescending<Stat> { it.speedBytesPerSecond > 0L }
                .thenByDescending { it.speedBytesPerSecond }
                .thenBy { if (it.delayMillis <= 0L) Long.MAX_VALUE else it.delayMillis }
        )
        .map { it.guid }
}

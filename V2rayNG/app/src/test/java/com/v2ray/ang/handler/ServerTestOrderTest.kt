package com.v2ray.ang.handler

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerTestOrderTest {
    @Test
    fun measuredSpeedsComeFirstThenLatencyFallback() {
        val stats = listOf(
            ServerTestOrder.Stat("slow", 40L, 2_000_000L),
            ServerTestOrder.Stat("fast", 120L, 9_000_000L),
            ServerTestOrder.Stat("unmeasured-fast", 20L, 0L),
            ServerTestOrder.Stat("unmeasured-slow", 300L, 0L),
            ServerTestOrder.Stat("failed", -1L, 0L),
        )

        assertEquals(
            listOf("fast", "slow", "unmeasured-fast", "unmeasured-slow", "failed"),
            ServerTestOrder.bySpeed(stats)
        )
    }

    @Test
    fun equalSpeedsKeepLowerLatencyFirst() {
        val stats = listOf(
            ServerTestOrder.Stat("b", 80L, 5_000_000L),
            ServerTestOrder.Stat("a", 30L, 5_000_000L),
        )

        assertEquals(listOf("a", "b"), ServerTestOrder.bySpeed(stats))
    }

    @Test
    fun partialResultsAscendWhileUntestedAndFailedSink() {
        val stats = listOf(
            ServerTestOrder.Stat("untested-a", 0L, 0L),
            ServerTestOrder.Stat("slow", 210L, 0L),
            ServerTestOrder.Stat("failed", -1L, 0L),
            ServerTestOrder.Stat("fast", 35L, 0L),
            ServerTestOrder.Stat("untested-b", 0L, 0L),
        )

        assertEquals(
            listOf("fast", "slow", "untested-a", "untested-b", "failed"),
            ServerTestOrder.byDelay(stats)
        )
    }
}

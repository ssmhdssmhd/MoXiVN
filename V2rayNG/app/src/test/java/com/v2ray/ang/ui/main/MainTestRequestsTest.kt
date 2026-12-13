package com.v2ray.ang.ui.main

import com.v2ray.ang.ui.mobile.main.MainTestRequests
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MainTestRequestsTest {
    @Test
    fun onlyTheLatestCurrentRequestCanFinishOnce() {
        val requests = MainTestRequests()
        assertFalse(requests.isTesting)
        assertFalse(requests.completeCurrent(""))
        val first = requests.beginCurrent()
        val second = requests.beginCurrent()
        assertNotEquals(first, second)
        assertFalse(requests.completeCurrent(first))
        assertTrue(requests.isTesting)
        assertTrue(requests.completeCurrent(second))
        assertFalse(requests.completeCurrent(second))
        assertFalse(requests.isTesting)
    }

    @Test
    fun stopAndRestartInvalidateThePreviousConnectionRequest() {
        val requests = MainTestRequests()
        val stopped = requests.beginCurrent()
        requests.invalidateCurrent()
        assertFalse(requests.completeCurrent(stopped))
        val restarted = requests.beginCurrent()
        assertFalse(requests.completeCurrent(stopped))
        assertTrue(requests.completeCurrent(restarted))
    }

    @Test
    fun parallelBulkTestsTrackEachGroupIndependently() {
        val requests = MainTestRequests()
        val first = requests.beginBulk("group-a")
        val second = requests.beginBulk("group-b")
        assertTrue(requests.isTesting)
        assertEquals(first, requests.activeBulk(first.id))
        assertEquals(second, requests.activeBulk(second.id))

        // Finishing one group must leave the other parallel batch running.
        assertEquals(first, requests.completeBulk(first.id))
        assertNull(requests.activeBulk(first.id))
        assertNull(requests.completeBulk(first.id))
        assertTrue(requests.isTesting)

        assertEquals(second, requests.completeBulk(second.id))
        assertNull(requests.completeBulk(second.id))
        assertFalse(requests.isTesting)
    }

    @Test
    fun cancellingAllBulksRejectsLateCompletions() {
        val requests = MainTestRequests()
        val first = requests.beginBulk("group-a")
        val second = requests.beginBulk("")
        requests.cancelBulks()
        assertNull(requests.completeBulk(first.id))
        assertNull(requests.completeBulk(second.id))
        assertFalse(requests.isTesting)
    }

    @Test
    fun currentResultDoesNotFinishAnIndependentBulkTest() {
        val requests = MainTestRequests()
        val bulk = requests.beginBulk("") // All servers is a valid group ID.
        val current = requests.beginCurrent()
        assertTrue(requests.completeCurrent(current))
        assertTrue(requests.isTesting)
        assertEquals(bulk, requests.completeBulk(bulk.id))
        assertFalse(requests.isTesting)
    }
}

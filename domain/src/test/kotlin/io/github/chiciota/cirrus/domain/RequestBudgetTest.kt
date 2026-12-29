package io.github.chiciota.cirrus.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RequestBudgetTest {

    @Test
    fun noMinuteEverHoldsMoreRequestsThanTheLimit() = runTest {
        val budget = RequestBudget(virtualClock(), limit = 90, backgroundLimit = 90)

        val sentAt = List(300) { async { budget.acquire(urgent = true); currentTime } }.awaitAll()

        sentAt.forEach { start ->
            assertTrue(sentAt.count { it in start until start + 60_000L } <= 90)
        }
        assertEquals(180_000L, sentAt.max())
    }

    @Test
    fun backgroundWorkLeavesRoomForWhatTheUserAsksFor() = runTest {
        val budget = RequestBudget(virtualClock(), limit = 5, backgroundLimit = 3)

        repeat(3) { budget.acquire(urgent = false) }
        val background = async { budget.acquire(urgent = false); currentTime }
        budget.acquire(urgent = true)
        budget.acquire(urgent = true)

        assertEquals(0L, currentTime)
        assertTrue(background.await() >= 60_000L)
    }

    @Test
    fun aClockSetBackDoesNotBlockRequests() = runTest {
        var now = 1_000_000L
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId?): Clock = this
            override fun instant(): Instant = Instant.ofEpochMilli(now)
        }
        val budget = RequestBudget(clock, limit = 1, backgroundLimit = 1)

        budget.acquire(urgent = true)
        now = 10_000L
        budget.acquire(urgent = true)

        assertEquals(0L, currentTime)
    }

    private fun TestScope.virtualClock(): Clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(currentTime)
    }
}

package io.github.chiciota.cirrus.domain

import java.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps requests under a limit counted over any [WINDOW_MILLIS] stretch, not per calendar minute.
 * Background work stops earlier, which leaves room for what the user asks for right now.
 */
class RequestBudget(
    private val clock: Clock,
    private val limit: Int,
    private val backgroundLimit: Int,
) {
    init {
        require(backgroundLimit in 1..limit)
    }

    private val mutex = Mutex()
    private val sentAtMillis = ArrayDeque<Long>()

    /** Returns once one more request may be sent, and counts it. */
    suspend fun acquire(urgent: Boolean) {
        while (true) {
            val waitMillis = mutex.withLock {
                val now = clock.millis()
                // A clock set back would otherwise keep old entries, and the wait, for too long.
                sentAtMillis.removeAll { now - it >= WINDOW_MILLIS || it > now }
                val allowed = if (urgent) limit else backgroundLimit
                if (sentAtMillis.size < allowed) {
                    sentAtMillis.addLast(now)
                    return
                }
                sentAtMillis[sentAtMillis.size - allowed] + WINDOW_MILLIS - now
            }
            delay(waitMillis.coerceAtLeast(1L))
        }
    }

    companion object {
        const val WINDOW_MILLIS = 60_000L
    }
}

package com.torn.efficient.core.api

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class RateGovernorTest {

    @Test
    fun `serves user priority before later background work`() = runTest {
        val scope = backgroundScope
        val order = mutableListOf<String>()
        val governor = RateGovernor(callsPerMinute = 60, scope = scope, clock = { 0L })
        governor.start()
        try {
            val bg1 = async { governor.call(ApiPriority.BACKGROUND) { order += "bg1"; "bg1" } }
            val bg2 = async { governor.call(ApiPriority.BACKGROUND) { order += "bg2"; "bg2" } }
            val user = async { governor.call(ApiPriority.USER) { order += "user"; "user" } }
            assertEquals("bg1", bg1.await())
            assertEquals("user", user.await())
            assertEquals("bg2", bg2.await())
            // user priority must jump the queue ahead of the later-enqueued background work
            assertEquals(listOf("user", "bg1", "bg2"), order)
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `coalesces identical in-flight requests`() = runTest {
        val scope = backgroundScope
        val executions = AtomicInteger(0)
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
        governor.start()
        try {
            val d1 = async {
                governor.call(ApiPriority.USER, key = "k") {
                    executions.incrementAndGet()
                    delay(50)
                    "result"
                }
            }
            val d2 = async {
                governor.call(ApiPriority.USER, key = "k") {
                    executions.incrementAndGet()
                    "other"
                }
            }
            assertEquals("result", d1.await())
            assertEquals("result", d2.await())
            assertEquals("exactly one execution", 1, executions.get())
        } finally {
            governor.stop()
        }
    }

    @Test
    fun `propagates exceptions to all callers of a key`() = runTest {
        val scope = backgroundScope
        val governor = RateGovernor(callsPerMinute = 600, scope = scope, clock = { 0L })
        governor.start()
        try {
            val boom = RuntimeException("nope")
            val d1 = async {
                try { governor.call(ApiPriority.USER, key = "e") { throw boom } }
                catch (t: Throwable) { "caught:" + t.message }
            }
            val d2 = async {
                try { governor.call(ApiPriority.USER, key = "e") { throw boom } }
                catch (t: Throwable) { "caught:" + t.message }
            }
            assertEquals("caught:nope", d1.await())
            assertEquals("caught:nope", d2.await())
        } finally {
            governor.stop()
        }
    }
}
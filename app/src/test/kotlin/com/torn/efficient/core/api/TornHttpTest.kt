package com.torn.efficient.core.api

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** SEC-07: the shared client factory must behave the same for every caller. */
class TornHttpTest {

    @Test
    fun `client sends the application user agent`() = runBlocking {
        var seen: String? = null
        val engine = MockEngine.create {
            addHandler { request ->
                seen = request.headers[HttpHeaders.UserAgent]
                respond(
                    content = "{}",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }

        TornHttp.client(engine = engine).use { client ->
            client.get("https://api.torn.com/user/?selections=basic")
        }

        assertEquals(TornHttp.USER_AGENT, seen)
        assertTrue(TornHttp.USER_AGENT.startsWith("torn-efficient/"))
    }

    @Test
    fun `error statuses are returned instead of thrown`() = runBlocking {
        val engine = MockEngine.create {
            addHandler { respond("boom", HttpStatusCode.InternalServerError) }
        }

        TornHttp.client(engine = engine).use { client ->
            val response: HttpResponse = client.get("https://api.torn.com/user/")
            assertEquals(HttpStatusCode.InternalServerError, response.status)
        }
    }

    @Test
    fun `slow responses hit the request timeout`() = runBlocking {
        val engine = MockEngine.create {
            addHandler {
                delay(10_000)
                respond("late")
            }
        }

        TornHttp.client(engine = engine, requestTimeoutMillis = 100).use { client ->
            try {
                client.get("https://api.torn.com/user/")
                fail("expected HttpRequestTimeoutException")
            } catch (expected: HttpRequestTimeoutException) {
                assertTrue(expected.message.orEmpty().isNotEmpty())
            }
        }
    }
}

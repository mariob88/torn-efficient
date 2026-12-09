package com.torn.efficient.core.api

import com.torn.efficient.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json

/**
 * SEC-07: the single hardened Ktor client factory for every Torn HTTP call.
 *
 * Before this, the status client had JSON negotiation and a User-Agent while the
 * forum client was a bare `HttpClient(OkHttp)`; neither had an explicit timeout
 * policy. Both now share one definition, so a change (headers, retries, logging)
 * only has to be made once.
 *
 * `expectSuccess` stays `false`: [TornApiV2] and [TornRequester] inspect the
 * status code themselves and map 429/4xx/5xx to domain exceptions.
 */
object TornHttp {

    /**
     * A desktop-class UA avoids any mobile-client throttling; harmless for an
     * API client. The version comes from `versionName` so it cannot drift.
     */
    val USER_AGENT: String = "torn-efficient/${BuildConfig.VERSION_NAME} (Kotlin)"

    const val CONNECT_TIMEOUT_MILLIS = 10_000L
    const val REQUEST_TIMEOUT_MILLIS = 20_000L
    const val SOCKET_TIMEOUT_MILLIS = 20_000L

    /**
     * @param engine pre-built engine for tests (for example `MockEngine`); the
     *   production call uses the OkHttp engine.
     */
    fun client(
        engine: HttpClientEngine? = null,
        connectTimeoutMillis: Long = CONNECT_TIMEOUT_MILLIS,
        requestTimeoutMillis: Long = REQUEST_TIMEOUT_MILLIS,
        socketTimeoutMillis: Long = SOCKET_TIMEOUT_MILLIS,
    ): HttpClient {
        val configure: HttpClientConfig<*>.() -> Unit = {
            install(HttpTimeout) {
                this.connectTimeoutMillis = connectTimeoutMillis
                this.requestTimeoutMillis = requestTimeoutMillis
                this.socketTimeoutMillis = socketTimeoutMillis
            }
            install(ContentNegotiation) { json(TornJson) }
            defaultRequest {
                header(HttpHeaders.UserAgent, USER_AGENT)
            }
            expectSuccess = false
        }
        return if (engine == null) HttpClient(OkHttp, configure) else HttpClient(engine, configure)
    }
}

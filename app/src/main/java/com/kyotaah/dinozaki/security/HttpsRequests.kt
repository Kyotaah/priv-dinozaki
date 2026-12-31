package com.kyotaah.dinozaki.security

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Follow only explicitly allowed HTTPS redirects, retaining normal platform TLS validation. */
internal fun openTrustedHttps(
    address: String,
    connectTimeoutMs: Int,
    readTimeoutMs: Int,
    headers: Map<String, String> = emptyMap(),
    allowed: (String) -> Boolean = { sameHttpsOrigin(address, it) },
): HttpURLConnection = openTrustedHttpsRequest(
    address = address,
    connectTimeoutMs = connectTimeoutMs,
    readTimeoutMs = readTimeoutMs,
    headers = headers,
    allowed = allowed,
)

/** Trusted HTTPS request variant for API endpoints that require a request body. */
internal fun openTrustedHttpsRequest(
    address: String,
    connectTimeoutMs: Int,
    readTimeoutMs: Int,
    headers: Map<String, String> = emptyMap(),
    method: String = "GET",
    body: ByteArray? = null,
    allowed: (String) -> Boolean = { sameHttpsOrigin(address, it) },
): HttpURLConnection {
    var next = address
    var requestHeaders = headers
    repeat(6) {
        require(allowed(next)) { "Untrusted download address" }
        val connection = (URL(next).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            requestHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
            requestMethod = method
            if (body != null) doOutput = true
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body) }
            if (connection.responseCode !in listOf(301, 302, 303, 307, 308)) return connection
            val location = connection.getHeaderField("Location") ?: error("Missing redirect destination")
            val destination = URL(URL(next), location).toExternalForm()
            val fromHost = URI(next).host
            val toHost = URI(destination).host
            // Never forward credentials to another host, even when the redirect is trusted.
            if (!fromHost.equals(toHost, ignoreCase = true)) {
                requestHeaders = requestHeaders.filterKeys {
                    !it.equals("Authorization", ignoreCase = true) &&
                        !it.equals("Cookie", ignoreCase = true) &&
                        !it.equals("Proxy-Authorization", ignoreCase = true)
                }
            }
            next = destination
        } catch (error: Exception) {
            connection.disconnect()
            throw error
        }
        connection.disconnect()
    }
    error("Too many redirects")
}

internal fun sameHttpsOrigin(origin: String, destination: String): Boolean = runCatching {
    val first = URI(origin)
    val next = URI(destination)
    first.scheme.equals("https", true) && next.scheme.equals("https", true) &&
        !first.host.isNullOrBlank() && first.host.equals(next.host, true) &&
        next.rawUserInfo == null && next.port in setOf(-1, 443) && next.fragment == null
}.getOrDefault(false)

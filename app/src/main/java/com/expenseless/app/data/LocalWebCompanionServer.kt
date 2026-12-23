package com.expenseless.app.data

import com.expenseless.app.domain.CompanionDashboardSnapshot
import com.expenseless.app.domain.CompanionHtmlBuilder
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Temporary, opt-in, read-only local Wi-Fi companion HTTP server using pure JDK `ServerSocket`.
 * Zero new Gradle dependencies.
 *
 * Security invariants:
 * - Off unless explicitly started inside `WifiCompanionSheet`; stopped on dismiss.
 * - Accepts private-LAN / loopback peers only.
 * - Requires a fresh 32-hex session token (`?token=<tok>` or `HttpOnly; SameSite=Strict` cookie)
 *   verified with constant-time `MessageDigest.isEqual`.
 * - Read-only GET endpoints (`/`, `/api/summary`, `/favicon.ico`).
 * - Strict CSP, `X-Content-Type-Options: nosniff`, `Cache-Control: no-store`.
 * - 16 KB max request header size, 5s socket read timeout, 15m idle auto-shutdown.
 */
class LocalWebCompanionServer(
    private val snapshotProvider: () -> CompanionDashboardSnapshot,
    private val maskAmountsProvider: () -> Boolean,
    private val onAutoStopped: () -> Unit = {}
) {
    private val running = AtomicBoolean(false)
    private val requestCount = AtomicInteger(0)
    private val lastActivityMs = AtomicLong(0L)
    private val executor = Executors.newFixedThreadPool(4)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var watchdogThread: Thread? = null

    @Volatile
    var sessionToken: String = ""
        private set

    @Volatile
    var boundPort: Int = -1
        private set

    @Volatile
    var lanAddress: String = "127.0.0.1"
        private set

    val isRunning: Boolean get() = running.get()
    val totalRequestsServed: Int get() = requestCount.get()

    val authenticatedUrl: String
        get() = if (isRunning && boundPort > 0) {
            "http://$lanAddress:$boundPort/?token=$sessionToken"
        } else {
            ""
        }

    fun start(): Result<String> = runCatching {
        if (running.get()) return@runCatching authenticatedUrl
        val socket = ServerSocket(0)
        serverSocket = socket
        boundPort = socket.localPort
        lanAddress = resolveLanIpv4()
        sessionToken = generateTokenHex()
        lastActivityMs.set(System.currentTimeMillis())
        running.set(true)

        acceptThread = Thread({
            while (running.get()) {
                val client = try {
                    socket.accept()
                } catch (_: Exception) {
                    break
                }
                executor.submit { handleClient(client) }
            }
        }, "expenseless-wifi-accept").apply {
            isDaemon = true
            start()
        }

        watchdogThread = Thread({
            while (running.get()) {
                try {
                    Thread.sleep(15_000L)
                } catch (_: InterruptedException) {
                    break
                }
                if (System.currentTimeMillis() - lastActivityMs.get() > IDLE_TIMEOUT_MS) {
                    stop()
                    onAutoStopped()
                    break
                }
            }
        }, "expenseless-wifi-watchdog").apply {
            isDaemon = true
            start()
        }

        authenticatedUrl
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        runCatching { serverSocket?.close() }
        serverSocket = null
        boundPort = -1
        acceptThread?.interrupt()
        watchdogThread?.interrupt()
    }

    fun shutdown() {
        stop()
        executor.shutdownNow()
    }

    private fun handleClient(client: Socket) {
        try {
            client.soTimeout = SOCKET_READ_TIMEOUT_MS
            val remoteAddr = client.inetAddress
            if (remoteAddr == null || !(remoteAddr.isLoopbackAddress || remoteAddr.isSiteLocalAddress)) {
                writeResponse(client, 403, "Forbidden", "text/plain; charset=utf-8", "LAN access only")
                return
            }

            val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII))
            val requestLine = reader.readLine() ?: return
            var headerBytes = requestLine.length
            var cookieToken: String? = null
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                headerBytes += line.length
                if (headerBytes > MAX_HEADER_BYTES) {
                    writeResponse(client, 431, "Request Header Fields Too Large", "text/plain; charset=utf-8", "Headers too large")
                    return
                }
                if (line.startsWith("Cookie:", ignoreCase = true)) {
                    val rawCookie = line.substringAfter(":", "").trim()
                    cookieToken = rawCookie.split(";")
                        .map { it.trim() }
                        .firstOrNull { it.startsWith("$COOKIE_NAME=") }
                        ?.substringAfter("=")
                }
            }

            val parts = requestLine.split(" ")
            if (parts.size < 2 || !parts[0].equals("GET", ignoreCase = true)) {
                writeResponse(client, 405, "Method Not Allowed", "text/plain; charset=utf-8", "Read-only GET endpoints")
                return
            }

            val rawTarget = parts[1]
            val path = rawTarget.substringBefore("?")
            val query = rawTarget.substringAfter("?", "")
            if (path == "/favicon.ico") {
                writeResponse(client, 204, "No Content", "text/plain; charset=utf-8", "")
                return
            }

            val queryToken = query.split("&")
                .firstOrNull { it.startsWith("token=") }
                ?.substringAfter("=")
            val presented = queryToken ?: cookieToken
            if (!isTokenValid(presented, sessionToken)) {
                writeResponse(client, 403, "Forbidden", "text/plain; charset=utf-8", "Invalid or missing session token")
                return
            }

            lastActivityMs.set(System.currentTimeMillis())
            requestCount.incrementAndGet()
            val setCookie = if (queryToken != null) {
                "$COOKIE_NAME=$sessionToken; HttpOnly; SameSite=Strict; Path=/"
            } else {
                null
            }

            val snapshot = snapshotProvider()
            val mask = maskAmountsProvider()
            when (path) {
                "/", "/index.html" -> {
                    val html = CompanionHtmlBuilder.buildDashboardHtml(snapshot, mask)
                    writeResponse(client, 200, "OK", "text/html; charset=utf-8", html, setCookie)
                }
                "/api/summary" -> {
                    val json = CompanionHtmlBuilder.buildSummaryJson(snapshot, mask)
                    writeResponse(client, 200, "OK", "application/json; charset=utf-8", json, setCookie)
                }
                else -> {
                    writeResponse(client, 404, "Not Found", "text/plain; charset=utf-8", "Not found")
                }
            }
        } catch (_: Exception) {
            // Silently close malformed/aborted client sockets
        } finally {
            runCatching { client.close() }
        }
    }

    private fun writeResponse(
        socket: Socket,
        status: Int,
        reason: String,
        contentType: String,
        body: String,
        setCookie: String? = null
    ) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; img-src data:;\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n")
            if (setCookie != null) {
                append("Set-Cookie: $setCookie\r\n")
            }
            append("\r\n")
        }.toByteArray(StandardCharsets.US_ASCII)

        BufferedOutputStream(socket.getOutputStream()).apply {
            write(headers)
            write(bodyBytes)
            flush()
        }
    }

    companion object {
        private const val COOKIE_NAME = "expenseless_lan_token"
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val SOCKET_READ_TIMEOUT_MS = 5_000
        private const val IDLE_TIMEOUT_MS = 15 * 60 * 1000L

        fun generateTokenHex(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun isTokenValid(presented: String?, expected: String): Boolean {
            if (presented.isNullOrEmpty() || expected.isEmpty()) return false
            return MessageDigest.isEqual(
                presented.toByteArray(StandardCharsets.US_ASCII),
                expected.toByteArray(StandardCharsets.US_ASCII)
            )
        }

        fun resolveLanIpv4(): String {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && addr.isSiteLocalAddress && !addr.isLoopbackAddress) {
                            return addr.hostAddress ?: "127.0.0.1"
                        }
                    }
                }
                "127.0.0.1"
            }.getOrDefault("127.0.0.1")
        }
    }
}

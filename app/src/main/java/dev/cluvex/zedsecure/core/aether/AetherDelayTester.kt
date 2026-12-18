package dev.cluvex.zedsecure.core.aether

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.util.concurrent.TimeUnit

object AetherDelayTester {
    const val UNTESTED = -1L
    const val DEFAULT_TEST_URL = "https://www.cloudflare.com/cdn-cgi/trace"
    private const val STARTUP_TIMEOUT_MS = 120_000L
    private const val REQUEST_TIMEOUT_MS = 5_000

    /**
     * Measures an actual HTTP request through the Aether SOCKS listener. A temporary Aether
     * process is used so this test cannot replace or stop the user's active VPN engine.
     */
    suspend fun measure(
        context: Context,
        profile: AetherProfile,
        endpoint: AetherEndpoint? = null,
        testUrl: String = DEFAULT_TEST_URL,
    ): Long {
        val selected = if (endpoint == null) profile else profile.copy(endpoint = endpoint.toString())
        return try {
            val needsWarpIdentity = selected.tor != AetherTor.ONLY && selected.psiphon != AetherPsiphon.ONLY
            if (needsWarpIdentity && AetherIdentityManager.missingFor(context, selected).isNotEmpty()) {
                val keyKind = when (selected.protocol) {
                    AetherProtocol.WG -> AetherKeyKind.WIREGUARD
                    AetherProtocol.MASQUE -> AetherKeyKind.MASQUE
                    AetherProtocol.GOOL -> AetherKeyKind.GOOL
                    AetherProtocol.MIM -> AetherKeyKind.MIM
                    AetherProtocol.WG_OVER_MASQUE -> AetherKeyKind.WG_OVER_MASQUE
                }
                val renewed = AetherIdentityManager.renew(context, keyKind, selected) ?: return UNTESTED
                if (!renewed.complete) return UNTESTED
            }

            AetherCoreManager.withTemporaryCore(
                context = context,
                profile = selected,
                timeoutMs = STARTUP_TIMEOUT_MS,
            ) { port ->
                // Measure data-plane latency only; endpoint discovery and process startup are not
                // part of the network round trip being compared.
                withContext(Dispatchers.IO) {
                    requestThroughSocks(port, testUrl, REQUEST_TIMEOUT_MS)
                }
            } ?: UNTESTED
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            UNTESTED
        }
    }

    /** Fast TCP edge reachability test; unlike [measure], it does not validate the tunnel data plane. */
    suspend fun reachability(host: String, port: Int = 443, timeoutMs: Int = 1_000): Long =
        withContext(Dispatchers.IO) {
            val started = System.nanoTime()
            try {
                java.net.Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                }
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
            } catch (_: Exception) {
                UNTESTED
            }
        }

    private fun requestThroughSocks(port: Int, urlText: String, timeoutMs: Int): Long {
        if (timeoutMs <= 0) return UNTESTED
        val url = runCatching { URL(urlText) }.getOrNull() ?: return UNTESTED
        var connection: HttpURLConnection? = null
        val started = System.nanoTime()
        return try {
            connection = (url.openConnection(
                Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port)),
            ) as? HttpURLConnection) ?: return UNTESTED
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = false
            connection.requestMethod = "GET"
            connection.setRequestProperty("Connection", "close")
            val code = connection.responseCode
            if (code !in 200..299) return UNTESTED
            val stream = connection.inputStream
            stream.use { it.read() }
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
        } catch (_: Exception) {
            UNTESTED
        } finally {
            connection?.disconnect()
        }
    }
}

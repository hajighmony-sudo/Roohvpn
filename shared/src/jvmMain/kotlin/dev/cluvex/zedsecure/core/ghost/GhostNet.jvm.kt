package dev.cluvex.zedsecure.core.ghost

import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

internal actual suspend fun ghostHttpSample(
    url: String,
    method: String,
    timeoutMs: Int,
    maxBytes: Int,
): GhostHttpSample {
    return try {
        val t0 = System.nanoTime()
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ZX-Ghost/1.1")
            setRequestProperty("Accept", "*/*")
        }
        val code = conn.responseCode
        val latency = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        var read = 0
        var bodyMs = 0L
        if (method == "GET" && code in 200..399 && maxBytes > 0) {
            val t1 = System.nanoTime()
            conn.inputStream.use { stream ->
                val buf = ByteArray(minOf(maxBytes, 32 * 1024))
                while (read < maxBytes) {
                    val n = stream.read(buf)
                    if (n <= 0) break
                    read += n
                }
            }
            bodyMs = ((System.nanoTime() - t1) / 1_000_000L).coerceAtLeast(1L)
        }
        conn.disconnect()
        GhostHttpSample(
            ok = code in 200..399 || code == 405,
            code = code,
            latencyMs = latency,
            bytesRead = read,
            bodyMs = bodyMs,
        )
    } catch (t: Throwable) {
        GhostHttpSample(false, -1, timeoutMs.toLong(), 0, 0, t.message ?: t::class.simpleName)
    }
}

internal actual suspend fun ghostResolveHost(host: String): GhostResolve {
    return try {
        val t0 = System.nanoTime()
        val addrs = InetAddress.getAllByName(host)
        val ms = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        GhostResolve(addrs.isNotEmpty(), ms, addrs.size)
    } catch (t: Throwable) {
        GhostResolve(false, 0, 0, t.message ?: t::class.simpleName)
    }
}

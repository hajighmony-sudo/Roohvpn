package dev.cluvex.zedsecure.core.aether

import android.content.Context
import dev.cluvex.zedsecure.core.AppLog as Log
import dev.cluvex.zedsecure.core.VpnSocketGuard
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Reference-counted SOCKS5 direct-underlay for Aether's child process.
 *
 * The proxy protects each outbound socket with the active Android VpnService before connecting,
 * so Aether's traffic does not loop back into the VPN TUN. It is intentionally independent of
 * Xray's public Libv2ray API.
 */
object AetherUnderlayManager {
    private const val TAG = "AetherUnderlay"
    private val lock = Any()
    private val workers = Executors.newCachedThreadPool { task ->
        Thread(task, "aether-underlay").apply { isDaemon = true }
    }

    @Volatile private var server: ServerSocket? = null
    @Volatile private var acceptThread: Thread? = null
    @Volatile private var active = false
    private var leases: Int = 0

    fun acquire(context: Context): Int = synchronized(lock) {
        server?.takeIf { active }?.let {
            leases++
            Log.i(TAG, "reusing protected SOCKS5 underlay on ${it.localPort} (leases=$leases)")
            return@synchronized it.localPort
        }

        check(VpnSocketGuard.service != null) {
            "Android VPN service is not available for protected Aether underlay"
        }
        val listener = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 64)
        }
        server = listener
        active = true
        leases = 1
        acceptThread = thread(name = "aether-underlay-accept", isDaemon = true) {
            while (active && !listener.isClosed) {
                try {
                    val client = listener.accept()
                    workers.execute { handleClient(context.applicationContext, client) }
                } catch (e: Exception) {
                    if (active) Log.w(TAG, "SOCKS5 accept failed: ${e.message}")
                }
            }
        }
        Log.i(TAG, "opened protected SOCKS5 underlay on 127.0.0.1:${listener.localPort}")
        listener.localPort
    }

    fun release() = synchronized(lock) {
        if (leases <= 0) return@synchronized
        leases--
        if (leases == 0) {
            active = false
            runCatching { server?.close() }
            server = null
            acceptThread = null
            Log.i(TAG, "closed protected SOCKS5 underlay")
        } else {
            Log.i(TAG, "retained protected underlay (leases=$leases)")
        }
    }

    fun activePort(): Int? = server?.takeIf { active }?.localPort
    fun activeLeases(): Int = synchronized(lock) { leases }

    private fun handleClient(context: Context, client: Socket) {
        client.use { incoming ->
            incoming.soTimeout = 30_000
            val input = DataInputStream(BufferedInputStream(incoming.getInputStream()))
            val output = DataOutputStream(BufferedOutputStream(incoming.getOutputStream()))
            var upstream: Socket? = null
            try {
                if (input.readUnsignedByte() != 5) return
                val methodCount = input.readUnsignedByte()
                repeat(methodCount) { input.readUnsignedByte() }
                output.write(byteArrayOf(5, 0))
                output.flush()

                if (input.readUnsignedByte() != 5) return
                val command = input.readUnsignedByte()
                input.readUnsignedByte() // RSV
                val addressType = input.readUnsignedByte()
                val host = when (addressType) {
                    1 -> ByteArray(4).also(input::readFully).let(InetAddress::getByAddress).hostAddress
                    3 -> ByteArray(input.readUnsignedByte()).also(input::readFully)
                        .toString(Charsets.UTF_8)
                    4 -> ByteArray(16).also(input::readFully).let(InetAddress::getByAddress).hostAddress
                    else -> {
                        reply(output, 8)
                        return
                    }
                }
                val port = input.readUnsignedShort()
                if (command == 3) {
                    // Aether uses SOCKS5 UDP ASSOCIATE for WireGuard and QUIC/H3 underlay
                    // sockets. Keep the TCP control channel alive for the lifetime of the relay.
                    incoming.soTimeout = 0
                    AetherSocksUdpRelay.serve(context, incoming, input, output, host, port)
                    return
                }
                if (command != 1) {
                    reply(output, 7)
                    return
                }

                val socket = Socket()
                upstream = socket
                val vpn = VpnSocketGuard.service
                if (vpn == null || !vpn.protect(socket)) {
                    reply(output, 2)
                    return
                }
                socket.connect(InetSocketAddress(host, port), 15_000)
                socket.soTimeout = 0
                reply(output, 0)
                relay(incoming, socket)
            } catch (e: Exception) {
                runCatching { reply(output, 1) }
                Log.w(TAG, "SOCKS5 client ended: ${e.message}")
            } finally {
                runCatching { upstream?.close() }
            }
        }
    }

    private fun reply(output: DataOutputStream, code: Int) {
        output.write(byteArrayOf(5, code.toByte(), 0, 1, 0, 0, 0, 0, 0, 0))
        output.flush()
    }

    private fun relay(client: Socket, upstream: Socket) {
        val finished = AtomicBoolean(false)
        fun copy(source: Socket, destination: Socket) {
            try {
                val buffer = ByteArray(16 * 1024)
                val input = source.getInputStream()
                val output = destination.getOutputStream()
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    output.flush()
                }
            } catch (_: Exception) {
            } finally {
                if (finished.compareAndSet(false, true)) {
                    runCatching { client.shutdownOutput() }
                    runCatching { upstream.shutdownOutput() }
                }
            }
        }
        val reverse = thread(name = "aether-underlay-up", isDaemon = true) {
            copy(upstream, client)
        }
        copy(client, upstream)
        reverse.join(2_000)
    }
}

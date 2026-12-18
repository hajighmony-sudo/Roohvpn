package dev.cluvex.zedsecure.core.aether

import android.content.Context
import dev.cluvex.zedsecure.core.AppLog as Log
import dev.cluvex.zedsecure.core.AppLog as Log
import dev.cluvex.zedsecure.core.UnderlyingNetwork
import dev.cluvex.zedsecure.core.VpnSocketGuard
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/** One SOCKS5 UDP datagram after its RFC 1928 header has been removed. */
internal data class AetherSocksUdpDatagram(
    val host: String,
    val port: Int,
    val payload: ByteArray,
)

/**
 * The protected UDP half of Aether's Android underlay.
 *
 * Aether's Rust core uses SOCKS5 UDP ASSOCIATE for WireGuard and HTTP/3/QUIC sockets.
 * The relay is loopback-only; each Internet-facing UDP socket is protected from the Android
 * VPN, so Aether can reach its physical underlay without recursively entering its own TUN.
 */
internal object AetherSocksUdpRelay {
    private const val UDP_BUFFER_SIZE = 65_535
    private const val MAX_UDP_DESTINATIONS = 512
    private const val SOCKET_POLL_MS = 1_000
    private const val TAG = "AetherUnderlay"

    private val ipv4Literal = Regex("""\d{1,3}(\.\d{1,3}){3}""")

    fun serve(
        context: Context,
        control: Socket,
        controlInput: java.io.DataInputStream,
        output: java.io.DataOutputStream,
        requestedHost: String,
        requestedPort: Int,
    ) {
        val controlAddress = control.inetAddress ?: run {
            reply(output, 2)
            return
        }
        val requestedAddress = parseLiteralAddress(requestedHost)
        if (
            requestedAddress != null &&
            !requestedAddress.isAnyLocalAddress &&
            requestedAddress != controlAddress
        ) {
            reply(output, 2)
            return
        }

        val vpn = VpnSocketGuard.service
        if (vpn == null) {
            reply(output, 2)
            return
        }

        val relay = DatagramSocket(null)
        val active = AtomicBoolean(true)
        val clientUdpAddress = AtomicReference<InetSocketAddress?>(null)
        val allowedDestinations = ConcurrentHashMap.newKeySet<InetSocketAddress>()
        val outboundSockets = ConcurrentHashMap<Int, DatagramSocket>()
        val responseThreads = CopyOnWriteArrayList<Thread>()
        var controlMonitor: Thread? = null

        try {
            relay.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0))
            relay.soTimeout = SOCKET_POLL_MS

            val boundPort = relay.localPort
            output.write(
                byteArrayOf(
                    0x05, 0x00, 0x00, 0x01,
                    127, 0, 0, 1,
                    ((boundPort ushr 8) and 0xff).toByte(),
                    (boundPort and 0xff).toByte(),
                ),
            )
            output.flush()

            // The control connection carries no more data after UDP ASSOCIATE. Its EOF ends
            // this relay and closes every protected socket belonging to the association.
            controlMonitor = thread(name = "aether-underlay-udp-control", isDaemon = true) {
                try {
                    controlInput.read()
                } catch (_: Exception) {
                    // Closing the control channel is the normal way to end an association.
                } finally {
                    active.set(false)
                    runCatching { relay.close() }
                    outboundSockets.values.forEach { socket -> runCatching { socket.close() } }
                }
            }

            val buffer = ByteArray(UDP_BUFFER_SIZE)
            while (active.get()) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    relay.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (e: SocketException) {
                    if (active.get()) throw e
                    break
                }

                if (packet.length < 1 || packet.address != controlAddress) continue
                if (requestedPort != 0 && packet.port != requestedPort) continue

                val source = InetSocketAddress(packet.address, packet.port)
                val pinnedClient = clientUdpAddress.get()
                if (pinnedClient == null) {
                    if (!clientUdpAddress.compareAndSet(null, source) && clientUdpAddress.get() != source) {
                        continue
                    }
                } else if (pinnedClient != source) {
                    continue
                }

                val request = parseDatagram(packet.data, packet.length) ?: continue
                val destinationAddress = resolveTarget(context, request.host) ?: continue
                val destination = InetSocketAddress(destinationAddress, request.port)
                if (
                    !allowedDestinations.contains(destination) &&
                    allowedDestinations.size >= MAX_UDP_DESTINATIONS
                ) {
                    continue
                }
                allowedDestinations.add(destination)

                val socket = outboundSocketFor(
                    destinationAddress = destinationAddress,
                    vpn = vpn,
                    active = active,
                    relay = relay,
                    clientUdpAddress = clientUdpAddress,
                    allowedDestinations = allowedDestinations,
                    outboundSockets = outboundSockets,
                    responseThreads = responseThreads,
                ) ?: continue

                try {
                    socket.send(DatagramPacket(request.payload, request.payload.size, destination))
                } catch (e: Exception) {
                    if (active.get()) Log.w(TAG, "protected UDP send failed: " + e.message)
                }
            }
        } catch (e: Exception) {
            if (active.get()) Log.w(TAG, "SOCKS5 UDP association ended: " + e.message)
        } finally {
            active.set(false)
            runCatching { relay.close() }
            outboundSockets.values.forEach { socket -> runCatching { socket.close() } }
            responseThreads.forEach { worker -> runCatching { worker.join(300) } }
            controlMonitor?.let { worker -> runCatching { worker.join(300) } }
        }
    }

    private fun outboundSocketFor(
        destinationAddress: InetAddress,
        vpn: android.net.VpnService,
        active: AtomicBoolean,
        relay: DatagramSocket,
        clientUdpAddress: AtomicReference<InetSocketAddress?>,
        allowedDestinations: Set<InetSocketAddress>,
        outboundSockets: ConcurrentHashMap<Int, DatagramSocket>,
        responseThreads: CopyOnWriteArrayList<Thread>,
    ): DatagramSocket? {
        val family = if (destinationAddress is Inet6Address) 6 else 4
        synchronized(outboundSockets) {
            outboundSockets[family]?.takeUnless { it.isClosed }?.let { return it }
            if (!active.get()) return null

            val bindHost = if (family == 6) "::" else "0.0.0.0"
            val socket = DatagramSocket(null)
            try {
                socket.bind(InetSocketAddress(InetAddress.getByName(bindHost), 0))
                if (!vpn.protect(socket)) {
                    socket.close()
                    Log.w(TAG, "Android refused to protect Aether's UDP underlay socket")
                    return null
                }
                socket.soTimeout = SOCKET_POLL_MS
                outboundSockets[family] = socket
                responseThreads += thread(name = "aether-underlay-udp-recv", isDaemon = true) {
                    relayResponses(
                        socket = socket,
                        active = active,
                        relay = relay,
                        clientUdpAddress = clientUdpAddress,
                        allowedDestinations = allowedDestinations,
                    )
                }
                return socket
            } catch (e: Exception) {
                runCatching { socket.close() }
                Log.w(TAG, "could not open protected UDP underlay socket: " + e.message)
                return null
            }
        }
    }

    private fun relayResponses(
        socket: DatagramSocket,
        active: AtomicBoolean,
        relay: DatagramSocket,
        clientUdpAddress: AtomicReference<InetSocketAddress?>,
        allowedDestinations: Set<InetSocketAddress>,
    ) {
        val buffer = ByteArray(UDP_BUFFER_SIZE)
        while (active.get()) {
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(packet)
            } catch (_: SocketTimeoutException) {
                continue
            } catch (_: SocketException) {
                if (active.get()) Log.w(TAG, "protected UDP receive socket closed unexpectedly")
                return
            } catch (e: Exception) {
                if (active.get()) Log.w(TAG, "protected UDP receive failed: " + e.message)
                continue
            }

            val origin = InetSocketAddress(packet.address, packet.port)
            if (!allowedDestinations.contains(origin)) continue
            val client = clientUdpAddress.get() ?: continue
            val payload = packet.data.copyOfRange(packet.offset, packet.offset + packet.length)
            val framed = encodeDatagram(packet.address, packet.port, payload)
            try {
                relay.send(DatagramPacket(framed, framed.size, client))
            } catch (e: Exception) {
                if (active.get()) Log.w(TAG, "could not return UDP response to Aether: " + e.message)
            }
        }
    }

    private fun resolveTarget(context: Context, host: String): InetAddress? {
        parseLiteralAddress(host)?.let { return it }
        // Resolve names on the selected physical network, not through the default VPN DNS route.
        val physical = UnderlyingNetwork.bestAvailable(context)?.first ?: return null
        return runCatching { physical.getAllByName(host).firstOrNull() }.getOrNull()
    }

    private fun parseLiteralAddress(host: String): InetAddress? {
        val ipv4 = ipv4Literal.matches(host)
        val ipv6 = host.contains(':') && host.all {
            it.isDigit() || it in "abcdefABCDEF:.%"
        }
        if (!ipv4 && !ipv6) return null
        return runCatching { InetAddress.getByName(host) }.getOrNull()
    }

    internal fun parseDatagram(data: ByteArray, length: Int): AetherSocksUdpDatagram? {
        if (length !in 7..data.size || length < 4) return null
        if (data[0] != 0.toByte() || data[1] != 0.toByte() || data[2] != 0.toByte()) return null

        var offset = 4
        val host = when (data[3].toInt() and 0xff) {
            0x01 -> {
                if (length - offset < 4 + 2) return null
                val address = InetAddress.getByAddress(data.copyOfRange(offset, offset + 4))
                offset += 4
                address.hostAddress
            }
            0x03 -> {
                if (length - offset < 1) return null
                val size = data[offset].toInt() and 0xff
                offset++
                if (size == 0 || length - offset < size + 2) return null
                String(data, offset, size, Charsets.UTF_8).also { offset += size }
            }
            0x04 -> {
                if (length - offset < 16 + 2) return null
                val address = InetAddress.getByAddress(data.copyOfRange(offset, offset + 16))
                offset += 16
                address.hostAddress
            }
            else -> return null
        }

        if (length - offset < 2) return null
        val port = ((data[offset].toInt() and 0xff) shl 8) or
            (data[offset + 1].toInt() and 0xff)
        if (port == 0) return null
        offset += 2
        return AetherSocksUdpDatagram(host, port, data.copyOfRange(offset, length))
    }

    internal fun encodeDatagram(address: InetAddress, port: Int, payload: ByteArray): ByteArray {
        require(port in 1..65535)
        val rawAddress = address.address
        require(rawAddress.size == 4 || rawAddress.size == 16)
        val addressType = if (rawAddress.size == 4) 0x01 else 0x04
        val result = ByteArray(4 + rawAddress.size + 2 + payload.size)
        result[0] = 0
        result[1] = 0
        result[2] = 0
        result[3] = addressType.toByte()
        rawAddress.copyInto(result, 4)
        val portOffset = 4 + rawAddress.size
        result[portOffset] = ((port ushr 8) and 0xff).toByte()
        result[portOffset + 1] = (port and 0xff).toByte()
        payload.copyInto(result, portOffset + 2)
        return result
    }

    private fun reply(output: java.io.DataOutputStream, code: Int) {
        output.write(byteArrayOf(0x05, code.toByte(), 0, 1, 0, 0, 0, 0, 0, 0))
        output.flush()
    }
}

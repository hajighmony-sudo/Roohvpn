package dev.cluvex.zedsecure.core.aether

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.net.InetAddress

class AetherSocksUdpRelayTest {

    @Test
    fun parsesIpv4UdpAssociateDatagrams() {
        val bytes = byteArrayOf(
            0, 0, 0, 1,
            1, 2, 3, 4,
            0x01, 0xbb.toByte(),
            9, 8, 7,
        )

        val parsed = AetherSocksUdpRelay.parseDatagram(bytes, bytes.size)

        assertEquals("1.2.3.4", parsed?.host)
        assertEquals(443, parsed?.port)
        assertArrayEquals(byteArrayOf(9, 8, 7), parsed?.payload)
    }

    @Test
    fun parsesDomainUdpAssociateDatagramsWithoutLocalDnsLookup() {
        val host = "edge.example"
        val name = host.toByteArray(Charsets.UTF_8)
        val bytes = byteArrayOf(0, 0, 0, 3, name.size.toByte()) +
            name + byteArrayOf(0x09, 0x78) + byteArrayOf(4, 5, 6)

        val parsed = AetherSocksUdpRelay.parseDatagram(bytes, bytes.size)

        assertEquals(host, parsed?.host)
        assertEquals(2424, parsed?.port)
        assertArrayEquals(byteArrayOf(4, 5, 6), parsed?.payload)
    }

    @Test
    fun encodesIpv4AndIpv6UdpRepliesUsingTheOriginalSourceAddress() {
        val payload = byteArrayOf(11, 12, 13)
        val addresses = listOf(
            InetAddress.getByName("192.0.2.9"),
            InetAddress.getByName("2001:db8::9"),
        )

        for (address in addresses) {
            val encoded = AetherSocksUdpRelay.encodeDatagram(address, 2408, payload)
            val parsed = AetherSocksUdpRelay.parseDatagram(encoded, encoded.size)

            assertNotNull(parsed)
            assertEquals(address.hostAddress, parsed?.host)
            assertEquals(2408, parsed?.port)
            assertArrayEquals(payload, parsed?.payload)
        }
    }

    @Test
    fun rejectsFragmentedMalformedAndUnsupportedUdpPackets() {
        val valid = byteArrayOf(0, 0, 0, 1, 1, 2, 3, 4, 0, 53, 1)

        assertNull(AetherSocksUdpRelay.parseDatagram(valid.copyOfRange(0, 8), 8))
        assertNull(AetherSocksUdpRelay.parseDatagram(valid.copyOf().apply { this[0] = 1 }, valid.size))
        assertNull(AetherSocksUdpRelay.parseDatagram(valid.copyOf().apply { this[2] = 1 }, valid.size))
        assertNull(AetherSocksUdpRelay.parseDatagram(valid.copyOf().apply { this[3] = 5 }, valid.size))
        assertNull(AetherSocksUdpRelay.parseDatagram(valid.copyOf().apply { this[8] = 0; this[9] = 0 }, valid.size))
    }
}

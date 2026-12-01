package io.pureg.launcher.feature.dns

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Ipv4UdpDnsCodecTest {

    @Test
    fun `parseIpv4UdpDnsQuery e buildIpv4UdpDnsResponse tratam pacote UDP porta 53 com checksum valido`() {
        val dnsPayload = byteArrayOf(0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00)
        val packet = buildSampleIpv4UdpPacket(
            srcIp = byteArrayOf(10, 215.toByte(), 173.toByte(), 1),
            dstIp = byteArrayOf(10, 215.toByte(), 173.toByte(), 2),
            srcPort = 51234,
            dstPort = 53,
            payload = dnsPayload,
        )

        val parsed = Ipv4UdpDnsCodec.parseIpv4UdpDnsQuery(packet, packet.size)
        assertNotNull(parsed)
        assertEquals(51234, parsed!!.sourcePort)
        assertEquals(53, parsed.destPort)
        assertArrayEquals(dnsPayload, parsed.dnsPayload)

        val dnsReplyPayload = byteArrayOf(0x12, 0x34, 0x81.toByte(), 0x80.toByte(), 0x00, 0x01, 0x00, 0x01)
        val responsePacket = Ipv4UdpDnsCodec.buildIpv4UdpDnsResponse(parsed, dnsReplyPayload)

        // Verifica inversão de IPs (10.215.173.2 -> 10.215.173.1) e portas (53 -> 51234)
        assertArrayEquals(byteArrayOf(10, 215.toByte(), 173.toByte(), 2), responsePacket.copyOfRange(12, 16))
        assertArrayEquals(byteArrayOf(10, 215.toByte(), 173.toByte(), 1), responsePacket.copyOfRange(16, 20))
        val respSrcPort = ((responsePacket[20].toInt() and 0xFF) shl 8) or (responsePacket[21].toInt() and 0xFF)
        val respDstPort = ((responsePacket[22].toInt() and 0xFF) shl 8) or (responsePacket[23].toInt() and 0xFF)
        assertEquals(53, respSrcPort)
        assertEquals(51234, respDstPort)

        // Checksum IPv4 calculado sobre o cabeçalho de 20 bytes incluindo o campo checksum deve dar 0
        assertEquals(0, Ipv4UdpDnsCodec.computeInternetChecksum(responsePacket, 0, 20))
    }

    @Test
    fun `parseIpv4UdpDnsQuery rejeita pacotes de outra porta ou truncados`() {
        val httpPacket = buildSampleIpv4UdpPacket(
            srcIp = byteArrayOf(10, 215.toByte(), 173.toByte(), 1),
            dstIp = byteArrayOf(10, 215.toByte(), 173.toByte(), 2),
            srcPort = 50000,
            dstPort = 443,
            payload = byteArrayOf(1, 2, 3),
        )
        assertNull(Ipv4UdpDnsCodec.parseIpv4UdpDnsQuery(httpPacket, httpPacket.size))
        assertNull(Ipv4UdpDnsCodec.parseIpv4UdpDnsQuery(byteArrayOf(0x45, 0x00), 2))
    }

    @Test
    fun `buildIpv4UdpDnsResponsePackets fragmenta respostas acima do MTU com checksums validos`() {
        val dnsQueryPayload = byteArrayOf(0x42, 0x24, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00)
        val queryPacket = buildSampleIpv4UdpPacket(
            srcIp = byteArrayOf(10, 215.toByte(), 173.toByte(), 1),
            dstIp = byteArrayOf(10, 215.toByte(), 173.toByte(), 2),
            srcPort = 54321,
            dstPort = 53,
            payload = dnsQueryPayload,
        )
        val parsed = Ipv4UdpDnsCodec.parseIpv4UdpDnsQuery(queryPacket, queryPacket.size)
        assertNotNull(parsed)

        val largeDnsReply = ByteArray(2200) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
        val fragments = Ipv4UdpDnsCodec.buildIpv4UdpDnsResponsePackets(
            query = parsed!!,
            dnsResponse = largeDnsReply,
            mtu = 1500,
        )

        assertEquals(2, fragments.size)

        val frag0 = fragments[0]
        val frag0Len = ((frag0[2].toInt() and 0xFF) shl 8) or (frag0[3].toInt() and 0xFF)
        val frag0FlagsOffset = ((frag0[6].toInt() and 0xFF) shl 8) or (frag0[7].toInt() and 0xFF)
        assertEquals(1500, frag0Len)
        assertEquals(1500, frag0.size)
        assertEquals(0x2000, frag0FlagsOffset)
        assertEquals(0, Ipv4UdpDnsCodec.computeInternetChecksum(frag0, 0, 20))

        val frag1 = fragments[1]
        val frag1Len = ((frag1[2].toInt() and 0xFF) shl 8) or (frag1[3].toInt() and 0xFF)
        val frag1FlagsOffset = ((frag1[6].toInt() and 0xFF) shl 8) or (frag1[7].toInt() and 0xFF)
        assertEquals(748, frag1Len)
        assertEquals(748, frag1.size)
        assertEquals(185, frag1FlagsOffset)
        assertEquals(0, Ipv4UdpDnsCodec.computeInternetChecksum(frag1, 0, 20))

        val reassembledIpPayload = frag0.copyOfRange(20, frag0.size) + frag1.copyOfRange(20, frag1.size)
        assertEquals(8 + largeDnsReply.size, reassembledIpPayload.size)
        assertArrayEquals(largeDnsReply, reassembledIpPayload.copyOfRange(8, reassembledIpPayload.size))
    }

    private fun buildSampleIpv4UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val buf = ByteArray(totalLen)
        buf[0] = 0x45
        buf[2] = ((totalLen ushr 8) and 0xFF).toByte()
        buf[3] = (totalLen and 0xFF).toByte()
        buf[8] = 64
        buf[9] = 17
        System.arraycopy(srcIp, 0, buf, 12, 4)
        System.arraycopy(dstIp, 0, buf, 16, 4)
        buf[20] = ((srcPort ushr 8) and 0xFF).toByte()
        buf[21] = (srcPort and 0xFF).toByte()
        buf[22] = ((dstPort ushr 8) and 0xFF).toByte()
        buf[23] = (dstPort and 0xFF).toByte()
        buf[24] = ((udpLen ushr 8) and 0xFF).toByte()
        buf[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(payload, 0, buf, 28, payload.size)
        return buf
    }
}

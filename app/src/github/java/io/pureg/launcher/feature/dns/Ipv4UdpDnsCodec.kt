package io.pureg.launcher.feature.dns

/**
 * Codec IPv4 + UDP (porta 53) puro para encaminhamento de consultas DNS no fallback VPN local.
 */
object Ipv4UdpDnsCodec {
    private const val MIN_IPV4_HEADER_BYTES = 20
    private const val UDP_HEADER_BYTES = 8
    private const val PROTOCOL_UDP = 17
    private const val DNS_PORT = 53

    data class ParsedUdpDnsQuery(
        val sourceIp: ByteArray,
        val destIp: ByteArray,
        val sourcePort: Int,
        val destPort: Int,
        val dnsPayload: ByteArray,
    )

    fun parseIpv4UdpDnsQuery(packet: ByteArray, length: Int): ParsedUdpDnsQuery? {
        if (length < MIN_IPV4_HEADER_BYTES + UDP_HEADER_BYTES + 1) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihlBytes = (packet[0].toInt() and 0x0F) * 4
        if (ihlBytes < MIN_IPV4_HEADER_BYTES || length < ihlBytes + UDP_HEADER_BYTES + 1) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != PROTOCOL_UDP) return null

        val totalLength = readUint16(packet, 2).coerceAtMost(length)
        val udpOffset = ihlBytes
        if (totalLength < udpOffset + UDP_HEADER_BYTES + 1) return null

        val sourcePort = readUint16(packet, udpOffset)
        val destPort = readUint16(packet, udpOffset + 2)
        if (destPort != DNS_PORT) return null

        val udpLength = readUint16(packet, udpOffset + 4)
        val payloadEnd = (udpOffset + udpLength).coerceAtMost(totalLength)
        val payloadStart = udpOffset + UDP_HEADER_BYTES
        if (payloadEnd <= payloadStart) return null

        return ParsedUdpDnsQuery(
            sourceIp = packet.copyOfRange(12, 16),
            destIp = packet.copyOfRange(16, 20),
            sourcePort = sourcePort,
            destPort = destPort,
            dnsPayload = packet.copyOfRange(payloadStart, payloadEnd),
        )
    }

    fun buildIpv4UdpDnsResponse(
        query: ParsedUdpDnsQuery,
        dnsResponse: ByteArray,
    ): ByteArray {
        val udpLength = UDP_HEADER_BYTES + dnsResponse.size
        val totalLength = MIN_IPV4_HEADER_BYTES + udpLength
        val out = ByteArray(totalLength)

        // Cabeçalho IPv4 (20 bytes)
        out[0] = 0x45
        out[1] = 0x00
        writeUint16(out, 2, totalLength)
        writeUint16(out, 4, 0x1A2B)
        writeUint16(out, 6, 0x0000)
        out[8] = 64
        out[9] = PROTOCOL_UDP.toByte()
        // Inverter IPs (servidor DNS virtual -> interface local)
        System.arraycopy(query.destIp, 0, out, 12, 4)
        System.arraycopy(query.sourceIp, 0, out, 16, 4)
        writeUint16(out, 10, computeInternetChecksum(out, 0, MIN_IPV4_HEADER_BYTES))

        // Cabeçalho UDP (8 bytes)
        val udpOffset = MIN_IPV4_HEADER_BYTES
        writeUint16(out, udpOffset, query.destPort)
        writeUint16(out, udpOffset + 2, query.sourcePort)
        writeUint16(out, udpOffset + 4, udpLength)
        System.arraycopy(dnsResponse, 0, out, udpOffset + UDP_HEADER_BYTES, dnsResponse.size)

        val udpChecksum = computeUdpIpv4Checksum(
            sourceIp = query.destIp,
            destIp = query.sourceIp,
            udpSegment = out,
            udpOffset = udpOffset,
            udpLength = udpLength,
        )
        writeUint16(out, udpOffset + 6, udpChecksum)
        return out
    }

    /**
     * Constrói um ou mais fragmentos IPv4 respeitando o [mtu] da interface TUN (mínimo 8 bytes
     * alinhados por fragmento além do cabeçalho IPv4).
     */
    fun buildIpv4UdpDnsResponsePackets(
        query: ParsedUdpDnsQuery,
        dnsResponse: ByteArray,
        mtu: Int = 1500,
    ): List<ByteArray> {
        val fullPacket = buildIpv4UdpDnsResponse(query, dnsResponse)
        if (fullPacket.size <= mtu) {
            return listOf(fullPacket)
        }

        val ipPayload = fullPacket.copyOfRange(MIN_IPV4_HEADER_BYTES, fullPacket.size)
        val maxFragmentPayload = ((mtu - MIN_IPV4_HEADER_BYTES) / 8) * 8
        if (maxFragmentPayload < 8) {
            return listOf(fullPacket)
        }

        val fragments = ArrayList<ByteArray>()
        var offsetBytes = 0
        while (offsetBytes < ipPayload.size) {
            val remaining = ipPayload.size - offsetBytes
            val chunkLen = if (remaining > maxFragmentPayload) maxFragmentPayload else remaining
            val hasMore = (offsetBytes + chunkLen) < ipPayload.size
            val totalLen = MIN_IPV4_HEADER_BYTES + chunkLen
            val frag = ByteArray(totalLen)
            System.arraycopy(fullPacket, 0, frag, 0, MIN_IPV4_HEADER_BYTES)
            writeUint16(frag, 2, totalLen)
            val flagsAndOffset = (if (hasMore) 0x2000 else 0) or (offsetBytes / 8)
            writeUint16(frag, 6, flagsAndOffset)
            writeUint16(frag, 10, 0)
            writeUint16(frag, 10, computeInternetChecksum(frag, 0, MIN_IPV4_HEADER_BYTES))
            System.arraycopy(ipPayload, offsetBytes, frag, MIN_IPV4_HEADER_BYTES, chunkLen)
            fragments.add(frag)
            offsetBytes += chunkLen
        }
        return fragments
    }

    internal fun computeInternetChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) {
            sum += (data[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFF).toInt()
    }

    private fun computeUdpIpv4Checksum(
        sourceIp: ByteArray,
        destIp: ByteArray,
        udpSegment: ByteArray,
        udpOffset: Int,
        udpLength: Int,
    ): Int {
        val pseudoAndUdp = ByteArray(12 + udpLength)
        System.arraycopy(sourceIp, 0, pseudoAndUdp, 0, 4)
        System.arraycopy(destIp, 0, pseudoAndUdp, 4, 4)
        pseudoAndUdp[8] = 0
        pseudoAndUdp[9] = PROTOCOL_UDP.toByte()
        writeUint16(pseudoAndUdp, 10, udpLength)
        System.arraycopy(udpSegment, udpOffset, pseudoAndUdp, 12, udpLength)
        val checksum = computeInternetChecksum(pseudoAndUdp, 0, pseudoAndUdp.size)
        return if (checksum == 0) 0xFFFF else checksum
    }

    private fun readUint16(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
    }

    /**
     * Resposta DNS mínima `SERVFAIL` (RCODE=2) para quando o upstream falha: ecoa o
     * ID e as perguntas da consulta, sem secções de resposta. Pura e testável na JVM —
     * evita pedidos pendurados até timeout na app cliente.
     */
    fun buildServFailDnsResponse(queryPayload: ByteArray): ByteArray? {
        if (queryPayload.size < 12) return null
        val out = ByteArray(queryPayload.size)
        System.arraycopy(queryPayload, 0, out, 0, queryPayload.size)
        // Flags: QR=1, Opcode=0, AA=0, TC=0, RD=copiado, RA=1, RCODE=2 (SERVFAIL).
        var flags = readUint16(out, 2)
        flags = flags or 0x8000 // QR=1 (resposta)
        flags = flags and 0xFBFF.inv() // AA=0 (não somos autoridade)
        flags = flags or 0x0080 // RA=1 (recursão disponível)
        flags = (flags and 0xFFF0) or 0x0002 // RCODE=SERVFAIL
        writeUint16(out, 2, flags)
        // Contagens: QDCOUNT ecoa a consulta; AN/NS/AR a zero.
        writeUint16(out, 6, 0)
        writeUint16(out, 8, 0)
        writeUint16(out, 10, 0)
        return out
    }

    private fun writeUint16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = ((value ushr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }
}

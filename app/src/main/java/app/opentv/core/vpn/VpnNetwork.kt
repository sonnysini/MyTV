/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.core.vpn

import okhttp3.Dns
import java.io.DataInputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import javax.net.SocketFactory

/**
 * Plugs the in-app VPN into OkHttp: names are resolved and connections opened through the tunnel
 * while it is [VpnManager.active], straight otherwise. Local addresses (the home network, loopback,
 * a Tailscale-style 100.64/10 network) always go direct: the tunnel's far end cannot reach them.
 * A split tunnel (a file with narrow AllowedIPs) turns that around: only its ranges go through, and
 * names are always resolved locally (see [VpnManager.throughTunnel]).
 */
class VpnDns(private val vpn: VpnManager) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        if (!vpn.active || vpn.split || LocalRoutes.isLocalName(hostname)) return Dns.SYSTEM.lookup(hostname)
        LocalRoutes.literal(hostname)?.let { return listOf(it) }
        return vpn.lookup(hostname)
    }
}

class VpnSocketFactory(private val vpn: VpnManager) : SocketFactory() {
    override fun createSocket(): Socket = VpnSocket(vpn)

    override fun createSocket(host: String, port: Int): Socket =
        createSocket().apply { connect(InetSocketAddress(host, port)) }

    override fun createSocket(host: String, port: Int, localHost: InetAddress?, localPort: Int): Socket =
        createSocket(host, port)

    override fun createSocket(host: InetAddress, port: Int): Socket =
        createSocket().apply { connect(InetSocketAddress(host, port)) }

    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
        createSocket(address, port)
}

/**
 * A socket that, for a public address while the VPN is on, connects to the tunnel's loopback
 * SOCKS5 listener and asks it for the real destination; the caller then talks through it as if
 * connected directly (TLS on top works unchanged: the server name comes from the URL, not here).
 */
private class VpnSocket(private val vpn: VpnManager) : Socket() {
    override fun connect(endpoint: SocketAddress, timeout: Int) {
        val target = endpoint as? InetSocketAddress
        if (target == null || target.address == null || !vpn.throughTunnel(target.address)) {
            super.connect(endpoint, timeout)
            return
        }
        val port = vpn.proxyPort()
        // 127.0.0.1 spelled out: Android's getLoopbackAddress() is ::1, where the tunnel does not listen.
        super.connect(InetSocketAddress(LOOPBACK_V4, port), timeout)
        val previous = soTimeout
        // The far side's connect happens during the handshake: the caller's connect timeout
        // bounds it, so a dead server is still given up on as quickly as without the VPN.
        soTimeout = if (timeout > 0) timeout else HANDSHAKE_TIMEOUT_MILLIS
        try {
            Socks5.connect(this, target.address, target.port, vpn.secret)
        } catch (e: IOException) {
            close()
            throw e
        } finally {
            if (!isClosed) soTimeout = previous
        }
    }

    private companion object {
        const val HANDSHAKE_TIMEOUT_MILLIS = 15_000
        val LOOPBACK_V4: InetAddress = InetAddress.getByAddress("localhost", byteArrayOf(127, 0, 0, 1))
    }
}

/** The client half of SOCKS5 CONNECT with username/password auth, enough for our own listener. */
internal object Socks5 {
    fun connect(socket: Socket, address: InetAddress, port: Int, password: String) {
        val out = socket.getOutputStream()
        val input = DataInputStream(socket.getInputStream())
        out.write(byteArrayOf(5, 1, 2))
        out.flush()
        if (input.readByte().toInt() != 5 || input.readByte().toInt() != 2) throw IOException("VPN proxy refused")
        val pass = password.toByteArray()
        out.write(byteArrayOf(1, 1, 'x'.code.toByte(), pass.size.toByte()) + pass)
        out.flush()
        input.readByte()
        if (input.readByte().toInt() != 0) throw IOException("VPN proxy auth failed")
        out.write(request(address, port))
        out.flush()
        val head = ByteArray(4)
        input.readFully(head)
        val code = head[1].toInt()
        // Drain the bound address whatever its type, so the stream starts at the payload.
        when (head[3].toInt()) {
            1 -> input.readFully(ByteArray(4 + 2))
            4 -> input.readFully(ByteArray(16 + 2))
            3 -> input.readFully(ByteArray(input.readUnsignedByte() + 2))
        }
        if (code != 0) throw java.net.ConnectException("VPN: ${address.hostAddress}:$port unreachable ($code)")
    }

    internal fun request(address: InetAddress, port: Int): ByteArray {
        val ip = address.address
        val type: Byte = if (ip.size == 4) 1 else 4
        return byteArrayOf(5, 1, 0, type) + ip + byteArrayOf((port shr 8).toByte(), port.toByte())
    }
}

internal object LocalRoutes {
    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home", ".internal", ".ts.net", ".home.arpa")

    /** A name only the local network can resolve: no dot, or a local-only suffix. */
    fun isLocalName(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        if (h == "localhost") return true
        literal(h)?.let { return isLocal(it) }
        return '.' !in h || LOCAL_SUFFIXES.any { h.endsWith(it) }
    }

    /** [host] as an address when it is an IP literal, without any DNS. */
    fun literal(host: String): InetAddress? {
        val h = host.removePrefix("[").removeSuffix("]")
        val looksV4 = h.isNotEmpty() && h.all { it.isDigit() || it == '.' } && h.count { it == '.' } == 3
        val looksV6 = ':' in h && h.all { it.isLetterOrDigit() || it == ':' || it == '.' || it == '%' }
        return if (looksV4 || looksV6) runCatching { InetAddress.getByName(h) }.getOrNull() else null
    }

    fun isLocal(address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress || address.isAnyLocalAddress) return true
        val b = address.address
        return when (address) {
            // 100.64.0.0/10: carrier-grade NAT, also where Tailscale puts its devices.
            is Inet4Address -> (b[0].toInt() and 0xFF) == 100 && (b[1].toInt() and 0xC0) == 64
            // fc00::/7: unique local addresses.
            is Inet6Address -> (b[0].toInt() and 0xFE) == 0xFC
            else -> false
        }
    }
}

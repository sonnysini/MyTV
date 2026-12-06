/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.core.vpn

/**
 * One WireGuard server the in-app tunnel can use: our side ([privateKey], [addresses], [dns]) and
 * the server's ([peerPublicKey], [endpointHost]:[endpointPort]). Keys are base64, as WireGuard
 * writes them everywhere; [uapi] turns them into the hex the tunnel library takes.
 */
data class TunnelSpec(
    val label: String,
    val addresses: List<String>,
    val dns: List<String>,
    val privateKey: String,
    val peerPublicKey: String,
    val endpointHost: String,
    val endpointPort: Int,
    val presharedKey: String? = null,
    val mtu: Int = 1420,
    val keepaliveSeconds: Int = 25,
    /** Server load in percent when known (NordVPN reports it), for the status line. */
    val load: Int? = null,
    /**
     * The file's AllowedIPs. Empty or a default route (0.0.0.0/0, ::/0): everything goes through,
     * as with NordVPN. Anything narrower (a home server's tunnel, e.g. 10.77.0.1/32): [split].
     */
    val allowedIps: List<String> = emptyList(),
) {
    val hasV6: Boolean get() = addresses.any { ':' in it }

    /**
     * Split tunnel: only [allowedIps] go through (even private ones, the far end is a home network),
     * everything else and every name lookup stay on the local connection.
     */
    val split: Boolean get() = allowedIps.isNotEmpty() && allowedIps.none { Cidr.isDefaultRoute(it) }

    /** The ranges [split] sends through the tunnel. */
    val routes: List<Cidr> by lazy { if (split) allowedIps.mapNotNull { Cidr.parse(it) } else emptyList() }

    /** WireGuard's configuration text for this server, reached at [endpointIp]. */
    fun uapi(endpointIp: String): String = buildString {
        append("private_key=").append(base64ToHex(privateKey)).append('\n')
        append("public_key=").append(base64ToHex(peerPublicKey)).append('\n')
        presharedKey?.takeIf { it.isNotBlank() }?.let { append("preshared_key=").append(base64ToHex(it)).append('\n') }
        val host = if (':' in endpointIp) "[$endpointIp]" else endpointIp
        append("endpoint=").append(host).append(':').append(endpointPort).append('\n')
        if (keepaliveSeconds > 0) append("persistent_keepalive_interval=").append(keepaliveSeconds).append('\n')
        if (split) {
            // Only the file's ranges: the far end routes nothing else.
            routes.forEach { append("allowed_ip=").append(it).append('\n') }
        } else {
            // Everything the app sends goes through: the app itself decides what to send (local
            // addresses never reach the tunnel), so the server's own AllowedIPs list is not needed.
            append("allowed_ip=0.0.0.0/0\n")
            if (hasV6) append("allowed_ip=::/0\n")
        }
    }

    companion object {
        private const val B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        /** Base64 → hex, without java.util.Base64 (API 26+) or android.util.Base64 (not in unit tests). */
        fun base64ToHex(b64: String): String {
            val clean = b64.trim().trimEnd('=')
            require(clean.isNotEmpty() && clean.all { B64.indexOf(it) >= 0 }) { "not base64" }
            val out = StringBuilder()
            var buffer = 0
            var bits = 0
            for (c in clean) {
                buffer = (buffer shl 6) or B64.indexOf(c)
                bits += 6
                if (bits >= 8) {
                    bits -= 8
                    out.append("%02x".format((buffer shr bits) and 0xFF))
                }
            }
            require(out.length == 64) { "a WireGuard key is 32 bytes" }
            return out.toString()
        }
    }
}

/**
 * A standard WireGuard configuration file ([Interface] + [Peer]), as any VPN service hands out:
 * the "works with every VPN" path next to the NordVPN token.
 */
object WireGuardConf {
    fun looksLikeConf(text: String): Boolean = text.contains("[Interface]", ignoreCase = true)

    fun parse(text: String): TunnelSpec {
        val iface = HashMap<String, String>()
        val peer = HashMap<String, String>()
        var section: MutableMap<String, String>? = null
        for (raw in text.lines()) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            when {
                line.equals("[Interface]", ignoreCase = true) -> section = iface
                line.equals("[Peer]", ignoreCase = true) -> section = if (peer.isEmpty()) peer else null // only the first peer
                '=' in line -> section?.let {
                    val key = line.substringBefore('=').trim().lowercase()
                    val value = line.substringAfter('=').trim()
                    it[key] = it[key]?.let { old -> "$old,$value" } ?: value
                }
            }
        }
        val privateKey = requireNotNull(iface["privatekey"]) { "PrivateKey missing" }
        val addresses = list(iface["address"]).ifEmpty { throw IllegalArgumentException("Address missing") }
        val publicKey = requireNotNull(peer["publickey"]) { "PublicKey missing" }
        val endpoint = requireNotNull(peer["endpoint"]) { "Endpoint missing" }
        val (host, port) = splitEndpoint(endpoint)
        // Only IP resolvers can be asked through the tunnel; a search domain in the DNS line is skipped.
        val dns = list(iface["dns"]).filter { it.first().isDigit() || ':' in it }.ifEmpty { listOf("1.1.1.1") }
        // Validate the keys now rather than on the first connection.
        TunnelSpec.base64ToHex(privateKey)
        TunnelSpec.base64ToHex(publicKey)
        return TunnelSpec(
            label = host,
            addresses = addresses,
            dns = dns,
            privateKey = privateKey,
            peerPublicKey = publicKey,
            endpointHost = host,
            endpointPort = port,
            presharedKey = peer["presharedkey"],
            mtu = iface["mtu"]?.toIntOrNull() ?: 1420,
            keepaliveSeconds = peer["persistentkeepalive"]?.toIntOrNull() ?: 25,
            allowedIps = list(peer["allowedips"]).also { ips ->
                require(ips.all { Cidr.parse(it) != null }) { "AllowedIPs not valid" }
            },
        )
    }

    private fun list(value: String?): List<String> =
        value.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

    internal fun splitEndpoint(endpoint: String): Pair<String, Int> {
        val e = endpoint.trim()
        return if (e.startsWith("[")) {
            val host = e.substring(1, e.indexOf(']'))
            host to e.substringAfterLast("]:", "51820").toInt()
        } else {
            val host = e.substringBeforeLast(':')
            val port = e.substringAfterLast(':', "").toIntOrNull()
            require(port != null) { "Endpoint without port" }
            host to port
        }
    }
}

/** An address range as WireGuard writes it ("10.77.0.1/32", "10.0.0.0/8", a bare address = one host). */
class Cidr private constructor(private val network: ByteArray, private val prefix: Int) {

    operator fun contains(address: java.net.InetAddress): Boolean {
        val a = address.address
        if (a.size != network.size) return false
        var bits = prefix
        for (i in a.indices) {
            if (bits <= 0) return true
            val mask = if (bits >= 8) 0xFF else (0xFF shl (8 - bits)) and 0xFF
            if ((a[i].toInt() and mask) != (network[i].toInt() and mask)) return false
            bits -= 8
        }
        return true
    }

    override fun toString(): String =
        (java.net.InetAddress.getByAddress(network).hostAddress ?: "") + "/" + prefix

    companion object {
        fun parse(text: String): Cidr? {
            val t = text.trim()
            val ip = LocalRoutes.literal(t.substringBefore('/')) ?: return null
            val bytes = ip.address
            val max = bytes.size * 8
            val prefix = if ('/' in t) t.substringAfter('/').toIntOrNull() ?: return null else max
            if (prefix !in 0..max) return null
            return Cidr(bytes, prefix)
        }

        fun isDefaultRoute(text: String): Boolean = parse(text)?.prefix == 0
    }
}

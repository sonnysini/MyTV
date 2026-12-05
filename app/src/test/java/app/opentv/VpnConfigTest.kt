/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv

import app.opentv.core.vpn.Cidr
import app.opentv.core.vpn.LocalRoutes
import app.opentv.core.vpn.NordApi
import app.opentv.core.vpn.Socks5
import app.opentv.core.vpn.TunnelSpec
import app.opentv.core.vpn.WireGuardConf
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.InetAddress

class VpnConfigTest {
    // Throwaway keys (32 bytes each), not tied to any account.
    private val priv = "yAnz5TF+lXXJte14tji3zlMNq+hd2rYUIgJBgB3fBmk="
    private val pub = "xTIBA5rboUvnH4htodjb6e697QjLERt1NAB4mZqp8Dg="

    @Test fun base64KeyBecomesHex() {
        assertThat(TunnelSpec.base64ToHex(priv)).isEqualTo("c809f3e5317e9575c9b5ed78b638b7ce530dabe85ddab61422024180 1ddf0669".replace(" ", ""))
        assertThrows(IllegalArgumentException::class.java) { TunnelSpec.base64ToHex("not a key!") }
        assertThrows(IllegalArgumentException::class.java) { TunnelSpec.base64ToHex("AAAA") }
    }

    @Test fun parsesAStandardFile() {
        val spec = WireGuardConf.parse(
            """
            [Interface]
            PrivateKey = $priv
            Address = 10.2.0.2/32, fd00::2/128
            DNS = 10.2.0.1, example.lan
            MTU = 1380

            [Peer]
            PublicKey = $pub
            AllowedIPs = 0.0.0.0/0, ::/0
            Endpoint = vpn.example.com:51821 # a comment
            PersistentKeepalive = 15
            """.trimIndent(),
        )
        assertThat(spec.addresses).containsExactly("10.2.0.2/32", "fd00::2/128").inOrder()
        assertThat(spec.dns).containsExactly("10.2.0.1")
        assertThat(spec.endpointHost).isEqualTo("vpn.example.com")
        assertThat(spec.endpointPort).isEqualTo(51821)
        assertThat(spec.mtu).isEqualTo(1380)
        assertThat(spec.keepaliveSeconds).isEqualTo(15)
        val uapi = spec.uapi("203.0.113.5")
        assertThat(uapi).contains("endpoint=203.0.113.5:51821\n")
        assertThat(uapi).contains("allowed_ip=0.0.0.0/0\n")
        assertThat(uapi).contains("allowed_ip=::/0\n")
        assertThat(uapi).contains("persistent_keepalive_interval=15\n")
        assertThat(uapi).startsWith("private_key=c809f3e5")
    }

    @Test fun fileWithoutDnsOrV6() {
        val spec = WireGuardConf.parse("[Interface]\nPrivateKey=$priv\nAddress=10.0.0.2/32\n[Peer]\nPublicKey=$pub\nEndpoint=[2001:db8::1]:51820\n")
        assertThat(spec.dns).containsExactly("1.1.1.1")
        assertThat(spec.endpointHost).isEqualTo("2001:db8::1")
        assertThat(spec.uapi("2001:db8::1")).contains("endpoint=[2001:db8::1]:51820\n")
        assertThat(spec.uapi("2001:db8::1")).doesNotContain("::/0")
    }

    @Test fun brokenFilesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { WireGuardConf.parse("[Interface]\nAddress=10.0.0.2/32\n[Peer]\nPublicKey=$pub\nEndpoint=a:1") }
        assertThrows(IllegalArgumentException::class.java) { WireGuardConf.parse("[Interface]\nPrivateKey=$priv\nAddress=10.0.0.2/32\n[Peer]\nPublicKey=$pub\nEndpoint=nohost") }
        assertThat(WireGuardConf.looksLikeConf("e9f2abc")).isFalse()
        assertThat(WireGuardConf.looksLikeConf("[interface]\n…")).isTrue()
    }

    @Test fun nordReplies() {
        assertThat(NordApi.parsePrivateKey("""{"username":"u","nordlynx_private_key":"$priv"}""")).isEqualTo(priv)
        assertThat(NordApi.parsePrivateKey("""{"errors":{}}""")).isNull()
        val servers = NordApi.parseServers(
            """[{"hostname":"it495.nordvpn.com","station":"203.0.113.9","load":7,
               "locations":[{"country":{"city":{"name":"Milan"}}}],
               "technologies":[{"identifier":"openvpn_udp","metadata":[]},
                               {"identifier":"wireguard_udp","metadata":[{"name":"public_key","value":"$pub"}]}]},
              {"hostname":"it1.nordvpn.com","station":"203.0.113.10","technologies":[]}]""",
        )
        assertThat(servers).hasSize(1)
        assertThat(servers[0].label).isEqualTo("it495 · Milan")
        assertThat(servers[0].endpointHost).isEqualTo("203.0.113.9")
        assertThat(servers[0].load).isEqualTo(7)
        assertThat(servers[0].peerPublicKey).isEqualTo(pub)
        assertThat(NordApi.parseServers("not json")).isEmpty()
    }

    @Test fun localAddressesStayDirect() {
        for (h in listOf("192.168.1.101", "10.0.0.1", "172.16.4.4", "127.0.0.1", "100.101.102.103", "fd12::1", "fe80::1")) {
            assertThat(LocalRoutes.isLocal(InetAddress.getByName(h))).isTrue()
        }
        for (h in listOf("8.8.8.8", "100.128.0.1", "2001:4860::8888")) {
            assertThat(LocalRoutes.isLocal(InetAddress.getByName(h))).isFalse()
        }
        assertThat(LocalRoutes.isLocalName("nas")).isTrue()
        assertThat(LocalRoutes.isLocalName("box.local")).isTrue()
        assertThat(LocalRoutes.isLocalName("tv.tail1234.ts.net")).isTrue()
        assertThat(LocalRoutes.isLocalName("192.168.1.101")).isTrue()
        assertThat(LocalRoutes.isLocalName("example.com")).isFalse()
        assertThat(LocalRoutes.isLocalName("8.8.8.8")).isFalse()
        assertThat(LocalRoutes.literal("example.com")).isNull()
        assertThat(LocalRoutes.literal("[2001:db8::1]")).isEqualTo(InetAddress.getByName("2001:db8::1"))
    }

    @Test fun socksRequest() {
        val v4 = Socks5.request(InetAddress.getByName("203.0.113.5"), 8080)
        assertThat(v4.map { it.toInt() and 0xFF }).containsExactly(5, 1, 0, 1, 203, 0, 113, 5, 0x1F, 0x90).inOrder()
        assertThat(Socks5.request(InetAddress.getByName("2001:db8::1"), 443)).hasLength(4 + 16 + 2)
    }

    @Test fun homeFileIsASplitTunnel() {
        val spec = WireGuardConf.parse(
            "[Interface]\nPrivateKey = $priv\nAddress = 10.77.0.2/32\n" +
                "[Peer]\nPublicKey = $pub\nEndpoint = 81.56.172.160:6182\nAllowedIPs = 10.77.0.1/32\nPersistentKeepalive = 25\n",
        )
        assertThat(spec.split).isTrue()
        val uapi = spec.uapi("81.56.172.160")
        assertThat(uapi).contains("allowed_ip=10.77.0.1/32\n")
        assertThat(uapi).doesNotContain("0.0.0.0/0")
        // Only the relay goes through, private as it is; everything else stays out.
        assertThat(spec.routes.any { InetAddress.getByName("10.77.0.1") in it }).isTrue()
        assertThat(spec.routes.any { InetAddress.getByName("10.77.0.3") in it }).isFalse()
        assertThat(spec.routes.any { InetAddress.getByName("8.8.8.8") in it }).isFalse()
    }

    @Test fun defaultRouteIsNotSplit() {
        val full = "[Interface]\nPrivateKey=$priv\nAddress=10.0.0.2/32\n[Peer]\nPublicKey=$pub\nEndpoint=a.example:1\n"
        assertThat(WireGuardConf.parse(full).split).isFalse()
        assertThat(WireGuardConf.parse(full + "AllowedIPs = 0.0.0.0/0\n").split).isFalse()
        assertThat(WireGuardConf.parse(full + "AllowedIPs = 0.0.0.0/1, 128.0.0.0/1, ::/0\n").split).isFalse()
        assertThrows(IllegalArgumentException::class.java) { WireGuardConf.parse(full + "AllowedIPs = banana\n") }
    }

    @Test fun ranges() {
        val net = Cidr.parse("192.168.1.0/24")!!
        assertThat(InetAddress.getByName("192.168.1.200") in net).isTrue()
        assertThat(InetAddress.getByName("192.168.2.1") in net).isFalse()
        assertThat(InetAddress.getByName("2001:db8::1") in net).isFalse()
        assertThat(InetAddress.getByName("10.1.2.3") in Cidr.parse("10.0.0.0/8")!!).isTrue()
        assertThat(InetAddress.getByName("172.20.0.1") in Cidr.parse("172.16.0.0/12")!!).isTrue()
        assertThat(InetAddress.getByName("172.32.0.1") in Cidr.parse("172.16.0.0/12")!!).isFalse()
        assertThat(Cidr.parse("10.77.0.1")!!.toString()).isEqualTo("10.77.0.1/32")
        assertThat(Cidr.parse("10.0.0.0/33")).isNull()
    }
}

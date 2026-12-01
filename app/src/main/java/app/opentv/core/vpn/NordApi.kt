/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.core.vpn

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * NordVPN's public API, the two calls the token path needs: the account's WireGuard (NordLynx)
 * private key, and the recommended servers of a country, best first (NordVPN ranks them by load
 * and distance). Called on a direct connection, never through the tunnel.
 */
class NordApi(private val http: OkHttpClient) {

    class BadTokenException : IOException("token rejected")

    /** The NordLynx private key (base64) of the account the access token belongs to. */
    fun privateKey(token: String): String {
        val request = Request.Builder()
            .url("$BASE/v1/users/services/credentials")
            .header("Authorization", Credentials.basic("token", token.trim()))
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code == 401 || response.code == 403 || response.code == 400) throw BadTokenException()
            if (!response.isSuccessful) throw IOException("credentials HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            return parsePrivateKey(body) ?: throw IOException("no NordLynx key in the reply")
        }
    }

    /** Recommended WireGuard servers of [countryId] (106 = Italy), best first. */
    fun servers(countryId: Int = ITALY, limit: Int = 10): List<TunnelSpec> {
        val url = "$BASE/v1/servers/recommendations?filters[country_id]=$countryId" +
            "&filters[servers_technologies][identifier]=wireguard_udp&limit=$limit"
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("servers HTTP ${response.code}")
            return parseServers(response.body?.string().orEmpty())
        }
    }

    companion object {
        private const val BASE = "https://api.nordvpn.com"
        const val ITALY = 106

        // NordLynx: every account gets 10.5.0.2, NordVPN's resolvers answer inside the tunnel.
        private val ADDRESSES = listOf("10.5.0.2/32")
        private val DNS = listOf("103.86.96.100", "103.86.99.100")

        internal fun parsePrivateKey(body: String): String? = runCatching {
            Json.parseToJsonElement(body).jsonObject["nordlynx_private_key"]?.jsonPrimitive?.content
        }.getOrNull()?.takeIf { it.isNotBlank() }

        /** Servers as tunnel specs with a placeholder private key, filled in by the caller. */
        internal fun parseServers(body: String): List<TunnelSpec> {
            val array = runCatching { Json.parseToJsonElement(body) as JsonArray }.getOrNull() ?: return emptyList()
            return array.mapNotNull { element ->
                val server = element as? JsonObject ?: return@mapNotNull null
                val hostname = server["hostname"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val ip = server["station"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val publicKey = server["technologies"]?.jsonArray
                    ?.map { it.jsonObject }
                    ?.firstOrNull { it["identifier"]?.jsonPrimitive?.content == "wireguard_udp" }
                    ?.get("metadata")?.jsonArray
                    ?.map { it.jsonObject }
                    ?.firstOrNull { it["name"]?.jsonPrimitive?.content == "public_key" }
                    ?.get("value")?.jsonPrimitive?.content
                    ?: return@mapNotNull null
                val city = server["locations"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("country")?.jsonObject?.get("city")?.jsonObject?.get("name")?.jsonPrimitive?.content
                val short = hostname.substringBefore('.')
                TunnelSpec(
                    label = listOfNotNull(short, city).joinToString(" · "),
                    addresses = ADDRESSES,
                    dns = DNS,
                    privateKey = "",
                    peerPublicKey = publicKey,
                    endpointHost = ip,
                    endpointPort = 51820,
                    load = server["load"]?.jsonPrimitive?.intOrNull,
                )
            }
        }
    }
}

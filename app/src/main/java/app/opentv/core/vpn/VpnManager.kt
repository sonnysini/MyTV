/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.core.vpn

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import app.opentv.R
import app.opentv.core.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * The in-app VPN: a WireGuard tunnel that lives inside the app (no system VPN, no permission, no
 * other app affected) and carries everything the app fetches from the internet while the switch
 * in settings is on.
 *
 * - Brought up on demand by the first connection after the switch is turned on (and warmed up
 *   right away), torn down when the switch goes off or the token changes.
 * - NordVPN token: the account key is fetched once, then the recommended Italian servers are
 *   asked for; of the best three the quickest to answer through the tunnel is used, the others are
 *   kept as spares.
 * - A server that stops answering is swapped for the next one, with a short notice on screen.
 * - No fallback to the direct connection, ever: with the switch on and no server reachable,
 *   connections fail ("VPN not reachable") until one comes back.
 */
class VpnManager(context: Context, private val settings: AppSettings) {

    sealed interface State {
        data object Off : State
        data object Connecting : State
        data class Connected(val label: String, val load: Int?) : State
        data class Failed(val reason: Reason) : State
    }

    enum class Reason { BAD_TOKEN, BAD_CONFIG, UNREACHABLE }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())
    private val lock = ReentrantLock()

    /** The NordVPN API and endpoint lookups go out directly, never through the tunnel. */
    private val direct = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
    private val nord = NordApi(direct)

    private val _state = MutableStateFlow<State>(State.Off)
    val state: StateFlow<State> = _state.asStateFlow()

    /**
     * The provider's login to ask through a server before settling on it (URL and User-Agent), or
     * null when there is none: a server the provider turns away is no use even if the tunnel works.
     */
    @Volatile var providerProbe: () -> Pair<String, String>? = { null }

    /** For the provider check only: through the tunnel, nothing pooled from one server to the next. */
    private val probeClient by lazy {
        direct.newBuilder()
            .dns(VpnDns(this))
            .socketFactory(VpnSocketFactory(this))
            .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
            .followRedirects(false)
            .callTimeout(PROBE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            .build()
    }

    /** Called when traffic changes route (on/off, new server): pooled connections must be dropped. */
    @Volatile var onRouteChange: () -> Unit = {}

    /** The SOCKS5 password the tunnel's loopback listener expects; new each process. */
    val secret: String = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    @Volatile private var port = 0
    @Volatile private var failedAt = 0L
    /** This connection's servers were turned away by the provider (not just out of reach). */
    @Volatile private var providerRefused = false
    @Volatile private var lastOk = 0L
    @Volatile private var lastUse = 0L
    @Volatile private var generation = 0
    private var current: TunnelSpec? = null
    private val spares = ArrayDeque<TunnelSpec>()

    /** True while the switch is on and something to connect with is set: traffic must go through. */
    val active: Boolean get() = settings.vpnEnabled.value && settings.vpnSecret.value.isNotBlank()

    /** The file in settings, parsed once per text; null for a NordVPN token or a broken file. */
    @Volatile private var parsedConf: Pair<String, TunnelSpec?>? = null

    private fun confSpec(): TunnelSpec? {
        val text = settings.vpnSecret.value
        parsedConf?.let { (t, spec) -> if (t == text) return spec }
        val spec = if (WireGuardConf.looksLikeConf(text)) runCatching { WireGuardConf.parse(text) }.getOrNull() else null
        parsedConf = text to spec
        return spec
    }

    /** On, with a file whose AllowedIPs name only some ranges (e.g. the home relay through a home WireGuard). */
    val split: Boolean get() = active && confSpec()?.split == true

    /**
     * Whether a connection to [address] goes through the tunnel: with a split file only its
     * AllowedIPs (private ones too), otherwise every public address.
     */
    fun throughTunnel(address: InetAddress): Boolean {
        if (!active) return false
        val spec = confSpec()
        if (spec != null && spec.split) return spec.routes.any { address in it }
        return !LocalRoutes.isLocal(address)
    }

    init {
        scope.launch {
            var first = true
            combine(settings.vpnEnabled, settings.vpnSecret) { on, secret -> on to secret }
                .distinctUntilChanged()
                .collect {
                    // The settings as they were at start: only warm up. Traffic may already have
                    // brought the tunnel up by now, and a reset would tear it down for nothing.
                    if (first) {
                        first = false
                        if (active) {
                            runCatching { ensureUp() }
                        }
                    } else {
                        reset()
                    }
                }
        }
        scope.launch { monitor() }
    }

    // ---- Used by the HTTP stack ----------------------------------------------------------------

    /** Resolves [host] through the tunnel (bringing it up if needed). */
    fun lookup(host: String): List<InetAddress> {
        ensureUp()
        val now = System.currentTimeMillis()
        dnsCache[host]?.let { (at, addresses) -> if (now - at < DNS_CACHE_MILLIS) return addresses }
        val found = try {
            wgtunnel.Wgtunnel.lookup(host, LOOKUP_TIMEOUT_MILLIS)
        } catch (e: Exception) {
            suspect()
            throw UnknownHostException("$host (VPN): ${e.message}")
        }
        return found.split(',').filter { it.isNotBlank() }.map { InetAddress.getByName(it) }
            .also { dnsCache[host] = now to it }
    }

    /** Names resolved through the tunnel, briefly: zapping asks for the same stream hosts over and over. */
    private val dnsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<InetAddress>>>()

    /** The loopback port of the tunnel's SOCKS5 listener (bringing the tunnel up if needed). */
    fun proxyPort(): Int = ensureUp()

    // ---- Lifecycle -----------------------------------------------------------------------------

    private fun reset() {
        lock.withLock {
            generation++
            dnsCache.clear()
            stopTunnel()
            spares.clear()
            current = null
            providerRefused = false
            _state.value = if (active) State.Connecting else State.Off
        }
        onRouteChange()
        // Warm up at once so the first channel does not pay for the handshake.
        if (active) scope.launch { runCatching { ensureUp() } }
    }

    private fun ensureUp(): Int {
        if (!active) throw IOException("VPN off")
        val now = System.currentTimeMillis()
        lastUse = now
        val p = port
        if (p > 0 && now - lastOk < FRESH_MILLIS) return p
        lock.withLock {
            if (!active) throw IOException("VPN off")
            if (port > 0) {
                // Unused for a while: make sure the server still answers before handing it out.
                if (check()) return port
                failover()
                if (port > 0) return port
                throw IOException(appContext.getString(R.string.vpn_unreachable))
            }
            // The provider turned the servers away: no new attempts until the app is opened again,
            // the switch is turned back on or "Change server" is pressed (each attempt is a login to
            // the provider, never hammered). Servers merely out of reach (no network yet after
            // standby): tried again after a pause, as no login is made to find that out.
            if (_state.value is State.Failed &&
                (providerRefused || System.currentTimeMillis() - failedAt < RETRY_MILLIS)
            ) {
                throw IOException(appContext.getString(R.string.vpn_unreachable))
            }
            connect()
            if (port > 0) return port
            throw IOException(appContext.getString(R.string.vpn_unreachable))
        }
    }

    /** First connection: the candidate servers, the quickest of the best few, the rest as spares. Under [lock]. */
    private fun connect() {
        _state.value = State.Connecting
        val candidates = try {
            candidates()
        } catch (e: NordApi.BadTokenException) {
            return fail(Reason.BAD_TOKEN)
        } catch (e: IllegalArgumentException) {
            return fail(Reason.BAD_CONFIG)
        } catch (e: Exception) {
            Log.w(TAG, "server list: ${e.message}")
            return fail(Reason.UNREACHABLE)
        }
        if (candidates.isEmpty()) return fail(Reason.UNREACHABLE)

        // The quickest to answer of the first three (NordVPN's own best picks).
        val timed = candidates.take(RANKED).mapNotNull { spec ->
            val t0 = System.nanoTime()
            if (start(spec) && check()) spec to (System.nanoTime() - t0) else null
        }.sortedBy { it.second }
        val ordered = timed.map { it.first } + candidates.filter { c -> timed.none { it.first === c } }
        spares.clear()
        spares.addAll(ordered.take(MAX_SERVERS))
        if (!useNextSpare()) fail(Reason.UNREACHABLE)
    }

    /**
     * Settings › VPN › Change server: leave the current server for another of the recommended ones
     * (fresh list, at most [MAX_SERVERS] tried, the current one left out).
     */
    fun changeServer() {
        if (!active) return
        scope.launch {
            lock.withLock {
                val leaving = current?.endpointHost
                stopTunnel()
                current = null
                providerRefused = false
                _state.value = State.Connecting
                val fresh = try {
                    candidates()
                } catch (e: NordApi.BadTokenException) {
                    return@withLock fail(Reason.BAD_TOKEN)
                } catch (e: IllegalArgumentException) {
                    return@withLock fail(Reason.BAD_CONFIG)
                } catch (e: Exception) {
                    return@withLock fail(Reason.UNREACHABLE)
                }
                spares.clear()
                spares.addAll(fresh.filter { it.endpointHost != leaving }.take(MAX_SERVERS))
                if (!useNextSpare()) fail(Reason.UNREACHABLE)
            }
        }
    }

    /** The current server stopped answering: the next one, with a notice. Under [lock]. */
    private fun failover() {
        val from = current
        Log.w(TAG, "server ${from?.label} not answering, switching")
        toast(R.string.vpn_switching)
        stopTunnel()
        // Only the spares left from this connection: no new list, no endless round of logins.
        if (!useNextSpare()) fail(Reason.UNREACHABLE)
    }

    private fun useNextSpare(): Boolean {
        while (spares.isNotEmpty()) {
            val spec = spares.removeFirst()
            if (start(spec) && check() && providerAnswers(spec)) {
                current = spec
                providerRefused = false
                _state.value = State.Connected(spec.label, spec.load)
                Log.i(TAG, "connected to ${spec.label}")
                onRouteChange()
                return true
            }
        }
        stopTunnel()
        return false
    }

    private fun fail(reason: Reason) {
        stopTunnel()
        failedAt = System.currentTimeMillis()
        current = null
        _state.value = State.Failed(reason)
        onRouteChange()
        toast(
            when (reason) {
                Reason.BAD_TOKEN -> R.string.vpn_bad_token
                Reason.BAD_CONFIG -> R.string.vpn_bad_config
                Reason.UNREACHABLE -> R.string.vpn_unreachable
            },
        )
    }

    /** The servers to try, best first. Network calls: runs on an IO thread. */
    private fun candidates(): List<TunnelSpec> {
        val secretText = settings.vpnSecret.value
        if (WireGuardConf.looksLikeConf(secretText)) return listOf(WireGuardConf.parse(secretText))
        val key = nordKey(secretText)
        return nord.servers().map { it.copy(privateKey = key) }
    }

    private fun nordKey(token: String): String {
        val tag = sha256(token)
        val cached = settings.vpnKeyCache
        if (cached.startsWith("$tag:")) return cached.substringAfter(':')
        val key = nord.privateKey(token)
        settings.vpnKeyCache = "$tag:$key"
        return key
    }

    private fun start(spec: TunnelSpec): Boolean = try {
        val ip = InetAddress.getByName(spec.endpointHost).hostAddress ?: spec.endpointHost
        port = wgtunnel.Wgtunnel.start(
            spec.addresses.joinToString(","), spec.dns.joinToString(","), spec.uapi(ip), spec.mtu.toLong(), secret,
        ).toInt()
        true
    } catch (e: Exception) {
        Log.w(TAG, "start ${spec.label}: ${e.message}")
        port = 0
        false
    }

    /**
     * The provider's login answers through the tunnel just started. Its 520-524 (Cloudflare in front
     * of the panel) or no answer at all: the provider turns this server away, take the next one.
     */
    private fun providerAnswers(spec: TunnelSpec): Boolean {
        val (url, agent) = runCatching { providerProbe() }.getOrNull() ?: return true
        val ok = try {
            probeClient.newCall(Request.Builder().url(url).header("User-Agent", agent).build())
                .execute().use { it.code !in 520..524 }
        } catch (e: IOException) {
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        if (!ok) {
            providerRefused = true
            Log.w(TAG, "provider refuses ${spec.label}, next server")
        }
        return ok
    }

    private fun check(): Boolean {
        if (port <= 0) return false
        // A split tunnel has no resolver on the far side to ask: a recent handshake is the proof.
        if (confSpec()?.split == true) return handshakeFresh()
        return try {
            wgtunnel.Wgtunnel.check(CHECK_TIMEOUT_MILLIS)
            lastOk = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * The server completed a handshake lately (waiting up to [CHECK_TIMEOUT_MILLIS] for the first
     * one: the keepalive set in the file starts it as soon as the tunnel is up).
     */
    private fun handshakeFresh(): Boolean {
        val deadline = System.currentTimeMillis() + CHECK_TIMEOUT_MILLIS
        while (true) {
            val last = runCatching { wgtunnel.Wgtunnel.lastHandshake() }.getOrDefault(0L)
            val now = System.currentTimeMillis()
            if (last > 0 && now / 1000 - last < HANDSHAKE_FRESH_SECONDS) {
                lastOk = now
                return true
            }
            if (now >= deadline) return false
            Thread.sleep(200)
        }
    }

    private fun stopTunnel() {
        port = 0
        lastOk = 0L
        runCatching { wgtunnel.Wgtunnel.stop() }
    }

    /** A lookup through the tunnel failed: check now rather than at the next round. */
    private fun suspect() {
        lastOk = 0L
        scope.launch { runCatching { lock.withLock { if (port > 0 && !check()) failover() } } }
    }

    /**
     * Every [MONITOR_MILLIS] while the app is in use: a tunnel that no longer answers twice in a
     * row moves to the next spare server; one that failed altogether waits for the user.
     */
    private suspend fun monitor() {
        while (true) {
            delay(MONITOR_MILLIS)
            if (!active || System.currentTimeMillis() - lastUse > IDLE_MILLIS) continue
            val gen = generation
            runCatching {
                lock.withLock {
                    if (gen != generation || !active) return@withLock
                    if (port > 0 && !check()) {
                        Thread.sleep(2_000)
                        if (!check()) failover()
                    }
                }
            }
        }
    }

    private fun toast(res: Int) {
        main.post { Toast.makeText(appContext, res, Toast.LENGTH_SHORT).show() }
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)

    private companion object {
        const val TAG = "MyTV-VPN"
        const val LOOKUP_TIMEOUT_MILLIS = 5_000L
        const val CHECK_TIMEOUT_MILLIS = 4_000L
        const val PROBE_TIMEOUT_MILLIS = 6_000L
        const val DNS_CACHE_MILLIS = 60_000L
        /** A server that answered this recently is handed out without asking again. */
        const val FRESH_MILLIS = 90_000L
        /** Servers tried per connection at most: each one costs a login to the provider. */
        const val MAX_SERVERS = 5
        /** Servers out of reach (no network): new connections fail at once for this long. */
        const val RETRY_MILLIS = 15_000L
        const val MONITOR_MILLIS = 30_000L
        /** No traffic for this long: the monitor stops checking (TV off, app in the background). */
        const val IDLE_MILLIS = 5 * 60_000L
        const val RANKED = 3
        /** WireGuard renews keys every 2 minutes while traffic (keepalives included) flows. */
        const val HANDSHAKE_FRESH_SECONDS = 180L
    }
}

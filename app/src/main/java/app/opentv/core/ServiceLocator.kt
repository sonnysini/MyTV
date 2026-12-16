/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.core

import android.content.Context
import app.opentv.data.db.OpenTvDatabase
import app.opentv.data.db.tableChanges
import app.opentv.data.remote.StalkerApi
import app.opentv.data.remote.StremioClient
import app.opentv.data.remote.XtreamApi
import app.opentv.data.repo.CatalogRepository
import app.opentv.data.repo.EpgRepository
import app.opentv.data.repo.RecordingRepository
import app.opentv.data.repo.ReminderRepository
import app.opentv.data.repo.SourceRepository
import app.opentv.recording.RecordingEngine
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * Hand-rolled dependency container.
 *
 * Hilt would be the conventional choice. It is deliberately not used: it adds an annotation
 * processor, a build-time graph, and a class of error message that is genuinely hard to read,
 * in exchange for wiring roughly a dozen objects. For a project whose main hope is drive-by
 * contributions from people fixing their own bugs, "you can read the whole graph in one file"
 * is worth more than the ceremony.
 */
object ServiceLocator {

    @Volatile private var instance: Graph? = null

    /** See [Graph.liveHttpClient]. */
    const val LIVE_CONNECT_TIMEOUT_MILLIS = 1_000L

    fun get(context: Context): Graph =
        instance ?: synchronized(this) {
            instance ?: Graph(context.applicationContext).also { instance = it }
        }

    class Graph(context: Context) {
        private val appContext = context.applicationContext

        val settings: AppSettings by lazy { AppSettings.get(appContext) }

        val database: OpenTvDatabase by lazy { OpenTvDatabase.build(context) }

        /** The in-app VPN; every client below routes through it while it is switched on. */
        val vpn: app.opentv.core.vpn.VpnManager by lazy {
            app.opentv.core.vpn.VpnManager(appContext, settings).also { vpn ->
                vpn.providerProbe = { providerLogin() }
            }
        }

        /** The first enabled provider out on the internet, as a login URL to ask through a VPN server. */
        private fun providerLogin(): Pair<String, String>? {
            val sources = kotlinx.coroutines.runBlocking { sourceRepository.enabled() }
            val source = sources.firstOrNull { s ->
                (s.kind == app.opentv.data.model.SourceKind.XTREAM || s.kind == app.opentv.data.model.SourceKind.M3U) &&
                    !app.opentv.core.vpn.LocalRoutes.isLocalName(java.net.URI(s.url).host ?: "")
            } ?: return null
            val url = if (source.kind == app.opentv.data.model.SourceKind.XTREAM) {
                val enc = { v: String? -> java.net.URLEncoder.encode(v.orEmpty(), "UTF-8") }
                "${source.url}/player_api.php?username=${enc(source.username)}&password=${enc(source.password)}"
            } else {
                source.url
            }
            return url to source.userAgent
        }

        val httpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .dns(app.opentv.core.vpn.VpnDns(vpn))
                .socketFactory(app.opentv.core.vpn.VpnSocketFactory(vpn))
                .connectTimeout(15, TimeUnit.SECONDS)
                // Generous: catalogue endpoints on a busy panel can take a long time to
                // produce 40,000 rows, and timing out mid-list is worse than waiting.
                .readTimeout(60, TimeUnit.SECONDS)
                .callTimeout(5, TimeUnit.MINUTES)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .build()
                // Every client is built from this one and shares its pool: a route change (VPN on or
                // off, another server) drops the pooled connections so none keeps the old route.
                .also { client -> vpn.onRouteChange = { client.connectionPool.evictAll() } }
        }

        /**
         * A separate client for the player's data source. A live stream is an effectively
         * infinite HTTP response body, so the catalogue client's five-minute [callTimeout] would
         * guillotine every live channel at that mark — here there is no overall call timeout, only
         * a read timeout that catches a genuinely dead connection. Cross-protocol redirects are
         * followed explicitly because IPTV stream URLs routinely bounce http→https onto a CDN, and
         * a client that stops at the redirect surfaces as "lost connection to server".
         */
        val streamingHttpClient: OkHttpClient by lazy {
            httpClient.newBuilder()
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
        }

        /**
         * The live player's client: like [streamingHttpClient] but gives up on opening a connection
         * after [LIVE_CONNECT_TIMEOUT_MILLIS]. A provider's panel redirects each request to one of
         * several streaming servers; a dead one never answers the connection at all (a live one does
         * in well under 100 ms), and waiting the default 15 s for it is what made a dead source cost
         * the whole fallback wait. Failing fast lets the player ask again and land elsewhere.
         */
        val liveHttpClient: OkHttpClient by lazy {
            streamingHttpClient.newBuilder()
                .connectTimeout(LIVE_CONNECT_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
                .build()
        }

        val xtreamApi: XtreamApi by lazy { XtreamApi(httpClient) }

        /** Stalker / Ministra portal client (MAC handshake + create_link). */
        val stalkerApi: StalkerApi by lazy { StalkerApi(httpClient) }

        /** Neutral Stremio add-on protocol client. Talks only to user-added manifest URLs. */
        val stremioClient: StremioClient by lazy { StremioClient(httpClient) }

        val sourceRepository: SourceRepository by lazy {
            SourceRepository(database.sources(), xtreamApi, stalkerApi)
        }

        val catalogRepository: CatalogRepository by lazy {
            CatalogRepository(
                sourceDao = database.sources(),
                channelDao = database.channels(),
                categoryDao = database.categories(),
                movieDao = database.movies(),
                seriesDao = database.series(),
                episodeDao = database.episodes(),
                positionDao = database.positions(),
                vodLinkDao = database.vodLinks(),
                api = xtreamApi,
                stalkerApi = stalkerApi,
                http = httpClient,
                settings = settings,
                channelNames = channelNamesRepository,
            )
        }

        /** The home country's channel names (public channel database + free guides), weekly. */
        val channelNamesRepository: app.opentv.data.repo.ChannelNamesRepository by lazy {
            app.opentv.data.repo.ChannelNamesRepository(appContext, httpClient, database.epgAliases(), settings)
        }

        val epgRepository: EpgRepository by lazy {
            EpgRepository(
                programmeDao = database.programmes(),
                feedDao = database.epgFeeds(),
                aliasDao = database.epgAliases(),
                channelDao = database.channels(),
                sourceDao = database.sources(),
                api = xtreamApi,
                http = httpClient,
                searchIndex = guideSearchIndex,
                programmeChanges = database.tableChanges("programmes"),
                database = database,
                matcherMemo = appContext.getSharedPreferences("epg_matcher", Context.MODE_PRIVATE),
                homeCountry = { settings.effectiveHomeCountry() },
            )
        }

        /** Title search over the guide (FTS), rebuilt after each guide download. */
        val guideSearchIndex: app.opentv.data.repo.GuideSearchIndex by lazy {
            app.opentv.data.repo.GuideSearchIndex(appContext, database)
        }

        val footballRepository: app.opentv.data.repo.FootballRepository by lazy {
            app.opentv.data.repo.FootballRepository(
                httpClient, database.programmes(), database.channels(), youTubeStreams,
                java.io.File(appContext.filesDir, "football"),
                dataUrl = { settings.footballDataUrl.value },
            )
        }

        val vodHomeRepository: app.opentv.data.repo.VodHomeRepository by lazy {
            app.opentv.data.repo.VodHomeRepository(
                database.movies(),
                database.series(),
                database.categories(),
                app.opentv.data.remote.TmdbLists(httpClient, settings, java.io.File(appContext.cacheDir, "tmdb")),
            )
        }

        val tvHighlightsRepository: app.opentv.data.repo.TvHighlightsRepository by lazy {
            app.opentv.data.repo.TvHighlightsRepository(
                httpClient,
                database.channels(),
                java.io.File(appContext.filesDir, "tv_highlights.json"),
            )
        }

        val youTubeStreams: app.opentv.data.remote.YouTubeStreams by lazy {
            app.opentv.data.remote.YouTubeStreams(httpClient, appContext.cacheDir)
        }

        val playbackPositions get() = database.positions()

        val profiles get() = database.profiles()

        val recordingRepository: RecordingRepository by lazy {
            RecordingRepository(database.recordings(), database.seriesRules())
        }

        val reminderRepository: ReminderRepository by lazy {
            ReminderRepository(database.reminders())
        }

        val recordingEngine: RecordingEngine by lazy {
            RecordingEngine(
                appContext, recordingRepository, sourceRepository, settings,
                database.channels(), epgRepository,
            )
        }
    }
}

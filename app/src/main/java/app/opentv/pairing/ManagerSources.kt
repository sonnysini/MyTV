/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.pairing

import android.content.Context
import app.opentv.core.AppSettings
import app.opentv.data.model.LiveStreamFormat
import app.opentv.data.model.SourceKind
import app.opentv.data.model.StreamKind
import app.opentv.data.repo.CatalogRepository
import app.opentv.data.repo.EpgRepository
import app.opentv.data.repo.SourceRepository
import app.opentv.data.work.SyncWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable

/**
 * The phone page's Sources › Providers, Guide and Categories, doing what the TV's own screens do:
 * the providers (edit, switch off, remove, stream format), what to download and a refresh; the
 * guide feeds (on/off, add, remove, download now); every category of a type, each switchable.
 */
internal class ManagerSources(
    private val context: Context,
    private val settings: AppSettings,
    private val sources: SourceRepository,
    private val catalog: CatalogRepository,
    private val epg: EpgRepository,
) {

    // ---- Providers -----------------------------------------------------------------------------

    @Serializable
    data class SourceItem(
        val id: Long,
        val name: String,
        val kind: String,
        val host: String,
        val enabled: Boolean,
        /** `HLS` or `MPEG_TS`; Xtream only. */
        val format: String? = null,
    )

    @Serializable
    data class SourcesDto(val sources: List<SourceItem>, val live: Boolean, val movies: Boolean, val series: Boolean)

    /** One provider's details for the edit form. The password never leaves the TV. */
    @Serializable
    data class SourceDetail(
        val id: Long,
        val kind: String,
        val name: String,
        val url: String,
        val username: String? = null,
        val hasPassword: Boolean = false,
        val mac: String? = null,
    )

    @Serializable
    data class SourceAction(val id: Long = 0, val action: String, val value: String? = null, val index: Int = -1)

    fun sourcesDto(): SourcesDto = runBlocking {
        SourcesDto(
            sources = sources.observeAll().first().map { s ->
                SourceItem(
                    id = s.id, name = s.name, kind = s.kind.name, host = hostOf(s.url), enabled = s.enabled,
                    format = if (s.kind == SourceKind.XTREAM) s.liveFormat.name else null,
                )
            },
            live = settings.liveEnabled.value,
            movies = settings.moviesEnabled.value,
            series = settings.seriesEnabled.value,
        )
    }

    fun detail(id: Long): SourceDetail? = runBlocking {
        sources.byId(id)?.let {
            SourceDetail(it.id, it.kind.name.lowercase(), it.name, it.url, it.username, !it.password.isNullOrEmpty(), it.macAddress)
        }
    }

    /** enable / disable / remove / format(value) / content(index 0 live, 1 films, 2 series) / refresh. */
    fun act(req: SourceAction): Boolean = runBlocking {
        when (req.action) {
            "refresh" -> SyncWorker.refreshNow(context)
            "content" -> when (req.index) {
                0 -> settings.setLiveEnabled(!settings.liveEnabled.value)
                1 -> settings.setMoviesEnabled(!settings.moviesEnabled.value)
                2 -> settings.setSeriesEnabled(!settings.seriesEnabled.value)
                else -> return@runBlocking false
            }
            else -> {
                val source = sources.byId(req.id) ?: return@runBlocking false
                when (req.action) {
                    "enable", "disable" -> {
                        val on = req.action == "enable"
                        if (source.enabled != on) {
                            catalog.setSourceEnabled(source.id, on)
                            if (on) SyncWorker.refreshNow(context)
                        }
                    }
                    "remove" -> catalog.deleteSource(source.id)
                    "format" -> {
                        val format = runCatching { LiveStreamFormat.valueOf(req.value.orEmpty()) }.getOrNull()
                            ?: return@runBlocking false
                        if (source.kind == SourceKind.XTREAM && source.liveFormat != format) catalog.setLiveFormat(source.id, format)
                    }
                    else -> return@runBlocking false
                }
            }
        }
        true
    }

    // ---- Guide feeds ---------------------------------------------------------------------------

    @Serializable
    data class FeedItem(
        val id: Long,
        val name: String,
        val host: String? = null,
        /** `builtin`, `provider` or `custom`. */
        val origin: String,
        val enabled: Boolean,
        val lastResult: String = "",
    )

    @Serializable
    data class GuideDto(val feeds: List<FeedItem>, val downloading: Boolean)

    @Serializable
    data class GuideAction(val id: Long = 0, val action: String, val name: String? = null, val url: String? = null)

    fun guideDto(): GuideDto = runBlocking {
        epg.ensureFeeds()
        GuideDto(
            feeds = epg.observeFeeds().first().map { f ->
                FeedItem(
                    id = f.id, name = f.name, host = f.url?.let(::hostOf),
                    origin = when {
                        f.providerSourceId != null -> "provider"
                        f.builtIn -> "builtin"
                        else -> "custom"
                    },
                    enabled = f.enabled, lastResult = f.lastResult,
                )
            },
            downloading = epg.runningRefresh() != null,
        )
    }

    /** on / off / remove (custom feeds only) / add(name, url) / refresh. */
    fun guideAct(req: GuideAction): Boolean = runBlocking {
        when (req.action) {
            "refresh" -> epg.refreshNow()
            "add" -> {
                val url = req.url?.trim().orEmpty()
                if (url.isEmpty()) return@runBlocking false
                epg.addCustomFeed(req.name.orEmpty(), url)
                epg.refreshNow()
            }
            else -> {
                val feed = epg.observeFeeds().first().firstOrNull { it.id == req.id } ?: return@runBlocking false
                when (req.action) {
                    "on", "off" -> {
                        epg.setFeedEnabled(feed.id, req.action == "on")
                        // Switching a guide on should visibly do something.
                        if (req.action == "on") epg.refreshNow()
                    }
                    "remove" -> if (!feed.builtIn && feed.providerSourceId == null) epg.removeFeed(feed) else return@runBlocking false
                    else -> return@runBlocking false
                }
            }
        }
        true
    }

    // ---- Categories ----------------------------------------------------------------------------

    @Serializable
    data class CategoryItem(val key: String, val label: String, val on: Boolean)

    @Serializable
    data class CategoriesDto(
        val kind: String,
        val items: List<CategoryItem>,
        /** Live only: the language rules. */
        val italianOnly: Boolean = false,
        val foreignSportOff: Boolean = false,
    )

    @Serializable
    data class CategoryAction(
        val kind: String,
        val keys: List<String> = emptyList(),
        val on: Boolean = true,
        val italianOnly: Boolean? = null,
        val foreignSportOff: Boolean? = null,
    )

    fun categoriesDto(kindName: String): CategoriesDto? = runBlocking {
        val kind = kindOf(kindName) ?: return@runBlocking null
        val rules = settings.categoryRules.value
        // One entry per switch: folded live categories share a key and appear once.
        val items = LinkedHashMap<String, CategoryItem>()
        for (category in catalog.observeAllCategories(kind).first()) {
            val key = CatalogRepository.categoryKey(category)
            items.getOrPut(key) { CategoryItem(key, CatalogRepository.categoryLabel(category), !rules.isOff(category)) }
        }
        CategoriesDto(kind.name, items.values.toList(), settings.italianOnly.value, settings.foreignSportOff.value)
    }

    /**
     * Switch categories on or off, like Settings › Categories: off drops what is stored at once, on
     * comes back with a catalogue refresh. Or change the live language rules.
     */
    fun categoriesAct(req: CategoryAction): Boolean = runBlocking {
        val kind = kindOf(req.kind) ?: return@runBlocking false
        if (req.italianOnly != null || req.foreignSportOff != null) {
            val cameBack = catalog.setLanguageRules(
                req.italianOnly ?: settings.italianOnly.value,
                req.foreignSportOff ?: settings.foreignSportOff.value,
            )
            if (cameBack) SyncWorker.refreshNow(context)
            return@runBlocking true
        }
        val keys = req.keys.filter { it.startsWith("${kind.name}:") }.toSet()
        if (keys.isEmpty()) return@runBlocking false
        catalog.setCategoriesEnabled(kind, keys, req.on)
        if (req.on) SyncWorker.refreshNow(context) else catalog.purgeCategories(kind, keys)
        true
    }

    private fun kindOf(name: String) = runCatching { StreamKind.valueOf(name.uppercase()) }.getOrNull()

    companion object {
        /** Host only — the full URL carries the login and has no place on a list. */
        fun hostOf(url: String): String = runCatching { java.net.URI(url).host ?: url }.getOrDefault(url)
    }
}

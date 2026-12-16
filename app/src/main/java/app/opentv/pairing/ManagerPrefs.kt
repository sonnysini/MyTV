/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.pairing

import android.content.Context
import app.opentv.R
import app.opentv.core.AppSettings
import app.opentv.core.AppText
import app.opentv.core.FavoriteTeam
import app.opentv.core.ManualSourceMode
import app.opentv.core.PreferredQuality
import app.opentv.core.ServiceLocator
import app.opentv.core.SleepTimer
import app.opentv.data.model.StreamKind
import app.opentv.data.parser.CategoryFamily
import app.opentv.ui.settings.OpenTvLanguages
import java.text.DecimalFormat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable

/**
 * Settings › Appearance and Settings › Playback for the phone page, row by row as the TV shows them.
 *
 * The TV describes each row (its title and note in the TV's own language, its pills, switch or
 * − / + value) and the page only draws what it is told, so the phone always matches the TV's
 * settings without a second copy of every label in the page. A change comes back as
 * `{section, id, action, index}`; the matching handler runs and the section is described again,
 * so rows that depend on others (the fallback's seconds only while the fallback is on) follow.
 */
internal class ManagerPrefs(private val context: Context, private val settings: AppSettings) {

    @Serializable
    data class Row(
        val id: String,
        /** `group` (a heading), `pills`, `multi` (several pills on), `switch`, `step`, `action`, `select`, `text`. */
        val type: String,
        val title: String,
        val note: String? = null,
        val options: List<String> = emptyList(),
        /** Pills that are on. */
        val on: List<Int> = emptyList(),
        val checked: Boolean = false,
        /** A step's value ("100%", "4 s"), a select's current choice, a text field's content. */
        val value: String? = null,
        val canDown: Boolean = false,
        val canUp: Boolean = false,
    )

    @Serializable
    data class Section(val rows: List<Row>, val message: String? = null)

    @Serializable
    data class Req(val section: String, val id: String, val action: String, val index: Int = -1, val text: String? = null)

    /** A row plus what to do when the page acts on it: pick(index), toggle, down, up, set(text). */
    private class Built {
        val rows = mutableListOf<Row>()
        val handlers = HashMap<String, (Req) -> String?>()
        fun group(title: String) { rows += Row("g${rows.size}", "group", title) }
        fun add(row: Row, handler: (Req) -> String? = { null }) { rows += row; handlers[row.id] = handler }
    }

    fun section(name: String): Section = Section(build(name)?.rows.orEmpty())

    /** Apply one change and describe the section again; null if the section or row does not exist. */
    fun apply(req: Req): Section? {
        val built = build(req.section) ?: return null
        val handler = built.handlers[req.id] ?: return null
        val message = handler(req)
        return Section(build(req.section)?.rows.orEmpty(), message)
    }

    /** Options for a `select` row: the language list, the Serie A teams. */
    fun options(id: String): List<String> = when (id) {
        "language" -> listOf(t(R.string.settings_language_system)) + OpenTvLanguages.map { it.second }
        "team" -> listOf(t(R.string.settings_favorite_team_none)) + teams().map { it.name }
        else -> emptyList()
    }

    private fun build(name: String): Built? = when (name) {
        "appearance" -> appearance()
        "playback" -> playback()
        else -> null
    }

    private fun t(id: Int, vararg args: Any) = AppText.get(id, *args)

    private fun <T> pills(b: Built, id: String, title: String, note: String?, values: List<T>, labels: List<String>, current: T, set: (T) -> Unit) {
        b.add(Row(id, "pills", title, note, labels, listOf(values.indexOf(current)))) { r ->
            values.getOrNull(r.index)?.let(set); null
        }
    }

    private fun switch(b: Built, id: String, title: String, note: String?, checked: Boolean, set: (Boolean) -> Unit) {
        b.add(Row(id, "switch", title, note, checked = checked)) { set(!checked); null }
    }

    private fun step(b: Built, id: String, title: String, note: String?, value: String, canDown: Boolean, canUp: Boolean, down: () -> Unit, up: () -> Unit) {
        b.add(Row(id, "step", title, note, value = value, canDown = canDown, canUp = canUp)) { r ->
            when (r.action) {
                "down" -> if (canDown) down()
                "up" -> if (canUp) up()
            }
            null
        }
    }

    // ---- Appearance ----------------------------------------------------------------------------

    private fun appearance() = Built().also { b ->
        b.group(t(R.string.settings_style_title))
        pills(
            b, "style", t(R.string.settings_style_title), null,
            listOf(AppSettings.AppStyle.OWNTV, AppSettings.AppStyle.CLASSIC),
            listOf(t(R.string.set_style_owntv), t(R.string.set_style_classic)),
            settings.appStyle.value, settings::setAppStyle,
        )
        pills(
            b, "theme", t(R.string.set_theme_title), t(R.string.settings_theme_note),
            listOf(AppSettings.ThemeMode.SYSTEM, AppSettings.ThemeMode.DARK, AppSettings.ThemeMode.LIGHT),
            listOf(t(R.string.settings_theme_system), t(R.string.settings_theme_dark), t(R.string.settings_theme_light)),
            settings.themeMode.value, settings::setThemeMode,
        )
        val scale = settings.uiScalePercent.value
        step(
            b, "scale", t(R.string.set_ui_scale_title), t(R.string.settings_ui_scale_note), "$scale%",
            scale > AppSettings.MIN_UI_SCALE, scale < AppSettings.MAX_UI_SCALE,
            { settings.setUiScalePercent(scale - AppSettings.UI_SCALE_STEP) },
            { settings.setUiScalePercent(scale + AppSettings.UI_SCALE_STEP) },
        )

        b.group(t(R.string.set_group_menu_guide))
        pills(
            b, "menu", t(R.string.settings_menu_style_title), t(R.string.settings_menu_style_note),
            listOf(AppSettings.MenuStyle.BAR, AppSettings.MenuStyle.HIDDEN, AppSettings.MenuStyle.COMPACT),
            listOf(t(R.string.settings_menu_style_bar), t(R.string.settings_menu_style_hidden), t(R.string.settings_menu_style_compact)),
            settings.menuStyle.value, settings::setMenuStyle,
        )
        pills(
            b, "layout", t(R.string.settings_channel_layout_title), null,
            listOf(AppSettings.ChannelLayout.GRID, AppSettings.ChannelLayout.LIST, AppSettings.ChannelLayout.FULLSCREEN),
            listOf(t(R.string.set_layout_grid), t(R.string.set_layout_list), t(R.string.set_layout_fullscreen)),
            settings.channelLayout.value, settings::setChannelLayout,
        )
        switch(b, "preview", t(R.string.settings_live_preview_title), t(R.string.settings_live_preview_subtitle), settings.guidePreviewVideo.value, settings::setGuidePreviewVideo)
        switch(b, "previewSound", t(R.string.settings_preview_sound_title), t(R.string.settings_preview_sound_subtitle), settings.guidePreviewSound.value, settings::setGuidePreviewSound)

        val tag = settings.languageTag.value
        b.add(
            Row(
                "language", "select", t(R.string.settings_section_language), t(R.string.settings_language_note),
                value = OpenTvLanguages.firstOrNull { it.first == tag }?.second ?: t(R.string.settings_language_system),
            ),
        ) { r ->
            // 0 = the system's language, then the list. The TV picks it up the next time MyTV starts.
            val next = if (r.index <= 0) "" else OpenTvLanguages.getOrNull(r.index - 1)?.first ?: return@add null
            if (next != tag) settings.setLanguageTag(next)
            "language"
        }
    }

    // ---- Playback ------------------------------------------------------------------------------

    private fun playback() = Built().also { b ->
        b.group(t(R.string.settings_section_player))
        switch(b, "resume", t(R.string.settings_resume_title), t(R.string.settings_resume_subtitle), settings.resumeLastChannel.value, settings::setResumeLastChannel)
        switch(b, "frameRate", t(R.string.settings_match_frame_rate_title), t(R.string.settings_match_frame_rate_subtitle), settings.matchFrameRate.value, settings::setMatchFrameRate)
        switch(b, "subtitles", t(R.string.settings_subtitles_title), t(R.string.settings_subtitles_subtitle), settings.subtitlesEnabled.value, settings::setSubtitlesEnabled)
        val controls = settings.controlsTimeoutSeconds.value
        step(
            b, "controls", t(R.string.set_controls_timeout_title), null, "$controls s",
            controls > AppSettings.MIN_CONTROLS_TIMEOUT_SECONDS, controls < AppSettings.MAX_CONTROLS_TIMEOUT_SECONDS,
            { settings.setControlsTimeoutSeconds(controls - 1) }, { settings.setControlsTimeoutSeconds(controls + 1) },
        )
        // The sleep timer: Off, or one of the presets, counting down from when it's picked.
        val remaining = SleepTimer.deadline.value?.let {
            val left = it - System.currentTimeMillis()
            if (left <= 0L) 0 else ((left + 59_999L) / 60_000L).toInt()
        }
        b.add(
            Row(
                "sleep", "multi", t(R.string.settings_sleep_timer),
                if (remaining == null) t(R.string.settings_sleep_off_desc) else t(R.string.settings_sleep_on_desc, remaining),
                listOf(t(R.string.settings_sleep_off)) + SleepTimer.presets.map { t(R.string.set_sleep_short, it) },
                on = if (remaining == null) listOf(0) else emptyList(),
            ),
        ) { r ->
            if (r.index == 0) SleepTimer.clear() else SleepTimer.presets.getOrNull(r.index - 1)?.let(SleepTimer::armMinutes)
            null
        }

        b.group(t(R.string.set_group_quality))
        val qualities = PreferredQuality.values().toList()
        pills(
            b, "quality", t(R.string.settings_quality_title), t(R.string.settings_quality_note),
            qualities, qualities.map { if (it == PreferredQuality.BEST) t(R.string.settings_quality_best) else it.name },
            settings.preferredQuality.value, settings::setPreferredQuality,
        )
        preferredSources(b)
        val seconds = { millis: Int -> t(R.string.set_seconds, DecimalFormat("0.#").format(millis / 1_000.0)) }
        val qualityFallback = settings.qualityFallback.value
        switch(b, "qualityFallback", t(R.string.settings_quality_fallback_title), t(R.string.settings_quality_fallback_subtitle), qualityFallback, settings::setQualityFallback)
        if (qualityFallback) {
            val ms = settings.qualityFallbackMillis.value
            step(
                b, "qualityFallbackMs", t(R.string.set_quality_timeout_title), null, seconds(ms),
                ms > AppSettings.MIN_FALLBACK_MILLIS, ms < AppSettings.MAX_FALLBACK_MILLIS,
                { settings.setQualityFallbackMillis((ms - AppSettings.FALLBACK_STEP_MILLIS).coerceAtLeast(AppSettings.MIN_FALLBACK_MILLIS)) },
                { settings.setQualityFallbackMillis((ms + AppSettings.FALLBACK_STEP_MILLIS).coerceAtMost(AppSettings.MAX_FALLBACK_MILLIS)) },
            )
        }
        val stall = settings.stallFallback.value
        switch(b, "stall", t(R.string.settings_stall_fallback_title), t(R.string.settings_stall_fallback_subtitle), stall, settings::setStallFallback)
        if (stall) {
            val ms = settings.stallFallbackMillis.value
            step(
                b, "stallMs", t(R.string.set_stall_timeout_title), null, seconds(ms),
                ms > AppSettings.MIN_FALLBACK_MILLIS, ms < AppSettings.MAX_FALLBACK_MILLIS,
                { settings.setStallFallbackMillis((ms - AppSettings.FALLBACK_STEP_MILLIS).coerceAtLeast(AppSettings.MIN_FALLBACK_MILLIS)) },
                { settings.setStallFallbackMillis((ms + AppSettings.FALLBACK_STEP_MILLIS).coerceAtMost(AppSettings.MAX_FALLBACK_MILLIS)) },
            )
        }
        val hiccups = settings.hiccupLimit.value
        switch(b, "hiccup", t(R.string.settings_hiccup_title), t(R.string.settings_hiccup_subtitle), hiccups > 0) { on ->
            settings.setHiccupLimit(if (on) AppSettings.DEFAULT_HICCUP_LIMIT else 0)
        }
        if (hiccups > 0) {
            step(
                b, "hiccupLimit", t(R.string.set_hiccup_limit_title), null, "$hiccups",
                hiccups > MIN_HICCUP_LIMIT, hiccups < AppSettings.MAX_HICCUP_LIMIT,
                { settings.setHiccupLimit((hiccups - 1).coerceAtLeast(MIN_HICCUP_LIMIT)) },
                { settings.setHiccupLimit((hiccups + 1).coerceAtMost(AppSettings.MAX_HICCUP_LIMIT)) },
            )
        }
        val offset = settings.liveOffsetSeconds.value
        step(
            b, "liveOffset", t(R.string.set_live_offset_title), t(R.string.settings_live_offset_note),
            if (offset == 0) t(R.string.set_auto) else "$offset s",
            offset > 0, offset < AppSettings.MAX_LIVE_OFFSET_SECONDS,
            { settings.setLiveOffsetSeconds((offset - AppSettings.LIVE_OFFSET_STEP_SECONDS).coerceAtLeast(0)) },
            { settings.setLiveOffsetSeconds((offset + AppSettings.LIVE_OFFSET_STEP_SECONDS).coerceAtMost(AppSettings.MAX_LIVE_OFFSET_SECONDS)) },
        )
        pills(
            b, "manualSource", t(R.string.settings_manual_source_title), t(R.string.settings_manual_source_note),
            listOf(ManualSourceMode.STAY, ManualSourceMode.STUTTER_ONLY, ManualSourceMode.AUTO),
            listOf(t(R.string.settings_manual_source_stay), t(R.string.settings_manual_source_stutter), t(R.string.settings_manual_source_auto)),
            settings.manualSourceMode.value, settings::setManualSourceMode,
        )
        switch(b, "rememberPicks", t(R.string.settings_remember_picks_title), t(R.string.settings_remember_picks_subtitle), settings.rememberPicks.value, settings::setRememberPicks)
        val picked = settings.pickedVariants.value.size
        if (picked > 0) {
            b.add(Row("forgetPicks", "action", t(R.string.settings_remember_picks_reset, picked))) { settings.clearPickedVariants(); null }
        }
        val team = settings.favoriteTeam.value
        b.add(
            Row(
                "team", "select", t(R.string.settings_favorite_team_title), t(R.string.settings_favorite_team_subtitle),
                value = team?.name ?: t(R.string.settings_favorite_team_none),
            ),
        ) { r ->
            if (r.index <= 0) settings.setFavoriteTeam(null)
            else teams().getOrNull(r.index - 1)?.let { settings.setFavoriteTeam(FavoriteTeam(it.id, it.name)) }
            null
        }
        b.add(Row("footballData", "text", t(R.string.football_data_title), t(R.string.football_data_desc), value = settings.footballDataUrl.value)) { r ->
            settings.setFootballDataUrl(r.text.orEmpty()); null
        }
        b.add(Row("scanServer", "text", t(R.string.scan_server_title), t(R.string.scan_server_desc), value = settings.scanServerUrl.value)) { r ->
            settings.setScanServerUrl(r.text.orEmpty()); null
        }
    }

    /** The preferred restream sources: tapping one adds it to the end of the order, or takes it off. */
    private fun preferredSources(b: Built) {
        val preferred = settings.preferredSources.value
        val known = runBlocking {
            ServiceLocator.get(context).catalogRepository.observeAllCategories(StreamKind.LIVE).first()
                .mapNotNull { CategoryFamily.of(it.name).source }
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
        }
        val gone = preferred.filter { p -> known.none { it.equals(p, ignoreCase = true) } }
        val sources = known + gone
        if (sources.isEmpty()) return
        val place = { s: String -> preferred.indexOfFirst { it.equals(s, ignoreCase = true) } }
        b.add(
            Row(
                "sources", "multi", t(R.string.settings_sources_title), t(R.string.settings_sources_note),
                sources.map { s -> place(s).let { if (it >= 0) "${it + 1}. $s" else s } },
                on = sources.indices.filter { place(sources[it]) >= 0 },
            ),
        ) { r ->
            val s = sources.getOrNull(r.index) ?: return@add null
            settings.setPreferredSources(if (place(s) >= 0) preferred.filterNot { it.equals(s, ignoreCase = true) } else preferred + s)
            null
        }
    }

    private fun teams() = runCatching {
        runBlocking { ServiceLocator.get(context).footballRepository.serieATeams() }
    }.getOrElse { emptyList() }

    private companion object {
        /** Fewer stutters than this in a minute is just a live stream being a live stream. */
        const val MIN_HICCUP_LIMIT = 2
    }
}

/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.pairing

import android.content.Context
import app.opentv.BuildConfig
import app.opentv.R
import app.opentv.core.AppText
import app.opentv.core.ServiceLocator
import app.opentv.data.model.StremioAddon
import app.opentv.sync.NasSync
import app.opentv.ui.ChannelsViewModel
import app.opentv.update.UpdateChecker
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable

/**
 * The phone page's last TV settings: Sources › Add-ons and TMDB, Parental, System › Sync and About.
 *
 * Secrets go one way only. An add-on's manifest URL can carry a debrid key, so the page gets its
 * host and name, never the URL; the TMDB key is "set" or "not set". The parental section answers
 * only to the TV's PIN, checked on every request, with a short lock after a few wrong tries so four
 * digits can't simply be counted through from the sofa.
 */
internal class ManagerMore(
    private val context: Context,
    /** The live groups as the TV lists them, for the parental list. */
    private val groups: () -> List<ChannelsViewModel.CategoryGroup>,
) {
    private val graph get() = ServiceLocator.get(context)
    private val settings get() = graph.settings

    // ---- Add-ons -------------------------------------------------------------------------------

    @Serializable
    data class AddonItem(val name: String, val host: String)

    @Serializable
    data class AddonsDto(val addons: List<AddonItem>, val error: String? = null)

    @Serializable
    data class AddonAction(val action: String, val url: String? = null, val index: Int = -1)

    fun addonsDto(error: String? = null) = AddonsDto(
        settings.stremioAddons.value.map { AddonItem(it.name, ManagerSources.hostOf(it.manifestUrl)) },
        error,
    )

    /** add(url): checked against the live add-on first, like the TV. remove(index). */
    fun addonsAct(req: AddonAction): AddonsDto? = when (req.action) {
        "add" -> {
            val url = req.url?.trim().orEmpty()
            if (url.isEmpty()) {
                null
            } else {
                val name = runCatching { graph.stremioClient.fetchManifest(url) }.getOrNull()
                if (name == null) {
                    addonsDto(AppText.get(R.string.addons_invalid))
                } else {
                    settings.addStremioAddon(StremioAddon(manifestUrl = url, name = name))
                    addonsDto()
                }
            }
        }
        "remove" -> settings.stremioAddons.value.getOrNull(req.index)?.let {
            settings.removeStremioAddon(it.manifestUrl)
            addonsDto()
        }
        else -> null
    }

    // ---- TMDB ----------------------------------------------------------------------------------

    @Serializable
    data class TmdbDto(val set: Boolean)

    @Serializable
    data class TmdbReq(val key: String = "")

    fun tmdbDto() = TmdbDto(settings.tmdbApiKey.value.isNotBlank())

    /** An empty key switches TMDB off. */
    fun tmdbSet(req: TmdbReq): TmdbDto {
        settings.setTmdbApiKey(req.key.trim())
        return tmdbDto()
    }

    // ---- Parental ------------------------------------------------------------------------------

    @Serializable
    data class ParentalGroup(val key: String, val label: String, val hidden: Boolean)

    @Serializable
    data class ParentalDto(
        val pinSet: Boolean,
        /** False: the PIN is missing or wrong, and nothing else is filled in. */
        val open: Boolean,
        /** Seconds before another PIN may be tried; 0 when not locked. */
        val waitSeconds: Int = 0,
        val showHidden: Boolean = false,
        val groups: List<ParentalGroup> = emptyList(),
    )

    @Serializable
    data class ParentalReq(
        val pin: String = "",
        /** `open`, `setPin`(newPin), `clearPin`, `showHidden`(on), `hide`(key, on). */
        val action: String = "open",
        val newPin: String? = null,
        val key: String? = null,
        val on: Boolean = false,
    )

    private var wrongTries = 0
    private var lockedUntil = 0L

    /** Null when the request is malformed; otherwise the section, closed if the PIN did not match. */
    @Synchronized
    fun parental(req: ParentalReq): ParentalDto? {
        val now = System.currentTimeMillis()
        if (settings.pinIsSet.value) {
            if (now < lockedUntil) return closed(now)
            if (!settings.verifyPin(req.pin)) {
                // Opening the page with no PIN yet isn't a guess.
                if (req.pin.isNotEmpty() && ++wrongTries >= MAX_TRIES) {
                    wrongTries = 0
                    lockedUntil = now + LOCK_MILLIS
                }
                return closed(now)
            }
            wrongTries = 0
        }
        when (req.action) {
            "open" -> Unit
            "setPin" -> {
                val pin = req.newPin.orEmpty()
                if (pin.length != 4 || !pin.all(Char::isDigit)) return null
                settings.setPin(pin)
            }
            "clearPin" -> settings.clearPin()
            "showHidden" -> settings.setHiddenUnlocked(req.on)
            "hide" -> {
                val key = req.key ?: return null
                val hidden = settings.hiddenCategories.value
                settings.setHiddenCategories(if (req.on) hidden + key else hidden - key)
            }
            else -> return null
        }
        val hidden = settings.hiddenCategories.value
        return ParentalDto(
            pinSet = settings.pinIsSet.value,
            open = true,
            showHidden = settings.hiddenUnlocked.value,
            groups = groups().map { ParentalGroup(it.key, it.label, it.key in hidden) },
        )
    }

    private fun closed(now: Long) = ParentalDto(
        pinSet = true,
        open = false,
        waitSeconds = if (now < lockedUntil) ((lockedUntil - now + 999) / 1000).toInt() else 0,
    )

    // ---- Sync ----------------------------------------------------------------------------------

    @Serializable
    data class SyncDto(val nas: Boolean, val auto: Boolean, val message: String? = null, val ok: Boolean = true)

    @Serializable
    data class SyncReq(val action: String, val on: Boolean = false)

    fun syncDto(message: String? = null, ok: Boolean = true) =
        SyncDto(settings.smbHost.value.isNotBlank(), settings.nasAutoSync.value, message, ok)

    /** nas: sync with the NAS now (waits for it); auto(on). */
    fun syncAct(req: SyncReq): SyncDto? = when (req.action) {
        "auto" -> { settings.setNasAutoSync(req.on); syncDto() }
        "nas" -> when (val r = runBlocking { NasSync(graph).sync() }) {
            is NasSync.Result.Success -> syncDto(
                if (r.peers == 0) AppText.get(R.string.sync_nas_uploaded) else AppText.get(R.string.sync_nas_done, r.merged, r.peers),
            )
            is NasSync.Result.NotConfigured -> syncDto(AppText.get(R.string.sync_nas_needs_setup), ok = false)
            is NasSync.Result.Failed -> syncDto(AppText.get(R.string.sync_nas_failed), ok = false)
        }
        else -> null
    }

    // ---- About ---------------------------------------------------------------------------------

    @Serializable
    data class UpdateDto(val version: String, val checked: Boolean = false, val newer: String? = null)

    /**
     * Look for a newer release. Read only: installing stays on the TV, where its own About screen
     * (or the automatic check) offers it.
     */
    fun checkUpdate(): UpdateDto {
        val update = runCatching {
            runBlocking { UpdateChecker(graph.httpClient, BuildConfig.VERSION_NAME).check() }
        }.getOrNull()
        return UpdateDto(BuildConfig.VERSION_NAME, checked = true, newer = update?.versionName)
    }

    private companion object {
        const val MAX_TRIES = 5
        const val LOCK_MILLIS = 60_000L
    }
}

package app.opentv.core

import app.opentv.data.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * The home relay's "shared channel": a fixed channel the relay adds to its live list, which
 * plays whatever the living-room TV is watching (and nothing when it isn't). Only a source
 * behind that relay has it in its list, so only there does the favourites list show its row.
 *
 * The relay tells what is on at `<server>/shared.json`: `{"on": true, "stream_id": "265960"}`.
 */
object SharedChannel {
    /** The stream id the relay gives the shared channel. */
    const val STREAM_ID = "999999999"

    private const val POLL_MILLIS = 10_000L

    fun isShared(channel: Channel) = channel.streamId == STREAM_ID

    /**
     * The stream id on the shared channel now, null when nothing is (or the relay can't be
     * reached), checked every few seconds for as long as it is collected.
     */
    fun watch(http: OkHttpClient, serverUrl: String): Flow<String?> = flow {
        val url = serverUrl.trimEnd('/') + "/shared.json"
        while (true) {
            emit(fetch(http, url))
            delay(POLL_MILLIS)
        }
    }.distinctUntilChanged()

    /**
     * The stream id on the shared channel, asked until it is on or [waitMillis] runs out: a
     * channel taken by the living room shows up there a moment after the old one closes.
     */
    suspend fun onNow(http: OkHttpClient, serverUrl: String, waitMillis: Long = 0): String? {
        val url = serverUrl.trimEnd('/') + "/shared.json"
        val until = System.currentTimeMillis() + waitMillis
        while (true) {
            fetch(http, url)?.let { return it }
            if (System.currentTimeMillis() + RECHECK_MILLIS > until) return null
            delay(RECHECK_MILLIS)
        }
    }

    private const val RECHECK_MILLIS = 500L

    private suspend fun fetch(http: OkHttpClient, url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val obj = Json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                if (obj["on"]?.jsonPrimitive?.contentOrNull != "true") null
                else obj["stream_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
            }
        }.getOrNull()
    }
}

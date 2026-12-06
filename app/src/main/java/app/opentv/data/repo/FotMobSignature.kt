package app.opentv.data.repo

import android.util.Log
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.ByteString.Companion.encodeUtf8

/**
 * The `x-mas` header FotMob's web API wants since 01/12/2026 (401 without it): base64 of
 * `{"body":{"url","code","foo","buildTime"},"signature":MD5(body JSON + secret) in capitals}`, the
 * same the site computes.
 *
 * The build ("foo", buildTime) and the secret live in the site's `_app-*.js` bundle and change with
 * each of its releases, so they are read from there and kept a few hours; the last known ones are
 * the spare when the site can't be read. After a 401 the caller [invalidate]s and tries once more.
 */
class FotMobSignature(private val fetch: (String) -> String?) {

    data class Keys(val foo: String, val buildTime: String, val secret: String)

    private var keys: Keys? = null
    private var readAt = 0L

    @Synchronized
    fun keys(now: Long = System.currentTimeMillis()): Keys {
        keys?.takeIf { now - readAt < TTL_MILLIS }?.let { return it }
        val fresh = runCatching { fromSite() }.getOrElse { Log.w(TAG, "keys", it); null }
        return (fresh ?: keys ?: SPARE).also { keys = it; readAt = now }
    }

    @Synchronized
    fun invalidate() {
        readAt = 0L
    }

    /** The header's value for [url] (absolute, or just path + query). */
    fun header(url: String, nowMillis: Long = System.currentTimeMillis()): String =
        sign(url, nowMillis, keys(nowMillis))

    private fun fromSite(): Keys? {
        val home = fetch(HOME) ?: return null
        val app = APP.find(home)?.value ?: return null
        return extract(fetch(HOME.trimEnd('/') + app) ?: return null)
    }

    companion object {
        private const val TAG = "FotMobSignature"
        private const val HOME = "https://www.fotmob.com/"
        private const val TTL_MILLIS = 6 * 3600_000L

        /** Read from the site on 01/12/2026: good until FotMob's next release. */
        val SPARE = Keys(
            foo = "production:209cc7cf6914ff1861d761c688b4e41373288c51",
            buildTime = "1796135052330",
            secret = "78857cb2c2a2f49ae6a2fdb7e4046c4099caa8e06da4950a30da923a85ac247e",
        )

        private val APP = Regex("""/_next/static/chunks/pages/_app-[0-9a-f]+\.js""")
        private val BUILD = Regex("""foo:"([^"]+)",buildTime:"(\d+)"""")
        private val SECRET = Regex("""JSON\.stringify\(\w+\)\}([0-9a-f]{16,})`""")
        private val ORIGIN = Regex("""^https?://[^/]+""")

        /** The keys in the `_app` bundle, or null when its shape changed. */
        fun extract(js: String): Keys? {
            val build = BUILD.find(js) ?: return null
            val secret = SECRET.find(js) ?: return null
            return Keys(build.groupValues[1], build.groupValues[2], secret.groupValues[1])
        }

        fun sign(url: String, nowMillis: Long, k: Keys): String {
            val body = buildJsonObject {
                put("url", ORIGIN.replace(url, ""))
                put("code", nowMillis)
                put("foo", k.foo)
                put("buildTime", k.buildTime)
            }
            val signature = (body.toString() + k.secret).encodeUtf8().md5().hex().uppercase()
            val packet = buildJsonObject {
                put("body", body)
                put("signature", signature)
            }
            return packet.toString().encodeUtf8().base64()
        }
    }
}

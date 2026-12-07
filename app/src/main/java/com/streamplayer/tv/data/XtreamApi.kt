package com.streamplayer.tv.data

import android.net.Uri
import com.streamplayer.tv.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Client per le Xtream Codes API (player_api.php). */
class XtreamApi(
    private val client: OkHttpClient,
    private val username: String,
    private val password: String
) {

    // ---------------------------------------------------------------- Autenticazione

    suspend fun authenticate(): Boolean {
        val raw = getRaw(emptyMap())
        return parse {
            val root = JSONObject(raw)
            val userInfo = root.optJSONObject("user_info") ?: return@parse false
            val auth = userInfo.opt("auth")
            auth?.toString() == "1" || auth == true
        }
    }

    // ---------------------------------------------------------------- Categorie

    suspend fun categories(section: Section): List<Category> {
        val action = when (section) {
            Section.LIVE -> "get_live_categories"
            Section.MOVIES -> "get_vod_categories"
            Section.SERIES -> "get_series_categories"
        }
        val raw = getRaw(mapOf("action" to action))
        return parse {
            parseArray(raw).objects().mapNotNull { o ->
                val id = o.str("category_id")
                if (id.isBlank()) null
                else Category(id = id, name = o.str("category_name").ifBlank { "Categoria $id" })
            }
        }
    }

    // ---------------------------------------------------------------- Contenuti

    suspend fun items(section: Section, categoryId: String): List<ContentItem> {
        val action = when (section) {
            Section.LIVE -> "get_live_streams"
            Section.MOVIES -> "get_vod_streams"
            Section.SERIES -> "get_series"
        }
        val raw = getRaw(mapOf("action" to action, "category_id" to categoryId))
        return parse {
            parseArray(raw).objects().mapNotNull { o ->
                when (section) {
                    Section.LIVE -> {
                        val id = o.str("stream_id")
                        if (id.isBlank()) null else ContentItem(
                            id = id,
                            name = o.str("name").ifBlank { "Canale $id" },
                            image = o.str("stream_icon").ifBlank { null },
                            extension = "ts",
                            section = section
                        )
                    }
                    Section.MOVIES -> {
                        val id = o.str("stream_id")
                        if (id.isBlank()) null else ContentItem(
                            id = id,
                            name = o.str("name").ifBlank { "Film $id" },
                            image = o.str("stream_icon").ifBlank { null },
                            extension = o.str("container_extension").ifBlank { "mp4" },
                            section = section
                        )
                    }
                    Section.SERIES -> {
                        val id = o.str("series_id")
                        if (id.isBlank()) null else ContentItem(
                            id = id,
                            name = o.str("name").ifBlank { "Serie $id" },
                            image = o.str("cover").ifBlank { null },
                            extension = null,
                            section = section
                        )
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- Dettaglio serie

    suspend fun seriesInfo(seriesId: String, fallbackName: String, fallbackCover: String?): SeriesDetail {
        val raw = getRaw(mapOf("action" to "get_series_info", "series_id" to seriesId))
        return parse {
            val root = JSONObject(raw)
            val info = root.optJSONObject("info")
            val name = info?.str("name").orEmpty().ifBlank { fallbackName }
            val cover = info?.str("cover").orEmpty().ifBlank { fallbackCover.orEmpty() }.ifBlank { null }
            val plot = info?.str("plot").orEmpty().ifBlank { null }

            val seasons = sortedMapOf<Int, MutableList<Episode>>()

            fun addEpisode(e: JSONObject, seasonKey: Int?) {
                val id = e.str("id")
                if (id.isBlank()) return
                val season = e.str("season").toIntOrNull() ?: seasonKey ?: 1
                val number = e.str("episode_num").toIntOrNull() ?: 0
                val epInfo = e.optJSONObject("info")
                val image = epInfo?.str("movie_image").orEmpty().ifBlank { null }
                seasons.getOrPut(season) { mutableListOf() }.add(
                    Episode(
                        id = id,
                        title = e.str("title").ifBlank { "Episodio $number" },
                        season = season,
                        number = number,
                        extension = e.str("container_extension").ifBlank { "mp4" },
                        image = image
                    )
                )
            }

            when (val episodes = root.opt("episodes")) {
                is JSONObject -> {
                    val keys = episodes.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val arr = episodes.optJSONArray(key) ?: continue
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { addEpisode(it, key.toIntOrNull()) }
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until episodes.length()) {
                        when (val element = episodes.opt(i)) {
                            is JSONArray -> for (j in 0 until element.length()) {
                                element.optJSONObject(j)?.let { addEpisode(it, null) }
                            }
                            is JSONObject -> addEpisode(element, null)
                        }
                    }
                }
            }

            val sorted = seasons.mapValues { (_, list) -> list.sortedBy { it.number } }
            SeriesDetail(name = name, cover = cover, plot = plot, seasons = sorted)
        }
    }

    // ---------------------------------------------------------------- HTTP

    private fun apiUrl(params: Map<String, String>): HttpUrl {
        val base = "${Config.BASE_SERVER_URL}/player_api.php".toHttpUrlOrNull()
            ?: throw XtreamException("Indirizzo del server non valido: configura BASE_SERVER_URL nel codice.")
        val builder = base.newBuilder()
            .addQueryParameter("username", username.trim())
            .addQueryParameter("password", password.trim())
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build()
    }

    private suspend fun getRaw(params: Map<String, String>): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(apiUrl(params)).header("User-Agent", "IPTVSmartersPlayer").build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw XtreamException("Il server ha risposto con errore HTTP ${response.code}.")
                }
                response.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw XtreamException("Connessione al server non riuscita (${e.javaClass.simpleName}: ${e.message}).", e)
        }
    }

    private fun <T> parse(block: () -> T): T = try {
        block()
    } catch (e: JSONException) {
        throw XtreamException("Risposta del server non valida.", e)
    }

    private fun parseArray(raw: String): JSONArray {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray()
    }

    companion object {
        private fun enc(s: String): String = Uri.encode(s)

        fun liveUrl(user: String, pass: String, streamId: String, ext: String): String =
            "${Config.BASE_SERVER_URL}/live/${enc(user)}/${enc(pass)}/$streamId.$ext"

        fun movieUrl(user: String, pass: String, streamId: String, ext: String): String =
            "${Config.BASE_SERVER_URL}/movie/${enc(user)}/${enc(pass)}/$streamId.$ext"

        fun episodeUrl(user: String, pass: String, episodeId: String, ext: String): String =
            "${Config.BASE_SERVER_URL}/series/${enc(user)}/${enc(pass)}/$episodeId.$ext"
    }
}

/** Legge una stringa gestendo null JSON (Android restituirebbe "null"). */
internal fun JSONObject.str(key: String): String =
    if (!has(key) || isNull(key)) "" else optString(key, "").trim()

internal fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

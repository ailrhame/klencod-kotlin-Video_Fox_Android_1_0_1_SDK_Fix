package com.videofox.app

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** API contract transcribed from movie.py; fields not read by that client are not assumed required. */
class VideoFoxApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun base(key: String) = "https://arabypros.dfkz.site/${key.trim()}/api"

    private fun get(key: String, path: String, query: Map<String, String?> = emptyMap()): JSONObject {
        if (key.isBlank()) throw ApiException("API key is missing / مفتاح API غير موجود")
        val url = (base(key) + "/" + path.trimStart('/')).toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> if (v != null) addQueryParameter(k, v) }
        }.build()
        val request = Request.Builder().url(url).header("Accept", "application/json")
            .header("User-Agent", "VideoFox-Android/1.0").get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = try { JSONObject(body) } catch (_: Exception) {
                throw ApiException("Invalid server response (HTTP ${response.code}) / استجابة خادم غير صالحة")
            }
            if (!response.isSuccessful || !json.optBoolean("ok", false)) {
                val message = json.optString("message").takeIf { it.isNotBlank() }
                    ?: "HTTP ${response.code}"
                throw ApiException(message)
            }
            return json
        }
    }

    fun search(key: String, query: String, type: String?, page: Int = 1): SearchPage {
        require(query.isNotBlank()) { "Search query cannot be empty" }
        val json = get(key, "search", mapOf("q" to query, "type" to type, "page" to page.toString()))
        val data = json.optJSONArray("data") ?: JSONArray()
        val results = buildList { for (i in 0 until data.length()) data.optJSONObject(i)?.let { add(it.toWork()) } }
        val meta = json.optJSONObject("meta") ?: JSONObject()
        return SearchPage(results, meta.optInt("total", results.size), page)
    }

    fun work(key: String, id: Long, type: String): Work =
        get(key, if (type == "series") "series/$id" else "movies/$id").optJSONObject("data")?.toWork()
            ?: throw ApiException("Work data missing / بيانات العمل غير موجودة")

    fun workById(key: String, id: Long): List<Work> {
        val found = mutableListOf<Work>()
        val errors = mutableListOf<String>()
        listOf("movie", "series").forEach { type ->
            try { found += work(key, id, type) } catch (e: Exception) { errors += e.message.orEmpty() }
        }
        if (found.isEmpty()) throw ApiException(errors.filter { it.isNotBlank() }.joinToString(" | ").ifBlank { "Work not found" })
        return found
    }

    fun episode(key: String, id: Long): Episode {
        val obj = get(key, "episodes/$id").optJSONObject("data")
            ?: throw ApiException("Episode data missing / بيانات الحلقة غير موجودة")
        return obj.toEpisode()
    }

    private fun JSONObject.toWork(): Work {
        val rating = optJSONObject("rating")?.opt("tmdb")?.toString()?.takeIf { it != "null" }
        val seasonsJson = optJSONArray("seasons") ?: JSONArray()
        val seasons = buildList { for (i in 0 until seasonsJson.length()) seasonsJson.optJSONObject(i)?.let { s ->
            val eps = s.optJSONArray("episodes") ?: JSONArray()
            add(Season(s.optLong("id"), s.optString("name"), s.optInt("episodes_count", eps.length()),
                buildList { for (j in 0 until eps.length()) eps.optJSONObject(j)?.let { add(it.toEpisode()) } }))
        } }
        return Work(optLong("id"), optString("type"), optString("title"), optString("year"), rating,
            stringArray(optJSONArray("genres")), optString("description"), optString("trailer"),
            optInt("runtime").takeIf { it > 0 }, parseServers(optJSONArray("servers")), seasons)
    }

    private fun JSONObject.toEpisode(): Episode = Episode(optLong("id"), optString("label"),
        optString("season").takeIf { it.isNotBlank() }, parseServers(optJSONArray("servers")))

    private fun parseServers(array: JSONArray?): List<VideoServer> = buildList {
        if (array == null) return@buildList
        for (i in 0 until array.length()) array.optJSONObject(i)?.let {
            val url = it.optString("url")
            if (url.startsWith("https://") || url.startsWith("http://"))
                add(VideoServer(it.optString("name", "Server"), it.optString("quality"), url))
        }
    }

    private fun stringArray(array: JSONArray?): List<String> = buildList {
        if (array == null) return@buildList
        for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(::add)
    }
}

data class SearchPage(val results: List<Work>, val total: Int, val page: Int)
data class Work(val id: Long, val type: String, val title: String, val year: String, val rating: String?,
    val genres: List<String>, val description: String, val trailer: String, val runtime: Int?,
    val servers: List<VideoServer>, val seasons: List<Season>)
data class Season(val id: Long, val name: String, val episodesCount: Int, val episodes: List<Episode>)
data class Episode(val id: Long, val label: String, val season: String?, val servers: List<VideoServer>)
data class VideoServer(val name: String, val quality: String, val url: String)
class ApiException(message: String) : IOException(message)

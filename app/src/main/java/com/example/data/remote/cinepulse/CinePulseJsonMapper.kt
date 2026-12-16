package com.example.data.remote.cinepulse

import com.example.domain.model.ContentType
import com.example.domain.model.DataSourceOrigin
import com.example.domain.model.MediaContent
import com.example.domain.model.StreamProtocol
import com.example.domain.model.VideoSource
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** Tolerant JSON reader supporting common response wrappers and field aliases. */
object CinePulseJsonMapper {
    fun mediaList(json: String, forcedType: ContentType? = null): List<MediaContent> {
        val root = runCatching { JSONTokener(json).nextValue() }.getOrNull() ?: return emptyList()
        if (root !is JSONObject && root !is JSONArray) return emptyList()
        val out = mutableListOf<MediaContent>()
        walk(root, "", out, forcedType)
        return out.distinctBy { it.id }
    }

    fun streams(json: String, contentId: String, episodeId: String? = null): List<VideoSource> {
        val root = runCatching { JSONTokener(json).nextValue() }.getOrNull() ?: return emptyList()
        if (root !is JSONObject && root !is JSONArray) return emptyList()
        val objects = mutableListOf<JSONObject>()
        collectObjects(root, objects)
        val rootHeaders = (root as? JSONObject)?.let(::readHeaders).orEmpty()
        return objects.mapNotNullIndexed { index, obj ->
            val url = firstString(obj, "url", "streamUrl", "stream_url", "playUrl", "play_url", "file", "src", "link")
                ?: return@mapNotNullIndexed null
            if (!url.startsWith("http", true)) return@mapNotNullIndexed null
            val protocol = when {
                url.contains(".m3u8", true) -> StreamProtocol.HLS
                url.contains(".mpd", true) -> StreamProtocol.DASH
                else -> StreamProtocol.MP4
            }
            VideoSource(
                id = firstString(obj, "id", "streamId", "stream_id") ?: "cinepulse_${index}_$contentId",
                contentId = contentId,
                episodeId = episodeId,
                streamUrl = url,
                protocol = protocol,
                qualityLabel = firstString(obj, "quality", "label", "resolution") ?: "Auto",
                language = firstString(obj, "language", "lang", "audio") ?: "en",
                isDefault = obj.optBoolean("default", obj.optBoolean("isDefault", index == 0))
            )
        }.distinctBy { it.streamUrl }
    }

    private fun walk(value: Any?, parentKey: String, out: MutableList<MediaContent>, forcedType: ContentType?) {
        when (value) {
            is JSONObject -> {
                val item = toMedia(value, parentKey, forcedType)
                if (item != null) out += item
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val child = value.opt(key)
                    if (child is JSONObject || child is JSONArray) walk(child, key, out, forcedType ?: typeFrom(key))
                }
            }
            is JSONArray -> for (i in 0 until value.length()) walk(value.opt(i), parentKey, out, forcedType)
        }
    }

    private fun toMedia(o: JSONObject, parentKey: String, forcedType: ContentType?): MediaContent? {
        val title = firstString(o, "title", "name", "subjectTitle", "subject_title", "vodName", "vod_name", "seriesName")?.trim().orEmpty()
        if (title.isBlank()) return null
        val rawType = firstString(o, "type", "category", "mediaType", "media_type", "contentType", "content_type", "vodType", "vod_type")
        val type = forcedType ?: typeFrom(rawType ?: parentKey) ?: ContentType.MOVIE
        val id = firstString(o, "id", "subjectId", "subject_id", "vodId", "vod_id", "slug")
            ?: title.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val poster = firstString(o, "poster", "posterUrl", "poster_url", "cover", "coverUrl", "cover_url", "image", "pic", "vodPic", "vod_pic")
        val backdrop = firstString(o, "backdrop", "backdropUrl", "backdrop_url", "banner", "bannerUrl", "banner_url", "background") ?: poster
        val overview = firstString(o, "overview", "description", "desc", "plot", "content", "synopsis") ?: ""
        val rating = firstNumber(o, "rating", "score", "voteAverage", "vote_average", "rate") ?: 0.0
        val year = firstString(o, "year", "releaseYear", "release_year", "releaseDate", "release_date", "firstAirDate")?.take(4)?.toIntOrNull()
        val genres = firstString(o, "genres", "genre", "tags", "categoryName")?.split(',', '/', '|')?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
        val episodes = firstNumber(o, "episodes", "episodeCount", "episode_count", "totalEpisodes")?.toInt()
        return MediaContent(
            id = "cinepulse_$id", title = title, overview = overview,
            posterUrl = poster?.takeIf { it.startsWith("http", true) },
            backdropUrl = backdrop?.takeIf { it.startsWith("http", true) },
            rating = rating, releaseYear = year, runtimeMinutes = firstNumber(o, "runtime", "duration")?.toInt(),
            genres = genres, contentType = type, origin = DataSourceOrigin.CINEPULSE,
            episodesCount = episodes, status = firstString(o, "status")
        )
    }

    private fun readHeaders(o: JSONObject): Map<String, String> {
        val result = linkedMapOf<String, String>()
        listOf("headers", "httpHeaders", "http_headers", "requestHeaders", "request_headers").forEach { key ->
            val value = o.opt(key)
            if (value is JSONObject) {
                val keys = value.keys()
                while (keys.hasNext()) {
                    val name = keys.next()
                    when (val headerValue = value.opt(name)) {
                        is String -> if (headerValue.isNotBlank()) result[name] = headerValue
                        is Number, is Boolean -> result[name] = headerValue.toString()
                    }
                }
            }
        }
        listOf("Referer", "Origin", "User-Agent", "Cookie", "Authorization").forEach { name ->
            firstString(o, name, name.lowercase())?.let { result.putIfAbsent(name, it) }
        }
        return result
    }

    private fun typeFrom(raw: String?): ContentType? {
        val s = raw?.lowercase().orEmpty()
        return when {
            "anime" in s || "donghua" in s -> ContentType.ANIME
            "series" in s || "tv" == s || "show" in s || "drama" in s || "shorttv" in s -> ContentType.SERIES
            "movie" in s || "film" in s -> ContentType.MOVIE
            else -> null
        }
    }

    private fun firstString(o: JSONObject, vararg keys: String): String? {
        for (key in keys) {
            when (val value = o.opt(key)) {
                is String -> if (value.isNotBlank()) return value
                is Number -> return value.toString()
                is JSONObject -> firstString(value, "url", "name", "title")?.let { return it }
                is JSONArray -> {
                    val parts = buildList {
                        for (index in 0 until value.length()) {
                            when (val item = value.opt(index)) {
                                is String -> if (item.isNotBlank()) add(item)
                                is Number -> add(item.toString())
                                is JSONObject -> firstString(item, "name", "title", "url")?.let(::add)
                            }
                        }
                    }
                    if (parts.isNotEmpty()) return parts.joinToString(",")
                }
            }
        }
        return null
    }

    private fun firstNumber(o: JSONObject, vararg keys: String): Double? = keys.firstNotNullOfOrNull { key ->
        when (val v = o.opt(key)) { is Number -> v.toDouble(); is String -> v.toDoubleOrNull(); else -> null }
    }

    private fun collectObjects(value: Any?, out: MutableList<JSONObject>) {
        when (value) {
            is JSONObject -> {
                out += value
                val keys = value.keys()
                while (keys.hasNext()) collectObjects(value.opt(keys.next()), out)
            }
            is JSONArray -> for (i in 0 until value.length()) collectObjects(value.opt(i), out)
        }
    }

    private inline fun <T, R : Any> Iterable<T>.mapNotNullIndexed(transform: (Int, T) -> R?): List<R> {
        val result = ArrayList<R>()
        forEachIndexed { index, item -> transform(index, item)?.let(result::add) }
        return result
    }
}

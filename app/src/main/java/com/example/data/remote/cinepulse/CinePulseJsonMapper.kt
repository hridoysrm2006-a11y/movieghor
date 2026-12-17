package com.example.data.remote.cinepulse

import com.example.domain.model.ContentType
import com.example.domain.model.DataSourceOrigin
import com.example.domain.model.Episode
import com.example.domain.model.MediaContent
import com.example.domain.model.Season
import com.example.domain.model.StreamProtocol
import com.example.domain.model.VideoSource
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Defensive parser for provider-owned response envelopes.
 *
 * CinePulse mixes MovieBox and MovieLinkBD payloads, and the two sites report
 * content types differently: MovieLinkBD uses a `typeBadge`/`url` pair, while
 * MovieBox only hints the type through the shelf it appears on (e.g. "Top
 * Series", "Top Anime Series"). Both are handled here so catalog rows land in
 * the right tab.
 */
object CinePulseJsonMapper {

    data class CinePulseDetail(
        val media: MediaContent,
        val seasons: List<Season> = emptyList(),
        val episodesBySeason: Map<Int, List<Episode>> = emptyMap()
    )

    /** Blocks that describe navigation or metadata instead of a catalog title. */
    private val ignoredKeys = setOf(
        "categories",
        "platforms",
        "filterOptions",
        "hotSearchSuggestions",
        "downloadButtons",
        "cast",
        "dubs",
        "screenshots",
        "relatedSeasons",
        "episodes",
        "playbackHeaders",
        "proxyHeaders",
        "communityScore",
        "uploadedBy"
    )

    fun mediaList(json: String, forcedType: ContentType? = null): List<MediaContent> {
        val root = parseRoot(json) ?: return emptyList()
        val out = mutableListOf<MediaContent>()
        walk(root, "", out, forcedType)
        // The same title can appear in several shelves ("Trending", "Top Anime
        // Series", ...). Keep the most specific type so it lands in the right tab.
        return out.groupBy { it.id }.map { (_, copies) ->
            copies.firstOrNull { it.contentType == ContentType.ANIME }
                ?: copies.firstOrNull { it.contentType == ContentType.SERIES }
                ?: copies.first()
        }
    }

    /**
     * Extracts direct playable URLs and preserves inherited HTTP headers.
     * Providers commonly put headers at the response root, a data object, or
     * an individual stream object; all three levels are merged here.
     */
    fun streams(json: String, contentId: String, episodeId: String? = null): List<VideoSource> {
        val root = parseRoot(json) ?: return emptyList()
        val candidates = mutableListOf<Pair<JSONObject, Map<String, String>>>()
        collectStreamObjects(root, emptyMap(), candidates)

        val parsed = candidates.mapNotNullIndexed { index, (obj, inheritedHeaders) ->
            val url = firstString(
                obj, "url", "streamUrl", "stream_url", "playUrl", "play_url",
                "playbackUrl", "playback_url", "file", "src", "link", "uri"
            )?.trim() ?: return@mapNotNullIndexed null
            if (!url.startsWith("https://", true) && !url.startsWith("http://", true)) {
                return@mapNotNullIndexed null
            }

            val mime = firstString(obj, "mimeType", "mime_type", "contentType", "format", "type")
                ?.lowercase().orEmpty()
            val path = url.substringBefore('?').substringBefore('#').lowercase()
            val protocol = when {
                path.endsWith(".m3u8") || "mpegurl" in mime || "hls" in mime -> StreamProtocol.HLS
                path.endsWith(".mpd") || "dash" in mime || "dash+xml" in mime -> StreamProtocol.DASH
                else -> StreamProtocol.MP4
            }
            val headers = linkedMapOf<String, String>().apply {
                putAll(inheritedHeaders)
                putAll(readHeaders(obj))
            }.filterValues { it.isNotBlank() }

            VideoSource(
                id = firstString(obj, "id", "streamId", "stream_id", "sourceId", "source_id")
                    ?: "cinepulse_${index}_$contentId",
                contentId = contentId,
                episodeId = episodeId,
                streamUrl = url,
                protocol = protocol,
                qualityLabel = firstString(
                    obj, "qualityLabel", "quality_label", "q", "label", "resolution", "definition", "quality"
                )?.let { if (it.all(Char::isDigit)) "${it}p" else it } ?: "Auto",
                language = firstString(obj, "language", "lang", "audio") ?: "en",
                isDefault = obj.optBoolean("default", obj.optBoolean("isDefault", index == 0)),
                requestHeaders = headers
            )
        }.distinctBy { it.streamUrl }

        // Prefer the highest quality stream as the default source.
        return parsed
            .sortedByDescending { qualityRank(it.qualityLabel) }
            .mapIndexed { index, source -> source.copy(isDefault = index == 0) }
    }

    /**
     * Parses `/api/v1/details` into a playable detail bundle. The endpoint already
     * embeds every episode with its own stream list and playback headers, so no
     * extra `/stream` round-trip is required.
     */
    fun detail(
        json: String,
        contentId: String,
        forcedType: ContentType
    ): CinePulseDetail? {
        val root = parseRoot(json) as? JSONObject ?: return null
        val detail = root.optJSONObject("detail") ?: root
        val title = firstString(detail, "title", "name")?.trim().orEmpty()
        if (title.isBlank()) return null

        val poster = firstString(detail, "poster", "posterUrl", "poster_url", "cover", "image")
            ?.takeIf { it.startsWith("http", true) }
        val screenshots = detail.optJSONArray("screenshots").stringList()
        val backdrop = screenshots.firstOrNull { it.startsWith("http", true) } ?: poster
        val genres = firstString(detail, "genre", "genres", "tags", "categoryName")
            ?.split(',', '/', '|')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val rawReleaseDate = firstString(detail, "releaseDate", "release_date", "releaseYear", "year")
        val year = rawReleaseDate?.take(4)?.toIntOrNull()
        val overview = firstString(detail, "storyline", "overview", "description", "desc", "synopsis").orEmpty()
        val rating = firstNumber(detail, "rating", "score")
            ?: detail.optJSONObject("communityScore")
                ?.let { firstNumber(it, "recommendedPercent")?.div(10.0) }
            ?: 0.0

        val episodesArray = detail.optJSONArray("episodes")
        val rawEpisodes = mutableListOf<RawEpisode>()
        val movieSources = mutableListOf<VideoSource>()

        if (episodesArray != null) {
            for (i in 0 until episodesArray.length()) {
                val ep = episodesArray.optJSONObject(i) ?: continue
                val kind = firstString(ep, "kind", "type")?.lowercase().orEmpty()
                val season = ep.optIntOrNull("season") ?: 1
                val number = ep.optIntOrNull("number") ?: (i + 1)
                val epId = "${contentId}_s${season}_e$number"
                val sources = streams(ep.toString(), contentId, epId)

                if (kind == "movie") {
                    movieSources += sources
                    continue
                }
                if (forcedType == ContentType.MOVIE) {
                    movieSources += sources
                    continue
                }

                val label = firstString(ep, "label", "title", "name")
                    ?.replace(Regex("^S\\d+E\\d+\\s*[•\\-–]\\s*", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    .orEmpty()
                rawEpisodes += RawEpisode(
                    season = season,
                    number = number,
                    title = label.ifBlank { "Episode $number" },
                    sources = sources
                )
            }
        }

        val seasonNumbers = sortedSetOf<Int>()
        root.optJSONArray("seasons").intList().filter { it > 0 }.forEach(seasonNumbers::add)
        rawEpisodes.forEach { seasonNumbers.add(it.season) }

        var seasons = seasonNumbers.map { number ->
            Season(
                id = "${contentId}_s$number",
                contentId = contentId,
                seasonNumber = number,
                title = "Season $number",
                overview = "",
                posterUrl = poster,
                episodeCount = rawEpisodes.count { it.season == number }
            )
        }

        var episodesBySeason = rawEpisodes
            .groupBy { it.season }
            .mapValues { (season, list) ->
                list.sortedBy { it.number }.map { raw ->
                    val epId = "${contentId}_s${season}_e${raw.number}"
                    Episode(
                        id = epId,
                        seasonId = "${contentId}_s$season",
                        contentId = contentId,
                        seasonNumber = season,
                        episodeNumber = raw.number,
                        title = raw.title,
                        overview = "",
                        thumbnailUrl = backdrop ?: poster,
                        durationMinutes = null,
                        videoSources = raw.sources
                    )
                }
            }

        // Titles that ship as a single file (anime films, single-episode dramas)
        // still need a playable row on the series/anime detail screen.
        if (episodesBySeason.isEmpty() && movieSources.isNotEmpty() && forcedType != ContentType.MOVIE) {
            val epId = "${contentId}_s1_e1"
            val synthetic = Episode(
                id = epId,
                seasonId = "${contentId}_s1",
                contentId = contentId,
                seasonNumber = 1,
                episodeNumber = 1,
                title = "Full Movie",
                overview = overview,
                thumbnailUrl = backdrop ?: poster,
                durationMinutes = null,
                videoSources = movieSources.distinctBy { it.streamUrl }
            )
            episodesBySeason = mapOf(1 to listOf(synthetic))
            seasons = listOf(
                Season(
                    id = "${contentId}_s1",
                    contentId = contentId,
                    seasonNumber = 1,
                    title = "Movie",
                    overview = "",
                    posterUrl = poster,
                    episodeCount = 1
                )
            )
        }

        val episodeCount = root.optIntOrNull("totalEpisodes")
            ?: episodesBySeason.values.sumOf { it.size }.takeIf { it > 0 }

        val media = MediaContent(
            id = contentId,
            title = title,
            overview = overview,
            posterUrl = poster,
            backdropUrl = backdrop,
            rating = rating,
            releaseYear = year,
            releaseDate = rawReleaseDate?.take(10),
            runtimeMinutes = null,
            genres = genres,
            contentType = forcedType,
            origin = DataSourceOrigin.CINEPULSE,
            seasonsCount = seasons.size.coerceAtLeast(1),
            episodesCount = episodeCount,
            videoSources = movieSources.distinctBy { it.streamUrl }
        )

        return CinePulseDetail(media = media, seasons = seasons, episodesBySeason = episodesBySeason)
    }

    private data class RawEpisode(
        val season: Int,
        val number: Int,
        val title: String,
        val sources: List<VideoSource>
    )

    private fun parseRoot(json: String): Any? {
        val root = runCatching { JSONTokener(json).nextValue() }.getOrNull()
        return root?.takeIf { it is JSONObject || it is JSONArray }
    }

    private fun walk(value: Any?, parentKey: String, out: MutableList<MediaContent>, forcedType: ContentType?) {
        when (value) {
            is JSONObject -> {
                toMedia(value, parentKey, forcedType)?.let(out::add)
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val child = value.opt(key)
                    if (child is JSONObject || child is JSONArray) {
                        if (key in ignoredKeys) continue
                        // Only shelf titles ("Top Anime Series", "Top Series", ...)
                        // are strong type hints. Container keys such as "moviebox"
                        // or "movielinkbd" must not force every item to MOVIE.
                        val isShelf = key == "items" && value.has("title")
                        val context = if (isShelf) firstString(value, "title") ?: key else key
                        val contextType = forcedType ?: if (isShelf) typeFrom(context) else null
                        walk(child, context, out, contextType)
                    }
                }
            }
            is JSONArray -> for (i in 0 until value.length()) walk(value.opt(i), parentKey, out, forcedType)
        }
    }

    private fun toMedia(o: JSONObject, parentKey: String, forcedType: ContentType?): MediaContent? {
        if (o.has("query") || o.has("streamEndpoint") || o.has("items") || o.has("itemCount")) return null
        val title = firstString(o, "title", "name", "subjectTitle", "subject_title", "vodName", "vod_name", "seriesName")
            ?.trim()
            .orEmpty()
        if (title.isBlank()) return null

        val genres = firstString(o, "genres", "genre", "tags", "categoryName")
            ?.split(',', '/', '|')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val rawType = firstString(o, "typeBadge", "type", "category", "mediaType", "media_type", "contentType", "content_type", "vodType", "vod_type")
        val urlHint = firstString(o, "url", "path", "detailPath")
        val inferredType = typeFrom(rawType) ?: typeFromUrl(urlHint)
        val genreType = if (genres.any { it.equals("Anime", ignoreCase = true) }) ContentType.ANIME else null

        val type = forcedType
            ?: inferredType?.takeIf { it != ContentType.MOVIE }
            ?: genreType
            ?: inferredType
            ?: ContentType.MOVIE

        val id = firstString(o, "id", "subjectId", "subject_id", "vodId", "vod_id", "slug")
            ?: title.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val poster = firstString(o, "poster", "posterUrl", "poster_url", "cover", "coverUrl", "cover_url", "image", "pic", "vodPic", "vod_pic")
        val backdrop = firstString(o, "backdrop", "backdropUrl", "backdrop_url", "banner", "bannerUrl", "banner_url", "background", "bannerImage")
            ?: poster
        val overview = firstString(o, "overview", "description", "desc", "plot", "content", "synopsis") ?: ""
        val rating = firstNumber(o, "rating", "score", "voteAverage", "vote_average", "rate") ?: 0.0
        val rawReleaseDate = firstString(o, "releaseDate", "release_date", "firstAirDate", "year", "releaseYear", "release_year")
        val year = rawReleaseDate?.take(4)?.toIntOrNull()
        val episodes = firstNumber(o, "episodes", "episodeCount", "episode_count", "totalEpisodes")?.toInt()

        return MediaContent(
            id = "cinepulse_$id", title = title, overview = overview,
            posterUrl = poster?.takeIf { it.startsWith("http", true) },
            backdropUrl = backdrop?.takeIf { it.startsWith("http", true) },
            rating = rating, releaseYear = year, releaseDate = rawReleaseDate?.take(10), runtimeMinutes = firstNumber(o, "runtime", "duration")?.toInt(),
            genres = genres, contentType = type, origin = DataSourceOrigin.CINEPULSE,
            episodesCount = episodes, status = firstString(o, "status")
        )
    }

    private fun collectStreamObjects(
        value: Any?,
        inheritedHeaders: Map<String, String>,
        out: MutableList<Pair<JSONObject, Map<String, String>>>
    ) {
        when (value) {
            is JSONObject -> {
                val mergedHeaders = linkedMapOf<String, String>().apply {
                    putAll(inheritedHeaders)
                    putAll(readHeaders(value))
                }
                if (firstString(
                        value, "url", "streamUrl", "stream_url", "playUrl", "play_url",
                        "playbackUrl", "playback_url", "file", "src", "link", "uri"
                    ) != null
                ) {
                    out += value to mergedHeaders
                }
                val keys = value.keys()
                while (keys.hasNext()) {
                    collectStreamObjects(value.opt(keys.next()), mergedHeaders, out)
                }
            }
            is JSONArray -> for (i in 0 until value.length()) {
                collectStreamObjects(value.opt(i), inheritedHeaders, out)
            }
        }
    }

    private fun readHeaders(o: JSONObject): Map<String, String> {
        val result = linkedMapOf<String, String>()
        listOf(
            "headers", "httpHeaders", "http_headers", "requestHeaders", "request_headers",
            "playbackHeaders", "playback_headers", "proxyHeaders", "proxy_headers"
        ).forEach { key ->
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
            "series" in s || "show" in s || "drama" in s || "shorttv" in s || "short tv" in s ||
                Regex("(^|\\s)tv($|\\s)").containsMatchIn(s) -> ContentType.SERIES
            "movie" in s || "film" in s -> ContentType.MOVIE
            else -> null
        }
    }

    private fun typeFromUrl(url: String?): ContentType? {
        val s = url?.lowercase().orEmpty()
        return when {
            "/anime/" in s -> ContentType.ANIME
            "/series/" in s || "/drama/" in s || "/shorttv/" in s -> ContentType.SERIES
            "/movie/" in s || "/mb/" in s -> ContentType.MOVIE
            else -> null
        }
    }

    private fun qualityRank(label: String): Int {
        Regex("(\\d{3,4})").find(label)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return if (label.contains("best", ignoreCase = true)) 1080 else 0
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

    private fun JSONObject.optIntOrNull(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return when (val value = opt(key)) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull()
            else -> null
        }
    }

    private fun JSONArray?.stringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                when (val value = opt(i)) {
                    is String -> if (value.isNotBlank()) add(value)
                    is Number -> add(value.toString())
                    is JSONObject -> firstString(value, "url", "name", "title")?.let(::add)
                }
            }
        }
    }

    private fun JSONArray?.intList(): List<Int> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                when (val value = opt(i)) {
                    is Number -> add(value.toInt())
                    is String -> value.toIntOrNull()?.let(::add)
                }
            }
        }
    }

    private inline fun <T, R : Any> Iterable<T>.mapNotNullIndexed(transform: (Int, T) -> R?): List<R> {
        val result = ArrayList<R>()
        forEachIndexed { index, item -> transform(index, item)?.let(result::add) }
        return result
    }
}

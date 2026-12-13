package com.oshostream.app.data.remote

import com.oshostream.app.data.local.AuthSessionManager
import com.oshostream.app.data.local.AuthStatus
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.ui.util.CompactSharedPlaylistPayload
import com.oshostream.app.ui.util.ShareLinkBuilder
import com.oshostream.app.ui.util.ShareTarget
import com.oshostream.app.ui.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class SharedPlaylistPreview(
    val shareCode: String,
    val title: String,
    val description: String,
    val creatorLabel: String,
    val coverUrl: String?,
    val tracks: List<DiscourseEpisode>,
    val isFromCloud: Boolean
)

/**
 * Publishes lightweight public snapshots to Supabase `shared_playlists` when available,
 * and seamlessly supports compact URL payloads so playlists share & import cleanly across
 * users even when signed out or offline.
 */
class SharedPlaylistRepository(
    private val authSessionManager: AuthSessionManager
) {
    private val supabaseClient get() = authSessionManager.supabaseClient

    suspend fun preparePlaylistShareUrl(target: ShareTarget.PlaylistTarget): String = withContext(Dispatchers.IO) {
        val authState = authSessionManager.authState.value
        val code = ShareLinkBuilder.deterministicShareCode(target.playlistId, authState.userId)
        val canPublishCloud = authState.status == AuthStatus.SIGNED_IN && supabaseClient.isConfigured
        var publishedClean = false

        if (canPublishCloud) {
            val token = authSessionManager.ensureValidAccessToken().orEmpty()
            val uid = authState.userId
            if (token.isNotBlank() && uid.isNotBlank()) {
                val now = System.currentTimeMillis()
                val tracksJson: JsonArray = buildJsonArray {
                    target.tracks.take(100).forEach { ep ->
                        add(
                            buildJsonObject {
                                put("slug", ep.slug)
                                put("seriesSlug", ep.seriesSlug)
                                put("seriesTitle", ep.seriesTitle)
                                put("title", ep.title)
                                put("durationText", ep.durationText)
                                put("durationMs", ep.durationMs)
                                put("audioUrl", ep.audioUrl)
                                ep.imageUrl?.let { put("imageUrl", it) }
                                put("language", ep.language)
                            }
                        )
                    }
                }
                val row = buildJsonArray {
                    add(
                        buildJsonObject {
                            put("share_code", code)
                            put("owner_user_id", uid)
                            put("source_playlist_id", target.playlistId)
                            put("title", target.title)
                            put("description", target.description)
                            put(
                                "cover_url",
                                target.coverUrl ?: target.tracks.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl
                            )
                            put("creator_label", target.creator.ifBlank { "Cadence Listener" })
                            put("tracks_json", tracksJson)
                            put("created_at", now)
                            put("updated_at", now)
                        }
                    )
                }
                publishedClean = supabaseClient.upsertRows(
                    accessToken = token,
                    table = "shared_playlists",
                    rows = row,
                    onConflict = "share_code"
                ).isSuccess
            }
        }

        // Always embed compact fallback when cloud publish wasn't confirmed (so recipients can open immediately),
        // or return crisp short link when cloud row succeeded.
        ShareLinkBuilder.buildPlaylistShareUrl(
            shareCode = code,
            target = target,
            includeCompactFallback = !publishedClean
        )
    }

    suspend fun fetchSharedPlaylist(
        shareCode: String,
        fallbackPayload: CompactSharedPlaylistPayload?
    ): SharedPlaylistPreview? = withContext(Dispatchers.IO) {
        if (supabaseClient.isConfigured && shareCode.isNotBlank()) {
            val cloudRows = supabaseClient.selectPublicRows(
                table = "shared_playlists",
                queryParams = "share_code=eq.${shareCode}&select=*&limit=1"
            ).getOrNull()
            val rowObj = cloudRows?.firstOrNull() as? JsonObject
            if (rowObj != null) {
                val parsedTracks = parseCloudTracks(rowObj["tracks_json"]?.jsonArray, rowObj["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                if (parsedTracks.isNotEmpty() || fallbackPayload == null) {
                    return@withContext SharedPlaylistPreview(
                        shareCode = shareCode,
                        title = rowObj["title"]?.jsonPrimitive?.contentOrNull ?: "Shared Playlist",
                        description = rowObj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        creatorLabel = rowObj["creator_label"]?.jsonPrimitive?.contentOrNull ?: "Cadence Listener",
                        coverUrl = (rowObj["cover_url"] as? JsonPrimitive)?.contentOrNull,
                        tracks = parsedTracks,
                        isFromCloud = true
                    )
                }
            }
        }

        if (fallbackPayload != null) {
            return@withContext SharedPlaylistPreview(
                shareCode = shareCode,
                title = fallbackPayload.n.ifBlank { "Shared Playlist" },
                description = fallbackPayload.desc,
                creatorLabel = fallbackPayload.c.ifBlank { "Cadence Listener" },
                coverUrl = fallbackPayload.img,
                tracks = ShareLinkBuilder.compactTracksToEpisodes(fallbackPayload),
                isFromCloud = false
            )
        }
        null
    }

    private fun parseCloudTracks(arr: JsonArray?, playlistTitle: String): List<DiscourseEpisode> {
        if (arr == null) return emptyList()
        return arr.mapIndexedNotNull { idx, el ->
            val obj = el as? JsonObject ?: return@mapIndexedNotNull null
            val slug = obj["slug"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
            val seriesSlug = obj["seriesSlug"]?.jsonPrimitive?.contentOrNull ?: slug
            val seriesTitle = obj["seriesTitle"]?.jsonPrimitive?.contentOrNull ?: playlistTitle
            val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "Talk ${idx + 1}"
            val durMs = obj["durationMs"]?.jsonPrimitive?.longOrNull ?: 0L
            val durText = obj["durationText"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: if (durMs > 0L) formatDuration(durMs) else ""
            val audioUrl = obj["audioUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val imageUrl = (obj["imageUrl"] as? JsonPrimitive)?.contentOrNull
            val lang = obj["language"]?.jsonPrimitive?.contentOrNull.orEmpty()
            DiscourseEpisode(
                slug = slug,
                seriesSlug = seriesSlug,
                seriesTitle = seriesTitle,
                title = title,
                index = idx + 1,
                durationText = durText,
                durationMs = durMs,
                audioUrl = audioUrl,
                imageUrl = imageUrl,
                language = lang,
                sourceType = inferSourceTypeFromSlug(slug)
            )
        }
    }
}

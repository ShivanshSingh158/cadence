package com.oshostream.app.data.remote

import android.content.Context
import com.oshostream.app.data.local.OshoDao
import com.oshostream.app.data.local.TranscriptCacheEntity
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.SyncLine
import com.oshostream.app.data.model.SyncWord
import com.oshostream.app.data.model.SyncedTranscript
import com.oshostream.app.data.model.TranscriptProvenance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class SyncFileJson(
    val episodeSlug: String = "",
    val isWordAligned: Boolean = true,
    val lines: List<SyncLineJson> = emptyList()
)

@Serializable
private data class SyncLineJson(
    val text: String = "",
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val words: List<SyncWordJson> = emptyList()
)

@Serializable
private data class SyncWordJson(
    val text: String = "",
    val startMs: Long = 0L,
    val endMs: Long = 0L
)

class TranscriptRepository(
    private val context: Context,
    private val oshoClient: OshoWorldClient,
    private val youtubeClient: YouTubeSpokenClient? = null,
    private val dao: OshoDao? = null
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    private val memoryCache = mutableMapOf<String, SyncedTranscript>()

    suspend fun getTranscript(episode: DiscourseEpisode, durationMsFallback: Long): SyncedTranscript? =
        withContext(Dispatchers.IO) {
            memoryCache[episode.slug]?.let { cached ->
                if (cached.lines.isNotEmpty()) return@withContext cached
            }

            dao?.getTranscriptCache(episode.slug)?.let { row ->
                runCatching {
                    val lines: List<SyncLine> = json.decodeFromString(row.linesJson)
                    if (lines.isNotEmpty()) {
                        val origin = runCatching { TranscriptProvenance.valueOf(row.sourceOrigin) }.getOrElse {
                            when {
                                row.isWordAligned -> TranscriptProvenance.WORD_ALIGNED
                                YouTubeSpokenClient.isYouTubeSlug(row.episodeSlug) -> TranscriptProvenance.OFFICIAL_CAPTIONS
                                else -> TranscriptProvenance.GENERATED_NOTES
                            }
                        }
                        val t = SyncedTranscript(
                            episodeSlug = row.episodeSlug,
                            isWordAligned = row.isWordAligned,
                            lines = lines,
                            provenance = origin
                        )
                        memoryCache[episode.slug] = t
                        return@withContext t
                    }
                }
            }

            // 1. Check exact RTX-4050 word-aligned .sync.json in external/internal transcripts folder
            val extFile = File(context.getExternalFilesDir(null), "transcripts/${episode.slug}.sync.json")
            val intFile = File(context.filesDir, "transcripts/${episode.slug}.sync.json")
            val localFile = when {
                extFile.exists() -> extFile
                intFile.exists() -> intFile
                else -> null
            }

            if (localFile != null) {
                parseSyncJson(localFile.readText(), episode.slug)?.let {
                    memoryCache[episode.slug] = it
                    return@withContext it
                }
            }

            // 2. Check bundled assets/transcripts/<slug>.sync.json if present
            val assetText = runCatching {
                context.assets.open("transcripts/${episode.slug}.sync.json").bufferedReader().use { it.readText() }
            }.getOrNull()
            if (assetText != null) {
                parseSyncJson(assetText, episode.slug)?.let {
                    memoryCache[episode.slug] = it
                    return@withContext it
                }
            }

            // 3. YouTube WebVTT Closed Captions (podcasts, lectures & audiobooks)
            val isYt = YouTubeSpokenClient.isYouTubeSlug(episode.slug) || episode.audioUrl.startsWith("ytv:")
            if (isYt && youtubeClient != null) {
                val ytRef = episode.audioUrl.ifBlank { episode.slug }
                val vttText = runCatching { youtubeClient.fetchBestSubtitleVtt(ytRef) }.getOrNull()
                if (!vttText.isNullOrBlank()) {
                    val vttLines = parseWebVtt(vttText)
                    if (vttLines.isNotEmpty()) {
                        val synced = SyncedTranscript(
                            episodeSlug = episode.slug,
                            isWordAligned = false,
                            lines = vttLines,
                            provenance = TranscriptProvenance.OFFICIAL_CAPTIONS
                        )
                        memoryCache[episode.slug] = synced
                        persistTranscript(episode, synced)
                        return@withContext synced
                    }
                }
            }

            // 4. Universal fallback: fetch Osho World's verbatim description text and build proportional synced lines
            val fullEpisode = if (episode.description.isBlank() && !isYt) {
                runCatching {
                    oshoClient.fetchEpisodeDetail(
                        episodeSlug = episode.slug,
                        seriesSlug = episode.seriesSlug,
                        seriesTitle = episode.seriesTitle,
                        fallbackIndex = episode.index
                    )
                }.getOrNull() ?: episode
            } else {
                episode
            }

            if (fullEpisode.description.isBlank()) return@withContext null

            val totalDur = maxOf(durationMsFallback, fullEpisode.durationMs, 60_000L)
            val built = buildUniversalTranscript(fullEpisode.slug, fullEpisode.description, totalDur)
            if (built.lines.isNotEmpty()) {
                memoryCache[episode.slug] = built
                persistTranscript(episode, built)
            }
            built
        }

    private suspend fun persistTranscript(episode: DiscourseEpisode, t: SyncedTranscript) {
        val d = dao ?: return
        runCatching {
            d.upsertTranscriptCache(
                TranscriptCacheEntity(
                    episodeSlug = episode.slug,
                    episodeTitle = episode.title,
                    seriesSlug = episode.seriesSlug,
                    seriesTitle = episode.seriesTitle,
                    fullText = t.lines.joinToString("\n") { it.text },
                    linesJson = json.encodeToString(t.lines),
                    isWordAligned = t.isWordAligned,
                    cachedAt = System.currentTimeMillis(),
                    sourceOrigin = t.provenance.name
                )
            )
        }
    }

    fun recalibrateFromLine(
        transcript: SyncedTranscript,
        lineIndex: Int,
        currentPosMs: Long,
        totalDurationMs: Long
    ): SyncedTranscript {
        if (transcript.isWordAligned || lineIndex !in transcript.lines.indices) return transcript
        val before = transcript.lines.take(lineIndex)
        val tail = transcript.lines.drop(lineIndex)
        val endDur = maxOf(totalDurationMs, currentPosMs + 30_000L)
        val remainingDur = (endDur - currentPosMs).coerceAtLeast(10_000L)
        val totalChars = tail.sumOf { it.text.length.coerceAtLeast(1) }.toDouble()

        var cursor = currentPosMs.toDouble()
        val updatedTail = tail.map { line ->
            val share = (line.text.length.coerceAtLeast(1) / totalChars) * remainingDur
            val start = cursor.toLong()
            val end = (cursor + share).toLong()
            cursor += share
            line.copy(startMs = start, endMs = end)
        }
        val result = transcript.copy(lines = before + updatedTail)
        memoryCache[transcript.episodeSlug] = result
        return result
    }

    private fun parseSyncJson(raw: String, fallbackSlug: String): SyncedTranscript? {
        return runCatching {
            val parsed = json.decodeFromString<SyncFileJson>(raw)
            SyncedTranscript(
                episodeSlug = parsed.episodeSlug.ifBlank { fallbackSlug },
                isWordAligned = parsed.isWordAligned,
                lines = parsed.lines.map { l ->
                    SyncLine(
                        text = l.text,
                        startMs = l.startMs,
                        endMs = l.endMs,
                        words = l.words.map { w -> SyncWord(w.text, w.startMs, w.endMs) }
                    )
                }
            )
        }.getOrNull()
    }

    companion object {
        internal fun parseWebVtt(rawVtt: String): List<SyncLine> {
        data class RawVttCue(val startMs: Long, val endMs: Long, val lines: List<String>, val words: List<SyncWord>)

        fun decodeVttEntities(raw: String): String = raw
            .replace("&amp;", "&")
            .replace("&nbsp;", " ")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()

        fun extractWordsFromRawLine(rawLine: String, fallbackStartMs: Long, fallbackEndMs: Long): List<SyncWord> {
            val inlineTagRegex = Regex("""<((?:\d{1,2}:)?\d{2}:\d{2}[.,]\d{3})>""")
            if (!inlineTagRegex.containsMatchIn(rawLine)) return emptyList()
            val matches = inlineTagRegex.findAll(rawLine).toList()
            val out = mutableListOf<SyncWord>()
            val prefixText = decodeVttEntities(rawLine.substring(0, matches.first().range.first).replace(Regex("<[^>]+>"), ""))
            val firstTs = parseVttTimestamp(matches.first().groupValues[1]) ?: fallbackEndMs
            if (prefixText.isNotBlank()) {
                prefixText.split(' ').filter { it.isNotBlank() }.forEach { tok ->
                    out.add(SyncWord(tok, fallbackStartMs, firstTs.coerceAtLeast(fallbackStartMs + 60L)))
                }
            }
            for (idx in matches.indices) {
                val segStart = parseVttTimestamp(matches[idx].groupValues[1]) ?: continue
                val textStart = matches[idx].range.last + 1
                val textEnd = if (idx + 1 < matches.size) matches[idx + 1].range.first else rawLine.length
                val segEnd = if (idx + 1 < matches.size) {
                    (parseVttTimestamp(matches[idx + 1].groupValues[1]) ?: fallbackEndMs).coerceAtLeast(segStart + 60L)
                } else {
                    fallbackEndMs.coerceAtLeast(segStart + 120L)
                }
                val segClean = decodeVttEntities(rawLine.substring(textStart, textEnd).replace(Regex("<[^>]+>"), ""))
                if (segClean.isNotBlank()) {
                    val tokens = segClean.split(' ').filter { it.isNotBlank() }
                    val step = ((segEnd - segStart).coerceAtLeast(tokens.size * 50L)) / tokens.size.coerceAtLeast(1)
                    tokens.forEachIndexed { wIdx, tok ->
                        val ws = segStart + (wIdx * step)
                        val we = if (wIdx == tokens.lastIndex) segEnd else (ws + step)
                        out.add(SyncWord(tok, ws, we))
                    }
                }
            }
            return out
        }

        val rawCues = mutableListOf<RawVttCue>()
        val timeRegex = Regex("""(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}\s*-->\s*(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}""")
        val lines = rawVtt.replace("\r\n", "\n").split("\n")
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (timeRegex.containsMatchIn(line)) {
                val parts = line.split("-->")
                val startMs = parseVttTimestamp(parts.getOrNull(0)?.trim()?.substringBefore(" ") ?: "")
                val endMs = parseVttTimestamp(parts.getOrNull(1)?.trim()?.substringBefore(" ") ?: "")
                i++
                val cueLines = mutableListOf<String>()
                val cueWords = mutableListOf<SyncWord>()
                while (i < lines.size && lines[i].isNotBlank()) {
                    val rawLine = lines[i]
                    val clean = decodeVttEntities(rawLine.replace(Regex("<[^>]+>"), ""))
                    if (clean.isNotBlank()) {
                        cueLines.add(clean)
                        if (startMs != null && endMs != null) {
                            cueWords.addAll(extractWordsFromRawLine(rawLine, startMs, maxOf(endMs, startMs + 250L)))
                        }
                    }
                    i++
                }
                if (startMs != null && endMs != null && cueLines.isNotEmpty()) {
                    rawCues.add(RawVttCue(startMs, maxOf(endMs, startMs + 200L), cueLines, cueWords))
                }
            }
            i++
        }
        if (rawCues.isEmpty()) return emptyList()

        // Step 1: Strip YouTube rolling 2-line duplicates, flash transitions & word overlap
        fun splitLineIntoSingleLineChunks(
            text: String,
            startMs: Long,
            endMs: Long,
            words: List<SyncWord>,
            maxChars: Int = 40
        ): List<SyncLine> {
            val trimmed = text.trim()
            if (trimmed.isBlank()) return emptyList()
            if (trimmed.length <= maxChars) {
                return listOf(SyncLine(text = trimmed, startMs = startMs, endMs = endMs, words = words))
            }
            if (words.isNotEmpty()) {
                val chunks = mutableListOf<SyncLine>()
                val curWords = mutableListOf<SyncWord>()
                var curLen = 0
                for (w in words) {
                    val addLen = if (curWords.isEmpty()) w.text.length else w.text.length + 1
                    val curEndsClause = curWords.lastOrNull()?.text?.lastOrNull() in setOf('.', '?', '!', '।', ',', ';', ':')
                    if (curWords.isNotEmpty() && (curLen + addLen > maxChars || (curLen >= 18 && curEndsClause))) {
                        chunks.add(
                            SyncLine(
                                text = curWords.joinToString(" ") { it.text },
                                startMs = curWords.first().startMs,
                                endMs = curWords.last().endMs.coerceAtLeast(curWords.first().startMs + 150L),
                                words = curWords.toList()
                            )
                        )
                        curWords.clear()
                        curLen = 0
                    }
                    curWords.add(w)
                    curLen += if (curWords.size == 1) w.text.length else w.text.length + 1
                }
                if (curWords.isNotEmpty()) {
                    chunks.add(
                        SyncLine(
                            text = curWords.joinToString(" ") { it.text },
                            startMs = curWords.first().startMs,
                            endMs = curWords.last().endMs.coerceAtLeast(curWords.first().startMs + 150L),
                            words = curWords.toList()
                        )
                    )
                }
                if (chunks.isNotEmpty()) return chunks
            }

            // Proportional word-boundary chunking when no inline word timings exist
            val tokens = trimmed.split(' ').filter { it.isNotBlank() }
            if (tokens.isEmpty()) return emptyList()
            val textChunks = mutableListOf<String>()
            val cur = StringBuilder()
            for (tok in tokens) {
                val addLen = if (cur.isEmpty()) tok.length else tok.length + 1
                val curStr = cur.toString()
                val endsClause = curStr.lastOrNull() in setOf('.', '?', '!', '।', ',', ';', ':')
                if (cur.isNotEmpty() && (cur.length + addLen > maxChars || (cur.length >= 18 && endsClause))) {
                    textChunks.add(curStr)
                    cur.clear()
                }
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(tok)
            }
            if (cur.isNotEmpty()) textChunks.add(cur.toString())

            val totalChars = textChunks.sumOf { it.length.coerceAtLeast(1) }.toDouble()
            val span = (endMs - startMs).coerceAtLeast(textChunks.size * 250L).toDouble()
            var cursor = startMs.toDouble()
            return textChunks.mapIndexed { idx, chunk ->
                val share = (chunk.length.coerceAtLeast(1) / totalChars) * span
                val s = cursor.toLong()
                val e = if (idx == textChunks.lastIndex) maxOf(endMs, s + 200L) else (cursor + share).toLong()
                cursor += share
                SyncLine(text = chunk, startMs = s, endMs = e)
            }
        }

        val deduplicated = mutableListOf<SyncLine>()
        val recentWords = ArrayDeque<String>()
        var lastFullNorm = ""
        for (cue in rawCues) {
            // Skip tiny flash transition cues that just repeat the adjacent text
            val joined = cue.lines.joinToString(" ").trim()
            val joinedNorm = joined.lowercase()
            if (joinedNorm == lastFullNorm) continue

            // Drop leading lines inside a 2-line rolling cue that repeat what was just emitted
            val filteredCueLines = cue.lines.dropWhile { l ->
                val n = l.lowercase()
                n == lastFullNorm || lastFullNorm.endsWith(n)
            }.ifEmpty { cue.lines }
            val candidateText = filteredCueLines.joinToString(" ").trim()
            val candidateWords = candidateText.split(' ').filter { it.isNotBlank() }
            if (candidateWords.isEmpty()) continue

            // Find exact trailing/leading word overlap against recent words (up to 16 words back)
            val recentList = recentWords.toList()
            val maxOverlap = minOf(recentList.size, candidateWords.size)
            var overlapCount = 0
            for (k in maxOverlap downTo 1) {
                var matches = true
                for (j in 0 until k) {
                    if (!recentList[recentList.size - k + j].equals(candidateWords[j], ignoreCase = true)) {
                        matches = false
                        break
                    }
                }
                if (matches) {
                    overlapCount = k
                    break
                }
            }
            if (overlapCount == candidateWords.size) {
                lastFullNorm = joinedNorm
                continue
            }

            val novelWordsText = candidateWords.drop(overlapCount).joinToString(" ")
            val novelWords = if (overlapCount > 0 && cue.words.size >= candidateWords.size) {
                cue.words.takeLast(candidateWords.size - overlapCount)
            } else if (overlapCount == 0) {
                cue.words
            } else emptyList()

            val effectiveStart = if (novelWords.isNotEmpty()) novelWords.first().startMs else cue.startMs
            val effectiveEnd = maxOf(cue.endMs, effectiveStart + 250L)

            val chunks = splitLineIntoSingleLineChunks(
                text = novelWordsText,
                startMs = effectiveStart,
                endMs = effectiveEnd,
                words = novelWords
            )
            deduplicated.addAll(chunks)

            lastFullNorm = joinedNorm
            candidateWords.drop(overlapCount).forEach { w ->
                recentWords.addLast(w)
                if (recentWords.size > 24) recentWords.removeFirst()
            }
        }

        // Clamp overlapping end times so consecutive cues transition cleanly right on cue
        for (idx in 0 until deduplicated.lastIndex) {
            val cur = deduplicated[idx]
            val next = deduplicated[idx + 1]
            if (cur.endMs > next.startMs) {
                deduplicated[idx] = cur.copy(endMs = maxOf(cur.startMs + 80L, next.startMs))
            }
        }
        return deduplicated
    }

    private fun parseVttTimestamp(ts: String): Long? {
        val clean = ts.replace(',', '.')
        val secParts = clean.split(".")
        val ms = secParts.getOrNull(1)?.take(3)?.padEnd(3, '0')?.toLongOrNull() ?: 0L
        val hms = secParts.getOrNull(0)?.split(":")?.mapNotNull { it.toLongOrNull() } ?: return null
        val totalSec = when (hms.size) {
            3 -> hms[0] * 3600 + hms[1] * 60 + hms[2]
            2 -> hms[0] * 60 + hms[1]
            else -> return null
        }
        return totalSec * 1000L + ms
    }

    internal fun buildUniversalTranscript(
        slug: String,
        rawText: String,
        durationMs: Long
    ): SyncedTranscript {
        // Split paragraphs and sentences across Hindi (।) and English (. ? !)
        val rawSegments = rawText
            .replace("\r\n", "\n")
            .split(Regex("(?<=[।.!?])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // Merge tiny fragments so every line is comfortable to read while listening
        val merged = mutableListOf<String>()
        var buffer = StringBuilder()
        for (seg in rawSegments) {
            if (buffer.isEmpty()) {
                buffer.append(seg)
            } else if (buffer.length + seg.length < 95) {
                buffer.append(" ").append(seg)
            } else {
                merged.add(buffer.toString())
                buffer = StringBuilder(seg)
            }
        }
        if (buffer.isNotEmpty()) merged.add(buffer.toString())

        if (merged.isEmpty()) return SyncedTranscript(slug, false, emptyList())

        // Osho talks typically begin after ~25s of intro music/silence on long recordings
        val introOffsetMs = if (durationMs > 300_000L) 25_000L else 0L
        val outroTrimMs = if (durationMs > 300_000L) 20_000L else 0L
        val usableMs = (durationMs - introOffsetMs - outroTrimMs).coerceAtLeast(10_000L)
        val totalChars = merged.sumOf { it.length.coerceAtLeast(1) }.toDouble()

        var cursor = introOffsetMs.toDouble()
        val lines = merged.map { lineText ->
            val share = (lineText.length.coerceAtLeast(1) / totalChars) * usableMs
            val start = cursor.toLong()
            val end = (cursor + share).toLong()
            cursor += share
            SyncLine(text = lineText, startMs = start, endMs = end)
        }

        return SyncedTranscript(
            episodeSlug = slug,
            isWordAligned = false,
            lines = lines,
            provenance = TranscriptProvenance.GENERATED_NOTES
        )
    }
    }
}

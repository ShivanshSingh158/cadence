package com.oshostream.app.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import java.io.EOFException
import java.io.IOException
import kotlin.math.min

/**
 * Pure range-planning and byte-offset estimation utilities for bounded packet streaming.
 */
object PacketRangePlanner {
    const val PACKET_BYTES_WIFI: Long = 512L * 1024L      // 512 KB cache-slot alignment & bounded prewarm cap
    const val STREAM_SLICE_BYTES_WIFI: Long = 2L * 1024L * 1024L // 2 MB HTTP/2 live-stream slice (matches CacheDataSink fragment)
    const val PACKET_BYTES_DATA_SAVER: Long = 256L * 1024L // 256 KB packet on saver/metered
    const val CHAPTER_PACKET_BYTES: Long = 256L * 1024L    // 256 KB instant chapter-start packet
    const val DOWNLOAD_CHUNK_BYTES: Long = 2L * 1024L * 1024L // 2 MB Range bursts for gap fills

    data class SidxSegment(
        val index: Int,
        val startMs: Long,
        val durationMs: Long,
        val startByte: Long,
        val sizeBytes: Long
    )

    private val YT_ITAG_REGEX = Regex("[?&]itag=(\\d+)")

    /**
     * Bounds any open-ended (`C.LENGTH_UNSET`) or oversized upstream HTTP request to [maxPacketBytes]
     * so CDNs treat it as a segmented DASH/chunk fetch rather than an engagement-throttled full GET.
     */
    fun computeSliceLength(requestedLength: Long, maxPacketBytes: Long): Long {
        val safeMax = maxPacketBytes.coerceAtLeast(64L * 1024L)
        return when {
            requestedLength == C.LENGTH_UNSET.toLong() || requestedLength <= 0L -> safeMax
            requestedLength > safeMax -> safeMax
            else -> requestedLength
        }
    }

    /**
     * Aligns an arbitrary byte offset downward to the start of its owning [packetSizeBytes] slot
     * so adjacent seeks coalesce onto shared sparse cache boundaries.
     */
    fun alignToPacketBoundary(byteOffset: Long, packetSizeBytes: Long = PACKET_BYTES_WIFI): Long {
        val safeOffset = byteOffset.coerceAtLeast(0L)
        val safePacket = packetSizeBytes.coerceAtLeast(1L)
        return (safeOffset / safePacket) * safePacket
    }

    /**
     * Estimates a safe byte offset corresponding to [positionMs] within a spoken track for predictive
     * pre-warming when no in-memory `sidx` map has been parsed yet.
     */
    fun estimateByteOffsetForPosition(
        positionMs: Long,
        durationMs: Long,
        bitrateBps: Int,
        minStartByte: Long = 0L,
        totalLengthBytes: Long = -1L
    ): Long {
        val clampedPosMs = positionMs.coerceAtLeast(0L)
        if (clampedPosMs == 0L) return minStartByte.coerceAtLeast(0L)

        val estimatedFromTotal = if (totalLengthBytes > 0L && durationMs > 0L) {
            val frac = (clampedPosMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 0.995)
            (totalLengthBytes.toDouble() * frac).toLong()
        } else {
            -1L
        }

        val estimated = if (estimatedFromTotal >= 0L) {
            estimatedFromTotal
        } else {
            val safeBitrate = bitrateBps.takeIf { it > 0 } ?: 128_000
            // 8 bits per byte; divide by 1000 for ms -> seconds
            ((clampedPosMs.toDouble() / 1000.0) * (safeBitrate.toDouble() / 8.0)).toLong()
        }
        return estimated.coerceAtLeast(minStartByte.coerceAtLeast(0L))
    }

    /**
     * Parses an ISO BMFF `sidx` box from [headerBytes] (starting at [bufferFileOffset] in the
     * remote stream) into exact segment start timestamps & byte offsets for zero-miss chapter warming.
     */
    fun parseMp4SidxBox(
        headerBytes: ByteArray,
        bufferFileOffset: Long = 0L,
        expectedSidxFileOffset: Long = -1L
    ): List<SidxSegment> {
        if (headerBytes.size < 32) return emptyList()
        val startGuess = if (expectedSidxFileOffset >= bufferFileOffset) {
            (expectedSidxFileOffset - bufferFileOffset).toInt()
        } else 0
        val boxStart = when {
            isSidxBoxAt(headerBytes, startGuess) -> startGuess
            else -> (0..(headerBytes.size - 8)).firstOrNull { isSidxBoxAt(headerBytes, it) } ?: -1
        }
        if (boxStart < 0 || boxStart + 32 > headerBytes.size) return emptyList()

        val boxSize = readUInt32(headerBytes, boxStart)
        if (boxSize < 32L) return emptyList()
        var pos = boxStart + 8 // skip size + 'sidx'
        val version = headerBytes[pos].toInt() and 0xFF
        pos += 4 // version + flags
        pos += 4 // reference_ID
        if (pos + 4 > headerBytes.size) return emptyList()
        val timescale = readUInt32(headerBytes, pos)
        if (timescale <= 0L) return emptyList()
        pos += 4

        val earliestPts: Long
        val firstOffset: Long
        if (version == 0) {
            if (pos + 8 > headerBytes.size) return emptyList()
            earliestPts = readUInt32(headerBytes, pos)
            firstOffset = readUInt32(headerBytes, pos + 4)
            pos += 8
        } else {
            if (pos + 16 > headerBytes.size) return emptyList()
            earliestPts = readUInt64(headerBytes, pos)
            firstOffset = readUInt64(headerBytes, pos + 8)
            pos += 16
        }

        if (pos + 4 > headerBytes.size) return emptyList()
        pos += 2 // reserved
        val refCount = ((headerBytes[pos].toInt() and 0xFF) shl 8) or (headerBytes[pos + 1].toInt() and 0xFF)
        pos += 2
        if (refCount <= 0) return emptyList()

        val result = ArrayList<SidxSegment>(refCount.coerceAtMost(2048))
        var cursorByte = bufferFileOffset + boxStart.toLong() + boxSize + firstOffset
        var cursorPts = earliestPts
        for (idx in 0 until refCount.coerceAtMost(4096)) {
            if (pos + 12 > headerBytes.size) break
            val refWord = readUInt32(headerBytes, pos)
            val refType = (refWord ushr 31) and 1L
            val refSize = refWord and 0x7FFF_FFFFL
            val subDur = readUInt32(headerBytes, pos + 4)
            pos += 12
            if (refType == 0L && refSize > 0L) {
                val startMs = (cursorPts * 1000L) / timescale
                val durMs = (subDur * 1000L) / timescale
                result.add(
                    SidxSegment(
                        index = result.size,
                        startMs = startMs,
                        durationMs = durMs,
                        startByte = cursorByte,
                        sizeBytes = refSize
                    )
                )
                cursorByte += refSize
                cursorPts += subDur
            }
        }
        return result
    }

    /**
     * Resolves the exact [SidxSegment] start byte when available (so ExoPlayer DASH hits disk 100%
     * on chapter taps), or falls back cleanly to bitrate/duration byte offset estimation.
     */
    fun resolveByteOffsetForChapter(
        chapterStartMs: Long,
        durationMs: Long,
        bitrateBps: Int,
        minStartByte: Long = 0L,
        sidxSegments: List<SidxSegment> = emptyList(),
        totalLengthBytes: Long = -1L
    ): Long {
        val clampedMs = chapterStartMs.coerceAtLeast(0L)
        if (clampedMs <= 1000L) return 0L
        if (sidxSegments.isNotEmpty()) {
            val idx = sidxSegments.indexOfLast { it.startMs <= clampedMs }.coerceAtLeast(0)
            return sidxSegments[idx].startByte.coerceAtLeast(minStartByte.coerceAtLeast(0L))
        }
        val est = estimateByteOffsetForPosition(
            positionMs = clampedMs,
            durationMs = durationMs,
            bitrateBps = bitrateBps,
            minStartByte = minStartByte,
            totalLengthBytes = totalLengthBytes
        )
        return alignToPacketBoundary(est, CHAPTER_PACKET_BYTES)
    }

    /**
     * Stable byte-stream identity across rotated CDN signed query params (e.g. YouTube `itag=140`).
     */
    fun extractStreamSignature(url: String, fallbackKey: String = ""): String {
        val itag = YT_ITAG_REGEX.find(url)?.groupValues?.getOrNull(1)
        if (!itag.isNullOrBlank()) return "itag:$itag"
        val clean = url.substringBefore('?').substringBefore('#')
        return if (clean.isNotBlank()) "url:$clean" else fallbackKey
    }

    /**
     * Guards cache-to-download promotion so 48 kbps Data Saver cached packets never mix with 128 kbps
     * HQ download bytes.
     */
    fun isStreamSignatureCompatible(
        cachedSignature: String?,
        targetSignature: String?,
        cachedContentLength: Long,
        remoteContentLength: Long
    ): Boolean {
        if (!cachedSignature.isNullOrBlank() && !targetSignature.isNullOrBlank() &&
            cachedSignature != targetSignature
        ) {
            return false
        }
        if (cachedContentLength > 0L && remoteContentLength > 0L &&
            cachedContentLength != remoteContentLength
        ) {
            return false
        }
        return true
    }

    private fun isSidxBoxAt(bytes: ByteArray, offset: Int): Boolean {
        if (offset < 0 || offset + 8 > bytes.size) return false
        return bytes[offset + 4] == 's'.code.toByte() &&
            bytes[offset + 5] == 'i'.code.toByte() &&
            bytes[offset + 6] == 'd'.code.toByte() &&
            bytes[offset + 7] == 'x'.code.toByte()
    }

    private fun readUInt32(bytes: ByteArray, offset: Int): Long {
        return ((bytes[offset].toLong() and 0xFFL) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 8) or
            (bytes[offset + 3].toLong() and 0xFFL)
    }

    private fun readUInt64(bytes: ByteArray, offset: Int): Long {
        return (readUInt32(bytes, offset) shl 32) or readUInt32(bytes, offset + 4)
    }

    /**
     * Returns true when an upstream slice ended with 0 bytes delivered while `Content-Range`
     * already established more bytes exist and the caller still expects data.
     */
    fun isUnexpectedPrematureEof(
        bytesReadInSlice: Long,
        nextReadPosition: Long,
        knownTotalStreamLength: Long,
        totalRemainingRequested: Long
    ): Boolean {
        val callerWantsMore = totalRemainingRequested == C.LENGTH_UNSET.toLong() || totalRemainingRequested > 0L
        val knownMoreRemains = knownTotalStreamLength > 0L && nextReadPosition < knownTotalStreamLength
        return callerWantsMore && knownMoreRemains && bytesReadInSlice <= 0L
    }

    /**
     * Returns true when either the current Range slice completed cleanly OR `Content-Range` shows
     * upstream bytes remain after an early socket close with partial bytes already delivered.
     */
    fun shouldChainNextSlice(
        bytesReadInSlice: Long,
        sliceLength: Long,
        nextReadPosition: Long,
        knownTotalStreamLength: Long,
        totalRemainingRequested: Long
    ): Boolean {
        val callerWantsMore = totalRemainingRequested == C.LENGTH_UNSET.toLong() || totalRemainingRequested > 0L
        if (!callerWantsMore) return false
        val knownMoreRemains = knownTotalStreamLength > 0L && nextReadPosition < knownTotalStreamLength
        return bytesReadInSlice >= sliceLength || (knownMoreRemains && bytesReadInSlice > 0L)
    }
}

/**
 * Slices open-ended or multi-megabyte HTTP(S) progressive reads into fixed 256-512 KB HTTP `Range`
 * packet bursts over a shared keep-alive upstream [DataSource].
 *
 * Non-HTTP/HTTPS schemes (`file:`, `content:`, `data:`, `asset:`) bypass slicing directly.
 */
@OptIn(UnstableApi::class)
class BoundedRangeDataSource(
    private val upstream: DataSource,
    private val packetSizeBytesProvider: () -> Long
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val packetSizeBytesProvider: () -> Long = { PacketRangePlanner.PACKET_BYTES_WIFI }
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return BoundedRangeDataSource(upstreamFactory.createDataSource(), packetSizeBytesProvider)
        }
    }

    private var rootSpec: DataSpec? = null
    private var upstreamOpened = false
    private var bypassMode = false
    private var nextReadPosition = 0L
    private var totalRemainingRequested = C.LENGTH_UNSET.toLong()
    private var knownTotalStreamLength = C.LENGTH_UNSET.toLong()
    private var currentSliceRemaining = C.LENGTH_UNSET.toLong()
    private var currentSliceLength = 0L
    private var bytesReadInCurrentSlice = 0L
    private var lastReportedUri: Uri? = null

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
        val scheme = dataSpec.uri.scheme?.lowercase()
        rootSpec = dataSpec
        lastReportedUri = dataSpec.uri
        knownTotalStreamLength = C.LENGTH_UNSET.toLong()
        transferInitializing(dataSpec)

        if (scheme != "http" && scheme != "https") {
            bypassMode = true
            val len = upstream.open(dataSpec)
            upstreamOpened = true
            lastReportedUri = upstream.uri ?: dataSpec.uri
            transferStarted(dataSpec)
            return len
        }

        bypassMode = false
        nextReadPosition = dataSpec.position.coerceAtLeast(0L)
        totalRemainingRequested = dataSpec.length

        // Small bounded reads (e.g., DASH init/sidx segments <= packet size) OR bounded DASH video
        // segments (<= 4 MB) pass through natively in a single HTTP/2 read for crisp 1080p+/VP9 throughput.
        val maxPacket = packetSizeBytesProvider().coerceAtLeast(64L * 1024L)
        val isBoundedDashVideo = dataSpec.length != C.LENGTH_UNSET.toLong() &&
            ExoCacheProvider.isUncachedVideoUrl(dataSpec.uri.toString()) &&
            dataSpec.length <= 4L * 1024L * 1024L
        if ((dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length <= maxPacket) || isBoundedDashVideo) {
            bypassMode = true
            val len = upstream.open(dataSpec)
            upstreamOpened = true
            lastReportedUri = upstream.uri ?: dataSpec.uri
            transferStarted(dataSpec)
            return len
        }

        val knownTotalLength = openNextSlice(isInitialSlice = true)
        transferStarted(dataSpec)
        return knownTotalLength
    }

    @Throws(IOException::class)
    private fun openNextSlice(isInitialSlice: Boolean): Long {
        closeUpstreamQuietly()
        val base = rootSpec ?: throw IOException("BoundedRangeDataSource opened without DataSpec")
        val maxPacket = packetSizeBytesProvider().coerceAtLeast(64L * 1024L)
        val sliceLen = PacketRangePlanner.computeSliceLength(totalRemainingRequested, maxPacket)
        val sliceSpec = base.buildUpon()
            .setPosition(nextReadPosition)
            .setLength(sliceLen)
            .build()

        val openedLen = upstream.open(sliceSpec)
        upstreamOpened = true
        lastReportedUri = upstream.uri ?: sliceSpec.uri
        currentSliceLength = sliceLen
        bytesReadInCurrentSlice = 0L
        currentSliceRemaining = if (openedLen == C.LENGTH_UNSET.toLong()) sliceLen else openedLen

        if (!isInitialSlice) return C.LENGTH_UNSET.toLong()

        // Preserve exact C.LENGTH_UNSET or parsed total Content-Range / requested bounds for extractors.
        if (totalRemainingRequested != C.LENGTH_UNSET.toLong()) {
            return totalRemainingRequested
        }
        val contentRangeTotal = parseContentRangeTotalLength(upstream.responseHeaders)
        if (contentRangeTotal != null && contentRangeTotal > 0L) {
            knownTotalStreamLength = contentRangeTotal
        }
        return if (contentRangeTotal != null && contentRangeTotal > nextReadPosition) {
            contentRangeTotal - nextReadPosition
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bypassMode) {
            val read = upstream.read(buffer, offset, length)
            if (read > 0) bytesTransferred(read)
            return read
        }

        if (totalRemainingRequested == 0L) {
            return C.RESULT_END_OF_INPUT
        }

        var totalRead = upstream.read(buffer, offset, length)
        if (totalRead > 0) {
            nextReadPosition += totalRead
            bytesReadInCurrentSlice += totalRead
            if (currentSliceRemaining != C.LENGTH_UNSET.toLong()) {
                currentSliceRemaining = (currentSliceRemaining - totalRead).coerceAtLeast(0L)
            }
            if (totalRemainingRequested != C.LENGTH_UNSET.toLong()) {
                totalRemainingRequested = (totalRemainingRequested - totalRead).coerceAtLeast(0L)
            }
            bytesTransferred(totalRead)
            return totalRead
        }

        // Known EOF reached without issuing an out-of-range HTTP request.
        if (knownTotalStreamLength > 0L && nextReadPosition >= knownTotalStreamLength) {
            return C.RESULT_END_OF_INPUT
        }

        if (PacketRangePlanner.isUnexpectedPrematureEof(
                bytesReadInSlice = bytesReadInCurrentSlice,
                nextReadPosition = nextReadPosition,
                knownTotalStreamLength = knownTotalStreamLength,
                totalRemainingRequested = totalRemainingRequested
            )
        ) {
            throw IOException("Unexpected EOF at $nextReadPosition / $knownTotalStreamLength")
        }

        // Reached EOF of this slice: chain the next packet when either the full slice completed
        // OR Content-Range told us more upstream bytes remain after an early socket close.
        if (PacketRangePlanner.shouldChainNextSlice(
                bytesReadInSlice = bytesReadInCurrentSlice,
                sliceLength = currentSliceLength,
                nextReadPosition = nextReadPosition,
                knownTotalStreamLength = knownTotalStreamLength,
                totalRemainingRequested = totalRemainingRequested
            )
        ) {
            return try {
                openNextSlice(isInitialSlice = false)
                val nextRead = upstream.read(buffer, offset, length)
                if (nextRead > 0) {
                    nextReadPosition += nextRead
                    bytesReadInCurrentSlice += nextRead
                    if (currentSliceRemaining != C.LENGTH_UNSET.toLong()) {
                        currentSliceRemaining = (currentSliceRemaining - nextRead).coerceAtLeast(0L)
                    }
                    if (totalRemainingRequested != C.LENGTH_UNSET.toLong()) {
                        totalRemainingRequested = (totalRemainingRequested - nextRead).coerceAtLeast(0L)
                    }
                    bytesTransferred(nextRead)
                }
                nextRead
            } catch (_: EOFException) {
                C.RESULT_END_OF_INPUT
            } catch (httpErr: HttpDataSource.InvalidResponseCodeException) {
                if (httpErr.responseCode == 416) C.RESULT_END_OF_INPUT else throw httpErr
            }
        }
        return C.RESULT_END_OF_INPUT
    }

    override fun getUri(): Uri? = lastReportedUri ?: rootSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    @Throws(IOException::class)
    override fun close() {
        rootSpec = null
        lastReportedUri = null
        try {
            closeUpstreamQuietly()
        } finally {
            transferEnded()
        }
    }

    private fun closeUpstreamQuietly() {
        if (upstreamOpened) {
            upstreamOpened = false
            runCatching { upstream.close() }
        }
    }

    companion object {
        internal fun parseContentRangeTotalLength(headers: Map<String, List<String>>): Long? {
            val raw = headers.entries.firstOrNull {
                it.key.equals("Content-Range", ignoreCase = true)
            }?.value?.firstOrNull() ?: return null
            val slashIdx = raw.lastIndexOf('/')
            if (slashIdx < 0 || slashIdx >= raw.lastIndex) return null
            val totalPart = raw.substring(slashIdx + 1).trim()
            if (totalPart == "*") return null
            return totalPart.toLongOrNull()
        }
    }
}

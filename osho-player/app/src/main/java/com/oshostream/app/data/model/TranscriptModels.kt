package com.oshostream.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
data class SyncWord(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

@Serializable
@Immutable
data class SyncLine(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val words: List<SyncWord> = emptyList()
)

@Serializable
enum class TranscriptProvenance {
    WORD_ALIGNED,
    OFFICIAL_CAPTIONS,
    GENERATED_NOTES;

    val badgeLabel: String
        get() = when (this) {
            WORD_ALIGNED -> "Transcript"
            OFFICIAL_CAPTIONS -> "Official captions"
            GENERATED_NOTES -> "Generated notes"
        }

    val isVerified: Boolean
        get() = this != GENERATED_NOTES
}

@Serializable
@Immutable
data class SyncedTranscript(
    val episodeSlug: String,
    val isWordAligned: Boolean,
    val lines: List<SyncLine>,
    val provenance: TranscriptProvenance = if (isWordAligned) {
        TranscriptProvenance.WORD_ALIGNED
    } else {
        TranscriptProvenance.GENERATED_NOTES
    }
)

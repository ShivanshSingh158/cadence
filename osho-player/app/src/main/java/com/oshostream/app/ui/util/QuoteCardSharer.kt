package com.oshostream.app.ui.util

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Legacy helper preserved for compatibility; delegates to [ShareCardExporter].
 */
object QuoteCardSharer {

    fun shareQuoteImage(
        context: Context,
        quote: String,
        episodeTitle: String,
        seriesTitle: String,
        accentTopHex: Int = 0xFF161818.toInt(),
        accentGlowHex: Int = 0xFF5EEAD4.toInt(),
        creatorName: String = "Cadence",
        shareUrl: String? = null
    ) {
        val target = ShareTarget.EpisodeTarget(
            episodeSlug = "quote",
            seriesSlug = "",
            title = episodeTitle,
            creator = creatorName.ifBlank { seriesTitle }.ifBlank { "Cadence" },
            imageUrl = null,
            sourceType = com.oshostream.app.data.model.ContentSource.OSHO_WORLD,
            initialQuoteSnippet = quote
        )
        CoroutineScope(Dispatchers.Main).launch {
            ShareCardExporter.shareVisualCard(
                context = context,
                target = target,
                mode = ShareCardMode.QUOTE,
                theme = ShareCardTheme.ARTWORK,
                aspect = ShareCardAspect.SQUARE,
                shortUrl = shareUrl ?: ShareLinkBuilder.shareBaseUrl(),
                includeTimestamp = false,
                customTopHex = accentTopHex,
                customBottomHex = 0xFF0B0C0C.toInt()
            )
        }
    }
}

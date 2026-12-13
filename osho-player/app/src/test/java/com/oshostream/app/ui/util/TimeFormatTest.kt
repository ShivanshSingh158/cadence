package com.oshostream.app.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {

    @Test
    fun formatDuration_handlesZeroMinutesAndHours() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("0:00", formatDuration(-500L))
        assertEquals("0:45", formatDuration(45_000L))
        assertEquals("9:05", formatDuration(545_000L))
        assertEquals("1:02:03", formatDuration(3_723_000L))
    }

    @Test
    fun formatRemaining_formatsMinutesHoursAndSubMinute() {
        assertEquals("", formatRemaining(0L, 0L))
        assertEquals("< 1m left", formatRemaining(580_000L, 600_000L))
        assertEquals("15m left", formatRemaining(300_000L, 1_200_000L))
        assertEquals("1h 30m left", formatRemaining(0L, 5_400_000L))
    }

    @Test
    fun formatMediaDuration_usesOneCompactGrammar() {
        assertEquals("<1m", formatMediaDuration(durationMs = 30_000L))
        assertEquals("35m", formatMediaDuration("35:17"))
        assertEquals("35m", formatMediaDuration(durationMs = 2_117_000L))
        assertEquals("1h 25m", formatMediaDuration("01:25:27"))
        assertEquals("1h 25m", formatMediaDuration(durationMs = 5_127_000L))
        assertEquals("Live", formatMediaDuration(" live "))
        assertEquals("", formatMediaDuration())
    }

    @Test
    fun formatSmartEpisodeDate_omitsCurrentYearAndKeepsPriorYears() {
        assertEquals("", formatSmartEpisodeDate("", currentYear = 2026))
        assertEquals("3 Jan", formatSmartEpisodeDate("03 Jan 2026", currentYear = 2026))
        assertEquals("5 Dec", formatSmartEpisodeDate("5 Dec 2026", currentYear = 2026))
        assertEquals("5 Dec", formatSmartEpisodeDate("2026-12-05", currentYear = 2026))
        assertEquals("3 Nov 2025", formatSmartEpisodeDate("3 Nov 2025", currentYear = 2026))
        assertEquals("20 Dec 2025", formatSmartEpisodeDate("2025-12-20", currentYear = 2026))
        assertEquals("3 Jan", formatSmartEpisodeDate("03 Jan", currentYear = 2026))
        assertEquals("Related", formatSmartEpisodeDate("Related", currentYear = 2026))
    }

    @Test
    fun cleanEditorialTitle_stripsRangeAndParentheticalDuplicatesCleanly() {
        assertEquals(
            "Adhyatam Upanishad 01",
            cleanEditorialTitle("Adhyatam Upanishad (अध्यात्म उपनिषद्) 01")
        )
        assertEquals(
            "Adhyatam Upanishad",
            cleanEditorialTitle("Adhyatam Upanishad (अध्यात्म उपनिषद्) # 1-17")
        )
        assertEquals(
            "Raj Yoga",
            cleanEditorialTitle("Raj Yoga [Full Audiobook] #osho #yoga")
        )
        assertEquals(
            "मैं कौन हूँ?",
            cleanEditorialTitle("मैं कौन हूँ?")
        )
        assertEquals(
            "I Don't Want a Baby Now... But Will I Regret It Later?",
            cleanEditorialTitle("I Don't Want a Baby Now... But Will I Regret It Later? || Acharya Prashant (2024)")
        )
        assertEquals(
            "Why We Fear Silence",
            cleanEditorialTitle("Why We Fear Silence | Official Video (20")
        )
    }

    @Test
    fun cleanEpisodeNotes_normalizesAllCapsAndTrimsPromoUrls() {
        val rawOsho = "THE SAGE SANKRITI ONCE VISITED ADITYALOK. AND BOWING TO HIM HE WORSHIPPED."
        assertEquals(
            "The sage sankriti once visited adityalok. And bowing to him he worshipped.",
            cleanEpisodeNotes(rawOsho)
        )
        val rawYoutube = """
            Practical insight on relationships.
            Join Live Sessions: https://acharyaprashant.org/en/join-live
            Another thoughtful point &amp; closing remark.
        """.trimIndent()
        assertEquals(
            "Practical insight on relationships.\n\nAnother thoughtful point & closing remark.",
            cleanEpisodeNotes(rawYoutube)
        )
        val rawHindiPromoAndTimestamps = """
            📚 आचार्य प्रशांत की पुस्तकें पढ़ना चाहते हैं?
            📲 आचार्य प्रशांत की मोबाइल ऐप डाउनलोड करें:
            00:00 Intro
            01:20 बच्चे की सही परवरिश कैसे करें?
            सच्ची समझ पर एक गहरा संवाद।
        """.trimIndent()
        assertEquals(
            "सच्ची समझ पर एक गहरा संवाद।",
            cleanEpisodeNotes(rawHindiPromoAndTimestamps)
        )
    }

    @Test
    fun formatNonRepeatingSubtitle_suppressesEchoingSeriesTitles() {
        assertEquals(
            "2:03:42",
            formatNonRepeatingSubtitle(
                "Vedanta Seven Steps to Samadhi 01",
                "Vedanta Seven Steps to Samadhi",
                "Osho",
                "2:03:42"
            )
        )
        assertEquals(
            "Osho",
            formatNonRepeatingSubtitle(
                "The Rebellious Spirit 01",
                "Rebellious Spirit",
                "Osho"
            )
        )
        assertEquals(
            "Stoic Lens • 37:51",
            formatNonRepeatingSubtitle(
                "8 Stoic Rules to Take Back Control",
                "Stoic Lens",
                "Podcast",
                "37:51"
            )
        )
    }

    @Test
    fun cleanEpisodeNotes_stripsTelegramAndInlinePromoUrls() {
        val raw = """
            Join our Telegram channel for updates
            Deep reflection on the Art of Listening.
            00:00 Intro
            12:30 Awareness
        """.trimIndent()
        assertEquals("Deep reflection on the Art of Listening.", cleanEpisodeNotes(raw))
    }
}

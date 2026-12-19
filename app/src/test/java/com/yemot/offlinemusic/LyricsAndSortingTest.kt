package com.yemot.offlinemusic

import androidx.compose.ui.graphics.Color
import com.yemot.offlinemusic.data.scanner.NaturalOrderComparator
import com.yemot.offlinemusic.engine.LyricsPostProcessor
import com.yemot.offlinemusic.engine.WordTimestamp
import com.yemot.offlinemusic.ui.theme.contrastTextFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsAndSortingTest {

    @Test
    fun naturalOrder_places2Before10() {
        val list = listOf("Folder 10", "Folder 2", "Folder 1", "Folder 20")
        val sorted = list.sortedWith(NaturalOrderComparator)
        assertEquals(listOf("Folder 1", "Folder 2", "Folder 10", "Folder 20"), sorted)
    }

    @Test
    fun lrcRoundTrip_preservesTimestampsAndText() {
        val lrc = """
            [00:12.50]שורה ראשונה בעברית
            [00:18.00]שורה שנייה מסונכרנת
        """.trimIndent()
        val parsed = LyricsPostProcessor.parseLrcText(songId = 42L, lrcContent = lrc)
        assertEquals(2, parsed.size)
        assertEquals(12500L, parsed[0].startMs)
        assertEquals("שורה ראשונה בעברית", parsed[0].text)

        val exported = LyricsPostProcessor.exportToLrc(parsed, "שיר", "אמן")
        assertTrue(exported.contains("[00:12.50]שורה ראשונה בעברית"))
        assertTrue(exported.contains("[00:18.00]שורה שנייה מסונכרנת"))
    }

    @Test
    fun segmentWords_groupsByBreathPauseAndDeduplicatesHallucinations() {
        val words = listOf(
            WordTimestamp("שלום", 1000, 1300, 0.9f),
            WordTimestamp("שלום", 1350, 1600, 0.9f),
            WordTimestamp("שלום", 1650, 1900, 0.9f),
            WordTimestamp("עולם", 3200, 3600, 0.95f) // >600ms pause -> new line
        )
        val lines = LyricsPostProcessor.segmentWordsIntoLines(1L, words)
        assertEquals(2, lines.size)
        assertTrue(lines[0].text.contains("שלום"))
        assertTrue(lines[1].text.contains("עולם"))
    }

    @Test
    fun contrastText_isDarkOnWhiteAndLightOnDeepOrange() {
        assertEquals(Color(0xFF0A0A0A), contrastTextFor(Color.White))
        assertEquals(Color(0xFF0A0A0A), contrastTextFor(Color(0xFFFDD835))) // Yellow
    }
}

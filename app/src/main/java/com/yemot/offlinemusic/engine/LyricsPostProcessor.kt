package com.yemot.offlinemusic.engine

import com.yemot.offlinemusic.data.db.LyricLineEntity
import java.io.File
import java.util.Locale

/**
 * Layers 6, 7 & 8: Decoder utilities, Forced Alignment & Line Segmentation,
 * Post-Processing (deduplication, RTL shaping, confidence filtering) & .lrc parser/exporter.
 */
object LyricsPostProcessor {

    private val LRC_LINE_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")
    private val HEBREW_CHAR_REGEX = Regex("""[\u0590-\u05FF]""")

    /**
     * Groups word-level timestamps into readable lyric lines (3-8 words per line, split on breath pauses > 600ms).
     */
    fun segmentWordsIntoLines(
        songId: Long,
        words: List<WordTimestamp>,
        maxWordsPerLine: Int = 7,
        breathPauseMs: Long = 600L
    ): List<LyricLineEntity> {
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<LyricLineEntity>()
        val current = mutableListOf<WordTimestamp>()

        fun flushLine() {
            if (current.isEmpty()) return
            val rawText = current.joinToString(" ") { it.word.trim() }.trim()
            val cleaned = cleanHallucinationsAndFormat(rawText)
            val avgConf = current.map { it.confidence }.average().toFloat()
            if (cleaned.isNotBlank() && avgConf >= 0.25f) {
                lines.add(
                    LyricLineEntity(
                        songId = songId,
                        lineIndex = lines.size,
                        startMs = current.first().startMs,
                        endMs = current.last().endMs,
                        text = cleaned,
                        confidence = avgConf,
                        isManuallyEdited = false
                    )
                )
            }
            current.clear()
        }

        for (w in words) {
            if (current.isNotEmpty()) {
                val gap = w.startMs - current.last().endMs
                if (gap >= breathPauseMs || current.size >= maxWordsPerLine) {
                    flushLine()
                }
            }
            current.add(w)
        }
        flushLine()
        return lines
    }

    /**
     * Removes abnormal consecutive word repetitions (common ASR hallucination on music)
     * and applies RTL mark for Hebrew lines.
     */
    fun cleanHallucinationsAndFormat(raw: String): String {
        val tokens = raw.trim().split(Regex("\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        val deduped = mutableListOf<String>()
        var repeatCount = 0
        for (t in tokens) {
            if (deduped.isNotEmpty() && deduped.last().equals(t, ignoreCase = true)) {
                repeatCount++
                if (repeatCount >= 2) continue // drop 3rd+ consecutive identical hallucinated word
            } else {
                repeatCount = 0
            }
            deduped.add(t)
        }
        val joined = deduped.joinToString(" ")
        return if (HEBREW_CHAR_REGEX.containsMatchIn(joined)) {
            "‏$joined"
        } else {
            joined
        }
    }

    fun parseLrcText(songId: Long, lrcContent: String): List<LyricLineEntity> {
        val parsed = mutableListOf<Pair<Long, String>>()
        for (line in lrcContent.lines()) {
            val match = LRC_LINE_REGEX.matchEntire(line.trim()) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = match.groupValues[3]
            val millis = when (fracStr.length) {
                0 -> 0L
                1 -> fracStr.toLong() * 100L
                2 -> fracStr.toLong() * 10L
                else -> fracStr.take(3).toLong()
            }
            val startMs = (min * 60 + sec) * 1000L + millis
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                parsed.add(startMs to text)
            }
        }
        parsed.sortBy { it.first }
        return parsed.mapIndexed { idx, (startMs, text) ->
            val endMs = parsed.getOrNull(idx + 1)?.first ?: (startMs + 4000L)
            LyricLineEntity(
                songId = songId,
                lineIndex = idx,
                startMs = startMs,
                endMs = endMs,
                text = text,
                confidence = 1.0f,
                isManuallyEdited = false
            )
        }
    }

    fun exportToLrc(lines: List<LyricLineEntity>, title: String, artist: String): String {
        val sb = StringBuilder()
        sb.appendLine("[ti:$title]")
        sb.appendLine("[ar:$artist]")
        sb.appendLine("[by:OfflineMusicPlayer LyricsEngine]")
        for (line in lines.sortedBy { it.startMs }) {
            val totalSec = line.startMs / 1000L
            val min = totalSec / 60L
            val sec = totalSec % 60L
            val cs = (line.startMs % 1000L) / 10L
            val cleanText = line.text.removePrefix("‏")
            sb.appendLine(String.format(Locale.US, "[%02d:%02d.%02d]%s", min, sec, cs, cleanText))
        }
        return sb.toString()
    }

    fun findSidecarLyricsFile(audioFilePath: String): File? {
        if (audioFilePath.isBlank()) return null
        val audioFile = File(audioFilePath)
        val parent = audioFile.parentFile ?: return null
        val base = audioFile.nameWithoutExtension
        val lrc = File(parent, "$base.lrc")
        if (lrc.exists() && lrc.canRead()) return lrc
        val txt = File(parent, "$base.txt")
        if (txt.exists() && txt.canRead()) return txt
        return null
    }
}

package com.apollo.music.core.lyrics

import kotlinx.serialization.Serializable

@Serializable
data class LyricWord(
    val startTimeMs: Long,
    val text: String
)

@Serializable
data class LyricLine(
    val startTimeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val translation: String? = null
)

@Serializable
data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val source: String = "embedded",
    val offsetMs: Long = 0L
) {
    /** Binary-search active line index at [positionMs], or -1 before the first line. */
    fun activeLineIndex(positionMs: Long): Int {
        if (!isSynced || lines.isEmpty()) return -1
        val adjusted = positionMs + offsetMs
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].startTimeMs <= adjusted) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    /** Active word index inside a word-synced line, or -1 if line-level only. */
    fun activeWordIndex(lineIndex: Int, positionMs: Long): Int {
        val line = lines.getOrNull(lineIndex) ?: return -1
        if (line.words.isEmpty()) return -1
        val adjusted = positionMs + offsetMs
        var ans = -1
        for (i in line.words.indices) {
            if (line.words[i].startTimeMs <= adjusted) ans = i else break
        }
        return ans
    }
}

/**
 * Parses standard LRC (`[mm:ss.xx]`), Enhanced word-synced LRC (`<mm:ss.xx>word`),
 * metadata `[offset:ms]`, and plain unsynced lyrics.
 */
object LrcParser {
    private val lineTimestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val wordTimestampRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(raw: String, source: String = "lrc"): ParsedLyrics {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return ParsedLyrics(emptyList(), isSynced = false, source = source)
        }

        var offsetMs = 0L
        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<String>()

        for (rawLine in trimmed.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val offsetMatch = offsetRegex.find(line)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }

            val matches = lineTimestampRegex.findAll(line).toList()
            if (matches.isEmpty()) {
                // Skip non-lyric metadata headers like [ar:Artist]
                if (!line.startsWith("[") || !line.endsWith("]")) {
                    plainLines.add(line)
                }
                continue
            }

            val contentStart = matches.last().range.last + 1
            val contentRaw = line.substring(contentStart).trim()
            val (cleanText, words) = parseEnhancedWords(contentRaw)

            for (match in matches) {
                val timeMs = parseTimestampMs(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues[3]
                )
                syncedLines.add(
                    LyricLine(
                        startTimeMs = timeMs,
                        text = cleanText,
                        words = words
                    )
                )
            }
        }

        if (syncedLines.isNotEmpty()) {
            val sorted = syncedLines.sortedBy { it.startTimeMs }
            return ParsedLyrics(
                lines = sorted,
                isSynced = true,
                source = source,
                offsetMs = offsetMs
            )
        }

        return ParsedLyrics(
            lines = plainLines.mapIndexed { idx, text -> LyricLine(startTimeMs = idx.toLong(), text = text) },
            isSynced = false,
            source = source
        )
    }

    private fun parseEnhancedWords(content: String): Pair<String, List<LyricWord>> {
        val wordMatches = wordTimestampRegex.findAll(content).toList()
        if (wordMatches.isEmpty()) return content to emptyList()

        val words = mutableListOf<LyricWord>()
        val fullText = StringBuilder()

        for (i in wordMatches.indices) {
            val match = wordMatches[i]
            val startMs = parseTimestampMs(
                match.groupValues[1],
                match.groupValues[2],
                match.groupValues[3]
            )
            val textStart = match.range.last + 1
            val textEnd = if (i + 1 < wordMatches.size) wordMatches[i + 1].range.first else content.length
            val token = content.substring(textStart, textEnd).trim()
            if (token.isNotEmpty()) {
                words.add(LyricWord(startTimeMs = startMs, text = token))
                if (fullText.isNotEmpty()) fullText.append(' ')
                fullText.append(token)
            }
        }
        return fullText.toString() to words
    }

    private fun parseTimestampMs(minStr: String, secStr: String, fracStr: String): Long {
        val minutes = minStr.toLongOrNull() ?: 0L
        val seconds = secStr.toLongOrNull() ?: 0L
        val millis = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return minutes * 60_000L + seconds * 1_000L + millis
    }

    fun applyOffset(lines: List<LyricLine>, offsetMs: Long): List<LyricLine> =
        lines.map { line ->
            val shiftedStart = (line.startTimeMs + offsetMs).coerceAtLeast(0L)
            val shiftedWords = line.words.map { w ->
                w.copy(startTimeMs = (w.startTimeMs + offsetMs).coerceAtLeast(0L))
            }
            line.copy(startTimeMs = shiftedStart, words = shiftedWords)
        }

    fun serialize(lines: List<LyricLine>): String =
        lines.joinToString("\n") { line ->
            val totalMs = line.startTimeMs.coerceAtLeast(0L)
            val min = totalMs / 60_000L
            val sec = (totalMs % 60_000L) / 1_000L
            val cs = (totalMs % 1_000L) / 10L
            val mm = min.toString().padStart(2, '0')
            val ss = sec.toString().padStart(2, '0')
            val cc = cs.toString().padStart(2, '0')
            "[$mm:$ss.$cc]${line.text}"
        }
}

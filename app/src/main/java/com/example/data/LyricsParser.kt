package com.example.data

data class LyricLine(
    val text: String,
    val chords: List<PositionedChord> = emptyList()
) {
    val hasChords: Boolean get() = chords.isNotEmpty()
    fun plainText(): String = text
}

data class PositionedChord(
    val chord: String,
    val columnIndex: Int
)

data class SongSection(
    val label: String,
    val shortLabel: String,
    val lines: List<LyricLine>
) {
    fun plainPreview(): String = lines
        .map { it.text.trim() }
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
}

object LyricsParser {
    private val SECTION_HEADER_REGEX = Regex("""^\s*\[([^\]]+)]\s*$""")
    private val INLINE_CHORD_REGEX = Regex("""\[([A-G][#b]?(?:m|maj|min|dim|aug|sus|add|M)?\d?(?:/[A-G][#b]?)?)]""")
    private val CHORD_TOKEN_REGEX = Regex("""^([A-G][#b]?)(.*?)(?:/([A-G][#b]?))?$""")

    private val SHARP_SCALE = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLAT_SCALE = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
    private val FLAT_KEYS = setOf("F", "Bb", "Eb", "Ab", "Db", "Gb", "Dm", "Gm", "Cm", "Fm", "Bbm")

    val AVAILABLE_KEYS = listOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")

    fun parse(rawLyrics: String): List<SongSection> {
        val normalized = rawLyrics.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        val sections = mutableListOf<SongSection>()
        var currentLabel: String? = null
        val currentLines = mutableListOf<LyricLine>()

        fun flush() {
            if (currentLines.isNotEmpty()) {
                val label = currentLabel ?: "Sección ${sections.size + 1}"
                sections.add(
                    SongSection(
                        label = label,
                        shortLabel = abbreviateLabel(label, sections.size + 1),
                        lines = currentLines.toList()
                    )
                )
                currentLines.clear()
            }
        }

        for (rawLine in normalized.split("\n")) {
            val headerMatch = SECTION_HEADER_REGEX.matchEntire(rawLine)
            if (headerMatch != null && !isChordOnlyToken(headerMatch.groupValues[1])) {
                flush()
                currentLabel = headerMatch.groupValues[1].trim()
                continue
            }

            if (rawLine.isBlank()) {
                if (currentLines.isNotEmpty() && currentLabel == null) {
                    flush()
                }
                continue
            }

            currentLines.add(parseLine(rawLine))
        }
        flush()

        return sections
    }

    fun countSections(rawLyrics: String): Int = parse(rawLyrics).size.coerceAtMost(100)

    private fun isChordOnlyToken(content: String): Boolean {
        return INLINE_CHORD_REGEX.matches("[$content]") &&
            !content.equals("Coro", ignoreCase = true) &&
            !content.equals("Final", ignoreCase = true) &&
            !content.equals("Puente", ignoreCase = true) &&
            !content.equals("Intro", ignoreCase = true) &&
            !content.equals("Verso", ignoreCase = true)
    }

    private fun parseLine(rawLine: String): LyricLine {
        val builder = StringBuilder()
        val chords = mutableListOf<PositionedChord>()
        var lastIndex = 0

        for (match in INLINE_CHORD_REGEX.findAll(rawLine)) {
            builder.append(rawLine, lastIndex, match.range.first)
            chords.add(PositionedChord(chord = match.groupValues[1], columnIndex = builder.length))
            lastIndex = match.range.last + 1
        }
        builder.append(rawLine, lastIndex, rawLine.length)

        return LyricLine(text = builder.toString(), chords = chords)
    }

    fun abbreviateLabel(label: String, fallbackIndex: Int): String {
        val trimmed = label.trim()
        val lower = trimmed.lowercase()
        val trailingNum = Regex("""\d+$""").find(trimmed)?.value.orEmpty()
        return when {
            lower.startsWith("estrofa") || lower.startsWith("verso") -> "E${trailingNum.ifEmpty { "" }}".ifEmpty { "E" }
            lower.startsWith("pre-coro") || lower.startsWith("precoro") || lower.startsWith("pre coro") -> "PC$trailingNum"
            lower.startsWith("coro") -> "C$trailingNum"
            lower.startsWith("puente") -> "P$trailingNum"
            lower.startsWith("intro") -> "IN"
            lower.startsWith("final") || lower.startsWith("outro") -> "F"
            lower.startsWith("inter") -> "IT"
            lower.startsWith("tag") -> "T$trailingNum"
            else -> trimmed.take(2).uppercase().ifEmpty { "$fallbackIndex" }
        }
    }

    fun formatChordLine(line: LyricLine, semitones: Int, preferFlats: Boolean): String {
        if (line.chords.isEmpty()) return ""
        val sb = StringBuilder()
        for (item in line.chords) {
            val targetCol = item.columnIndex.coerceAtLeast(sb.length)
            while (sb.length < targetCol) {
                sb.append(' ')
            }
            val transposed = transposeChord(item.chord, semitones, preferFlats)
            sb.append(transposed)
            sb.append(' ')
        }
        return sb.toString().trimEnd()
    }

    fun transposeKey(originalKey: String, semitones: Int): String {
        val clean = originalKey.trim()
        if (clean.isEmpty() || semitones == 0) return clean
        val preferFlats = FLAT_KEYS.contains(clean) || clean.contains('b')
        return transposeChord(clean, semitones, preferFlats)
    }

    fun transposeChord(chord: String, semitones: Int, preferFlats: Boolean = false): String {
        if (semitones == 0) return chord
        val match = CHORD_TOKEN_REGEX.matchEntire(chord.trim()) ?: return chord
        val root = match.groupValues[1]
        val suffix = match.groupValues[2]
        val bass = match.groupValues[3]
        val newRoot = shiftNote(root, semitones, preferFlats)
        val newBass = if (bass.isNotEmpty()) "/${shiftNote(bass, semitones, preferFlats)}" else ""
        return "$newRoot$suffix$newBass"
    }

    private fun shiftNote(note: String, semitones: Int, preferFlats: Boolean): String {
        val index = SHARP_SCALE.indexOf(note).takeIf { it >= 0 }
            ?: FLAT_SCALE.indexOf(note).takeIf { it >= 0 }
            ?: return note
        val shifted = ((index + semitones) % 12 + 12) % 12
        val scale = if (preferFlats || note.contains('b')) FLAT_SCALE else SHARP_SCALE
        return scale[shifted]
    }
}

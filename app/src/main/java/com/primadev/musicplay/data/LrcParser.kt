package com.primadev.musicplay.data

import androidx.compose.runtime.Immutable
import java.nio.charset.Charset

@Immutable
data class LrcLine(
    val timeMs: Long,
    val text: String
)

@Immutable
data class ParsedLyrics(
    val lines: List<LrcLine>,
    val isSynced: Boolean,
    val fileOffsetMs: Long = 0L,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null
)

object LrcParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val META_REGEX = Regex("""^\[(ti|ar|al|by|length|re|ve):(.*)]$""", RegexOption.IGNORE_CASE)

    /**
     * Membaca byte array dengan deteksi otomatis BOM UTF-8 / UTF-16
     * agar file .lrc lama dari Windows tidak tampil berantakan.
     */
    fun decodeBytesSmart(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                return String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16LE"))
            }
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
                return String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16BE"))
            }
        }
        return String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
    }

    fun parse(rawContent: String): ParsedLyrics? {
        val cleaned = rawContent.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return null

        val syncedLines = mutableListOf<LrcLine>()
        val plainLines = mutableListOf<String>()
        var fileOffsetMs = 0L
        var metaTitle: String? = null
        var metaArtist: String? = null
        var metaAlbum: String? = null

        cleaned.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            OFFSET_REGEX.find(line)?.let { match ->
                fileOffsetMs = match.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val timestamps = TIMESTAMP_REGEX.findAll(line).toList()
            if (timestamps.isNotEmpty()) {
                // Bersihkan seluruh tag waktu di awal baris untuk mengambil teks lirik murni
                val lyricText = TIMESTAMP_REGEX.replace(line, "").trim()
                timestamps.forEach { ts ->
                    val minutes = ts.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = ts.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = ts.groupValues[3]
                    val fracMs = when (fracStr.length) {
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        3 -> fracStr.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    val totalMs = (minutes * 60_000L) + (seconds * 1_000L) + fracMs
                    syncedLines += LrcLine(timeMs = totalMs, text = lyricText)
                }
                return@forEach
            }

            META_REGEX.matchEntire(line)?.let { meta ->
                val key = meta.groupValues[1].lowercase()
                val value = meta.groupValues[2].trim().ifBlank { null }
                when (key) {
                    "ti" -> metaTitle = value
                    "ar" -> metaArtist = value
                    "al" -> metaAlbum = value
                }
                return@forEach
            }

            // Abaikan tag kurung siku tak dikenal seperti [00:00] atau [id:...]
            if (line.startsWith("[") && line.endsWith("]") && line.contains(":")) {
                return@forEach
            }

            plainLines += line
        }

        return if (syncedLines.isNotEmpty()) {
            val sorted = syncedLines.sortedBy { it.timeMs }
            ParsedLyrics(
                lines = sorted,
                isSynced = true,
                fileOffsetMs = fileOffsetMs,
                title = metaTitle,
                artist = metaArtist,
                album = metaAlbum
            )
        } else if (plainLines.isNotEmpty()) {
            ParsedLyrics(
                lines = plainLines.mapIndexed { idx, txt ->
                    LrcLine(timeMs = idx.toLong(), text = txt)
                },
                isSynced = false,
                fileOffsetMs = 0L,
                title = metaTitle,
                artist = metaArtist,
                album = metaAlbum
            )
        } else {
            null
        }
    }

    /**
     * Mengembalikan index baris yang sedang dinyanyikan, atau -1 jika belum masuk bait pertama.
     */
    fun findActiveLineIndex(lines: List<LrcLine>, effectivePositionMs: Long): Int {
        if (lines.isEmpty()) return -1
        return lines.indexOfLast { it.timeMs <= effectivePositionMs }
    }
}

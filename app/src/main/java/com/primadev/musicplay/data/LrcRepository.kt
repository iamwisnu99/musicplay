package com.primadev.musicplay.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

enum class LyricSource {
    CUSTOM_SAVED,
    BULK_POOL,
    MEDIA_STORE
}

@Immutable
data class LoadedLyrics(
    val parsed: ParsedLyrics,
    val source: LyricSource,
    val manualOffsetMs: Long = 0L
) {
    val canDeleteCustom: Boolean
        get() = source == LyricSource.CUSTOM_SAVED
}

object LrcRepository {

    private const val MAX_LRC_BYTES = 1_500_000 // ~1.5 MB batas aman agar terhindar salah pilih file biner
    private val NON_ALNUM_REGEX = Regex("""[^a-z0-9]+""")

    private fun rootDir(context: Context): File =
        File(context.filesDir, "lyrics").apply { mkdirs() }

    private fun tracksDir(context: Context): File =
        File(rootDir(context), "tracks").apply { mkdirs() }

    private fun poolDir(context: Context): File =
        File(rootDir(context), "pool").apply { mkdirs() }

    private fun offsetsFile(context: Context): File =
        File(rootDir(context), "offsets.json")

    suspend fun loadLyricsForTrack(
        context: Context,
        track: Track
    ): LoadedLyrics? = withContext(Dispatchers.IO) {
        val savedOffset = readOffsetMs(context, track.id)

        // Prioritas 1: lirik yang dipasang khusus untuk track ini
        val customFile = File(tracksDir(context), "${sha256(track.id)}.lrc")
        if (customFile.exists()) {
            val parsed = runCatching {
                LrcParser.parse(LrcParser.decodeBytesSmart(customFile.readBytes()))
            }.getOrNull()
            if (parsed != null) {
                return@withContext LoadedLyrics(
                    parsed = parsed,
                    source = LyricSource.CUSTOM_SAVED,
                    manualOffsetMs = savedOffset
                )
            }
        }

        val candidates = buildCandidateKeys(context, track)

        // Prioritas 2: pool hasil impor massal .lrc internal
        val poolFiles = poolDir(context).listFiles().orEmpty()
        if (poolFiles.isNotEmpty()) {
            val poolMap = poolFiles
                .filter { it.isFile && it.extension.equals("lrc", ignoreCase = true) }
                .associateBy { it.nameWithoutExtension }

            candidates.firstNotNullOfOrNull { poolMap[it] }?.let { matchedFile ->
                val parsed = runCatching {
                    LrcParser.parse(LrcParser.decodeBytesSmart(matchedFile.readBytes()))
                }.getOrNull()
                if (parsed != null) {
                    return@withContext LoadedLyrics(
                        parsed = parsed,
                        source = LyricSource.BULK_POOL,
                        manualOffsetMs = savedOffset
                    )
                }
            }
        }

        // Prioritas 3: file .lrc senama yang terbaca oleh MediaStore.Files
        findMatchingMediaStoreLrc(context, candidates)?.let { uri ->
            val rawText = readTextFromUri(context, uri)
            val parsed = rawText?.let { LrcParser.parse(it) }
            if (parsed != null) {
                return@withContext LoadedLyrics(
                    parsed = parsed,
                    source = LyricSource.MEDIA_STORE,
                    manualOffsetMs = savedOffset
                )
            }
        }

        null
    }

    suspend fun importCustomLrcForTrack(
        context: Context,
        track: Track,
        uri: Uri
    ): LoadedLyrics? = withContext(Dispatchers.IO) {
        val rawText = readTextFromUri(context, uri) ?: return@withContext null
        val parsed = LrcParser.parse(rawText) ?: return@withContext null

        val dest = File(tracksDir(context), "${sha256(track.id)}.lrc")
        dest.writeText(rawText, Charsets.UTF_8)

        LoadedLyrics(
            parsed = parsed,
            source = LyricSource.CUSTOM_SAVED,
            manualOffsetMs = readOffsetMs(context, track.id)
        )
    }

    suspend fun importBulkLrcToPool(
        context: Context,
        uris: List<Uri>
    ): Int = withContext(Dispatchers.IO) {
        var importedCount = 0
        uris.forEach { uri ->
            val name = queryDisplayName(context, uri) ?: return@forEach
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext != "lrc" && ext != "txt") return@forEach

            val rawText = readTextFromUri(context, uri) ?: return@forEach
            if (LrcParser.parse(rawText) == null) return@forEach

            val key = normalizeKey(name.substringBeforeLast('.'))
            if (key.isBlank()) return@forEach

            File(poolDir(context), "$key.lrc").writeText(rawText, Charsets.UTF_8)
            importedCount++
        }
        importedCount
    }

    suspend fun removeCustomLrc(
        context: Context,
        trackId: String
    ) = withContext(Dispatchers.IO) {
        val file = File(tracksDir(context), "${sha256(trackId)}.lrc")
        if (file.exists()) file.delete()
    }

    suspend fun saveOffsetMs(
        context: Context,
        trackId: String,
        offsetMs: Long
    ) = withContext(Dispatchers.IO) {
        val file = offsetsFile(context)
        val obj = runCatching {
            if (file.exists()) JSONObject(file.readText()) else JSONObject()
        }.getOrElse { JSONObject() }

        if (offsetMs == 0L) {
            obj.remove(trackId)
        } else {
            obj.put(trackId, offsetMs)
        }
        file.writeText(obj.toString())
    }

    private fun readOffsetMs(context: Context, trackId: String): Long {
        val file = offsetsFile(context)
        if (!file.exists()) return 0L
        return runCatching {
            JSONObject(file.readText()).optLong(trackId, 0L)
        }.getOrElse { 0L }
    }

    private fun readTextFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.isEmpty() || bytes.size > MAX_LRC_BYTES) return null
                LrcParser.decodeBytesSmart(bytes)
            }
        }.getOrNull()
    }

    private fun buildCandidateKeys(context: Context, track: Track): List<String> {
        val displayName = queryDisplayName(context, track.contentUri)
        val hasKnownArtist = !track.artist.equals("Artis Tidak Dikenal", ignoreCase = true)

        return buildList {
            displayName?.substringBeforeLast('.')?.let { add(normalizeKey(it)) }
            if (hasKnownArtist) {
                add(normalizeKey("${track.artist} - ${track.title}"))
                add(normalizeKey("${track.title} - ${track.artist}"))
            }
            add(normalizeKey(track.title))
        }.filter { it.isNotBlank() }.distinct()
    }

    private fun findMatchingMediaStoreLrc(
        context: Context,
        candidateKeys: List<String>
    ): Uri? {
        if (candidateKeys.isEmpty()) return null
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME
        )

        val candidateSet = candidateKeys.toSet()

        return runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%.lrc"),
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                var bestUri: Uri? = null
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol).orEmpty()
                    val key = normalizeKey(name.substringBeforeLast('.'))
                    if (key in candidateSet) {
                        bestUri = ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                        break
                    }
                }
                bestUri
            }
        }.getOrNull()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun normalizeKey(raw: String): String {
        return raw
            .lowercase(Locale.ROOT)
            .replace(NON_ALNUM_REGEX, " ")
            .trim()
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

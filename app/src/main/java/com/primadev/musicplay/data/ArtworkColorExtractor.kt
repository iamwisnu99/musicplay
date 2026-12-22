package com.primadev.musicplay.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Immutable
data class ArtworkColorSeed(
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val tertiaryArgb: Int,
    val isMonochrome: Boolean = false
)

@Immutable
data class AuraColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color
)

/**
 * Konversi warna mentah artwork ke aura lembut yang tetap menghormati
 * aturan kontras 60-30-10 pada Light Mode maupun Dark Mode.
 */
fun ArtworkColorSeed.toAuraColors(isDark: Boolean): AuraColors {
    if (isMonochrome) {
        return if (isDark) {
            AuraColors(
                primary = Color(0xFF1F2738),
                secondary = Color(0xFF282336),
                tertiary = Color(0xFF181D2B)
            )
        } else {
            AuraColors(
                primary = Color(0xFFDCE3F2),
                secondary = Color(0xFFE7E2F0),
                tertiary = Color(0xFFD7DFEC)
            )
        }
    }

    return AuraColors(
        primary = tuneAuraTone(primaryArgb, isDark = isDark, layer = 0),
        secondary = tuneAuraTone(secondaryArgb, isDark = isDark, layer = 1),
        tertiary = tuneAuraTone(tertiaryArgb, isDark = isDark, layer = 2)
    )
}

private fun tuneAuraTone(argb: Int, isDark: Boolean, layer: Int): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    val hue = hsv[0]
    val rawSat = hsv[1]

    // Jinakkan kuning/hijau stabilo agar tetap mewah & enak dipandang
    val harshHueFactor = if (hue in 45f..150f) 0.72f else 1.0f

    if (isDark) {
        val targetSat = (rawSat * 0.72f * harshHueFactor).coerceIn(0.40f, 0.64f)
        val baseVal = when (layer) {
            0 -> if (hue in 45f..150f) 0.31f else 0.40f
            1 -> if (hue in 45f..150f) 0.27f else 0.35f
            else -> 0.28f
        }
        hsv[1] = targetSat
        hsv[2] = baseVal
    } else {
        val targetSat = (rawSat * 0.40f * harshHueFactor).coerceIn(0.18f, 0.34f)
        val baseVal = when (layer) {
            0 -> 0.96f
            1 -> 0.95f
            else -> 0.97f
        }
        hsv[1] = targetSat
        hsv[2] = baseVal
    }

    return Color(AndroidColor.HSVToColor(hsv))
}

object ArtworkColorExtractor {
    private const val SAMPLE_SIZE = 36
    private const val HUE_BINS = 36
    private const val MIN_BIN_SEPARATION = 4 // minimal 40 derajat antar warna utama & kedua

    private val seedCache = LruCache<String, ArtworkColorSeed>(80)
    private val missingCache = LruCache<String, Boolean>(120)

    fun getCached(trackId: String): ArtworkColorSeed? = seedCache.get(trackId)

    suspend fun extractForTrack(
        context: Context,
        track: Track
    ): ArtworkColorSeed? {
        seedCache.get(track.id)?.let { return it }
        if (missingCache.get(track.id) == true) return null

        // 1. Coba pakai bitmap yang sudah ada di RAM (nol baca disk)
        val bitmap = ArtworkCache.findByTrackId(track.id)?.asAndroidBitmap()
            ?: loadArtworkBitmap(context, track, 64)?.asAndroidBitmap()

        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            missingCache.put(track.id, true)
            return null
        }

        val seed = withContext(Dispatchers.Default) {
            runCatching { extractSeedFromBitmap(bitmap) }.getOrNull()
        }

        if (seed != null) {
            seedCache.put(track.id, seed)
        } else {
            missingCache.put(track.id, true)
        }
        return seed
    }

    private fun extractSeedFromBitmap(source: Bitmap): ArtworkColorSeed {
        // Wajib copy bila bitmap bertipe HARDWARE agar getPixels() tidak crash
        val safeSource = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }

        val scaled = Bitmap.createScaledBitmap(safeSource, SAMPLE_SIZE, SAMPLE_SIZE, false)
        val w = scaled.width
        val h = scaled.height
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)

        // Hanya recycle bitmap sementara yang kita alokasikan sendiri
        if (scaled !== safeSource) scaled.recycle()
        if (safeSource !== source) safeSource.recycle()

        val weights = FloatArray(HUE_BINS)
        val sumR = FloatArray(HUE_BINS)
        val sumG = FloatArray(HUE_BINS)
        val sumB = FloatArray(HUE_BINS)
        val hsv = FloatArray(3)

        var validCount = 0
        var chromaticWeightTotal = 0f

        for (px in pixels) {
            val alpha = AndroidColor.alpha(px)
            if (alpha < 180) continue
            validCount++

            AndroidColor.colorToHSV(px, hsv)
            val s = hsv[1]
            val v = hsv[2]

            // Lewati piksel terlalu gelap, terlalu putih, atau nyaris abu-abu
            if (v < 0.14f || (v > 0.96f && s < 0.12f) || s < 0.12f) continue

            val bin = ((hsv[0] / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
            val brightnessPreference = 1f - abs(v - 0.62f) * 0.7f
            val weight = 0.25f + (s * 1.45f) * brightnessPreference

            weights[bin] += weight
            sumR[bin] += AndroidColor.red(px) * weight
            sumG[bin] += AndroidColor.green(px) * weight
            sumB[bin] += AndroidColor.blue(px) * weight
            chromaticWeightTotal += weight
        }

        if (validCount == 0 || chromaticWeightTotal < validCount * 0.10f) {
            return ArtworkColorSeed(
                primaryArgb = AndroidColor.GRAY,
                secondaryArgb = AndroidColor.GRAY,
                tertiaryArgb = AndroidColor.GRAY,
                isMonochrome = true
            )
        }

        // Haluskan histogram lintas batas 360 -> 0 derajat
        val smoothed = FloatArray(HUE_BINS)
        for (i in 0 until HUE_BINS) {
            val prev = (i - 1 + HUE_BINS) % HUE_BINS
            val next = (i + 1) % HUE_BINS
            smoothed[i] = weights[prev] * 0.25f + weights[i] * 0.50f + weights[next] * 0.25f
        }

        var primaryBin = 0
        for (i in 1 until HUE_BINS) {
            if (smoothed[i] > smoothed[primaryBin]) primaryBin = i
        }

        val primaryArgb = averageBinColor(primaryBin, weights, sumR, sumG, sumB)
        val primaryHsv = FloatArray(3).also { AndroidColor.colorToHSV(primaryArgb, it) }

        // Cari warna kedua yang cukup kontras (>= 40 derajat dari warna utama)
        var secondaryBin = -1
        var bestSecondaryScore = 0f
        val minScore = smoothed[primaryBin] * 0.22f

        for (i in 0 until HUE_BINS) {
            val rawDiff = abs(i - primaryBin)
            val circularDiff = minOf(rawDiff, HUE_BINS - rawDiff)
            if (circularDiff >= MIN_BIN_SEPARATION &&
                smoothed[i] >= minScore &&
                smoothed[i] > bestSecondaryScore
            ) {
                bestSecondaryScore = smoothed[i]
                secondaryBin = i
            }
        }

        val secondaryArgb = if (secondaryBin >= 0) {
            averageBinColor(secondaryBin, weights, sumR, sumG, sumB)
        } else {
            // Cover satu warna -> geser harmonis +32 derajat (analogous)
            val shifted = floatArrayOf(
                wrapHue(primaryHsv[0] + 32f),
                (primaryHsv[1] * 0.90f).coerceIn(0.2f, 1f),
                primaryHsv[2].coerceIn(0.35f, 0.95f)
            )
            AndroidColor.HSVToColor(shifted)
        }

        // Warna ketiga untuk orb bawah agar gradasi tidak datar
        val tertiaryHsv = floatArrayOf(
            wrapHue(primaryHsv[0] - 28f),
            (primaryHsv[1] * 0.85f).coerceIn(0.18f, 1f),
            primaryHsv[2].coerceIn(0.30f, 0.92f)
        )
        val tertiaryArgb = AndroidColor.HSVToColor(tertiaryHsv)

        return ArtworkColorSeed(
            primaryArgb = primaryArgb,
            secondaryArgb = secondaryArgb,
            tertiaryArgb = tertiaryArgb,
            isMonochrome = false
        )
    }

    private fun averageBinColor(
        centerBin: Int,
        weights: FloatArray,
        sumR: FloatArray,
        sumG: FloatArray,
        sumB: FloatArray
    ): Int {
        val prev = (centerBin - 1 + HUE_BINS) % HUE_BINS
        val next = (centerBin + 1) % HUE_BINS

        val totalW = weights[prev] * 0.25f + weights[centerBin] * 0.50f + weights[next] * 0.25f
        if (totalW <= 0f) return AndroidColor.GRAY

        val r = ((sumR[prev] * 0.25f + sumR[centerBin] * 0.50f + sumR[next] * 0.25f) / totalW)
            .toInt().coerceIn(0, 255)
        val g = ((sumG[prev] * 0.25f + sumG[centerBin] * 0.50f + sumG[next] * 0.25f) / totalW)
            .toInt().coerceIn(0, 255)
        val b = ((sumB[prev] * 0.25f + sumB[centerBin] * 0.50f + sumB[next] * 0.25f) / totalW)
            .toInt().coerceIn(0, 255)

        return AndroidColor.rgb(r, g, b)
    }

    private fun wrapHue(hue: Float): Float = ((hue % 360f) + 360f) % 360f
}

/**
 * Mengembalikan State warna mentah artwork secara asinkron tanpa memblokir UI thread.
 */
@Composable
fun rememberArtworkColorSeed(track: Track?): State<ArtworkColorSeed?> {
    val context = LocalContext.current
    return produceState<ArtworkColorSeed?>(
        initialValue = track?.let { ArtworkColorExtractor.getCached(it.id) },
        key1 = track?.id
    ) {
        value = if (track == null) {
            null
        } else {
            ArtworkColorExtractor.extractForTrack(context, track)
        }
    }
}

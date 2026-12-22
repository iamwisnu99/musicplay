package com.primadev.musicplay.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FavoriteStateBridge {

    private const val PREFS_NAME = "musicplay_favorites_bridge"
    private const val KEY_FAVORITES = "favorite_track_ids"
    private const val KEY_INITIALIZED = "initialized"

    private val lock = Any()
    @Volatile
    private var loaded = false

    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val stored = prefs(context).getStringSet(KEY_FAVORITES, emptySet())?.toSet().orEmpty()
            _favorites.value = stored
            loaded = true
        }
    }

    /**
     * Dipanggil saat MusicPlayApp memuat data awal dari LibraryPrefsStore.
     * - Pertama kali migrasi: menyalin favorit lama ke bridge.
     * - Selanjutnya: jika favorit diubah lewat notifikasi saat app tertutup,
     *   nilai dari bridge tetap menang agar tidak tertimpa data lama.
     */
    fun resolveOnAppLoad(context: Context, storeFavorites: Set<String>): Set<String> {
        synchronized(lock) {
            val sp = prefs(context)
            val initialized = sp.getBoolean(KEY_INITIALIZED, false)
            val resolved = if (!initialized) {
                val copy = storeFavorites.toSet()
                sp.edit()
                    .putStringSet(KEY_FAVORITES, copy)
                    .putBoolean(KEY_INITIALIZED, true)
                    .apply()
                copy
            } else {
                sp.getStringSet(KEY_FAVORITES, emptySet())?.toSet().orEmpty()
            }
            _favorites.value = resolved
            loaded = true
            return resolved
        }
    }

    fun isFavorite(context: Context, trackId: String): Boolean {
        ensureLoaded(context)
        return trackId in _favorites.value
    }

    fun replaceAll(context: Context, next: Set<String>) {
        synchronized(lock) {
            val copy = next.toSet()
            prefs(context).edit()
                .putStringSet(KEY_FAVORITES, copy)
                .putBoolean(KEY_INITIALIZED, true)
                .apply()
            _favorites.value = copy
            loaded = true
        }
    }

    fun toggle(context: Context, trackId: String): Boolean {
        synchronized(lock) {
            ensureLoaded(context)
            val updated = _favorites.value.toMutableSet()
            val added = if (trackId in updated) {
                updated.remove(trackId)
                false
            } else {
                updated.add(trackId)
                true
            }
            val frozen = updated.toSet()
            prefs(context).edit()
                .putStringSet(KEY_FAVORITES, frozen)
                .putBoolean(KEY_INITIALIZED, true)
                .apply()
            _favorites.value = frozen
            return added
        }
    }
}

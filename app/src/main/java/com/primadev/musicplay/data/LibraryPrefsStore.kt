package com.primadev.musicplay.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StoredLibraryData(
    val favorites: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val importedUris: List<String> = emptyList()
)

class LibraryPrefsStore(context: Context) {
    private val file = File(context.filesDir, "musicplay_store.json")

    suspend fun load(): StoredLibraryData = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext StoredLibraryData()
        runCatching {
            val root = JSONObject(file.readText())
            val favs = buildSet {
                val arr = root.optJSONArray("favorites") ?: JSONArray()
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
            val playlists = buildList {
                val arr = root.optJSONArray("playlists") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val trackArr = obj.optJSONArray("trackIds") ?: JSONArray()
                    val ids = buildList {
                        for (j in 0 until trackArr.length()) add(trackArr.getString(j))
                    }
                    add(
                        Playlist(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            trackIds = ids
                        )
                    )
                }
            }
            val imported = buildList {
                val arr = root.optJSONArray("importedUris") ?: JSONArray()
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
            StoredLibraryData(favorites = favs, playlists = playlists, importedUris = imported)
        }.getOrElse {
            StoredLibraryData()
        }
    }

    suspend fun save(data: StoredLibraryData) = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("favorites", JSONArray(data.favorites.toList()))
            put("importedUris", JSONArray(data.importedUris))
            put(
                "playlists",
                JSONArray().apply {
                    data.playlists.forEach { playlist ->
                        put(
                            JSONObject().apply {
                                put("id", playlist.id)
                                put("name", playlist.name)
                                put("trackIds", JSONArray(playlist.trackIds))
                            }
                        )
                    }
                }
            )
        }
        file.writeText(root.toString())
    }
}

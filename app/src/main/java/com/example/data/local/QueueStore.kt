package com.example.data.local

import android.content.Context
import com.example.data.model.Song
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the whole listening session, not just the one track: the queue in its order, where in
 * it he was, and enough of each track to rebuild it even if the library is still scanning.
 */
class QueueStore(context: Context) {

    private val prefs = context.getSharedPreferences("jym_queue", Context.MODE_PRIVATE)

    fun save(queue: List<Song>, index: Int) {
        if (queue.isEmpty()) return
        val array = JSONArray()
        queue.forEach { song ->
            array.put(JSONObject().apply {
                put("id", song.id)
                put("title", song.title)
                put("artist", song.artist)
                put("album", song.album)
                put("durationMs", song.durationMs)
                put("uri", song.uriString)
                put("art", song.albumArtUri ?: "")
                put("folder", song.folderName)
                put("folderPath", song.folderPath)
                put("plays", song.playCount)
                put("lastPlayed", song.lastPlayed)
                put("liked", song.isLiked)
            })
        }
        prefs.edit()
            .putString(KEY_QUEUE, array.toString())
            .putInt(KEY_INDEX, index)
            .apply()
    }

    fun load(): Pair<List<Song>, Int>? {
        val raw = prefs.getString(KEY_QUEUE, null) ?: return null
        return runCatching {
            val array = JSONArray(raw)
            val songs = ArrayList<Song>(array.length())
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                songs.add(
                    Song(
                        id = row.getString("id"),
                        title = row.optString("title", "Unknown"),
                        artist = row.optString("artist", "Unknown Artist"),
                        album = row.optString("album", "Unknown Album"),
                        durationMs = row.optLong("durationMs", 0L),
                        uriString = row.getString("uri"),
                        albumArtUri = row.optString("art", "").ifBlank { null },
                        folderName = row.optString("folder", "Music"),
                        folderPath = row.optString("folderPath", ""),
                        playCount = row.optInt("plays", 0),
                        lastPlayed = row.optLong("lastPlayed", 0L),
                        isLiked = row.optBoolean("liked", false)
                    )
                )
            }
            if (songs.isEmpty()) null else songs to prefs.getInt(KEY_INDEX, 0)
        }.getOrNull()
    }

    private companion object {
        const val KEY_QUEUE = "queue"
        const val KEY_INDEX = "index"
    }
}

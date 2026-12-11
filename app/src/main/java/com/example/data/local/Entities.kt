package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs_meta",
    indices = [
        Index("title"),
        Index("artist"),
        Index("album")
    ]
)
data class SongMetaEntity(
    @PrimaryKey val songId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uriString: String,
    val albumArtUri: String?,
    val folderName: String = "Music",
    val folderPath: String = "",
    val playCount: Int = 0,
    val lastPlayed: Long = 0L,
    val isLiked: Boolean = false,
    val lyrics: String? = null,
    // A cover the user picked, stored as a file:// uri in the app's own folder. Null means album art.
    val artOverride: String? = null,
    val isDemo: Boolean = false,
    // MediaStore's DATE_ADDED, so the library can be sorted newest first.
    val dateAdded: Long = 0L
)

/**
 * One row per play, so the most-played page can count the last 30 days instead of
 * trusting a single running total. Additive: nothing else reads it.
 */
@Entity(
    tableName = "play_events",
    indices = [Index("playedAt"), Index("songId")]
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: String,
    val artist: String,
    val playedAt: Long
)

@Entity(
    tableName = "playlists",
    indices = [Index("name")]
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val coverUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_song_cross_ref",
    primaryKeys = ["playlistId", "songId"],
    indices = [
        Index("playlistId"),
        Index("songId")
    ]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "excluded_folders")
data class ExcludedFolderEntity(
    @PrimaryKey val folderPath: String,
    val folderName: String
)

/** One playlist/song link, used to build every playlist in a single query. */
data class PlaylistSongRow(
    val playlistId: Long,
    val songId: String,
    val addedAt: Long
)

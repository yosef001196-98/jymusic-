package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SongMetaDao {
    @Query("SELECT * FROM songs_meta ORDER BY title ASC")
    fun getAllSongs(): Flow<List<SongMetaEntity>>

    @Query("SELECT * FROM songs_meta WHERE songId = :id LIMIT 1")
    suspend fun getSongById(id: String): SongMetaEntity?

    // Never overwrites existing rows: keeps likes, lyrics, play counts and edited tags alive across rescans.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongsIfNew(songs: List<SongMetaEntity>)

    // Refreshes only the fields that come from the file system, so user data is untouched.
    @Query("UPDATE songs_meta SET uriString = :uriString, albumArtUri = :albumArtUri, durationMs = :durationMs, folderName = :folderName, folderPath = :folderPath WHERE songId = :id")
    suspend fun updateScannedFields(
        id: String,
        uriString: String,
        albumArtUri: String?,
        durationMs: Long,
        folderName: String,
        folderPath: String
    )

    // A rescan touches every row. Doing that in one transaction instead of one per row is the
    // difference between a fast refresh and a library that crawls in on a big collection.
    @Transaction
    suspend fun updateScannedFieldsBulk(items: List<SongMetaEntity>) {
        items.forEach {
            updateScannedFields(
                id = it.songId,
                uriString = it.uriString,
                albumArtUri = it.albumArtUri,
                durationMs = it.durationMs,
                folderName = it.folderName,
                folderPath = it.folderPath
            )
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSong(song: SongMetaEntity)

    @Query("UPDATE songs_meta SET isLiked = :isLiked WHERE songId = :id")
    suspend fun updateLiked(id: String, isLiked: Boolean)

    @Query("UPDATE songs_meta SET playCount = playCount + 1, lastPlayed = :timestamp WHERE songId = :id")
    suspend fun incrementPlayCount(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE songs_meta SET lyrics = :lyrics WHERE songId = :id")
    suspend fun updateLyrics(id: String, lyrics: String?)

    @Query("UPDATE songs_meta SET title = :title, artist = :artist WHERE songId = :id")
    suspend fun updateMetadata(id: String, title: String, artist: String)

    // Only the picked cover is touched, so the scanned album art is still there if the user resets.
    @Query("UPDATE songs_meta SET artOverride = :path WHERE songId = :id")
    suspend fun updateArtOverride(id: String, path: String?)

    @Query("DELETE FROM songs_meta WHERE songId = :id")
    suspend fun deleteSong(id: String)
}

data class CountedSong(val songId: String, val plays: Int)
data class CountedArtist(val artist: String, val plays: Int)

@Dao
interface PlayEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: PlayEventEntity)

    @Query("SELECT songId, COUNT(*) AS plays FROM play_events WHERE playedAt >= :since GROUP BY songId ORDER BY plays DESC LIMIT :limit")
    suspend fun topSongsSince(since: Long, limit: Int): List<CountedSong>

    @Query("SELECT artist, COUNT(*) AS plays FROM play_events WHERE playedAt >= :since GROUP BY artist ORDER BY plays DESC LIMIT :limit")
    suspend fun topArtistsSince(since: Long, limit: Int): List<CountedArtist>

    @Query("DELETE FROM play_events WHERE playedAt < :before")
    suspend fun deleteOlderThan(before: Long)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getPlaylistById(id: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(crossRef: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_song_cross_ref WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeCrossRef(playlistId: Long, songId: String)

    @Query("DELETE FROM playlist_song_cross_ref WHERE playlistId = :playlistId")
    suspend fun clearPlaylistItems(playlistId: Long)

    // Removes a deleted song from every playlist instead of leaving dead entries behind.
    @Query("DELETE FROM playlist_song_cross_ref WHERE songId = :songId")
    suspend fun removeSongFromAllPlaylists(songId: String)

    // Solves empty playlist bug: fetches all songs belonging to a playlist in insertion order
    @Transaction
    @Query("""
        SELECT songs_meta.* FROM songs_meta
        INNER JOIN playlist_song_cross_ref ON songs_meta.songId = playlist_song_cross_ref.songId
        WHERE playlist_song_cross_ref.playlistId = :playlistId
        ORDER BY playlist_song_cross_ref.addedAt ASC
    """)
    fun getSongsForPlaylist(playlistId: Long): Flow<List<SongMetaEntity>>

    @Query("SELECT songId FROM playlist_song_cross_ref WHERE playlistId = :playlistId ORDER BY addedAt ASC")
    fun getSongIdsForPlaylist(playlistId: Long): Flow<List<String>>

    // One query for every playlist instead of one query per playlist.
    @Query("SELECT playlistId, songId, addedAt FROM playlist_song_cross_ref ORDER BY addedAt ASC")
    fun getAllPlaylistRefs(): Flow<List<PlaylistSongRow>>

    // Excluded Folders for Smart Folders Scanner
    @Query("SELECT * FROM excluded_folders")
    fun getExcludedFolders(): Flow<List<ExcludedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExcludedFolder(folder: ExcludedFolderEntity)

    @Query("DELETE FROM excluded_folders WHERE folderPath = :path")
    suspend fun removeExcludedFolder(path: String)
}

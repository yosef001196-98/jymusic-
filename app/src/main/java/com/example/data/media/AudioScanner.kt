package com.example.data.media

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class AudioScanner(private val context: Context) {

    /**
     * Finds every audio file the device indexes, on every volume. Nothing is hidden by the
     * "is music" flag or by a minimum duration, so voice notes, recordings and short clips are
     * part of the library too. Only files still being copied and files in the trash are skipped.
     */
    suspend fun scanDeviceAudio(
        excludedFolderPaths: Set<String> = emptySet()
    ): List<Song> = withContext(Dispatchers.IO) {
        val songList = mutableListOf<Song>()
        val albumUris = mutableMapOf<Long, String>()
        val songAlbumIds = mutableMapOf<String, Long>()
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.MediaColumns.VOLUME_NAME)
            projectionList.add(MediaStore.MediaColumns.RELATIVE_PATH)
        }
        val projection = projectionList.toTypedArray()

        // No IS_MUSIC and no duration floor any more: a full scan returns every audio row.
        val selection = buildString {
            append("${MediaStore.MediaColumns.SIZE} > 0")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                append(" AND ${MediaStore.MediaColumns.IS_PENDING} = 0")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                append(" AND ${MediaStore.MediaColumns.IS_TRASHED} = 0")
            }
        }
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            val cursor: Cursor? = context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val dataColumn = it.getColumnIndex(MediaStore.Audio.Media.DATA)
                val displayNameColumn = it.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val volumeColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    it.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
                } else -1
                val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    it.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1

                while (it.moveToNext()) {
                    val id = it.getLong(idColumn)
                    // Rows that carry no title (voice notes, recordings) fall back to the file name.
                    val displayName = if (displayNameColumn >= 0) it.getString(displayNameColumn) else null
                    val title = it.getString(titleColumn)?.takeIf { t -> t.isNotBlank() }
                        ?: displayName?.substringBeforeLast('.')?.takeIf { n -> n.isNotBlank() }
                        ?: "Track $id"
                    val artist = it.getString(artistColumn).let { a ->
                        if (a.isNullOrBlank() || a == "<unknown>") "Unknown Artist" else a
                    }
                    val album = it.getString(albumColumn).let { al ->
                        if (al.isNullOrBlank() || al == "<unknown>") "Unknown Album" else al
                    }
                    val duration = it.getLong(durationColumn)
                    val albumId = it.getLong(albumIdColumn)
                    val filePath = if (dataColumn >= 0) it.getString(dataColumn) ?: "" else ""
                    val relativePath = if (relativePathColumn >= 0) {
                        it.getString(relativePathColumn) ?: ""
                    } else ""

                    // DATA is deprecated and empty for some providers, so fall back to RELATIVE_PATH.
                    val folder = when {
                        filePath.isNotBlank() -> File(filePath).parentFile?.name ?: "Music"
                        relativePath.isNotBlank() ->
                            relativePath.trimEnd('/').substringAfterLast('/').ifBlank { "Music" }
                        else -> "Music"
                    }

                    val folderPath = when {
                        filePath.isNotBlank() -> File(filePath).parentFile?.absolutePath ?: ""
                        relativePath.isNotBlank() -> relativePath.trimEnd('/')
                        else -> ""
                    }

                    if (excludedFolderPaths.isNotEmpty() && folderPath.isNotBlank()) {
                        val isExcluded = excludedFolderPaths.any { excluded ->
                            folderPath.equals(excluded, ignoreCase = true) ||
                                    folderPath.startsWith("$excluded/", ignoreCase = true)
                        }
                        if (isExcluded) continue
                    }

                    // Ids from the merged external volume must be resolved against their own volume,
                    // otherwise tracks on an SD card fail to open.
                    val volumeName = if (volumeColumn >= 0) it.getString(volumeColumn) else null
                    val collectionForItem = if (!volumeName.isNullOrBlank()) {
                        MediaStore.Audio.Media.getContentUri(volumeName)
                    } else {
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    }
                    val contentUri = ContentUris.withAppendedId(collectionForItem, id).toString()
                    albumUris.putIfAbsent(albumId, contentUri)
                    songAlbumIds["device_$id"] = albumId

                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    songList.add(
                        Song(
                            id = "device_$id",
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = duration,
                            uriString = contentUri,
                            albumArtUri = albumArtUri,
                            folderName = folder,
                            folderPath = folderPath,
                            isDemo = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("AudioScanner", "Error querying MediaStore", e)
        }

        val withArt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            attachRealArtwork(songList, albumUris, songAlbumIds)
        } else {
            songList
        }

        withArt
    }

    /**
     * content://media/external/audio/albumart is deprecated and is not served on many Android 10+
     * devices, which left most covers blank. Load one thumbnail per album and cache it as a file,
     * which Coil loads natively.
     */
    private fun attachRealArtwork(
        songs: List<Song>,
        albumUris: Map<Long, String>,
        songAlbumIds: Map<String, Long>
    ): List<Song> {
        val cacheDir = File(context.cacheDir, "album_art").apply { mkdirs() }
        val artByAlbum = mutableMapOf<Long, String>()
        val resolver = context.contentResolver
        val size = android.util.Size(512, 512)

        albumUris.forEach { (albumId, uriString) ->
            val target = File(cacheDir, "album_$albumId.jpg")
            try {
                if (!target.exists() || target.length() == 0L) {
                    val bitmap = resolver.loadThumbnail(Uri.parse(uriString), size, null)
                    FileOutputStream(target).use { out ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                    }
                    bitmap.recycle()
                }
                if (target.length() > 0L) artByAlbum[albumId] = target.absolutePath
            } catch (e: Exception) {
                Log.w("AudioScanner", "No artwork for album $albumId", e)
            }
        }

        if (artByAlbum.isEmpty()) return songs
        return songs.map { song ->
            val art = songAlbumIds[song.id]?.let { artByAlbum[it] }
            if (art != null) song.copy(albumArtUri = art) else song
        }
    }

    /**
     * Curated showcase tracks for emulators or testing.
     */
    fun getCuratedShowcaseSongs(): List<Song> {
        return listOf(
            Song(
                id = "showcase_1",
                title = "Midnight Horizon",
                artist = "JY Synth Collective",
                album = "Neon Drift Vol. 1",
                durationMs = 186000L,
                uriString = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                albumArtUri = "https://picsum.photos/seed/synth1/400/400",
                folderName = "Showcase",
                folderPath = "/storage/emulated/0/Music/Showcase",
                lyrics = "Driving through the neon lights\nEchoes calling in the night\nBasslines pulsing through the floor\nChasing stars and wanting more...",
                isDemo = true
            ),
            Song(
                id = "showcase_2",
                title = "Emerald Euphoria",
                artist = "Aura Wave",
                album = "Green Frequency",
                durationMs = 214000L,
                uriString = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                albumArtUri = "https://picsum.photos/seed/synth2/400/400",
                folderName = "Electronic",
                folderPath = "/storage/emulated/0/Music/Electronic",
                lyrics = "Feel the rhythm in the dark\nLighting up a vibrant spark\nGreen horizons in the haze\nLost inside a sonic maze...",
                isDemo = true
            ),
            Song(
                id = "showcase_3",
                title = "Sahara Chillout",
                artist = "Desert Soundscape",
                album = "Nomad Dreams",
                durationMs = 195000L,
                uriString = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                albumArtUri = "https://picsum.photos/seed/synth3/400/400",
                folderName = "Acoustic",
                folderPath = "/storage/emulated/0/Music/Acoustic",
                lyrics = "Golden sands under midnight sky\nCool desert winds blowing by\nOasis waiting in the deep\nMelodies that never sleep...",
                isDemo = true
            ),
            Song(
                id = "showcase_4",
                title = "Cyber Velocity",
                artist = "Pulse Runner",
                album = "Overdrive",
                durationMs = 240000L,
                uriString = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                albumArtUri = "https://picsum.photos/seed/synth4/400/400",
                folderName = "Cyberpunk",
                folderPath = "/storage/emulated/0/Music/Cyberpunk",
                lyrics = "Accelerate beyond the grid\nSecret paths the shadows hid\nDigital rain falling fast\nFutures broken from the past...",
                isDemo = true
            ),
            Song(
                id = "showcase_5",
                title = "Lo-Fi Coffee Thoughts",
                artist = "Rainy Beats",
                album = "Late Night Study",
                durationMs = 172000L,
                uriString = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
                albumArtUri = "https://picsum.photos/seed/synth5/400/400",
                folderName = "Lo-Fi",
                folderPath = "/storage/emulated/0/Music/Lo-Fi",
                lyrics = "Steam rising from warm tea\nNotes flowing gently free\nTurn the page and take a breath\nPeace in every step...",
                isDemo = true
            )
        )
    }
}

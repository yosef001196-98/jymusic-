package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Lyrics fetched automatically for one song.
 *
 * This is deliberately a separate table from `songs_meta.lyrics`:
 * `songs_meta.lyrics` holds what the user typed, and nothing automatic is ever
 * written there. The screen shows the user's own text when it exists.
 */
@Entity(tableName = "auto_lyrics")
data class AutoLyricsEntity(
    @PrimaryKey val songId: String,
    /** title|artist|duration at fetch time; a changed tag means a fresh lookup. */
    val queryKey: String,
    /** found | instrumental | not_found | error */
    val status: String,
    val source: String,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Int,
    val durationDiffSec: Int,
    val plainLyrics: String?,
    val syncedLyrics: String?,
    val fetchedAt: Long,
    val translatedLang: String?,
    val translatedBy: String?,
    val translatedLinesJson: String?
)

@Dao
interface AutoLyricsDao {

    @Query("SELECT * FROM auto_lyrics WHERE songId = :songId LIMIT 1")
    suspend fun get(songId: String): AutoLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AutoLyricsEntity)

    @Query(
        "UPDATE auto_lyrics SET translatedLang = :lang, translatedBy = :by, " +
            "translatedLinesJson = :json WHERE songId = :songId"
    )
    suspend fun saveTranslation(songId: String, lang: String, by: String, json: String)

    @Query("DELETE FROM auto_lyrics WHERE songId = :songId")
    suspend fun delete(songId: String)
}

/**
 * Adds the `auto_lyrics` table. Written as a real migration on purpose:
 * the app only falls back to a destructive migration on downgrade, so shipping version 3
 * without a 2 -> 3 migration would crash on upgrade for anyone already on version 2.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `auto_lyrics` (
                `songId` TEXT NOT NULL,
                `queryKey` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `trackName` TEXT NOT NULL,
                `artistName` TEXT NOT NULL,
                `albumName` TEXT NOT NULL,
                `durationSec` INTEGER NOT NULL,
                `durationDiffSec` INTEGER NOT NULL,
                `plainLyrics` TEXT,
                `syncedLyrics` TEXT,
                `fetchedAt` INTEGER NOT NULL,
                `translatedLang` TEXT,
                `translatedBy` TEXT,
                `translatedLinesJson` TEXT,
                PRIMARY KEY(`songId`)
            )
            """.trimIndent()
        )
    }
}

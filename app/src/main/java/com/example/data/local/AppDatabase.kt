package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SongMetaEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        ExcludedFolderEntity::class,
        AutoLyricsEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songMetaDao(): SongMetaDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun autoLyricsDao(): AutoLyricsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "jy_music_database"
                )
                    // A downgrade can only happen by sideloading an older build; wiping is fine there.
                    .fallbackToDestructiveMigrationOnDowngrade()
                    // 2 -> 3 adds the auto_lyrics table. Without this, an upgrade would not wipe,
                    // it would throw, because the fallback above no longer covers upgrades.
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

/**
 * 3 -> 4 adds the user's own cover picture. Additive on purpose: one nullable column, nothing
 * dropped, so likes, play counts, edited tags, lyrics and hidden flags all survive the update.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE songs_meta ADD COLUMN artOverride TEXT")
    }
}

package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DownloadedTrackEntity::class,
        FavoriteTrackEntity::class,
        LocalImportedTrackEntity::class,
        CustomPlaylistEntity::class,
        PlaylistTrackEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KovaraDatabase : RoomDatabase() {
    abstract fun kovaraDao(): KovaraDao

    companion object {
        @Volatile
        private var INSTANCE: KovaraDatabase? = null

        fun getInstance(context: Context): KovaraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KovaraDatabase::class.java,
                    "kovara_offline_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

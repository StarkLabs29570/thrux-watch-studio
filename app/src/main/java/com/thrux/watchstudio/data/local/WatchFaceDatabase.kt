package com.thrux.watchstudio.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WatchFaceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WatchFaceDatabase : RoomDatabase() {
    abstract fun watchFaceDao(): WatchFaceDao

    companion object {
        @Volatile
        private var INSTANCE: WatchFaceDatabase? = null

        fun getInstance(context: Context): WatchFaceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WatchFaceDatabase::class.java,
                    "thrux_watch_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

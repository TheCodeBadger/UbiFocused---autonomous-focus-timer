package com.example.ubifocused

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Singleton Room database holding UbiFocused session history.
 */
@Database(entities = [FocusSessionEntity::class], version = 1, exportSchema = false)
abstract class FocusDatabase : RoomDatabase() {

    abstract fun focusDao(): FocusDao

    companion object {
        @Volatile
        private var INSTANCE: FocusDatabase? = null

        fun getDatabase(context: Context): FocusDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FocusDatabase::class.java,
                    "ubifocused_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}


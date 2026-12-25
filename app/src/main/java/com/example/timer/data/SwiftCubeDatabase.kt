package com.example.timer.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class, SolveEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SwiftCubeDatabase : RoomDatabase() {
    abstract fun timerDao(): TimerDao

    companion object {
        const val DATABASE_NAME = "swift_cube_timer.db"

        @Volatile
        private var instance: SwiftCubeDatabase? = null

        fun getInstance(context: Context): SwiftCubeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SwiftCubeDatabase::class.java,
                    DATABASE_NAME,
                )
                    // Never use destructive fallback — preserve user solve history across updates.
                    .build()
                    .also { instance = it }
            }
    }
}

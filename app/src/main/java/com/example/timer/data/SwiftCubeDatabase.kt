package com.example.timer.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SessionEntity::class, SolveEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class SwiftCubeDatabase : RoomDatabase() {
    abstract fun timerDao(): TimerDao

    companion object {
        const val DATABASE_NAME = "swift_cube_timer.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE solves ADD COLUMN isLocked INTEGER NOT NULL DEFAULT 0")
            }
        }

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
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}

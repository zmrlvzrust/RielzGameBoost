package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GameProfileEntity::class,
        ProtectedAppEntity::class,
        FrozenAppEntity::class,
        GamingSessionEntity::class,
        RestoreSnapshotEntity::class,
        TweakStateEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class RielzDatabase : RoomDatabase() {
    abstract fun rielzDao(): RielzDao

    companion object {
        @Volatile
        private var instance: RielzDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN downscaleFactor REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN gameModeOverride TEXT NOT NULL DEFAULT 'PERFORMANCE'")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN lockMinRefreshRate INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE game_profiles ADD COLUMN lastCompiledAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): RielzDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RielzDatabase::class.java,
                    "rielz_game_boost.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .enableMultiInstanceInvalidation()
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

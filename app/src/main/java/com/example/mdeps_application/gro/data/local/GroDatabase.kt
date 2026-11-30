package com.example.mdeps_application.gro.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RiskEntity::class,
        MilestoneEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(GroTypeConverters::class)
abstract class GroDatabase : RoomDatabase() {

    abstract fun riskDao(): RiskDao

    abstract fun milestoneDao(): MilestoneDao

    companion object {
        private const val DATABASE_NAME = "gro_database"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE milestones ADD COLUMN type TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE milestones ADD COLUMN date_wire TEXT NOT NULL DEFAULT ''")
            }
        }

        fun create(context: Context): GroDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GroDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}

package com.mednotice.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    MedicationEntity::class,
    ScheduleEntity::class,
    DoseLogEntity::class,
  ],
  version = 3,
  exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MedNoticeDatabase : RoomDatabase() {
  abstract fun medNoticeDao(): MedNoticeDao

  companion object {
    const val DATABASE_NAME = "med_notice.db"

    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE medications ADD COLUMN injectionSitesCsv TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE medications ADD COLUMN rotateInjectionSites INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE dose_logs ADD COLUMN injectionSite TEXT")
      }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE medications ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE medications ADD COLUMN archivedAtMillis INTEGER")
      }
    }

    fun build(context: Context): MedNoticeDatabase =
      Room.databaseBuilder(
        context.applicationContext,
        MedNoticeDatabase::class.java,
        DATABASE_NAME,
      )
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .build()
  }
}

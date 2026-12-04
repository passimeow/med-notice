package com.mednotice.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
  entities = [
    MedicationEntity::class,
    ScheduleEntity::class,
    DoseLogEntity::class,
  ],
  version = 1,
  exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MedNoticeDatabase : RoomDatabase() {
  abstract fun medNoticeDao(): MedNoticeDao

  companion object {
    const val DATABASE_NAME = "med_notice.db"

    fun build(context: Context): MedNoticeDatabase =
      Room.databaseBuilder(
        context.applicationContext,
        MedNoticeDatabase::class.java,
        DATABASE_NAME,
      ).build()
  }
}

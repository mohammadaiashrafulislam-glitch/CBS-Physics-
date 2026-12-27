package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudentEntity::class,
        AttendanceEntity::class,
        ExamResultEntity::class,
        FeePaymentEntity::class,
        AdmissionApplicationEntity::class,
        ExamScheduleEntity::class,
        ClassRoutineEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class PathshalaDatabase : RoomDatabase() {
    abstract fun pathshalaDao(): PathshalaDao

    companion object {
        @Volatile
        private var INSTANCE: PathshalaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `admission_applications` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `applicationCode` TEXT NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `className` TEXT NOT NULL,
                        `section` TEXT NOT NULL,
                        `gender` TEXT NOT NULL,
                        `guardianName` TEXT NOT NULL,
                        `guardianPhone` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `dateOfBirth` TEXT NOT NULL,
                        `bloodGroup` TEXT NOT NULL,
                        `previousSchool` TEXT NOT NULL,
                        `photoUri` TEXT,
                        `notes` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `submittedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_admission_applications_applicationCode` ON `admission_applications` (`applicationCode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_admission_applications_status` ON `admission_applications` (`status`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exam_schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `className` TEXT NOT NULL,
                        `fullMarks` REAL NOT NULL,
                        `examDate` TEXT NOT NULL,
                        `examTime` TEXT NOT NULL,
                        `syllabus` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_exam_schedules_examDate` ON `exam_schedules` (`examDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_exam_schedules_className` ON `exam_schedules` (`className`)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `class_routines` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `endTime` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `className` TEXT NOT NULL,
                        `roomOrBatch` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_class_routines_dayOfWeek` ON `class_routines` (`dayOfWeek`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_class_routines_className` ON `class_routines` (`className`)"
                )
            }
        }

        fun getInstance(context: Context): PathshalaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PathshalaDatabase::class.java,
                    "pathshala_db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
        }
    }
}

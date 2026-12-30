package com.snut.assistant.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CourseEntity::class,
        AssignmentEntity::class,
        ExamEntity::class,
        GradeEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun assignmentDao(): AssignmentDao
    abstract fun examDao(): ExamDao
    abstract fun gradeDao(): GradeDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "snut_assistant.db"
                )
                    .addMigrations(
                        object : androidx.room.migration.Migration(1, 2) {
                            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                                db.execSQL("CREATE TABLE IF NOT EXISTS `exams` (`id` TEXT NOT NULL, `courseName` TEXT NOT NULL, `examTime` TEXT NOT NULL, `location` TEXT NOT NULL, `seatNumber` TEXT NOT NULL, `examType` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                                db.execSQL("CREATE TABLE IF NOT EXISTS `grades` (`id` TEXT NOT NULL, `semester` TEXT NOT NULL, `courseName` TEXT NOT NULL, `credit` TEXT NOT NULL, `score` TEXT NOT NULL, `gpa` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                            }
                        },
                        object : androidx.room.migration.Migration(2, 3) {
                            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                                db.execSQL("ALTER TABLE courses ADD COLUMN localSource TEXT")
                            }
                        }
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}

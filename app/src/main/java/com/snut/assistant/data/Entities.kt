package com.snut.assistant.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val teacher: String,
    val location: String,
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startSection: Int,
    val endSection: Int,
    val weeksText: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "assignments")
data class AssignmentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val courseName: String,
    val statusText: String,
    val deadlineEpochMillis: Long?,
    val deadlineText: String,
    val detailUrl: String,
    val isSubmitted: Boolean = false,
    val notified24h: Boolean = false,
    val notified2h: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey val id: String,
    val courseName: String,
    val examTime: String,
    val location: String,
    val seatNumber: String,
    val examType: String = "期末考试",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "grades")
data class GradeEntity(
    @PrimaryKey val id: String,
    val semester: String,
    val courseName: String,
    val credit: String,
    val score: String,
    val gpa: String,
    val updatedAt: Long = System.currentTimeMillis()
)

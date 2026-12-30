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
    val updatedAt: Long = System.currentTimeMillis(),
    // null = unmodified server row, empty = manual addition, otherwise original server slot.
    val localSource: String? = null
)

internal fun CourseEntity.sourceSlot() = listOf(name, dayOfWeek, startSection, endSection, weeksText).joinToString("|")

internal fun CourseEntity.asLocalEdit() = copy(localSource = localSource ?: if (id == 0L) "" else sourceSlot())

internal fun mergeCourses(existing: List<CourseEntity>, incoming: List<CourseEntity>): List<CourseEntity> {
    if (incoming.isEmpty()) return existing
    val local = existing.filter { it.localSource != null }
    val occupied = local.flatMap { listOf(it.localSource, it.sourceSlot()) }.toSet()
    return local + incoming.filterNot { it.sourceSlot() in occupied }
}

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

internal fun ExamEntity.withExamOverride(values: Map<String, Triple<String, String, String>>): ExamEntity {
    val edit = values[id] ?: return this
    return copy(examTime = edit.first.ifBlank { examTime }, location = edit.second, seatNumber = edit.third)
}

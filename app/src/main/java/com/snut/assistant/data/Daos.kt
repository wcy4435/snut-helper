package com.snut.assistant.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY dayOfWeek ASC, startSection ASC")
    fun observeAll(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses ORDER BY dayOfWeek ASC, startSection ASC")
    suspend fun getAll(): List<CourseEntity>

    @Query("DELETE FROM courses")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CourseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CourseEntity)

    @Query("DELETE FROM courses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Transaction
    suspend fun mergeRemote(items: List<CourseEntity>) {
        if (items.isNotEmpty()) replaceAll(mergeCourses(getAll(), items))
    }

    @Transaction
    suspend fun replaceAll(items: List<CourseEntity>) {
        clearAll()
        if (items.isNotEmpty()) insertAll(items)
    }
}

@Dao
interface AssignmentDao {
    @Query("SELECT * FROM assignments ORDER BY isSubmitted ASC, COALESCE(deadlineEpochMillis, 9999999999999) ASC")
    fun observeAll(): Flow<List<AssignmentEntity>>

    @Query("SELECT * FROM assignments")
    suspend fun getAll(): List<AssignmentEntity>

    @Query("SELECT * FROM assignments WHERE isSubmitted = 0")
    suspend fun getPending(): List<AssignmentEntity>

    @Query("SELECT * FROM assignments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AssignmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AssignmentEntity>)

    @Query("UPDATE assignments SET notified24h = 1 WHERE id = :id")
    suspend fun markNotified24h(id: String)

    @Query("UPDATE assignments SET notified2h = 1 WHERE id = :id")
    suspend fun markNotified2h(id: String)

    @Query("DELETE FROM assignments")
    suspend fun clearAll()
}

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams ORDER BY examTime ASC")
    fun observeAll(): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams ORDER BY examTime ASC")
    suspend fun getAll(): List<ExamEntity>

    @Query("DELETE FROM exams")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExamEntity>)

    @Transaction
    suspend fun replaceAll(items: List<ExamEntity>) {
        clearAll()
        if (items.isNotEmpty()) insertAll(items)
    }
}

@Dao
interface GradeDao {
    @Query("SELECT * FROM grades ORDER BY semester DESC, courseName ASC")
    fun observeAll(): Flow<List<GradeEntity>>

    @Query("SELECT * FROM grades")
    suspend fun getAll(): List<GradeEntity>

    @Query("DELETE FROM grades")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GradeEntity>)

    @Transaction
    suspend fun replaceAll(items: List<GradeEntity>) {
        clearAll()
        if (items.isNotEmpty()) insertAll(items)
    }
}

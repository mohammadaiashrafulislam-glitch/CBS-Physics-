package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PathshalaDao {

    // Students
    @Query("SELECT * FROM students ORDER BY className ASC, rollNumber ASC, fullName ASC")
    fun observeAllStudents(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE id = :studentId")
    fun observeStudentById(studentId: Long): Flow<StudentEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Delete
    suspend fun deleteStudent(student: StudentEntity)

    @Query("DELETE FROM students WHERE id = :studentId")
    suspend fun deleteStudentById(studentId: Long)

    // Attendance
    @Query("SELECT * FROM attendance ORDER BY date DESC")
    fun observeAllAttendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE date = :date")
    fun observeAttendanceByDate(date: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE studentId = :studentId ORDER BY date DESC")
    fun observeAttendanceForStudent(studentId: Long): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE date LIKE :yearMonthPrefix || '%' ORDER BY date DESC")
    fun observeAttendanceForMonth(yearMonthPrefix: String): Flow<List<AttendanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(record: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendanceList(records: List<AttendanceEntity>)

    @Query("DELETE FROM attendance WHERE studentId = :studentId AND date = :date")
    suspend fun deleteAttendance(studentId: Long, date: String)

    // Exam Results
    @Query("SELECT * FROM exam_results ORDER BY createdAt DESC")
    fun observeAllResults(): Flow<List<ExamResultEntity>>

    @Query("SELECT * FROM exam_results WHERE studentId = :studentId ORDER BY examName ASC, subject ASC")
    fun observeResultsForStudent(studentId: Long): Flow<List<ExamResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(result: ExamResultEntity): Long

    @Update
    suspend fun updateResult(result: ExamResultEntity)

    @Query("DELETE FROM exam_results WHERE id = :resultId")
    suspend fun deleteResultById(resultId: Long)

    @Query("DELETE FROM exam_results WHERE id IN (:resultIds)")
    suspend fun deleteResultsByIds(resultIds: List<Long>)

    @Query("DELETE FROM exam_results WHERE examName = :examName")
    suspend fun deleteResultsByExam(examName: String)

    @Query("DELETE FROM exam_results WHERE studentId = :studentId AND examName = :examName")
    suspend fun deleteResultsByStudentAndExam(studentId: Long, examName: String)

    // Fee Payments
    @Query("SELECT * FROM fee_payments ORDER BY year DESC, month DESC, paymentDate DESC, id DESC")
    fun observeAllPayments(): Flow<List<FeePaymentEntity>>

    @Query("SELECT * FROM fee_payments WHERE year = :year AND month = :month ORDER BY paymentDate DESC, id DESC")
    fun observePaymentsForMonth(year: Int, month: Int): Flow<List<FeePaymentEntity>>

    @Query("SELECT * FROM fee_payments WHERE studentId = :studentId ORDER BY year DESC, month DESC, paymentDate DESC")
    fun observePaymentsForStudent(studentId: Long): Flow<List<FeePaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: FeePaymentEntity): Long

    @Query("DELETE FROM fee_payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)

    // Admission Applications
    @Query("SELECT * FROM admission_applications ORDER BY submittedAt DESC")
    fun observeAllApplications(): Flow<List<AdmissionApplicationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApplication(application: AdmissionApplicationEntity): Long

    @Query("UPDATE admission_applications SET status = :status WHERE id = :applicationId")
    suspend fun updateApplicationStatus(applicationId: Long, status: String)

    @Query("DELETE FROM admission_applications WHERE id = :applicationId")
    suspend fun deleteApplicationById(applicationId: Long)

    // Backup Restore Helpers
    @Query("SELECT id FROM students")
    suspend fun getAllStudentIds(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<StudentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResults(results: List<ExamResultEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<FeePaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApplications(applications: List<AdmissionApplicationEntity>)

    // Exam Schedules
    @Query("SELECT * FROM exam_schedules ORDER BY examDate ASC, examTime ASC, id DESC")
    fun observeAllExamSchedules(): Flow<List<ExamScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamSchedule(schedule: ExamScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamSchedules(schedules: List<ExamScheduleEntity>)

    @Update
    suspend fun updateExamSchedule(schedule: ExamScheduleEntity)

    @Query("DELETE FROM exam_schedules WHERE id = :scheduleId")
    suspend fun deleteExamScheduleById(scheduleId: Long)

    // Class Routines
    @Query("SELECT * FROM class_routines ORDER BY dayOfWeek ASC, startTime ASC, id ASC")
    fun observeAllClassRoutines(): Flow<List<ClassRoutineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClassRoutine(routine: ClassRoutineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClassRoutines(routines: List<ClassRoutineEntity>)

    @Update
    suspend fun updateClassRoutine(routine: ClassRoutineEntity)

    @Query("DELETE FROM class_routines WHERE id = :routineId")
    suspend fun deleteClassRoutineById(routineId: Long)

    @androidx.room.Transaction
    suspend fun restoreBackup(
        students: List<StudentEntity>,
        attendance: List<AttendanceEntity>,
        results: List<ExamResultEntity>,
        payments: List<FeePaymentEntity>,
        applications: List<AdmissionApplicationEntity>,
        examSchedules: List<ExamScheduleEntity> = emptyList(),
        classRoutines: List<ClassRoutineEntity> = emptyList()
    ) {
        if (students.isNotEmpty()) insertStudents(students)
        val validStudentIds = getAllStudentIds().toHashSet()
        val validAttendance = attendance.filter { it.studentId in validStudentIds }
        val validResults = results.filter { it.studentId in validStudentIds }
        val validPayments = payments.filter { it.studentId in validStudentIds }

        if (validAttendance.isNotEmpty()) upsertAttendanceList(validAttendance)
        if (validResults.isNotEmpty()) insertResults(validResults)
        if (validPayments.isNotEmpty()) insertPayments(validPayments)
        if (applications.isNotEmpty()) insertApplications(applications)
        if (examSchedules.isNotEmpty()) insertExamSchedules(examSchedules)
        if (classRoutines.isNotEmpty()) insertClassRoutines(classRoutines)
    }
}

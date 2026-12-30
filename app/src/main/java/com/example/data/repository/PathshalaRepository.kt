package com.example.data.repository

import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.PathshalaDao
import com.example.data.local.StudentEntity
import kotlinx.coroutines.flow.Flow

class PathshalaRepository(private val dao: PathshalaDao) {

    val allStudents: Flow<List<StudentEntity>> = dao.observeAllStudents()
    val allAttendance: Flow<List<AttendanceEntity>> = dao.observeAllAttendance()
    val allResults: Flow<List<ExamResultEntity>> = dao.observeAllResults()
    val allPayments: Flow<List<FeePaymentEntity>> = dao.observeAllPayments()
    val allApplications: Flow<List<AdmissionApplicationEntity>> = dao.observeAllApplications()
    val allExamSchedules: Flow<List<ExamScheduleEntity>> = dao.observeAllExamSchedules()
    val allClassRoutines: Flow<List<ClassRoutineEntity>> = dao.observeAllClassRoutines()

    fun observeStudent(id: Long): Flow<StudentEntity?> = dao.observeStudentById(id)

    fun observeAttendanceByDate(date: String): Flow<List<AttendanceEntity>> =
        dao.observeAttendanceByDate(date)

    fun observeAttendanceForStudent(studentId: Long): Flow<List<AttendanceEntity>> =
        dao.observeAttendanceForStudent(studentId)

    fun observeResultsForStudent(studentId: Long): Flow<List<ExamResultEntity>> =
        dao.observeResultsForStudent(studentId)

    fun observePaymentsForStudent(studentId: Long): Flow<List<FeePaymentEntity>> =
        dao.observePaymentsForStudent(studentId)

    fun observePaymentsForMonth(year: Int, month: Int): Flow<List<FeePaymentEntity>> =
        dao.observePaymentsForMonth(year, month)

    suspend fun saveStudent(student: StudentEntity): Long {
        return if (student.id == 0L) {
            dao.insertStudent(student)
        } else {
            dao.updateStudent(student)
            student.id
        }
    }

    suspend fun deleteStudent(studentId: Long) {
        dao.deleteStudentById(studentId)
    }

    suspend fun setAttendance(
        studentId: Long,
        date: String,
        status: AttendanceStatus,
        note: String = ""
    ) {
        dao.upsertAttendance(
            AttendanceEntity(
                studentId = studentId,
                date = date,
                status = status.key,
                note = note.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markAllAttendance(
        studentIds: List<Long>,
        date: String,
        status: AttendanceStatus
    ) {
        val now = System.currentTimeMillis()
        val records = studentIds.map { id ->
            AttendanceEntity(
                studentId = id,
                date = date,
                status = status.key,
                updatedAt = now
            )
        }
        dao.upsertAttendanceList(records)
    }

    suspend fun clearAttendance(studentId: Long, date: String) {
        dao.deleteAttendance(studentId, date)
    }

    suspend fun saveResult(result: ExamResultEntity): Long {
        return if (result.id == 0L) {
            dao.insertResult(result)
        } else {
            dao.updateResult(result)
            result.id
        }
    }

    suspend fun saveResultsBulk(results: List<ExamResultEntity>) {
        if (results.isNotEmpty()) {
            dao.insertResults(results)
        }
    }

    suspend fun deleteResult(resultId: Long) {
        dao.deleteResultById(resultId)
    }

    suspend fun deleteResultsByIds(resultIds: List<Long>) {
        if (resultIds.isNotEmpty()) {
            dao.deleteResultsByIds(resultIds)
        }
    }

    suspend fun deleteResultsForExam(examName: String) {
        dao.deleteResultsByExam(examName)
    }

    suspend fun deleteResultsForStudentExam(studentId: Long, examName: String) {
        dao.deleteResultsByStudentAndExam(studentId, examName)
    }

    suspend fun recordPayment(payment: FeePaymentEntity): Long {
        return dao.insertPayment(payment)
    }

    suspend fun deletePayment(paymentId: Long) {
        dao.deletePaymentById(paymentId)
    }

    suspend fun submitApplication(application: AdmissionApplicationEntity): Long {
        return dao.insertApplication(application)
    }

    suspend fun updateApplicationStatus(applicationId: Long, status: AdmissionStatus) {
        dao.updateApplicationStatus(applicationId, status.key)
    }

    suspend fun deleteApplication(applicationId: Long) {
        dao.deleteApplicationById(applicationId)
    }

    suspend fun saveExamSchedule(schedule: ExamScheduleEntity): Long {
        return if (schedule.id == 0L) {
            dao.insertExamSchedule(schedule)
        } else {
            dao.updateExamSchedule(schedule)
            schedule.id
        }
    }

    suspend fun deleteExamSchedule(scheduleId: Long) {
        dao.deleteExamScheduleById(scheduleId)
    }

    suspend fun saveClassRoutine(routine: ClassRoutineEntity): Long {
        return if (routine.id == 0L) {
            dao.insertClassRoutine(routine)
        } else {
            dao.updateClassRoutine(routine)
            routine.id
        }
    }

    suspend fun saveClassRoutines(routines: List<ClassRoutineEntity>) {
        if (routines.isNotEmpty()) dao.insertClassRoutines(routines)
    }

    suspend fun deleteClassRoutine(routineId: Long) {
        dao.deleteClassRoutineById(routineId)
    }

    suspend fun restoreBackupPayload(payload: com.example.util.FullBackupPayload): com.example.util.RestoreSummary {
        dao.restoreBackup(
            students = payload.students,
            attendance = payload.attendance,
            results = payload.results,
            payments = payload.payments,
            applications = payload.applications,
            examSchedules = payload.examSchedules,
            classRoutines = payload.classRoutines
        )
        return com.example.util.RestoreSummary(
            students = payload.students.size,
            attendance = payload.attendance.size,
            results = payload.results.size,
            payments = payload.payments.size,
            applications = payload.applications.size,
            examSchedules = payload.examSchedules.size,
            classRoutines = payload.classRoutines.size
        )
    }

    suspend fun restoreStudentBundle(bundle: com.example.util.RecycledStudentBundle) {
        dao.insertStudent(bundle.student)
        if (bundle.attendance.isNotEmpty()) dao.upsertAttendanceList(bundle.attendance)
        if (bundle.results.isNotEmpty()) dao.insertResults(bundle.results)
        if (bundle.payments.isNotEmpty()) dao.insertPayments(bundle.payments)
    }

    suspend fun restoreApplication(application: AdmissionApplicationEntity) {
        dao.insertApplication(application)
    }
}

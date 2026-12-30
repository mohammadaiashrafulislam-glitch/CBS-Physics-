package com.example.util

import android.content.Context
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AttendanceEntity
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.StudentEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class RecycleBinItemType(val key: String, val labelBn: String) {
    STUDENT("student", "শিক্ষার্থী"),
    RESULTS("results", "ফলাফল"),
    PAYMENT("payment", "বেতন"),
    EXAM_SCHEDULE("exam_schedule", "পরীক্ষার সূচি"),
    CLASS_ROUTINE("class_routine", "ক্লাস রুটিন"),
    ADMISSION("admission", "ভর্তি আবেদন");

    companion object {
        fun fromKey(raw: String): RecycleBinItemType =
            entries.firstOrNull { it.key == raw } ?: RESULTS
    }
}

data class RecycleBinEntry(
    val id: String,
    val type: RecycleBinItemType,
    val title: String,
    val subtitle: String,
    val itemCount: Int,
    val deletedAtMillis: Long,
    val payloadJson: String
)

data class RecycledStudentBundle(
    val student: StudentEntity,
    val attendance: List<AttendanceEntity>,
    val results: List<ExamResultEntity>,
    val payments: List<FeePaymentEntity>
)

/**
 * Local JSON-backed Recycle Bin so deleted students, marks, fee receipts,
 * schedules, routines, and admission applications can always be restored.
 */
class RecycleBinStore(context: Context) {
    private val appContext = context.applicationContext
    private val binFile = File(appContext.filesDir, FILE_NAME)
    private val lock = Any()

    private val _entries = MutableStateFlow<List<RecycleBinEntry>>(readFromDisk())
    val entries: StateFlow<List<RecycleBinEntry>> = _entries.asStateFlow()

    fun add(entry: RecycleBinEntry) {
        synchronized(lock) {
            val updated = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
            writeToDisk(updated)
            _entries.value = updated
        }
    }

    fun remove(entryId: String) {
        synchronized(lock) {
            val updated = _entries.value.filterNot { it.id == entryId }
            writeToDisk(updated)
            _entries.value = updated
        }
    }

    fun clearAll() {
        synchronized(lock) {
            writeToDisk(emptyList())
            _entries.value = emptyList()
        }
    }

    private fun readFromDisk(): List<RecycleBinEntry> {
        if (!binFile.exists()) return emptyList()
        return runCatching {
            val raw = binFile.readText(Charsets.UTF_8)
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val type = RecycleBinItemType.fromKey(obj.optString("type"))
                    add(
                        RecycleBinEntry(
                            id = id,
                            type = type,
                            title = obj.optString("title"),
                            subtitle = obj.optString("subtitle"),
                            itemCount = obj.optInt("itemCount", 1).coerceAtLeast(1),
                            deletedAtMillis = obj.optLong("deletedAtMillis", System.currentTimeMillis()),
                            payloadJson = obj.optString("payloadJson")
                        )
                    )
                }
            }.sortedByDescending { it.deletedAtMillis }
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(list: List<RecycleBinEntry>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("type", entry.type.key)
                        put("title", entry.title)
                        put("subtitle", entry.subtitle)
                        put("itemCount", entry.itemCount)
                        put("deletedAtMillis", entry.deletedAtMillis)
                        put("payloadJson", entry.payloadJson)
                    }
                )
            }
            binFile.writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    companion object {
        private const val FILE_NAME = "cbs_physics_recycle_bin.json"
        private const val MAX_ENTRIES = 120

        private fun newId(): String = UUID.randomUUID().toString()

        fun createStudentEntry(
            student: StudentEntity,
            attendance: List<AttendanceEntity>,
            results: List<ExamResultEntity>,
            payments: List<FeePaymentEntity>
        ): RecycleBinEntry {
            val root = JSONObject().apply {
                put("student", studentToJson(student))
                put("attendance", JSONArray().apply { attendance.forEach { put(attendanceToJson(it)) } })
                put("results", JSONArray().apply { results.forEach { put(resultToJson(it)) } })
                put("payments", JSONArray().apply { payments.forEach { put(paymentToJson(it)) } })
            }
            val extra = buildList {
                if (results.isNotEmpty()) add("${results.size.toBengaliDigits()}টি ফলাফল")
                if (payments.isNotEmpty()) add("${payments.size.toBengaliDigits()}টি রসিদ")
                if (attendance.isNotEmpty()) add("${attendance.size.toBengaliDigits()}টি উপস্থিতি")
            }.joinToString(", ")
            val subtitle = buildString {
                append("${student.className} • রোল ${student.rollNumber.toBengaliDigits()}")
                if (extra.isNotBlank()) append(" • $extra")
            }
            return RecycleBinEntry(
                id = newId(),
                type = RecycleBinItemType.STUDENT,
                title = student.fullName,
                subtitle = subtitle,
                itemCount = 1 + results.size + payments.size + attendance.size,
                deletedAtMillis = System.currentTimeMillis(),
                payloadJson = root.toString()
            )
        }

        fun parseStudentBundle(payloadJson: String): RecycledStudentBundle? = runCatching {
            val root = JSONObject(payloadJson)
            val student = studentFromJson(root.getJSONObject("student"))
            val attArr = root.optJSONArray("attendance") ?: JSONArray()
            val resArr = root.optJSONArray("results") ?: JSONArray()
            val payArr = root.optJSONArray("payments") ?: JSONArray()
            RecycledStudentBundle(
                student = student,
                attendance = buildList {
                    for (i in 0 until attArr.length()) add(attendanceFromJson(attArr.getJSONObject(i)))
                },
                results = buildList {
                    for (i in 0 until resArr.length()) add(resultFromJson(resArr.getJSONObject(i)))
                },
                payments = buildList {
                    for (i in 0 until payArr.length()) add(paymentFromJson(payArr.getJSONObject(i)))
                }
            )
        }.getOrNull()

        fun createResultsEntry(
            results: List<ExamResultEntity>,
            title: String,
            subtitle: String
        ): RecycleBinEntry {
            val arr = JSONArray().apply { results.forEach { put(resultToJson(it)) } }
            return RecycleBinEntry(
                id = newId(),
                type = RecycleBinItemType.RESULTS,
                title = title,
                subtitle = subtitle,
                itemCount = results.size.coerceAtLeast(1),
                deletedAtMillis = System.currentTimeMillis(),
                payloadJson = arr.toString()
            )
        }

        fun parseResults(payloadJson: String): List<ExamResultEntity> = runCatching {
            val arr = JSONArray(payloadJson)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) add(resultFromJson(arr.getJSONObject(i)))
            }
        }.getOrDefault(emptyList())

        fun createPaymentEntry(payment: FeePaymentEntity, studentName: String): RecycleBinEntry =
            RecycleBinEntry(
                id = newId(),
                type = RecycleBinItemType.PAYMENT,
                title = "বেতনের রসিদ — ${studentName.ifBlank { "শিক্ষার্থী" }}",
                subtitle = "${payment.amountPaid.formatTaka()} • ${DateHelper.formatMonthYearBn(payment.year, payment.month)} (${payment.paymentDate})",
                itemCount = 1,
                deletedAtMillis = System.currentTimeMillis(),
                payloadJson = paymentToJson(payment).toString()
            )

        fun parsePayment(payloadJson: String): FeePaymentEntity? = runCatching {
            paymentFromJson(JSONObject(payloadJson))
        }.getOrNull()

        fun createExamScheduleEntry(schedule: ExamScheduleEntity): RecycleBinEntry =
            RecycleBinEntry(
                id = newId(),
                type = RecycleBinItemType.EXAM_SCHEDULE,
                title = "${schedule.title} — ${schedule.subject}",
                subtitle = "${schedule.examDate} • ${schedule.className.ifBlank { "সব শ্রেণি" }} • পূর্ণমান ${schedule.fullMarks.formatMarks()}",
                itemCount = 1,
                deletedAtMillis = System.currentTimeMillis(),
                payloadJson = scheduleToJson(schedule).toString()
            )

        fun parseExamSchedule(payloadJson: String): ExamScheduleEntity? = runCatching {
            scheduleFromJson(JSONObject(payloadJson))
        }.getOrNull()

        fun createClassRoutineEntry(routine: ClassRoutineEntity, dayLabel: String): RecycleBinEntry =
            RecycleBinEntry(
                id = newId(),
                type = RecycleBinItemType.CLASS_ROUTINE,
                title = "${routine.subject} ($dayLabel)",
                subtitle = "${routine.className} • ${routine.startTime}${if (routine.endTime.isNotBlank()) "–${routine.endTime}" else ""}",
                itemCount = 1,
                deletedAtMillis = System.currentTimeMillis(),
                payloadJson = routineToJson(routine).toString()
            )

        fun parseClassRoutine(payloadJson: String): ClassRoutineEntity? = runCatching {
            routineFromJson(JSONObject(payloadJson))
        }.getOrNull()

        fun createAdmissionEntry(application: AdmissionApplicationEntity): RecycleBinEntry =
            RecycleBinEntry(
                id = newId(),
                type = RecycleBinItemType.ADMISSION,
                title = "আবেদন — ${application.fullName}",
                subtitle = "${application.className} • ${application.guardianPhone} • কোড ${application.applicationCode}",
                itemCount = 1,
                deletedAtMillis = System.currentTimeMillis(),
                payloadJson = admissionToJson(application).toString()
            )

        fun parseAdmission(payloadJson: String): AdmissionApplicationEntity? = runCatching {
            admissionFromJson(JSONObject(payloadJson))
        }.getOrNull()

        private fun studentToJson(st: StudentEntity) = JSONObject().apply {
            put("id", st.id)
            put("fullName", st.fullName)
            put("className", st.className)
            put("section", st.section)
            put("rollNumber", st.rollNumber)
            put("gender", st.gender)
            put("guardianName", st.guardianName)
            put("guardianPhone", st.guardianPhone)
            put("address", st.address)
            put("dateOfBirth", st.dateOfBirth)
            put("bloodGroup", st.bloodGroup)
            put("monthlyFee", st.monthlyFee)
            put("admissionDate", st.admissionDate)
            put("photoUri", st.photoUri)
            put("notes", st.notes)
        }

        private fun studentFromJson(o: JSONObject) = StudentEntity(
            id = o.optLong("id", 0L),
            fullName = o.optString("fullName"),
            className = o.optString("className"),
            section = o.optString("section"),
            rollNumber = o.optString("rollNumber"),
            gender = o.optString("gender", "ছাত্র"),
            guardianName = o.optString("guardianName"),
            guardianPhone = o.optString("guardianPhone"),
            address = o.optString("address"),
            dateOfBirth = o.optString("dateOfBirth"),
            bloodGroup = o.optString("bloodGroup"),
            monthlyFee = o.optDouble("monthlyFee", 0.0),
            admissionDate = o.optString("admissionDate"),
            photoUri = o.optString("photoUri"),
            notes = o.optString("notes")
        )

        private fun attendanceToJson(a: AttendanceEntity) = JSONObject().apply {
            put("id", a.id)
            put("studentId", a.studentId)
            put("date", a.date)
            put("status", a.status)
            put("note", a.note)
            put("updatedAt", a.updatedAt)
        }

        private fun attendanceFromJson(o: JSONObject) = AttendanceEntity(
            id = o.optLong("id", 0L),
            studentId = o.optLong("studentId", 0L),
            date = o.optString("date"),
            status = o.optString("status"),
            note = o.optString("note"),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )

        private fun resultToJson(r: ExamResultEntity) = JSONObject().apply {
            put("id", r.id)
            put("studentId", r.studentId)
            put("examName", r.examName)
            put("subject", r.subject)
            put("obtainedMarks", r.obtainedMarks)
            put("fullMarks", r.fullMarks)
            put("examDate", r.examDate)
            put("remarks", r.remarks)
            put("createdAt", r.createdAt)
        }

        private fun resultFromJson(o: JSONObject) = ExamResultEntity(
            id = o.optLong("id", 0L),
            studentId = o.optLong("studentId", 0L),
            examName = o.optString("examName"),
            subject = o.optString("subject"),
            obtainedMarks = o.optDouble("obtainedMarks", 0.0),
            fullMarks = o.optDouble("fullMarks", 100.0),
            examDate = o.optString("examDate"),
            remarks = o.optString("remarks"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )

        private fun paymentToJson(p: FeePaymentEntity) = JSONObject().apply {
            put("id", p.id)
            put("studentId", p.studentId)
            put("year", p.year)
            put("month", p.month)
            put("amountPaid", p.amountPaid)
            put("paymentDate", p.paymentDate)
            put("paymentMethod", p.paymentMethod)
            put("receiptNo", p.receiptNo)
            put("notes", p.notes)
            put("createdAt", p.createdAt)
        }

        private fun paymentFromJson(o: JSONObject) = FeePaymentEntity(
            id = o.optLong("id", 0L),
            studentId = o.optLong("studentId", 0L),
            year = o.optInt("year", 2026),
            month = o.optInt("month", 1),
            amountPaid = o.optDouble("amountPaid", 0.0),
            paymentDate = o.optString("paymentDate"),
            paymentMethod = o.optString("paymentMethod", "নগদ"),
            receiptNo = o.optString("receiptNo"),
            notes = o.optString("notes"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )

        private fun scheduleToJson(s: ExamScheduleEntity) = JSONObject().apply {
            put("id", s.id)
            put("title", s.title)
            put("className", s.className)
            put("subject", s.subject)
            put("examDate", s.examDate)
            put("examTime", s.examTime)
            put("fullMarks", s.fullMarks)
            put("syllabus", s.syllabus)
            put("createdAt", s.createdAt)
        }

        private fun scheduleFromJson(o: JSONObject) = ExamScheduleEntity(
            id = o.optLong("id", 0L),
            title = o.optString("title"),
            className = o.optString("className"),
            subject = o.optString("subject"),
            examDate = o.optString("examDate"),
            examTime = o.optString("examTime"),
            fullMarks = o.optDouble("fullMarks", 100.0),
            syllabus = o.optString("syllabus"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )

        private fun routineToJson(r: ClassRoutineEntity) = JSONObject().apply {
            put("id", r.id)
            put("className", r.className)
            put("dayOfWeek", r.dayOfWeek)
            put("startTime", r.startTime)
            put("endTime", r.endTime)
            put("subject", r.subject)
            put("roomOrBatch", r.roomOrBatch)
            put("note", r.note)
            put("createdAt", r.createdAt)
        }

        private fun routineFromJson(o: JSONObject) = ClassRoutineEntity(
            id = o.optLong("id", 0L),
            className = o.optString("className"),
            dayOfWeek = o.optInt("dayOfWeek", 0),
            startTime = o.optString("startTime"),
            endTime = o.optString("endTime"),
            subject = o.optString("subject"),
            roomOrBatch = o.optString("roomOrBatch"),
            note = o.optString("note"),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )

        private fun admissionToJson(a: AdmissionApplicationEntity) = JSONObject().apply {
            put("id", a.id)
            put("applicationCode", a.applicationCode)
            put("fullName", a.fullName)
            put("className", a.className)
            put("section", a.section)
            put("gender", a.gender)
            put("guardianName", a.guardianName)
            put("guardianPhone", a.guardianPhone)
            put("address", a.address)
            put("previousSchool", a.previousSchool)
            put("dateOfBirth", a.dateOfBirth)
            put("bloodGroup", a.bloodGroup)
            put("notes", a.notes)
            put("status", a.status)
            put("submittedAt", a.submittedAt)
            put("photoUri", a.photoUri)
        }

        private fun admissionFromJson(o: JSONObject) = AdmissionApplicationEntity(
            id = o.optLong("id", 0L),
            applicationCode = o.optString("applicationCode"),
            fullName = o.optString("fullName"),
            className = o.optString("className"),
            section = o.optString("section"),
            gender = o.optString("gender", "ছাত্র"),
            guardianName = o.optString("guardianName"),
            guardianPhone = o.optString("guardianPhone"),
            address = o.optString("address"),
            previousSchool = o.optString("previousSchool"),
            dateOfBirth = o.optString("dateOfBirth"),
            bloodGroup = o.optString("bloodGroup"),
            notes = o.optString("notes"),
            status = o.optString("status"),
            submittedAt = o.optLong("submittedAt", System.currentTimeMillis()),
            photoUri = o.optString("photoUri")
        )
    }
}

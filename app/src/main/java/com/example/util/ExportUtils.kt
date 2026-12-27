package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.StudentEntity
import com.example.ui.PathshalaUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

private const val UTF8_BOM = "\uFEFF"
private const val MAX_RESTORE_BYTES = 20L * 1024L * 1024L // 20 MB guard

data class FullBackupPayload(
    val students: List<StudentEntity>,
    val attendance: List<AttendanceEntity>,
    val results: List<ExamResultEntity>,
    val payments: List<FeePaymentEntity>,
    val applications: List<AdmissionApplicationEntity>,
    val examSchedules: List<ExamScheduleEntity> = emptyList(),
    val classRoutines: List<ClassRoutineEntity> = emptyList(),
    val customClasses: List<String> = emptyList()
) {
    val totalRecords: Int
        get() = students.size + attendance.size + results.size + payments.size +
            applications.size + examSchedules.size + classRoutines.size
}

data class RestoreSummary(
    val students: Int,
    val attendance: Int,
    val results: Int,
    val payments: Int,
    val applications: Int,
    val examSchedules: Int = 0,
    val classRoutines: Int = 0
)

enum class ExportOption(
    val titleBn: String,
    val subtitleBn: String,
    val mimeType: String,
    val filePrefix: String,
    val extension: String
) {
    FULL_JSON(
        titleBn = "সম্পূর্ণ ব্যাকআপ (JSON)",
        subtitleBn = "শিক্ষার্থী, উপস্থিতি, ফলাফল ও বেতন — সব এক ফাইলে",
        mimeType = "application/json",
        filePrefix = "cbs_physics_full_backup",
        extension = "json"
    ),
    STUDENTS_CSV(
        titleBn = "শিক্ষার্থীদের তালিকা (CSV)",
        subtitleBn = "Excel বা Google Sheets-এ খোলার উপযোগী",
        mimeType = "text/csv",
        filePrefix = "cbs_physics_students",
        extension = "csv"
    ),
    ATTENDANCE_CSV(
        titleBn = "উপস্থিতির রেকর্ড (CSV)",
        subtitleBn = "তারিখভিত্তিক সকল উপস্থিতি ও অনুপস্থিতির তালিকা",
        mimeType = "text/csv",
        filePrefix = "cbs_physics_attendance",
        extension = "csv"
    ),
    RESULTS_CSV(
        titleBn = "পরীক্ষার ফলাফল (CSV)",
        subtitleBn = "নম্বর, শতকরা হার, গ্রেড ও জিপিএসহ সম্পূর্ণ তালিকা",
        mimeType = "text/csv",
        filePrefix = "cbs_physics_results",
        extension = "csv"
    ),
    FEES_CSV(
        titleBn = "বেতন আদায়ের হিসাব (CSV)",
        subtitleBn = "রসিদ নম্বর, মাধ্যম ও তারিখসহ সকল পরিশোধের তথ্য",
        mimeType = "text/csv",
        filePrefix = "cbs_physics_fees",
        extension = "csv"
    );

    fun suggestedFileName(isoDate: String = DateHelper.todayIso()): String =
        "${filePrefix}_$isoDate.$extension"
}

object ExportGenerator {

    private fun csvCell(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    private fun csvRow(vararg values: String): String =
        values.joinToString(",") { csvCell(it) }

    fun generateContent(option: ExportOption, state: PathshalaUiState): String = when (option) {
        ExportOption.FULL_JSON -> buildFullBackupJson(state)
        ExportOption.STUDENTS_CSV -> buildStudentsCsv(state)
        ExportOption.ATTENDANCE_CSV -> buildAttendanceCsv(state)
        ExportOption.RESULTS_CSV -> buildResultsCsv(state)
        ExportOption.FEES_CSV -> buildFeesCsv(state)
    }

    fun buildStudentsCsv(state: PathshalaUiState): String = buildString {
        append(UTF8_BOM)
        appendLine(
            csvRow(
                "আইডি", "নাম", "শ্রেণি", "শাখা", "রোল", "লিঙ্গ",
                "অভিভাবকের নাম", "অভিভাবকের মোবাইল", "ঠিকানা",
                "জন্ম তারিখ", "রক্তের গ্রুপ", "মাসিক বেতন", "ভর্তির তারিখ", "নোট"
            )
        )
        state.students.forEach { st ->
            appendLine(
                csvRow(
                    st.id.toString(),
                    st.fullName,
                    st.className,
                    st.section,
                    st.rollNumber,
                    st.gender,
                    st.guardianName,
                    st.guardianPhone,
                    st.address,
                    st.dateOfBirth,
                    st.bloodGroup,
                    String.format(Locale.US, "%.2f", st.monthlyFee),
                    st.admissionDate,
                    st.notes
                )
            )
        }
    }

    fun buildAttendanceCsv(state: PathshalaUiState): String = buildString {
        val studentMap = state.students.associateBy { it.id }
        append(UTF8_BOM)
        appendLine(csvRow("তারিখ", "শিক্ষার্থীর নাম", "শ্রেণি", "রোল", "অবস্থা", "নোট"))
        state.attendance.sortedByDescending { it.date }.forEach { att ->
            val st = studentMap[att.studentId]
            val statusLabel = AttendanceStatus.fromKey(att.status)?.labelBn ?: att.status
            appendLine(
                csvRow(
                    att.date,
                    st?.fullName ?: "অজানা (#${att.studentId})",
                    st?.className.orEmpty(),
                    st?.rollNumber.orEmpty(),
                    statusLabel,
                    att.note
                )
            )
        }
    }

    fun buildResultsCsv(state: PathshalaUiState): String = buildString {
        val studentMap = state.students.associateBy { it.id }
        append(UTF8_BOM)
        appendLine(
            csvRow(
                "পরীক্ষার নাম", "শিক্ষার্থীর নাম", "শ্রেণি", "রোল",
                "বিষয়", "প্রাপ্ত নম্বর", "পূর্ণমান", "শতকরা (%)",
                "গ্রেড", "জিপিএ", "তারিখ", "মন্তব্য"
            )
        )
        state.results.sortedWith(compareBy({ it.examName }, { it.studentId }, { it.subject }))
            .forEach { res ->
                val st = studentMap[res.studentId]
                val pct = GradeCalculator.percentage(res.obtainedMarks, res.fullMarks)
                val grade = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
                appendLine(
                    csvRow(
                        res.examName,
                        st?.fullName ?: "অজানা (#${res.studentId})",
                        st?.className.orEmpty(),
                        st?.rollNumber.orEmpty(),
                        res.subject,
                        String.format(Locale.US, "%.2f", res.obtainedMarks),
                        String.format(Locale.US, "%.2f", res.fullMarks),
                        String.format(Locale.US, "%.1f", pct),
                        grade.letter,
                        String.format(Locale.US, "%.2f", grade.gpa),
                        res.examDate,
                        res.remarks
                    )
                )
            }
    }

    fun buildFeesCsv(state: PathshalaUiState): String = buildString {
        val studentMap = state.students.associateBy { it.id }
        append(UTF8_BOM)
        appendLine(
            csvRow(
                "রসিদ নং", "শিক্ষার্থীর নাম", "শ্রেণি", "রোল",
                "বছর", "মাস", "পরিশোধিত টাকা", "মাধ্যম", "তারিখ", "নোট"
            )
        )
        state.payments.forEach { pay ->
            val st = studentMap[pay.studentId]
            val monthName = AcademicConstants.monthNamesBn.getOrElse(pay.month - 1) { pay.month.toString() }
            appendLine(
                csvRow(
                    pay.receiptNo,
                    st?.fullName ?: "অজানা (#${pay.studentId})",
                    st?.className.orEmpty(),
                    st?.rollNumber.orEmpty(),
                    pay.year.toString(),
                    monthName,
                    String.format(Locale.US, "%.2f", pay.amountPaid),
                    pay.paymentMethod,
                    pay.paymentDate,
                    pay.notes
                )
            )
        }
    }

    fun buildFullBackupJson(
        state: PathshalaUiState,
        includeTimestamp: Boolean = true
    ): String {
        val root = JSONObject().apply {
            put("app", "CBS Physics")
            if (includeTimestamp) {
                put("exportedAt", DateHelper.todayIso())
                put("exportedAtMillis", System.currentTimeMillis())
            }

            put("students", JSONArray().apply {
                state.students.forEach { st ->
                    put(JSONObject().apply {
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
                        put("notes", st.notes)
                        put("createdAt", st.createdAt)
                    })
                }
            })

            put("attendance", JSONArray().apply {
                state.attendance.forEach { att ->
                    put(JSONObject().apply {
                        put("id", att.id)
                        put("studentId", att.studentId)
                        put("date", att.date)
                        put("status", att.status)
                        put("note", att.note)
                        put("updatedAt", att.updatedAt)
                    })
                }
            })

            put("examResults", JSONArray().apply {
                state.results.forEach { res ->
                    put(JSONObject().apply {
                        put("id", res.id)
                        put("studentId", res.studentId)
                        put("examName", res.examName)
                        put("subject", res.subject)
                        put("obtainedMarks", res.obtainedMarks)
                        put("fullMarks", res.fullMarks)
                        put("examDate", res.examDate)
                        put("remarks", res.remarks)
                        put("createdAt", res.createdAt)
                    })
                }
            })

            put("feePayments", JSONArray().apply {
                state.payments.forEach { pay ->
                    put(JSONObject().apply {
                        put("id", pay.id)
                        put("studentId", pay.studentId)
                        put("year", pay.year)
                        put("month", pay.month)
                        put("amountPaid", pay.amountPaid)
                        put("paymentDate", pay.paymentDate)
                        put("paymentMethod", pay.paymentMethod)
                        put("receiptNo", pay.receiptNo)
                        put("notes", pay.notes)
                        put("createdAt", pay.createdAt)
                    })
                }
            })

            put("admissionApplications", JSONArray().apply {
                state.applications.forEach { app ->
                    put(JSONObject().apply {
                        put("id", app.id)
                        put("applicationCode", app.applicationCode)
                        put("fullName", app.fullName)
                        put("className", app.className)
                        put("section", app.section)
                        put("gender", app.gender)
                        put("guardianName", app.guardianName)
                        put("guardianPhone", app.guardianPhone)
                        put("address", app.address)
                        put("dateOfBirth", app.dateOfBirth)
                        put("bloodGroup", app.bloodGroup)
                        put("previousSchool", app.previousSchool)
                        put("notes", app.notes)
                        put("status", app.status)
                        put("submittedAt", app.submittedAt)
                    })
                }
            })

            put("examSchedules", JSONArray().apply {
                state.examSchedules.forEach { sch ->
                    put(JSONObject().apply {
                        put("id", sch.id)
                        put("title", sch.title)
                        put("subject", sch.subject)
                        put("className", sch.className)
                        put("fullMarks", sch.fullMarks)
                        put("examDate", sch.examDate)
                        put("examTime", sch.examTime)
                        put("syllabus", sch.syllabus)
                        put("createdAt", sch.createdAt)
                    })
                }
            })

            put("classRoutines", JSONArray().apply {
                state.classRoutines.forEach { rt ->
                    put(JSONObject().apply {
                        put("id", rt.id)
                        put("dayOfWeek", rt.dayOfWeek)
                        put("startTime", rt.startTime)
                        put("endTime", rt.endTime)
                        put("subject", rt.subject)
                        put("className", rt.className)
                        put("roomOrBatch", rt.roomOrBatch)
                        put("note", rt.note)
                        put("createdAt", rt.createdAt)
                    })
                }
            })

            put("customClasses", JSONArray().apply {
                state.customClasses.forEach { put(it) }
            })
        }
        return root.toString(2)
    }

    fun parseFullBackupJson(jsonText: String): Result<FullBackupPayload> = runCatching {
        val cleaned = jsonText.removePrefix(UTF8_BOM).trim()
        if (cleaned.isEmpty()) error("ফাইলটি খালি")
        val root = JSONObject(cleaned)

        val studentsArr = root.optJSONArray("students")
        val attendanceArr = root.optJSONArray("attendance")
        val resultsArr = root.optJSONArray("examResults")
        val paymentsArr = root.optJSONArray("feePayments")
        val applicationsArr = root.optJSONArray("admissionApplications")
        val examSchedulesArr = root.optJSONArray("examSchedules")
        val classRoutinesArr = root.optJSONArray("classRoutines")

        if (studentsArr == null && attendanceArr == null && resultsArr == null &&
            paymentsArr == null && applicationsArr == null && examSchedulesArr == null &&
            classRoutinesArr == null
        ) {
            error("এটি CBS Physics-এর সঠিক JSON ব্যাকআপ ফাইল নয়")
        }

        val students = buildList {
            if (studentsArr != null) {
                for (i in 0 until studentsArr.length()) {
                    val o = studentsArr.optJSONObject(i) ?: continue
                    val fullName = o.optString("fullName").trim()
                    val className = o.optString("className").trim()
                    if (fullName.isEmpty() || className.isEmpty()) continue
                    add(
                        StudentEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            fullName = fullName,
                            className = className,
                            section = o.optString("section"),
                            rollNumber = o.optString("rollNumber"),
                            gender = o.optString("gender", "ছাত্র").ifBlank { "ছাত্র" },
                            guardianName = o.optString("guardianName"),
                            guardianPhone = o.optString("guardianPhone"),
                            address = o.optString("address"),
                            dateOfBirth = o.optString("dateOfBirth"),
                            bloodGroup = o.optString("bloodGroup"),
                            monthlyFee = o.optDouble("monthlyFee", 500.0)
                                .takeIf { it.isFinite() && it >= 0.0 } ?: 500.0,
                            admissionDate = o.optString("admissionDate"),
                            photoUri = null,
                            notes = o.optString("notes"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val attendance = buildList {
            if (attendanceArr != null) {
                for (i in 0 until attendanceArr.length()) {
                    val o = attendanceArr.optJSONObject(i) ?: continue
                    val studentId = o.optLong("studentId", -1L)
                    val date = o.optString("date").trim()
                    val status = o.optString("status").trim()
                    if (studentId <= 0L || date.isEmpty() || AttendanceStatus.fromKey(status) == null) continue
                    add(
                        AttendanceEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            studentId = studentId,
                            date = date,
                            status = status,
                            note = o.optString("note"),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val results = buildList {
            if (resultsArr != null) {
                for (i in 0 until resultsArr.length()) {
                    val o = resultsArr.optJSONObject(i) ?: continue
                    val studentId = o.optLong("studentId", -1L)
                    val examName = o.optString("examName").trim()
                    val subject = o.optString("subject").trim()
                    if (studentId <= 0L || examName.isEmpty() || subject.isEmpty()) continue
                    val obtained = o.optDouble("obtainedMarks", 0.0)
                        .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                    val full = o.optDouble("fullMarks", 100.0)
                        .takeIf { it.isFinite() && it > 0.0 } ?: 100.0
                    add(
                        ExamResultEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            studentId = studentId,
                            examName = examName,
                            subject = subject,
                            obtainedMarks = obtained,
                            fullMarks = full,
                            examDate = o.optString("examDate"),
                            remarks = o.optString("remarks"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val payments = buildList {
            if (paymentsArr != null) {
                for (i in 0 until paymentsArr.length()) {
                    val o = paymentsArr.optJSONObject(i) ?: continue
                    val studentId = o.optLong("studentId", -1L)
                    val year = o.optInt("year", 0)
                    val month = o.optInt("month", 0)
                    if (studentId <= 0L || year !in 2000..2100 || month !in 1..12) continue
                    val amount = o.optDouble("amountPaid", 0.0)
                        .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                    add(
                        FeePaymentEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            studentId = studentId,
                            year = year,
                            month = month,
                            amountPaid = amount,
                            paymentDate = o.optString("paymentDate"),
                            paymentMethod = o.optString("paymentMethod", "নগদ").ifBlank { "নগদ" },
                            receiptNo = o.optString("receiptNo"),
                            notes = o.optString("notes"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val applications = buildList {
            if (applicationsArr != null) {
                for (i in 0 until applicationsArr.length()) {
                    val o = applicationsArr.optJSONObject(i) ?: continue
                    val code = o.optString("applicationCode").trim()
                    val fullName = o.optString("fullName").trim()
                    val className = o.optString("className").trim()
                    if (code.isEmpty() || fullName.isEmpty() || className.isEmpty()) continue
                    val rawStatus = o.optString("status", AdmissionStatus.PENDING.key)
                    add(
                        AdmissionApplicationEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            applicationCode = code,
                            fullName = fullName,
                            className = className,
                            section = o.optString("section"),
                            gender = o.optString("gender", "ছাত্র").ifBlank { "ছাত্র" },
                            guardianName = o.optString("guardianName"),
                            guardianPhone = o.optString("guardianPhone"),
                            address = o.optString("address"),
                            dateOfBirth = o.optString("dateOfBirth"),
                            bloodGroup = o.optString("bloodGroup"),
                            previousSchool = o.optString("previousSchool"),
                            photoUri = null,
                            notes = o.optString("notes"),
                            status = AdmissionStatus.fromKey(rawStatus).key,
                            submittedAt = o.optLong("submittedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val examSchedules = buildList<ExamScheduleEntity> {
            if (examSchedulesArr != null) {
                for (i in 0 until examSchedulesArr.length()) {
                    val o = examSchedulesArr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    val subject = o.optString("subject").trim()
                    val examDate = o.optString("examDate").trim()
                    if (title.isEmpty() || subject.isEmpty() || examDate.isEmpty()) continue
                    val full = o.optDouble("fullMarks", 100.0)
                        .takeIf { it.isFinite() && it > 0.0 } ?: 100.0
                    add(
                        ExamScheduleEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            title = title,
                            subject = subject,
                            className = o.optString("className").trim(),
                            fullMarks = full,
                            examDate = examDate,
                            examTime = o.optString("examTime").trim(),
                            syllabus = o.optString("syllabus").trim(),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val classRoutines = buildList<ClassRoutineEntity> {
            if (classRoutinesArr != null) {
                for (i in 0 until classRoutinesArr.length()) {
                    val o = classRoutinesArr.optJSONObject(i) ?: continue
                    val day = o.optInt("dayOfWeek", -1)
                    val startTime = o.optString("startTime").trim()
                    val subject = o.optString("subject").trim()
                    if (day !in 0..6 || startTime.isEmpty() || subject.isEmpty()) continue
                    add(
                        ClassRoutineEntity(
                            id = o.optLong("id", 0L).coerceAtLeast(0L),
                            dayOfWeek = day,
                            startTime = startTime,
                            endTime = o.optString("endTime").trim(),
                            subject = subject,
                            className = o.optString("className").trim(),
                            roomOrBatch = o.optString("roomOrBatch").trim(),
                            note = o.optString("note").trim(),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }

        val customClassesArr = root.optJSONArray("customClasses")
        val customClasses = buildList<String> {
            if (customClassesArr != null) {
                for (i in 0 until customClassesArr.length()) {
                    val clean = CustomClassesStore.normalize(customClassesArr.optString(i))
                    if (clean.isNotEmpty() && none { it.equals(clean, ignoreCase = true) }) {
                        add(clean)
                    }
                }
            }
        }

        FullBackupPayload(
            students = students,
            attendance = attendance,
            results = results,
            payments = payments,
            applications = applications,
            examSchedules = examSchedules,
            classRoutines = classRoutines,
            customClasses = customClasses
        )
    }

    suspend fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("ফাইলটি খোলা যায়নি")
                Unit
            }
        }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_RESTORE_BYTES) {
                            error("ফাইলটি অতিরিক্ত বড় (সর্বোচ্চ ২০ MB)")
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toString(Charsets.UTF_8.name())
                } ?: error("ব্যাকআপ ফাইলটি পড়া যায়নি")
            }
        }

    suspend fun shareBackupFileToDrive(
        context: Context,
        jsonContent: String,
        rawFileName: String = ExportOption.FULL_JSON.suggestedFileName()
    ): Result<Unit> {
        val backupFileResult = withContext(Dispatchers.IO) {
            runCatching {
                val safeBase = rawFileName
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    .let { if (it.endsWith(".json", ignoreCase = true)) it else "$it.json" }

                val backupsDir = File(context.cacheDir, "backups").apply { mkdirs() }
                // Clean older temporary backup files so cache stays tidy
                backupsDir.listFiles()?.forEach { old ->
                    if (old.isFile && old.name != safeBase) old.delete()
                }
                val targetFile = File(backupsDir, safeBase)
                val canonicalDir = backupsDir.canonicalPath + File.separator
                require(targetFile.canonicalPath.startsWith(canonicalDir)) {
                    "অবৈধ ফাইলের নাম"
                }
                targetFile.writeText(jsonContent, Charsets.UTF_8)
                targetFile
            }
        }

        val file = backupFileResult.getOrElse { return Result.failure(it) }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "CBS Physics Backup (${DateHelper.todayIso()})")
                putExtra(Intent.EXTRA_TEXT, "CBS Physics সম্পূর্ণ ডেটা ব্যাকআপ ফাইল (${DateHelper.todayIso()})")
                clipData = ClipData.newUri(context.contentResolver, "CBS Physics Backup", contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Google Drive-এ ব্যাকআপ সেভ করুন")
            context.startActivity(chooser)
            Unit
        }
    }

    fun buildSingleStudentPortalJson(
        student: StudentEntity,
        state: PathshalaUiState
    ): String {
        val singleState = state.copy(
            students = listOf(student),
            attendance = state.attendance.filter { it.studentId == student.id },
            results = state.results.filter { it.studentId == student.id },
            payments = state.payments.filter { it.studentId == student.id },
            applications = emptyList(),
            examSchedules = state.examSchedules.filter {
                it.className.isBlank() || it.className == student.className
            },
            classRoutines = state.classRoutines.filter {
                it.className.isBlank() || it.className == student.className
            },
            customClasses = listOf(student.className)
        )
        val obj = JSONObject(buildFullBackupJson(singleState, includeTimestamp = true))
        obj.put("portalMode", "single_student")
        obj.put("studentId", student.id)
        return obj.toString(2)
    }

    suspend fun shareSingleStudentJson(
        context: Context,
        student: StudentEntity,
        jsonContent: String
    ): Result<Unit> {
        val studentFileResult = withContext(Dispatchers.IO) {
            runCatching {
                val safeName = "cbs_physics_student_${student.id}_${DateHelper.todayIso()}.json"
                val cardsDir = File(context.cacheDir, "backups").apply { mkdirs() }
                cardsDir.listFiles()?.forEach { old ->
                    if (old.isFile && old.name.startsWith("cbs_physics_student_") && old.name != safeName) {
                        old.delete()
                    }
                }
                val targetFile = File(cardsDir, safeName)
                val canonicalDir = cardsDir.canonicalPath + File.separator
                require(targetFile.canonicalPath.startsWith(canonicalDir)) {
                    "অবৈধ ফাইলের নাম"
                }
                targetFile.writeText(jsonContent, Charsets.UTF_8)
                targetFile
            }
        }

        val file = studentFileResult.getOrElse { return Result.failure(it) }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "CBS Physics — ${student.fullName} (${student.displayStudentId()})")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "${buildStudentIdShareText(student)}\n\nটিপস: এই কার্ডটি সরাসরি CBS Physics অ্যাপ দিয়ে খুললে আপনার সব তথ্য সুন্দরভাবে দেখতে পাবেন।"
                )
                clipData = ClipData.newUri(context.contentResolver, "CBS Physics শিক্ষার্থী কার্ড", contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "শিক্ষার্থী কার্ড শেয়ার করুন")
            context.startActivity(chooser)
            Unit
        }
    }
}

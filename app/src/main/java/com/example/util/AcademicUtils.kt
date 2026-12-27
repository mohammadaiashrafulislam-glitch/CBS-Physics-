package com.example.util

import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.RoutineDays
import com.example.data.local.StudentEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

object AcademicConstants {
    const val TEACHER_PHONE_DISPLAY = "০১৮২৭-২৭৯২১০"
    const val TEACHER_PHONE_RAW = "01827279210"
    const val TEACHER_WHATSAPP_URL = "https://wa.me/8801827279210?s=t"

    val classes = listOf(
        "প্লে",
        "নার্সারি",
        "কেজি",
        "১ম শ্রেণি",
        "২য় শ্রেণি",
        "৩য় শ্রেণি",
        "৪র্থ শ্রেণি",
        "৫ম শ্রেণি",
        "৬ষ্ঠ শ্রেণি",
        "৭ম শ্রেণি",
        "৮ম শ্রেণি",
        "৯ম শ্রেণি",
        "১০ম শ্রেণি",
        "একাদশ",
        "দ্বাদশ"
    )

    val sections = listOf("ক", "খ", "গ", "ঘ")
    val genders = listOf("ছাত্র", "ছাত্রী", "অন্যান্য")
    val bloodGroups = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    val examNames = listOf(
        "১ম সাময়িক",
        "২য় সাময়িক",
        "বার্ষিক পরীক্ষা",
        "মাসিক টেস্ট",
        "মডেল টেস্ট"
    )

    val subjects = listOf(
        "বাংলা",
        "ইংরেজি",
        "গণিত",
        "বিজ্ঞান",
        "বাংলাদেশ ও বিশ্বপরিচয়",
        "ধর্ম ও নৈতিক শিক্ষা",
        "তথ্য ও যোগাযোগ প্রযুক্তি",
        "পদার্থবিজ্ঞান",
        "রসায়ন",
        "জীববিজ্ঞান",
        "উচ্চতর গণিত",
        "হিসাববিজ্ঞান"
    )

    val paymentMethods = listOf("নগদ", "বিকাশ", "নগদ অ্যাপ", "রকেট", "ব্যাংক")

    val monthNamesBn = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল",
        "মে", "জুন", "জুলাই", "আগস্ট",
        "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    val weekdayNamesBn = mapOf(
        Calendar.SUNDAY to "রবিবার",
        Calendar.MONDAY to "সোমবার",
        Calendar.TUESDAY to "মঙ্গলবার",
        Calendar.WEDNESDAY to "বুধবার",
        Calendar.THURSDAY to "বৃহস্পতিবার",
        Calendar.FRIDAY to "শুক্রবার",
        Calendar.SATURDAY to "শনিবার"
    )
}

object DateHelper {
    private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayIso(): String = isoFormat().format(Calendar.getInstance().time)

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun shiftDate(isoDate: String, deltaDays: Int): String {
        val cal = parseIsoToCalendar(isoDate)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return isoFormat().format(cal.time)
    }

    fun parseIsoToCalendar(isoDate: String): Calendar {
        val cal = Calendar.getInstance()
        runCatching {
            val parsed = isoFormat().parse(isoDate)
            if (parsed != null) cal.time = parsed
        }
        return cal
    }

    fun millisToIso(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return isoFormat().format(cal.time)
    }

    fun isoToMillis(isoDate: String): Long = parseIsoToCalendar(isoDate).timeInMillis

    fun formatDisplayBn(isoDate: String): String {
        val cal = parseIsoToCalendar(isoDate)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val year = cal.get(Calendar.YEAR)
        val monthName = AcademicConstants.monthNamesBn[monthIdx]
        return "${day.toBengaliDigits()} $monthName ${year.toBengaliDigits()}"
    }

    fun formatShortWithWeekdayBn(isoDate: String): String {
        val cal = parseIsoToCalendar(isoDate)
        val weekday = AcademicConstants.weekdayNamesBn[cal.get(Calendar.DAY_OF_WEEK)].orEmpty()
        return if (weekday.isNotBlank()) "${formatDisplayBn(isoDate)} ($weekday)" else formatDisplayBn(isoDate)
    }

    fun formatMonthYearBn(year: Int, month: Int): String {
        val idx = (month - 1).coerceIn(0, 11)
        return "${AcademicConstants.monthNamesBn[idx]} ${year.toBengaliDigits()}"
    }

    fun yearMonthPrefix(year: Int, month: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month)

    fun shiftMonth(year: Int, month: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun generateReceiptNo(studentId: Long, year: Int, month: Int): String {
        val suffix = (System.currentTimeMillis() % 10000).toString().padStart(4, '0')
        return "PS-${year % 100}${month.toString().padStart(2, '0')}-${studentId}-$suffix"
    }
}

data class GradeInfo(
    val letter: String,
    val gpa: Double,
    val isPass: Boolean
)

object GradeCalculator {
    // Standard Bangladesh NCTB 5.00 GPA scale
    fun evaluate(obtained: Double, fullMarks: Double): GradeInfo {
        if (fullMarks <= 0.0) return GradeInfo("F", 0.0, false)
        val pct = (obtained / fullMarks) * 100.0
        return when {
            pct >= 80.0 -> GradeInfo("A+", 5.0, true)
            pct >= 70.0 -> GradeInfo("A", 4.0, true)
            pct >= 60.0 -> GradeInfo("A-", 3.5, true)
            pct >= 50.0 -> GradeInfo("B", 3.0, true)
            pct >= 40.0 -> GradeInfo("C", 2.0, true)
            pct >= 33.0 -> GradeInfo("D", 1.0, true)
            else -> GradeInfo("F", 0.0, false)
        }
    }

    fun averageGpa(results: List<ExamResultEntity>): GradeInfo {
        if (results.isEmpty()) return GradeInfo("-", 0.0, false)
        val grades = results.map { evaluate(it.obtainedMarks, it.fullMarks) }
        if (grades.any { !it.isPass }) return GradeInfo("F", 0.0, false)
        val gpa = grades.map { it.gpa }.average()
        val letter = when {
            gpa >= 5.0 -> "A+"
            gpa >= 4.0 -> "A"
            gpa >= 3.5 -> "A-"
            gpa >= 3.0 -> "B"
            gpa >= 2.0 -> "C"
            gpa >= 1.0 -> "D"
            else -> "F"
        }
        return GradeInfo(letter, gpa, true)
    }

    fun percentage(obtained: Double, full: Double): Double {
        if (full <= 0.0) return 0.0
        return (obtained / full) * 100.0
    }
}

private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

fun Int.toBengaliDigits(): String = toString().toBengaliDigits()

fun Long.toBengaliDigits(): String = toString().toBengaliDigits()

fun String.toBengaliDigits(): String = buildString(length) {
    for (ch in this@toBengaliDigits) {
        if (ch in '0'..'9') append(bengaliDigits[ch - '0']) else append(ch)
    }
}

fun Double.formatTaka(): String {
    val rounded = if (this % 1.0 == 0.0) this.roundToInt().toString() else String.format(Locale.US, "%.2f", this)
    return "৳${rounded.toBengaliDigits()}"
}

fun Double.formatMarks(): String {
    val text = if (this % 1.0 == 0.0) this.roundToInt().toString() else String.format(Locale.US, "%.1f", this)
    return text.toBengaliDigits()
}

fun Double.formatDecimalBn(decimals: Int = 2): String =
    String.format(Locale.US, "%.${decimals}f", this).toBengaliDigits()

fun normalizeBengaliDigitsToAscii(input: String): String = buildString(input.length) {
    for (ch in input) {
        val idx = bengaliDigits.indexOf(ch)
        if (idx >= 0) append(('0' + idx)) else append(ch)
    }
}

fun shareMarksheetText(
    student: StudentEntity,
    examName: String,
    results: List<ExamResultEntity>
): String {
    val totalObtained = results.sumOf { it.obtainedMarks }
    val totalFull = results.sumOf { it.fullMarks }
    val overallGrade = GradeCalculator.averageGpa(results)
    val sb = StringBuilder()
    sb.appendLine("CBS Physics — পরীক্ষার নম্বরপত্র")
    sb.appendLine("━━━━━━━━━━━━━━━━━━")
    sb.appendLine("শিক্ষার্থীর নাম: ${student.fullName}")
    sb.appendLine("শ্রেণি: ${student.className}${if (student.section.isNotBlank()) " (${student.section})" else ""} | রোল: ${student.rollNumber.toBengaliDigits()}")
    sb.appendLine("পরীক্ষা: $examName")
    sb.appendLine("━━━━━━━━━━━━━━━━━━")
    results.forEach { res ->
        val g = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
        sb.appendLine("• ${res.subject}: ${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()} (${g.letter})")
    }
    sb.appendLine("━━━━━━━━━━━━━━━━━━")
    sb.appendLine("মোট নম্বর: ${totalObtained.formatMarks()} / ${totalFull.formatMarks()}")
    sb.appendLine("জিপিএ: ${overallGrade.gpa.formatDecimalBn(2)} | গ্রেড: ${overallGrade.letter}")
    return sb.toString()
}

fun shareReceiptText(
    student: StudentEntity,
    payment: FeePaymentEntity
): String {
    return buildString {
        appendLine("CBS Physics — বেতন আদায়ের রসিদ")
        appendLine("━━━━━━━━━━━━━━━━━━")
        if (payment.receiptNo.isNotBlank()) appendLine("রসিদ নং: ${payment.receiptNo}")
        appendLine("শিক্ষার্থীর নাম: ${student.fullName}")
        appendLine("শ্রেণি: ${student.className}${if (student.section.isNotBlank()) " (${student.section})" else ""} | রোল: ${student.rollNumber.toBengaliDigits()}")
        appendLine("মাস: ${DateHelper.formatMonthYearBn(payment.year, payment.month)}")
        appendLine("পরিশোধিত পরিমাণ: ${payment.amountPaid.formatTaka()}")
        appendLine("পরিশোধের মাধ্যম: ${payment.paymentMethod}")
        appendLine("তারিখ: ${DateHelper.formatDisplayBn(payment.paymentDate)}")
        if (payment.notes.isNotBlank()) appendLine("মন্তব্য: ${payment.notes}")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("ধন্যবাদ!")
    }
}

fun shareSummaryReportText(
    totalStudents: Int,
    presentToday: Int,
    absentToday: Int,
    year: Int,
    month: Int,
    expectedFee: Double,
    collectedFee: Double
): String {
    val due = (expectedFee - collectedFee).coerceAtLeast(0.0)
    return buildString {
        appendLine("CBS Physics — সারসংক্ষেপ রিপোর্ট")
        appendLine("তারিখ: ${DateHelper.formatDisplayBn(DateHelper.todayIso())}")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("মোট শিক্ষার্থী: ${totalStudents.toBengaliDigits()} জন")
        appendLine("আজ উপস্থিত: ${presentToday.toBengaliDigits()} জন | অনুপস্থিত: ${absentToday.toBengaliDigits()} জন")
        appendLine("মাস: ${DateHelper.formatMonthYearBn(year, month)}")
        appendLine("মোট প্রাপ্য বেতন: ${expectedFee.formatTaka()}")
        appendLine("আদায়কৃত: ${collectedFee.formatTaka()}")
        appendLine("বকেয়া: ${due.formatTaka()}")
    }
}

fun buildAbsenceSmsText(
    student: StudentEntity? = null,
    isoDate: String = DateHelper.todayIso()
): String {
    val dateBn = DateHelper.formatDisplayBn(isoDate)
    return if (student != null) {
        "সম্মানিত অভিভাবক, আজ $dateBn আপনার সন্তান ${student.fullName} (${student.className}, রোল ${student.rollNumber.toBengaliDigits()}) শ্রেণিতে অনুপস্থিত ছিল। অনুগ্রহ করে যোগাযোগ করুন। - CBS Physics"
    } else {
        "সম্মানিত অভিভাবক, আজ $dateBn আপনার সন্তান CBS Physics শ্রেণিতে অনুপস্থিত ছিল। অনুগ্রহ করে খোঁজ নেওয়ার জন্য অনুরোধ করা হলো। - CBS Physics"
    }
}

fun buildFeeDueSmsText(
    student: StudentEntity? = null,
    year: Int,
    month: Int,
    dueAmount: Double? = null
): String {
    val monthBn = DateHelper.formatMonthYearBn(year, month)
    return if (student != null) {
        val amount = dueAmount ?: student.monthlyFee
        "সম্মানিত অভিভাবক, ${student.fullName} (${student.className}, রোল ${student.rollNumber.toBengaliDigits()})-এর $monthBn মাসের বেতন বাবদ ${amount.formatTaka()} বকেয়া রয়েছে। অনুগ্রহ করে পরিশোধ করুন। - CBS Physics"
    } else {
        "সম্মানিত অভিভাবক, আপনার সন্তানের $monthBn মাসের বকেয়া বেতন দ্রুত পরিশোধ করার জন্য অনুরোধ করা হচ্ছে। - CBS Physics"
    }
}

fun buildFeePaidSmsText(
    student: StudentEntity,
    payment: FeePaymentEntity
): String {
    val receiptPart = if (payment.receiptNo.isNotBlank()) " রসিদ: ${payment.receiptNo}।" else ""
    return "ধন্যবাদ! ${student.fullName}-এর ${DateHelper.formatMonthYearBn(payment.year, payment.month)} মাসের বেতন বাবদ ${payment.amountPaid.formatTaka()} (${payment.paymentMethod}) গৃহীত হয়েছে।$receiptPart - CBS Physics"
}

fun buildResultSmsText(
    student: StudentEntity,
    examName: String,
    results: List<ExamResultEntity>
): String {
    val totalObtained = results.sumOf { it.obtainedMarks }
    val totalFull = results.sumOf { it.fullMarks }
    val grade = GradeCalculator.averageGpa(results)
    return "CBS Physics: ${student.fullName} ($examName) মোট নম্বর ${totalObtained.formatMarks()}/${totalFull.formatMarks()}, জিপিএ ${grade.gpa.formatDecimalBn(2)} (${grade.letter})।"
}

fun buildExamScheduleSmsText(schedule: ExamScheduleEntity): String {
    val dateBn = if (schedule.examDate.isNotBlank()) DateHelper.formatDisplayBn(schedule.examDate) else ""
    val classPart = schedule.className.ifBlank { "সকল শ্রেণি" }
    val timePart = if (schedule.examTime.isNotBlank()) ", সময়: ${schedule.examTime}" else ""
    val syllabusPart = if (schedule.syllabus.isNotBlank()) "। সিলেবাস: ${schedule.syllabus}" else ""
    return "পরীক্ষার নোটিশ (CBS Physics): ${schedule.title} — বিষয়: ${schedule.subject}, শ্রেণি: $classPart, পূর্ণমান: ${schedule.fullMarks.formatMarks()}, তারিখ: $dateBn$timePart$syllabusPart। প্রস্তুতি নিয়ে আসার অনুরোধ করা হলো।"
}

fun buildClassRoutineSmsText(
    routines: List<ClassRoutineEntity>,
    filterLabel: String = "সকল শ্রেণি"
): String = buildString {
    appendLine("ক্লাস রুটিন (CBS Physics) — $filterLabel")
    routines.groupBy { it.dayOfWeek }
        .toSortedMap()
        .forEach { (day, list) ->
            append("${RoutineDays.shortLabelBn(day)}: ")
            appendLine(
                list.joinToString(" | ") { rt ->
                    val timeRange = if (rt.endTime.isNotBlank()) "${rt.startTime}-${rt.endTime}" else rt.startTime
                    val batch = if (rt.roomOrBatch.isNotBlank()) " (${rt.roomOrBatch})" else ""
                    "$timeRange ${rt.subject}$batch"
                }
            )
        }
    append("যোগাযোগ: ${AcademicConstants.TEACHER_PHONE_DISPLAY}")
}

fun estimateSmsSegments(text: String): Int {
    if (text.isEmpty()) return 0
    val isAsciiOnly = text.all { it.code < 128 }
    return if (isAsciiOnly) {
        if (text.length <= 160) 1 else (text.length + 152) / 153
    } else {
        // Unicode / Bengali SMS uses 70 chars for single SMS, 67 chars per multipart segment
        if (text.length <= 70) 1 else (text.length + 66) / 67
    }
}

fun formatStudentId(id: Long): String = "CBS-${id.coerceAtLeast(0L).toString().padStart(4, '0')}"

fun StudentEntity.displayStudentId(): String = formatStudentId(id)

fun parseStudentIdInput(raw: String): Long? {
    val normalized = normalizeBengaliDigitsToAscii(raw.trim())
        .uppercase(Locale.US)
        .removePrefix("সিবিএস")
        .removePrefix("CBS")
        .trimStart('-', '_', ' ', '#')
        .filter { it.isDigit() }
    if (normalized.isEmpty()) return null
    return normalized.toLongOrNull()?.takeIf { it > 0L }
}

sealed interface StudentLookupResult {
    data class Matched(val student: StudentEntity) : StudentLookupResult
    data object NotFound : StudentLookupResult
    data object VerificationFailed : StudentLookupResult
}

private fun normalizePhoneDigits(raw: String): String =
    normalizeBengaliDigitsToAscii(raw).filter { it.isDigit() }

private fun normalizeRollToken(raw: String): String =
    normalizeBengaliDigitsToAscii(raw.trim()).replace(Regex("[\\s\\-]"), "")

fun matchesStudentVerification(student: StudentEntity, rawSecret: String): Boolean {
    val cleanInput = normalizeBengaliDigitsToAscii(rawSecret.trim())
        .replace(Regex("[\\s\\-+()]"), "")
    if (cleanInput.isEmpty()) return false

    // 1) Match Student ID (e.g., CBS-0001 or 1)
    val parsedVerifyId = parseStudentIdInput(rawSecret)
    if (parsedVerifyId != null && parsedVerifyId == student.id &&
        (rawSecret.uppercase(Locale.US).contains("CBS") || rawSecret.contains("সিবিএস"))
    ) {
        return true
    }

    // 2) Match Roll Number (exact or numeric ignoring leading zeros)
    val cleanRoll = normalizeRollToken(student.rollNumber)
    if (cleanRoll.isNotEmpty()) {
        if (cleanRoll.equals(cleanInput, ignoreCase = true)) return true
        val rollNum = cleanRoll.toLongOrNull()
        val inputNum = cleanInput.toLongOrNull()
        if (rollNum != null && inputNum != null && rollNum == inputNum) return true
    }

    // 3) Match Guardian Phone (last 4 to 11 digits, forgiving BD +88 prefix & hyphens)
    val phoneDigits = normalizePhoneDigits(student.guardianPhone)
    val inputDigits = cleanInput.filter { it.isDigit() }
    if (phoneDigits.length >= 4 && inputDigits.length in 4..phoneDigits.length) {
        if (phoneDigits.endsWith(inputDigits)) return true
    }
    if (phoneDigits.length >= 10 && inputDigits.length >= 10 &&
        phoneDigits.endsWith(inputDigits.takeLast(10))
    ) {
        return true
    }

    // 4) Match bare numeric student ID as fallback (e.g., student entered "1" for CBS-0001)
    if (parsedVerifyId != null && parsedVerifyId == student.id && rawSecret.trim().all { it.isDigit() || it in bengaliDigits }) {
        return true
    }

    return false
}

fun findStudentForLogin(
    students: List<StudentEntity>,
    identifierRaw: String,
    verifyRaw: String
): StudentLookupResult {
    if (students.isEmpty()) return StudentLookupResult.NotFound

    val idTrim = identifierRaw.trim()
    val parsedId = parseStudentIdInput(idTrim)
    val isExplicitCbsId = idTrim.uppercase(Locale.US).contains("CBS") || idTrim.contains("সিবিএস")
    val phoneQueryDigits = normalizePhoneDigits(idTrim)
    val rollQuery = normalizeRollToken(idTrim)
    val rollQueryNum = rollQuery.toLongOrNull()

    // Collect plausible candidates in priority order
    val candidates = buildList<StudentEntity> {
        // Explicit CBS-XXXX ID
        if (isExplicitCbsId && parsedId != null) {
            students.firstOrNull { it.id == parsedId }?.let { add(it) }
        }
        // Full/partial guardian phone (>= 7 digits)
        if (phoneQueryDigits.length >= 7) {
            val tail = phoneQueryDigits.takeLast(10)
            students.forEach { st ->
                val p = normalizePhoneDigits(st.guardianPhone)
                if (p.length >= 7 && (p.endsWith(tail) || p.endsWith(phoneQueryDigits)) && none { it.id == st.id }) {
                    add(st)
                }
            }
        }
        // Exact numeric/text Room ID
        if (!isExplicitCbsId && parsedId != null) {
            students.firstOrNull { it.id == parsedId }?.let { st ->
                if (none { it.id == st.id }) add(st)
            }
        }
        // Roll number match
        if (rollQuery.isNotEmpty()) {
            students.forEach { st ->
                val r = normalizeRollToken(st.rollNumber)
                val rNum = r.toLongOrNull()
                val matchesRoll = r.equals(rollQuery, ignoreCase = true) ||
                    (rollQueryNum != null && rNum != null && rollQueryNum == rNum)
                if (matchesRoll && none { it.id == st.id }) {
                    add(st)
                }
            }
        }
    }

    if (candidates.isEmpty()) return StudentLookupResult.NotFound

    // Verify candidate(s)
    val verified = candidates.firstOrNull { st ->
        // Prevent verifying phone-with-same-phone? Only require a genuine match on roll, phone tail, or ID.
        matchesStudentVerification(st, verifyRaw)
    }
    return if (verified != null) {
        StudentLookupResult.Matched(verified)
    } else {
        StudentLookupResult.VerificationFailed
    }
}

fun buildStudentIdShareText(student: StudentEntity): String {
    val studentId = student.displayStudentId()
    val sec = if (student.section.isNotBlank()) " (${student.section})" else ""
    return buildString {
        appendLine("CBS Physics — শিক্ষার্থী পোর্টাল তথ্য")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("নাম: ${student.fullName}")
        appendLine("শ্রেণি: ${student.className}$sec | রোল: ${student.rollNumber.toBengaliDigits()}")
        appendLine("স্টুডেন্ট আইডি: $studentId")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("CBS Physics অ্যাপে 'শিক্ষার্থী' ট্যাবে গিয়ে আপনার আইডি ($studentId) এবং রোল নম্বর অথবা অভিভাবকের মোবাইলের শেষ ৪ সংখ্যা দিয়ে লগইন করুন।")
        appendLine("যোগাযোগ (কল/SMS): ${AcademicConstants.TEACHER_PHONE_DISPLAY}")
        appendLine("WhatsApp: ${AcademicConstants.TEACHER_WHATSAPP_URL}")
    }
}

fun buildFullStudentReportCardText(
    student: StudentEntity,
    attendance: List<AttendanceEntity>,
    results: List<ExamResultEntity>,
    payments: List<FeePaymentEntity>,
    classRoutines: List<ClassRoutineEntity>,
    examSchedules: List<ExamScheduleEntity>
): String {
    val studentId = student.displayStudentId()
    val sec = if (student.section.isNotBlank()) " (${student.section})" else ""
    val myAttendance = attendance.filter { it.studentId == student.id }
    val totalDays = myAttendance.size
    val presentDays = myAttendance.count {
        it.status == AttendanceStatus.PRESENT.key || it.status == AttendanceStatus.LATE.key
    }
    val absentDays = myAttendance.count { it.status == AttendanceStatus.ABSENT.key }
    val attendancePct = if (totalDays > 0) ((presentDays * 100.0) / totalDays).roundToInt() else null

    val myResults = results.filter { it.studentId == student.id }
    val myPayments = payments.filter { it.studentId == student.id }
    val (curYear, curMonth) = DateHelper.currentYearMonth()
    val curMonthPaid = myPayments.filter { it.year == curYear && it.month == curMonth }.sumOf { it.amountPaid }
    val curMonthDue = (student.monthlyFee - curMonthPaid).coerceAtLeast(0.0)
    val totalPaid = myPayments.sumOf { it.amountPaid }

    val myRoutines = classRoutines
        .filter { it.className.isBlank() || it.className == student.className }
        .sortedWith(compareBy<ClassRoutineEntity>({ it.dayOfWeek }, { it.startTime }, { it.id }))
    val myExams = examSchedules
        .filter { it.className.isBlank() || it.className == student.className }
        .sortedWith(compareBy<ExamScheduleEntity>({ it.examDate }, { it.examTime }, { it.title }))

    return buildString {
        appendLine("CBS Physics — সম্পূর্ণ রিপোর্ট কার্ড")
        appendLine("তারিখ: ${DateHelper.formatDisplayBn(DateHelper.todayIso())}")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("নাম: ${student.fullName}")
        appendLine("স্টুডেন্ট আইডি: $studentId")
        appendLine("শ্রেণি: ${student.className}$sec | রোল: ${student.rollNumber.toBengaliDigits()}")
        if (student.guardianName.isNotBlank()) {
            appendLine("অভিভাবক: ${student.guardianName}")
        }
        if (student.guardianPhone.isNotBlank()) {
            appendLine("মোবাইল: ${student.guardianPhone.toBengaliDigits()}")
        }
        if (student.bloodGroup.isNotBlank()) {
            appendLine("রক্তের গ্রুপ: ${student.bloodGroup}")
        }

        appendLine()
        appendLine("[ উপস্থিতির সারসংক্ষেপ ]")
        if (totalDays == 0) {
            appendLine("এখনও কোনো হাজিরার রেকর্ড নেই।")
        } else {
            appendLine("মোট ক্লাস: ${totalDays.toBengaliDigits()} দিন | উপস্থিত: ${presentDays.toBengaliDigits()} দিন | অনুপস্থিত: ${absentDays.toBengaliDigits()} দিন (${attendancePct?.toBengaliDigits() ?: "০"}%)")
        }

        appendLine()
        appendLine("[ পরীক্ষার ফলাফল ]")
        if (myResults.isEmpty()) {
            appendLine("এখনও কোনো পরীক্ষার ফলাফল প্রকাশ হয়নি।")
        } else {
            myResults.groupBy { it.examName }.forEach { (examName, examList) ->
                val overall = GradeCalculator.averageGpa(examList)
                val totalObtained = examList.sumOf { it.obtainedMarks }
                val totalFull = examList.sumOf { it.fullMarks }
                appendLine("• $examName — মোট: ${totalObtained.formatMarks()}/${totalFull.formatMarks()}, GPA: ${overall.gpa.formatDecimalBn(2)} (${overall.letter})")
                examList.forEach { res ->
                    val g = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
                    appendLine("  - ${res.subject}: ${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()} (${g.letter})")
                }
            }
        }

        appendLine()
        appendLine("[ বেতন ও হিসাব ]")
        appendLine("মাসিক বেতন: ${student.monthlyFee.formatTaka()}")
        appendLine("চলতি মাস (${DateHelper.formatMonthYearBn(curYear, curMonth)}): পরিশোধ ${curMonthPaid.formatTaka()} | বকেয়া ${curMonthDue.formatTaka()}")
        appendLine("মোট পরিশোধিত: ${totalPaid.formatTaka()}")

        if (myRoutines.isNotEmpty()) {
            appendLine()
            appendLine("[ সাপ্তাহিক ক্লাস রুটিন ]")
            myRoutines.groupBy { it.dayOfWeek }.toSortedMap().forEach { (day, list) ->
                val entries = list.joinToString(", ") { rt ->
                    val t = if (rt.endTime.isNotBlank()) "${rt.startTime}-${rt.endTime}" else rt.startTime
                    val b = if (rt.roomOrBatch.isNotBlank()) " (${rt.roomOrBatch})" else ""
                    "$t ${rt.subject}$b"
                }
                appendLine("• ${RoutineDays.labelBn(day)}: $entries")
            }
        }

        if (myExams.isNotEmpty()) {
            appendLine()
            appendLine("[ পরীক্ষার সূচি ]")
            myExams.take(5).forEach { ex ->
                val dateBn = if (ex.examDate.isNotBlank()) DateHelper.formatDisplayBn(ex.examDate) else ""
                val timePart = if (ex.examTime.isNotBlank()) ", ${ex.examTime}" else ""
                appendLine("• ${ex.title} (${ex.subject}) — $dateBn$timePart | পূর্ণমান: ${ex.fullMarks.formatMarks()}")
            }
        }

        appendLine()
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("শিক্ষকের সাথে যোগাযোগ: ${AcademicConstants.TEACHER_PHONE_DISPLAY}")
        appendLine("WhatsApp: ${AcademicConstants.TEACHER_WHATSAPP_URL}")
    }
}



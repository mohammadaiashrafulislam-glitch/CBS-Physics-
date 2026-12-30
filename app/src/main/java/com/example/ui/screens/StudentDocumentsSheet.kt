package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.CertificateOptions
import com.example.util.DateHelper
import com.example.util.GradeCalculator
import com.example.util.StudentDocumentConfigStore
import com.example.util.StudentDocumentPdfHelper
import com.example.util.StudentDocumentType
import com.example.util.displayStudentId
import com.example.util.formatDecimalBn
import com.example.util.formatMarks
import com.example.util.formatPositionBn
import com.example.util.toBengaliDigits
import java.util.Calendar
import kotlin.math.roundToInt

private const val COMBINED_EXAM_KEY = "__COMBINED_ALL__"

private val attestationPurposePresets = listOf(
    "ভর্তির জন্য",
    "বৃত্তির জন্য",
    "পরিচয় নিশ্চিতকরণ",
    "অভিভাবকের আবেদন"
)

private val certificateTitlePresets = listOf(
    "কৃতিত্ব ও সাফল্যের সনদ",
    "মেধা তালিকায় কৃতিত্ব অর্জন",
    "কোর্স সমাপনী সনদপত্র",
    "নিয়মিত উপস্থিতি ও শৃঙ্খলা"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDocumentsSheet(
    students: List<StudentEntity>,
    attendance: List<AttendanceEntity>,
    results: List<ExamResultEntity>,
    initialStudent: StudentEntity? = null,
    initialDocType: StudentDocumentType = StudentDocumentType.MARKSHEET,
    initialExamName: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(Unit) { StudentDocumentConfigStore.load(context) }
    val config by StudentDocumentConfigStore.config.collectAsState()

    var selectedStudent by remember(initialStudent) {
        mutableStateOf(initialStudent ?: students.firstOrNull())
    }
    var showStudentPicker by remember(initialStudent) {
        mutableStateOf(initialStudent == null && students.size > 1)
    }
    var activeType by remember(initialDocType) { mutableStateOf(initialDocType) }

    val student = selectedStudent
    val currentYearBn = remember { Calendar.getInstance().get(Calendar.YEAR).toBengaliDigits() }
    var sessionYear by remember { mutableStateOf(currentYearBn) }
    var issueDateIso by remember { mutableStateOf(DateHelper.todayIso()) }
    var customSerialNo by remember(activeType, config.nextSerialNumber) {
        mutableStateOf(
            StudentDocumentConfigStore.formatSerialNumber(
                serial = config.nextSerialNumber,
                prefix = activeType.serialPrefix
            )
        )
    }

    val studentResults = remember(results, student?.id) {
        if (student == null) emptyList()
        else results.filter { it.studentId == student.id }.sortedByDescending { it.createdAt }
    }
    val studentExams = remember(studentResults) {
        studentResults.map { it.examName }.distinct()
    }
    var selectedExamKey by remember(student?.id, initialExamName) {
        mutableStateOf(
            when {
                !initialExamName.isNullOrBlank() && initialExamName in studentExams -> initialExamName
                studentExams.isNotEmpty() -> studentExams.first()
                else -> COMBINED_EXAM_KEY
            }
        )
    }
    LaunchedEffect(studentExams) {
        if (selectedExamKey != COMBINED_EXAM_KEY && selectedExamKey !in studentExams) {
            selectedExamKey = studentExams.firstOrNull() ?: COMBINED_EXAM_KEY
        }
    }

    val isCombined = selectedExamKey == COMBINED_EXAM_KEY
    val activeResults = remember(studentResults, selectedExamKey) {
        if (isCombined) studentResults else studentResults.filter { it.examName == selectedExamKey }
    }
    val activeExamTitle = if (isCombined) "সকল পরীক্ষার সম্মিলিত নম্বরপত্র" else selectedExamKey

    val classmateIds = remember(students, student?.className) {
        val s = student ?: return@remember emptySet()
        students.filter { it.className == s.className }.map { it.id }.toSet()
    }
    val positionInfo = remember(results, classmateIds, selectedExamKey, student?.id) {
        val s = student ?: return@remember null
        val scope = results.filter { res ->
            res.studentId in classmateIds && (isCombined || res.examName == selectedExamKey)
        }
        GradeCalculator.computeExamPositions(scope)[s.id]
    }
    val overallGrade = remember(activeResults) {
        if (activeResults.isEmpty()) null else GradeCalculator.averageGpa(activeResults)
    }

    val attendancePercent = remember(attendance, student?.id) {
        val s = student ?: return@remember null
        val recs = attendance.filter { it.studentId == s.id }
        if (recs.isEmpty()) null
        else {
            val present = recs.count {
                it.status == AttendanceStatus.PRESENT.key || it.status == AttendanceStatus.LATE.key
            }
            ((present * 100.0) / recs.size).roundToInt()
        }
    }

    val academicSummaryLine = remember(activeResults, activeExamTitle, positionInfo, overallGrade) {
        if (activeResults.isEmpty() || overallGrade == null) ""
        else {
            val posPart = positionInfo?.let { ", মেধা অবস্থান ${formatPositionBn(it.position)}" }.orEmpty()
            "$activeExamTitle — জিপিএ ${overallGrade.gpa.formatDecimalBn(2)} (${overallGrade.letter})$posPart"
        }
    }

    // Editable certificate fields
    var includeAttendanceInMarksheet by remember { mutableStateOf(true) }
    var attestationPurpose by remember { mutableStateOf("ভর্তির জন্য") }
    var includeAttAdmissionDate by remember { mutableStateOf(true) }
    var includeAttAttendance by remember { mutableStateOf(true) }
    var includeAttResult by remember { mutableStateOf(true) }
    var certTitle by remember { mutableStateOf(certificateTitlePresets.first()) }
    var customBody by remember(student?.id, activeType) { mutableStateOf("") }
    var showFullHtmlPreview by remember { mutableStateOf(false) }

    val resolvedBodyDefault = remember(
        student, activeType, config.institutionName, sessionYear,
        attestationPurpose, includeAttAdmissionDate, includeAttAttendance,
        attendancePercent, includeAttResult, academicSummaryLine, activeExamTitle, positionInfo, overallGrade
    ) {
        val s = student ?: return@remember ""
        when (activeType) {
            StudentDocumentType.MARKSHEET -> ""
            StudentDocumentType.CHARACTER_CERTIFICATE -> StudentDocumentPdfHelper.defaultCharacterBody(
                student = s,
                institutionName = config.institutionName,
                sessionYear = sessionYear
            )
            StudentDocumentType.ATTESTATION_LETTER -> StudentDocumentPdfHelper.defaultAttestationBody(
                student = s,
                institutionName = config.institutionName,
                sessionYear = sessionYear,
                purpose = attestationPurpose.trim(),
                includeAdmissionDate = includeAttAdmissionDate,
                includeAttendance = includeAttAttendance,
                attendancePercent = attendancePercent,
                includeResult = includeAttResult,
                academicSummaryLine = academicSummaryLine
            )
            StudentDocumentType.CERTIFICATE -> StudentDocumentPdfHelper.defaultCertificateDetail(
                student = s,
                institutionName = config.institutionName,
                examName = if (activeResults.isNotEmpty()) activeExamTitle else null,
                positionInfo = positionInfo,
                gradeInfo = overallGrade
            )
        }
    }

    val certOptions = remember(
        customSerialNo, issueDateIso, sessionYear, attestationPurpose, certTitle,
        resolvedBodyDefault, customBody, includeAttAttendance, attendancePercent,
        includeAttResult, academicSummaryLine, includeAttAdmissionDate
    ) {
        CertificateOptions(
            serialNo = customSerialNo.ifBlank {
                StudentDocumentConfigStore.formatSerialNumber(config.nextSerialNumber, activeType.serialPrefix)
            },
            issueDateIso = issueDateIso,
            sessionYear = sessionYear.ifBlank { currentYearBn },
            purposeOrReason = attestationPurpose.trim(),
            achievementTitle = certTitle.trim().ifBlank { certificateTitlePresets.first() },
            achievementDetail = resolvedBodyDefault,
            customBody = customBody.trim(),
            includeAttendance = includeAttAttendance,
            attendancePercent = attendancePercent,
            includeAcademicResult = includeAttResult,
            academicSummaryLine = academicSummaryLine,
            includeAdmissionDate = includeAttAdmissionDate
        )
    }

    val buildHtml: () -> String = {
        val s = student ?: error("No student selected")
        when (activeType) {
            StudentDocumentType.MARKSHEET -> StudentDocumentPdfHelper.buildIndividualMarksheetHtml(
                student = s,
                examTitle = activeExamTitle,
                results = activeResults,
                positionInfo = positionInfo,
                config = config,
                serialNo = certOptions.serialNo,
                issueDateIso = issueDateIso,
                isCombinedAllExams = isCombined,
                attendancePercent = if (includeAttendanceInMarksheet) attendancePercent else null
            )
            StudentDocumentType.CHARACTER_CERTIFICATE ->
                StudentDocumentPdfHelper.buildCharacterCertificateHtml(s, config, certOptions)
            StudentDocumentType.ATTESTATION_LETTER ->
                StudentDocumentPdfHelper.buildAttestationLetterHtml(s, config, certOptions)
            StudentDocumentType.CERTIFICATE ->
                StudentDocumentPdfHelper.buildAchievementCertificateHtml(s, config, certOptions)
        }
    }

    val triggerPrint: () -> Unit = {
        val s = student
        if (s != null) {
            if (activeType == StudentDocumentType.MARKSHEET && activeResults.isEmpty()) {
                Toast.makeText(context, "এই শিক্ষার্থীর এখনও কোনো পরীক্ষার নম্বর নেই", Toast.LENGTH_SHORT).show()
            } else {
                val html = buildHtml()
                val jobTitle = "${s.fullName}_${activeType.shortLabelBn}"
                val result = StudentDocumentPdfHelper.printStudentDocument(
                    context = context,
                    html = html,
                    jobTitle = jobTitle,
                    isLandscape = activeType.isLandscape
                )
                if (result.isSuccess) {
                    StudentDocumentConfigStore.consumeNextSerial(context)
                } else {
                    Toast.makeText(
                        context,
                        result.exceptionOrNull()?.message ?: "প্রিন্ট চালু করা যায়নি",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IconEmerald.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            tint = IconEmerald,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "মার্কশিট ও সনদপত্র প্রিন্ট",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "আলাদা মার্কশিট, চারিত্রিক সনদ, প্রত্যয়ন ও সার্টিফিকেট",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("doc_sheet_close")) {
                    Icon(Icons.Outlined.Close, contentDescription = "বন্ধ করুন")
                }
            }

            Spacer(Modifier.height(10.dp))

            if (students.isEmpty()) {
                Text(
                    text = "প্রথমে শিক্ষার্থী যোগ করুন, তারপর মার্কশিট বা সনদপত্র তৈরি করা যাবে।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp)
                )
            } else {
                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Selected Student Banner
                    if (student != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudentAvatar(name = student.fullName, photoUri = student.photoUri, size = 42.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.fullName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${student.className} • রোল ${student.rollNumber.toBengaliDigits()} • ${student.displayStudentId()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (students.size > 1) {
                                    OutlinedButton(
                                        onClick = { showStudentPicker = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("doc_change_student_button")
                                    ) {
                                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("বদল", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    // 4 Document Type Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudentDocumentType.entries.forEach { type ->
                            val selected = activeType == type
                            val chipAccent = when (type) {
                                StudentDocumentType.MARKSHEET -> IconEmerald
                                StudentDocumentType.CHARACTER_CERTIFICATE -> Color(0xFF0F5C4D)
                                StudentDocumentType.ATTESTATION_LETTER -> IconRoyalBlue
                                StudentDocumentType.CERTIFICATE -> IconViolet
                            }
                            val chipIcon = when (type) {
                                StudentDocumentType.MARKSHEET -> Icons.Outlined.Description
                                StudentDocumentType.CHARACTER_CERTIFICATE -> Icons.Outlined.Verified
                                StudentDocumentType.ATTESTATION_LETTER -> Icons.Outlined.Article
                                StudentDocumentType.CERTIFICATE -> Icons.Outlined.WorkspacePremium
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { activeType = type },
                                leadingIcon = {
                                    Icon(chipIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(type.shortLabelBn, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = chipAccent.copy(alpha = 0.16f),
                                    selectedLabelColor = chipAccent,
                                    selectedLeadingIconColor = chipAccent
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("doc_type_chip_${type.name.lowercase()}")
                            )
                        }
                    }

                    // Live Styled Preview Card
                    if (student != null) {
                        val previewHeading = when (activeType) {
                            StudentDocumentType.MARKSHEET -> "একাডেমিক নম্বরপত্র / মার্কশিট"
                            StudentDocumentType.CHARACTER_CERTIFICATE -> "চারিত্রিক সনদপত্র"
                            StudentDocumentType.ATTESTATION_LETTER -> "প্রত্যয়ন পত্র"
                            StudentDocumentType.CERTIFICATE -> certOptions.achievementTitle
                        }
                        val previewSummary = when (activeType) {
                            StudentDocumentType.MARKSHEET -> {
                                if (activeResults.isEmpty() || overallGrade == null) {
                                    "এই শিক্ষার্থীর এখনও কোনো ফলাফল এন্ট্রি হয়নি"
                                } else {
                                    val totObt = activeResults.sumOf { it.obtainedMarks }
                                    val totFull = activeResults.sumOf { it.fullMarks }
                                    "$activeExamTitle • মোট ${totObt.formatMarks()}/${totFull.formatMarks()} • জিপিএ ${overallGrade.gpa.formatDecimalBn(2)} (${overallGrade.letter})"
                                }
                            }
                            StudentDocumentType.CHARACTER_CERTIFICATE -> "শিক্ষাবর্ষ: ${certOptions.sessionYear}"
                            StudentDocumentType.ATTESTATION_LETTER ->
                                if (attestationPurpose.isNotBlank()) "বিষয়: $attestationPurpose" else "নিয়মিত শিক্ষার্থী প্রত্যয়ন"
                            StudentDocumentType.CERTIFICATE -> academicSummaryLine.ifBlank { "প্রশংসা ও কৃতিত্বের স্বীকৃতি" }
                        }
                        val previewSnippet = when (activeType) {
                            StudentDocumentType.MARKSHEET -> {
                                if (activeResults.isEmpty()) ""
                                else activeResults.take(4).joinToString(" • ") {
                                    "${it.subject}: ${it.obtainedMarks.formatMarks()}/${it.fullMarks.formatMarks()}"
                                }
                            }
                            else -> customBody.ifBlank { resolvedBodyDefault }
                        }

                        DocumentMiniPreviewCard(
                            docType = activeType,
                            student = student,
                            config = config,
                            serialNo = certOptions.serialNo,
                            issueDateIso = issueDateIso,
                            headingLine = previewHeading,
                            summaryLine = previewSummary,
                            bodySnippet = previewSnippet,
                            onFullPreviewClick = {
                                if (activeType == StudentDocumentType.MARKSHEET && activeResults.isEmpty()) {
                                    Toast.makeText(context, "প্রিভিউ দেখার জন্য আগে পরীক্ষার নম্বর যোগ করুন", Toast.LENGTH_SHORT).show()
                                } else {
                                    showFullHtmlPreview = true
                                }
                            }
                        )
                    }

                    // Document-Specific Options
                    when (activeType) {
                        StudentDocumentType.MARKSHEET -> {
                            Text(
                                text = "পরীক্ষা নির্বাচন করুন",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            if (studentExams.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusDueBgLight,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "এই শিক্ষার্থীর এখনও কোনো পরীক্ষার ফলাফল নেই। মার্কশিট প্রিন্ট করতে আগে ফলাফল এন্ট্রি করুন।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusAbsentColor,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    studentExams.forEach { exam ->
                                        FilterChip(
                                            selected = selectedExamKey == exam,
                                            onClick = { selectedExamKey = exam },
                                            label = { Text(exam, maxLines = 1) },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                    if (studentExams.size > 1) {
                                        FilterChip(
                                            selected = isCombined,
                                            onClick = { selectedExamKey = COMBINED_EXAM_KEY },
                                            label = { Text("সব পরীক্ষা একসাথে", maxLines = 1) },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                                if (attendancePercent != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { includeAttendanceInMarksheet = !includeAttendanceInMarksheet }
                                    ) {
                                        Checkbox(
                                            checked = includeAttendanceInMarksheet,
                                            onCheckedChange = { includeAttendanceInMarksheet = it }
                                        )
                                        Text(
                                            text = "উপস্থিতির হার (${attendancePercent.toBengaliDigits()}%) মার্কশিটে দেখান",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }

                        StudentDocumentType.CHARACTER_CERTIFICATE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = sessionYear,
                                    onValueChange = { sessionYear = it },
                                    label = { Text("শিক্ষাবর্ষ") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customSerialNo,
                                    onValueChange = { customSerialNo = it },
                                    label = { Text("স্মারক নং") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f)
                                )
                            }
                            EditableBodyField(
                                value = customBody.ifBlank { resolvedBodyDefault },
                                isCustomized = customBody.isNotBlank(),
                                label = "চারিত্রিক সনদের মূল লেখা (প্রয়োজনে পরিবর্তন করুন)",
                                onChange = { customBody = it },
                                onReset = { customBody = "" }
                            )
                        }

                        StudentDocumentType.ATTESTATION_LETTER -> {
                            Text(
                                text = "প্রত্যয়নের উদ্দেশ্য",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                attestationPurposePresets.forEach { preset ->
                                    FilterChip(
                                        selected = attestationPurpose == preset,
                                        onClick = {
                                            attestationPurpose = preset
                                            customBody = ""
                                        },
                                        label = { Text(preset, maxLines = 1) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = attestationPurpose,
                                    onValueChange = { attestationPurpose = it },
                                    label = { Text("উদ্দেশ্য / বিষয়") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = sessionYear,
                                    onValueChange = { sessionYear = it },
                                    label = { Text("শিক্ষাবর্ষ") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = customSerialNo,
                                onValueChange = { customSerialNo = it },
                                label = { Text("স্মারক নং") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = includeAttAdmissionDate,
                                    onClick = { includeAttAdmissionDate = !includeAttAdmissionDate },
                                    label = { Text("ভর্তির তারিখ") },
                                    modifier = Modifier.height(48.dp)
                                )
                                if (attendancePercent != null) {
                                    FilterChip(
                                        selected = includeAttAttendance,
                                        onClick = { includeAttAttendance = !includeAttAttendance },
                                        label = { Text("উপস্থিতি (${attendancePercent.toBengaliDigits()}%)") },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                                if (academicSummaryLine.isNotBlank()) {
                                    FilterChip(
                                        selected = includeAttResult,
                                        onClick = { includeAttResult = !includeAttResult },
                                        label = { Text("সর্বশেষ GPA") },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            EditableBodyField(
                                value = customBody.ifBlank { resolvedBodyDefault },
                                isCustomized = customBody.isNotBlank(),
                                label = "প্রত্যয়ন পত্রের মূল লেখা (প্রয়োজনে পরিবর্তন করুন)",
                                onChange = { customBody = it },
                                onReset = { customBody = "" }
                            )
                        }

                        StudentDocumentType.CERTIFICATE -> {
                            Text(
                                text = "সার্টিফিকেটের ধরন / শিরোনাম",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                certificateTitlePresets.forEach { preset ->
                                    FilterChip(
                                        selected = certTitle == preset,
                                        onClick = { certTitle = preset },
                                        label = { Text(preset, maxLines = 1) },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = certTitle,
                                    onValueChange = { certTitle = it },
                                    label = { Text("শিরোনাম") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = customSerialNo,
                                    onValueChange = { customSerialNo = it },
                                    label = { Text("স্মারক নং") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (studentExams.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    studentExams.forEach { exam ->
                                        FilterChip(
                                            selected = selectedExamKey == exam,
                                            onClick = {
                                                selectedExamKey = exam
                                                customBody = ""
                                            },
                                            label = { Text(exam, maxLines = 1) },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                            }
                            EditableBodyField(
                                value = customBody.ifBlank { resolvedBodyDefault },
                                isCustomized = customBody.isNotBlank(),
                                label = "সার্টিফিকেটের প্রশংসাবাণী (প্রয়োজনে পরিবর্তন করুন)",
                                onChange = { customBody = it },
                                onReset = { customBody = "" }
                            )
                        }
                    }

                    // Serial No input for Marksheet too
                    if (activeType == StudentDocumentType.MARKSHEET && studentExams.isNotEmpty()) {
                        OutlinedTextField(
                            value = customSerialNo,
                            onValueChange = { customSerialNo = it },
                            label = { Text("স্মারক / সিরিয়াল নং") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Institution & Signatory Settings (saved permanently)
                    InstitutionSettingsExpandableCard(
                        config = config,
                        onSave = { updated ->
                            StudentDocumentConfigStore.save(context, updated)
                            Toast.makeText(context, "প্রতিষ্ঠানের তথ্য সংরক্ষিত হয়েছে", Toast.LENGTH_SHORT).show()
                        }
                    )

                    Spacer(Modifier.height(6.dp))
                }

                // Pinned Bottom Action Bar
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (student == null) return@OutlinedButton
                            if (activeType == StudentDocumentType.MARKSHEET && activeResults.isEmpty()) {
                                Toast.makeText(context, "আগে পরীক্ষার নম্বর যোগ করুন", Toast.LENGTH_SHORT).show()
                            } else {
                                showFullHtmlPreview = true
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_full_preview_button")
                    ) {
                        Icon(Icons.Outlined.Visibility, contentDescription = "প্রিভিউ", modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            val s = student ?: return@OutlinedButton
                            val text = StudentDocumentPdfHelper.buildDocumentShareText(
                                type = activeType,
                                student = s,
                                config = config,
                                options = certOptions,
                                examTitle = activeExamTitle,
                                results = activeResults,
                                positionInfo = positionInfo
                            )
                            ShareHelper.shareText(context, "${s.fullName} — ${activeType.labelBn}", text)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("doc_share_text_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("শেয়ার", maxLines = 1)
                    }
                    Button(
                        onClick = triggerPrint,
                        colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(48.dp)
                            .testTag("doc_print_pdf_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("প্রিন্ট / PDF", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showStudentPicker) {
        StudentPickerDialog(
            students = students,
            selectedId = student?.id,
            onSelect = { chosen ->
                selectedStudent = chosen
                customBody = ""
                showStudentPicker = false
            },
            onDismiss = { showStudentPicker = false }
        )
    }

    if (showFullHtmlPreview && student != null) {
        val html = remember(
            student, activeType, config, certOptions, activeExamTitle,
            activeResults, positionInfo, includeAttendanceInMarksheet, attendancePercent
        ) { buildHtml() }
        FullDocumentHtmlPreviewDialog(
            title = "${student.fullName} — ${activeType.shortLabelBn}",
            htmlContent = html,
            isLandscape = activeType.isLandscape,
            onDismiss = { showFullHtmlPreview = false },
            onPrint = {
                showFullHtmlPreview = false
                triggerPrint()
            }
        )
    }
}

@Composable
private fun EditableBodyField(
    value: String,
    isCustomized: Boolean,
    label: String,
    onChange: (String) -> Unit,
    onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("doc_custom_body_input")
        )
        if (isCustomized) {
            TextButton(
                onClick = onReset,
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("ডিফল্ট লিখায় ফিরুন")
            }
        }
    }
}

@Composable
private fun StudentPickerDialog(
    students: List<StudentEntity>,
    selectedId: Long?,
    onSelect: (StudentEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(students, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) students
        else students.filter {
            it.fullName.lowercase().contains(q) ||
                it.rollNumber.lowercase().contains(q) ||
                it.className.lowercase().contains(q) ||
                it.displayStudentId().lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("শিক্ষার্থী নির্বাচন করুন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("নাম, রোল বা আইডি খুঁজুন") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { st ->
                        val isSelected = st.id == selectedId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelect(st) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudentAvatar(name = st.fullName, photoUri = st.photoUri, size = 36.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = st.fullName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${st.className} • রোল ${st.rollNumber.toBengaliDigits()} • ${st.displayStudentId()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    StatusPill(
                                        text = "নির্বাচিত",
                                        containerColor = StatusPaidBgLight,
                                        contentColor = StatusPresentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ করুন") }
        }
    )
}

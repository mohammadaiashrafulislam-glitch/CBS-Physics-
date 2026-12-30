package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bloodtype
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.ExamResultEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.ProgressRingChart
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusExcusedBgLight
import com.example.ui.theme.StatusExcusedColor
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPartialBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.util.DateHelper
import com.example.util.ExamPositionInfo
import com.example.util.GradeCalculator
import com.example.util.StudentDocumentConfigStore
import com.example.util.StudentDocumentPdfHelper
import com.example.util.StudentDocumentType
import com.example.util.displayStudentId
import com.example.util.formatDecimalBn
import com.example.util.formatMarks
import com.example.util.formatTaka
import com.example.util.shareMarksheetText
import com.example.util.shareReceiptText
import com.example.util.toBengaliDigits
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDetailScreen(
    student: StudentEntity,
    attendance: List<AttendanceEntity>,
    results: List<ExamResultEntity>,
    payments: List<FeePaymentEntity>,
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    onBack: () -> Unit,
    onEditStudent: () -> Unit,
    onDeleteStudent: () -> Unit,
    onAddResult: () -> Unit,
    onCollectFee: () -> Unit,
    onSmsStudent: () -> Unit,
    onDeleteResult: (Long) -> Unit,
    onDeletePayment: (Long) -> Unit,
    onShareStudentId: () -> Unit = {},
    allStudents: List<StudentEntity> = emptyList(),
    onDeleteExamResults: ((String) -> Unit)? = null,
    onOpenDocuments: (StudentDocumentType, String?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val studentAttendance = remember(attendance, student.id) {
        attendance.filter { it.studentId == student.id }.sortedByDescending { it.date }
    }
    val studentResults = remember(results, student.id) {
        results.filter { it.studentId == student.id }.sortedByDescending { it.createdAt }
    }
    val studentPayments = remember(payments, student.id) {
        payments.filter { it.studentId == student.id }
            .sortedWith(compareByDescending<FeePaymentEntity> { it.year }.thenByDescending { it.month }.thenByDescending { it.id })
    }

    val tabs = listOf(
        stringResource(R.string.tab_info),
        stringResource(R.string.tab_attendance),
        stringResource(R.string.tab_results),
        stringResource(R.string.tab_fees)
    )

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = student.fullName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenDocuments(StudentDocumentType.MARKSHEET, null) },
                        modifier = Modifier.testTag("detail_documents_button")
                    ) {
                        Icon(
                            Icons.Outlined.WorkspacePremium,
                            contentDescription = "মার্কশিট ও সনদপত্র",
                            tint = IconEmerald
                        )
                    }
                    IconButton(
                        onClick = onShareStudentId,
                        modifier = Modifier.testTag("detail_share_id_button")
                    ) {
                        Icon(
                            Icons.Outlined.Badge,
                            contentDescription = stringResource(R.string.student_id_share_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onEditStudent) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.action_edit))
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Profile Header Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    StudentAvatar(name = student.fullName, photoUri = student.photoUri, size = 64.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val sec = if (student.section.isNotBlank()) " (${student.section})" else ""
                        Text(
                            text = "${student.className}$sec • রোল ${student.rollNumber.toBengaliDigits()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StatusPill(
                            text = "ID: ${student.displayStudentId()}",
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "মাসিক বেতন: ${student.monthlyFee.formatTaka()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (student.guardianPhone.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onSmsStudent,
                                modifier = Modifier.testTag("detail_sms_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Sms,
                                    contentDescription = stringResource(R.string.action_sms),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            FilledTonalButton(
                                onClick = { ShareHelper.dialPhone(context, student.guardianPhone) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.action_call), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            when (selectedTab) {
                0 -> InfoTab(student = student, onOpenDocuments = onOpenDocuments)
                1 -> AttendanceHistoryTab(studentAttendance)
                2 -> ResultsHistoryTab(
                    student = student,
                    results = studentResults,
                    allResults = results,
                    allStudents = allStudents,
                    attendanceRecords = studentAttendance,
                    onAddResult = onAddResult,
                    onDeleteResult = onDeleteResult,
                    onDeleteExamResults = onDeleteExamResults,
                    onOpenDocuments = onOpenDocuments
                )
                3 -> FeesHistoryTab(
                    student = student,
                    payments = studentPayments,
                    onCollectFee = onCollectFee,
                    onDeletePayment = onDeletePayment
                )
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.confirm_delete_title)) },
            text = { Text(stringResource(R.string.delete_student_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteStudent()
                    }
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun InfoTab(
    student: StudentEntity,
    onOpenDocuments: (StudentDocumentType, String?) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        IconEmerald.copy(alpha = 0.35f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            tint = IconEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "মার্কশিট ও সনদপত্র প্রিন্ট",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "আলাদা মার্কশিট, চারিত্রিক সনদ, প্রত্যয়ন ও সার্টিফিকেট প্রদান করুন",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(StudentDocumentType.MARKSHEET, Icons.Outlined.Description, IconEmerald),
                            Triple(StudentDocumentType.CHARACTER_CERTIFICATE, Icons.Outlined.Verified, Color(0xFF0F5C4D)),
                            Triple(StudentDocumentType.ATTESTATION_LETTER, Icons.Outlined.Article, IconRoyalBlue),
                            Triple(StudentDocumentType.CERTIFICATE, Icons.Outlined.WorkspacePremium, IconViolet)
                        ).forEach { (type, icon, color) ->
                            FilterChip(
                                selected = true,
                                onClick = { onOpenDocuments(type, null) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(type.shortLabelBn, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = color.copy(alpha = 0.13f),
                                    selectedLabelColor = color,
                                    selectedLeadingIconColor = color
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("detail_doc_chip_${type.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
        item {
            InfoRowCard(Icons.Outlined.Badge, "স্টুডেন্ট আইডি (পোর্টাল লগইন)", student.displayStudentId())
        }
        item {
            InfoRowCard(Icons.Outlined.Person, "অভিভাবকের নাম", student.guardianName)
        }
        item {
            InfoRowCard(Icons.Outlined.Call, "মোবাইল নম্বর", student.guardianPhone.toBengaliDigits())
        }
        item {
            InfoRowCard(Icons.Outlined.Person, "লিঙ্গ", student.gender)
        }
        if (student.bloodGroup.isNotBlank()) {
            item { InfoRowCard(Icons.Outlined.Bloodtype, "রক্তের গ্রুপ", student.bloodGroup) }
        }
        if (student.dateOfBirth.isNotBlank()) {
            item { InfoRowCard(Icons.Outlined.Cake, "জন্ম তারিখ", DateHelper.formatDisplayBn(student.dateOfBirth)) }
        }
        if (student.admissionDate.isNotBlank()) {
            item { InfoRowCard(Icons.Outlined.CalendarMonth, "ভর্তির তারিখ", DateHelper.formatDisplayBn(student.admissionDate)) }
        }
        if (student.address.isNotBlank()) {
            item { InfoRowCard(Icons.Outlined.LocationOn, "ঠিকানা", student.address) }
        }
        if (student.notes.isNotBlank()) {
            item { InfoRowCard(Icons.Outlined.Notes, "নোট", student.notes) }
        }
        item {
            InfoRowCard(Icons.Outlined.Payments, "মাসিক বেতনের হার", student.monthlyFee.formatTaka())
        }
    }
}

@Composable
private fun InfoRowCard(icon: ImageVector, label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun AttendanceHistoryTab(records: List<AttendanceEntity>) {
    val present = records.count { it.status == AttendanceStatus.PRESENT.key }
    val absent = records.count { it.status == AttendanceStatus.ABSENT.key }
    val late = records.count { it.status == AttendanceStatus.LATE.key }
    val excused = records.count { it.status == AttendanceStatus.EXCUSED.key }
    val rate = if (records.isNotEmpty()) (present + late).toFloat() / records.size.toFloat() else 0f

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ProgressRingChart(
                        progress = rate,
                        ringColor = StatusPresentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        size = 76.dp,
                        strokeWidth = 8.dp,
                        centerTitle = "${(rate * 100).roundToInt().toBengaliDigits()}%"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("মোট রেকর্ড: ${records.size.toBengaliDigits()} দিন", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "উপ: ${present.toBengaliDigits()} • অনু: ${absent.toBengaliDigits()} • বি: ${late.toBengaliDigits()} • ছু: ${excused.toBengaliDigits()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (records.isEmpty()) {
            item {
                Text(
                    "এখনও কোনো উপস্থিতির রেকর্ড নেই।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        } else {
            items(records, key = { it.id }) { rec ->
                val st = AttendanceStatus.fromKey(rec.status) ?: AttendanceStatus.PRESENT
                val (bg, fg) = when (st) {
                    AttendanceStatus.PRESENT -> StatusPaidBgLight to StatusPresentColor
                    AttendanceStatus.ABSENT -> StatusDueBgLight to StatusAbsentColor
                    AttendanceStatus.LATE -> StatusPartialBgLight to StatusLateColor
                    AttendanceStatus.EXCUSED -> StatusExcusedBgLight to StatusExcusedColor
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(DateHelper.formatShortWithWeekdayBn(rec.date), style = MaterialTheme.typography.bodyMedium)
                            if (rec.note.isNotBlank()) {
                                Text(rec.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(text = st.labelBn, containerColor = bg, contentColor = fg)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsHistoryTab(
    student: StudentEntity,
    results: List<ExamResultEntity>,
    allResults: List<ExamResultEntity>,
    allStudents: List<StudentEntity>,
    attendanceRecords: List<AttendanceEntity>,
    onAddResult: () -> Unit,
    onDeleteResult: (Long) -> Unit,
    onDeleteExamResults: ((String) -> Unit)? = null,
    onOpenDocuments: (StudentDocumentType, String?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val grouped = remember(results) {
        results.groupBy { it.examName }.mapValues { (_, list) -> list.sortedBy { it.subject } }
    }
    val classmateIds = remember(allStudents, student.className) {
        if (allStudents.isEmpty()) null
        else allStudents.filter { it.className == student.className }.map { it.id }.toSet()
    }
    val positionsByExam = remember(allResults, classmateIds, student.id) {
        allResults.groupBy { it.examName }.mapValues { (_, examList) ->
            val scoped = if (classmateIds != null) {
                examList.filter { it.studentId in classmateIds }
            } else {
                examList
            }
            GradeCalculator.computeExamPositions(scoped)[student.id]
        }
    }

    var pendingDeleteSubject by remember { mutableStateOf<ExamResultEntity?>(null) }
    var pendingDeleteExam by remember { mutableStateOf<Pair<String, List<ExamResultEntity>>?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = onAddResult, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_result_title))
            }
        }
        if (grouped.isEmpty()) {
            item {
                Text(
                    "এখনও কোনো পরীক্ষার ফলাফল যোগ করা হয়নি।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            grouped.forEach { (examName, examResults) ->
                val grade = GradeCalculator.averageGpa(examResults)
                val obtained = examResults.sumOf { it.obtainedMarks }
                val full = examResults.sumOf { it.fullMarks }
                val pct = GradeCalculator.percentage(obtained, full)
                val posInfo: ExamPositionInfo? = positionsByExam[examName]
                item(key = "exam_$examName") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        examName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        "মোট ${obtained.formatMarks()}/${full.formatMarks()} (${pct.roundToInt().toBengaliDigits()}%) • জিপিএ ${grade.gpa.formatDecimalBn(2)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = grade.letter,
                                        containerColor = if (grade.isPass) StatusPaidBgLight else StatusDueBgLight,
                                        contentColor = if (grade.isPass) StatusPresentColor else StatusAbsentColor
                                    )
                                    IconButton(
                                        onClick = {
                                            val config = StudentDocumentConfigStore.getConfig(context)
                                            val serial = StudentDocumentConfigStore.formatSerialNumber(
                                                StudentDocumentConfigStore.consumeNextSerial(context),
                                                StudentDocumentType.MARKSHEET.serialPrefix
                                            )
                                            val attPct = if (attendanceRecords.isNotEmpty()) {
                                                val present = attendanceRecords.count {
                                                    it.status == AttendanceStatus.PRESENT.key || it.status == AttendanceStatus.LATE.key
                                                }
                                                ((present * 100.0) / attendanceRecords.size).roundToInt()
                                            } else null
                                            val html = StudentDocumentPdfHelper.buildIndividualMarksheetHtml(
                                                student = student,
                                                examTitle = examName,
                                                results = examResults,
                                                positionInfo = posInfo,
                                                config = config,
                                                serialNo = serial,
                                                attendancePercent = attPct
                                            )
                                            StudentDocumentPdfHelper.printStudentDocument(
                                                context = context,
                                                html = html,
                                                jobTitle = "${student.fullName}_${examName}_মার্কশিট",
                                                isLandscape = false
                                            )
                                        },
                                        modifier = Modifier.testTag("detail_print_exam_$examName")
                                    ) {
                                        Icon(
                                            Icons.Outlined.Print,
                                            contentDescription = "মার্কশিট প্রিন্ট / PDF",
                                            tint = IconEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            ShareHelper.shareText(
                                                context,
                                                "${student.fullName} নম্বরপত্র",
                                                shareMarksheetText(student, examName, examResults, posInfo)
                                            )
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Share,
                                            contentDescription = stringResource(R.string.share_marksheet),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteExam = examName to examResults },
                                        modifier = Modifier.testTag("detail_cancel_exam_$examName")
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteSweep,
                                            contentDescription = stringResource(R.string.cancel_student_marksheet_button),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            if (posInfo != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PositionBadgePill(
                                        position = posInfo.position,
                                        isPass = posInfo.isPass,
                                        showOrdinalSuffix = true
                                    )
                                    Text(
                                        text = "মোট ${posInfo.totalStudents.toBengaliDigits()} জনের মধ্যে",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.subject_history_col),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = stringResource(R.string.subject_marks_col),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(end = 36.dp)
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    examResults.forEachIndexed { idx, res ->
                                        val g = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(vertical = 8.dp)
                                            ) {
                                                Text(
                                                    res.subject,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (res.examDate.isNotBlank()) {
                                                    Text(
                                                        DateHelper.formatDisplayBn(res.examDate),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Text(
                                                "${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()} (${g.letter})",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (g.isPass) StatusPresentColor else StatusAbsentColor
                                            )
                                            IconButton(onClick = { pendingDeleteSubject = res }) {
                                                Icon(
                                                    Icons.Outlined.Delete,
                                                    contentDescription = "${res.subject} মার্ক বাতিল",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (idx < examResults.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val subjectToDelete = pendingDeleteSubject
    if (subjectToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteSubject = null },
            title = { Text(stringResource(R.string.delete_subject_mark_title)) },
            text = {
                Text(
                    "${student.fullName}-এর \"${subjectToDelete.subject}\" বিষয়ের মার্ক (${subjectToDelete.obtainedMarks.formatMarks()}/${subjectToDelete.fullMarks.formatMarks()}) মুছে ফেলা হবে।"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSubject = null
                        onDeleteResult(subjectToDelete.id)
                    }
                ) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSubject = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val examToDelete = pendingDeleteExam
    if (examToDelete != null) {
        val (examName, examList) = examToDelete
        AlertDialog(
            onDismissRequest = { pendingDeleteExam = null },
            title = { Text("পরীক্ষার ফলাফল বাতিল করবেন?") },
            text = {
                Text(
                    "${student.fullName}-এর \"$examName\" পরীক্ষার ${examList.size.toBengaliDigits()}টি বিষয়ের সব নম্বর মুছে ফেলা হবে।"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteExam = null
                        if (onDeleteExamResults != null) {
                            onDeleteExamResults(examName)
                        } else {
                            examList.forEach { onDeleteResult(it.id) }
                        }
                    }
                ) {
                    Text(
                        stringResource(R.string.cancel_student_marksheet_button),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExam = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun FeesHistoryTab(
    student: StudentEntity,
    payments: List<FeePaymentEntity>,
    onCollectFee: () -> Unit,
    onDeletePayment: (Long) -> Unit
) {
    val context = LocalContext.current
    val totalPaid = payments.sumOf { it.amountPaid }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("মোট পরিশোধিত", style = MaterialTheme.typography.labelMedium)
                        Text(totalPaid.formatTaka(), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Button(onClick = onCollectFee) {
                        Text(stringResource(R.string.action_collect))
                    }
                }
            }
        }
        if (payments.isEmpty()) {
            item {
                Text(
                    "এখনও কোনো বেতন পরিশোধের রেকর্ড নেই।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(payments, key = { it.id }) { pay ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                DateHelper.formatMonthYearBn(pay.year, pay.month),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "${pay.paymentMethod} • ${DateHelper.formatDisplayBn(pay.paymentDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pay.receiptNo.isNotBlank()) {
                                Text(
                                    "রসিদ: ${pay.receiptNo}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            pay.amountPaid.formatTaka(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = StatusPresentColor
                        )
                        IconButton(
                            onClick = {
                                ShareHelper.shareText(
                                    context,
                                    "বেতন রসিদ",
                                    shareReceiptText(student, pay)
                                )
                            }
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.share_receipt))
                        }
                        IconButton(onClick = { onDeletePayment(pay.id) }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

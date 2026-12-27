package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.StudentEntity
import com.example.ui.PathshalaUiState
import com.example.ui.PathshalaViewModel
import com.example.ui.components.ClassFilterRow
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.GradeCalculator
import com.example.util.buildResultSmsText
import com.example.util.formatDecimalBn
import com.example.util.formatMarks
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.shareMarksheetText
import com.example.util.toBengaliDigits
import kotlin.math.roundToInt

private data class StudentMarksheetRow(
    val student: StudentEntity,
    val results: List<ExamResultEntity>,
    val totalObtained: Double,
    val totalFull: Double
) {
    val percentage: Double get() = GradeCalculator.percentage(totalObtained, totalFull)
    val gradeInfo get() = GradeCalculator.averageGpa(results)
}

@Composable
fun ResultsScreen(
    state: PathshalaUiState,
    viewModel: PathshalaViewModel,
    onAddResultClick: () -> Unit,
    onAddStudentClick: () -> Unit,
    onAddResultForSchedule: (ExamScheduleEntity) -> Unit = { onAddResultClick() },
    onSmsExamSchedule: (ExamScheduleEntity) -> Unit = {},
    initialSubTab: Int = 0,
    subTabVersion: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedClass by viewModel.selectedResultsClass.collectAsState()
    var activeTab by remember(initialSubTab, subTabVersion) {
        mutableIntStateOf(initialSubTab.coerceIn(0, 1))
    }
    var activeMarksheet by remember { mutableStateOf<StudentMarksheetRow?>(null) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ExamScheduleEntity?>(null) }

    val studentMap = remember(state.students) { state.students.associateBy { it.id } }

    val marksheets = remember(state.results, studentMap, state.selectedExamFilter, selectedClass) {
        state.results
            .filter { it.examName == state.selectedExamFilter }
            .groupBy { it.studentId }
            .mapNotNull { (studentId, resList) ->
                val student = studentMap[studentId] ?: return@mapNotNull null
                if (selectedClass != null && student.className != selectedClass) return@mapNotNull null
                StudentMarksheetRow(
                    student = student,
                    results = resList.sortedBy { it.subject },
                    totalObtained = resList.sumOf { it.obtainedMarks },
                    totalFull = resList.sumOf { it.fullMarks }
                )
            }
            .sortedByDescending { it.percentage }
    }

    val filteredSchedules = remember(state.examSchedules, selectedClass) {
        state.examSchedules
            .filter { sch ->
                selectedClass == null || sch.className.isBlank() || sch.className == selectedClass
            }
            .sortedWith(compareBy<ExamScheduleEntity>({ it.examDate }, { it.examTime }, { it.title }))
    }

    val todayIso = remember { DateHelper.todayIso() }
    val upcomingCount = filteredSchedules.count { it.examDate >= todayIso }
    val scheduleClasses = remember(state.availableClasses, state.examSchedules) {
        val fromSchedules = state.examSchedules.map { it.className }.filter { it.isNotBlank() }
        (state.availableClasses + fromSchedules).distinct()
    }

    val avgPct = if (marksheets.isNotEmpty()) marksheets.map { it.percentage }.average() else 0.0
    val highestPct = marksheets.maxOfOrNull { it.percentage } ?: 0.0
    val passCount = marksheets.count { it.gradeInfo.isPass }
    val passRate = if (marksheets.isNotEmpty()) (passCount.toDouble() / marksheets.size) * 100.0 else 0.0

    val openScheduleForm: (ExamScheduleEntity?) -> Unit = { schedule ->
        editingSchedule = schedule
        showScheduleSheet = true
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (activeTab == 0) {
                FloatingActionButton(
                    onClick = { openScheduleForm(null) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_exam_schedule_fab")
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.exam_schedule_add_title)
                    )
                }
            } else if (state.students.isNotEmpty()) {
                FloatingActionButton(
                    onClick = onAddResultClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_result_fab")
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add_result_title)
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                val scheduleLabel = if (state.examSchedules.isNotEmpty()) {
                    "${stringResource(R.string.results_tab_schedule)} (${state.examSchedules.size.toBengaliDigits()})"
                } else {
                    stringResource(R.string.results_tab_schedule)
                }
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = {
                        Text(
                            text = scheduleLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("results_tab_schedule")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = {
                        Text(
                            text = stringResource(R.string.results_tab_marksheet),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("results_tab_marksheet")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))

                if (activeTab == 0) {
                    if (scheduleClasses.isNotEmpty()) {
                        ClassFilterRow(
                            classes = scheduleClasses,
                            selectedClass = selectedClass,
                            onSelectClass = { viewModel.selectedResultsClass.value = it }
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    if (filteredSchedules.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MiniStatColumn("মোট সূচি", "${filteredSchedules.size.toBengaliDigits()}টি")
                                MiniStatColumn("আসন্ন / আজ", "${upcomingCount.toBengaliDigits()}টি")
                                MiniStatColumn(
                                    "সম্পন্ন",
                                    "${(filteredSchedules.size - upcomingCount).coerceAtLeast(0).toBengaliDigits()}টি"
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (filteredSchedules.isEmpty()) {
                        EmptyStatePanel(
                            title = stringResource(R.string.exam_schedule_empty_title),
                            body = stringResource(R.string.exam_schedule_empty_body),
                            actionLabel = stringResource(R.string.exam_schedule_add_button),
                            onAction = { openScheduleForm(null) },
                            showIllustration = false
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 90.dp)
                        ) {
                            items(filteredSchedules, key = { it.id }) { schedule ->
                                ExamScheduleCard(
                                    schedule = schedule,
                                    onEdit = { openScheduleForm(schedule) },
                                    onDelete = { viewModel.deleteExamSchedule(schedule.id) },
                                    onAddResult = { onAddResultForSchedule(schedule) },
                                    onSendSmsNotice = { onSmsExamSchedule(schedule) }
                                )
                            }
                        }
                    }
                } else {
                    // Exam Term Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.availableExams.forEach { exam ->
                            FilterChip(
                                selected = state.selectedExamFilter == exam,
                                onClick = { viewModel.setExamFilter(exam) },
                                label = { Text(exam) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    if (state.availableClasses.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        ClassFilterRow(
                            classes = state.availableClasses,
                            selectedClass = selectedClass,
                            onSelectClass = { viewModel.selectedResultsClass.value = it }
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    if (marksheets.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MiniStatColumn("গড় নম্বর", "${avgPct.roundToInt().toBengaliDigits()}%")
                                MiniStatColumn("সর্বোচ্চ", "${highestPct.roundToInt().toBengaliDigits()}%")
                                MiniStatColumn("পাসের হার", "${passRate.roundToInt().toBengaliDigits()}%")
                                MiniStatColumn("শিক্ষার্থী", "${marksheets.size.toBengaliDigits()} জন")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    if (state.students.isEmpty()) {
                        EmptyStatePanel(
                            title = stringResource(R.string.empty_students_title),
                            body = "ফলাফল সংরক্ষণ করতে প্রথমে শিক্ষার্থী নিবন্ধন করুন।",
                            actionLabel = stringResource(R.string.add_first_student),
                            onAction = onAddStudentClick
                        )
                    } else if (marksheets.isEmpty()) {
                        EmptyStatePanel(
                            title = stringResource(R.string.empty_results_title),
                            body = stringResource(R.string.empty_results_body),
                            actionLabel = stringResource(R.string.add_result_title),
                            onAction = onAddResultClick,
                            showIllustration = false
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 90.dp)
                        ) {
                            items(marksheets, key = { it.student.id }) { row ->
                                val rank = marksheets.indexOf(row) + 1
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .clickable { activeMarksheet = row }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = "#${rank.toBengaliDigits()}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            StudentAvatar(
                                                name = row.student.fullName,
                                                photoUri = row.student.photoUri,
                                                size = 42.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = row.student.fullName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${row.student.className} • রোল ${row.student.rollNumber.toBengaliDigits()} • ${row.totalObtained.formatMarks()}/${row.totalFull.formatMarks()}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                val g = row.gradeInfo
                                                StatusPill(
                                                    text = "${g.letter} (${g.gpa.formatDecimalBn(2)})",
                                                    containerColor = if (g.isPass) StatusPaidBgLight else StatusDueBgLight,
                                                    contentColor = if (g.isPass) StatusPresentColor else StatusAbsentColor
                                                )
                                            }
                                        }
                                        // Subject chips preview
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            row.results.forEach { res ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                                ) {
                                                    Text(
                                                        text = "${res.subject}: ${res.obtainedMarks.formatMarks()}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
        }
    }

    if (showScheduleSheet) {
        ExamScheduleFormSheet(
            existingSchedule = editingSchedule,
            allClasses = state.allClasses,
            onDismiss = {
                showScheduleSheet = false
                editingSchedule = null
            },
            onSave = { schedule ->
                viewModel.saveExamSchedule(schedule) {
                    showScheduleSheet = false
                    editingSchedule = null
                }
            }
        )
    }

    val sheetRow = activeMarksheet
    if (sheetRow != null) {
        val freshResults = state.results.filter {
            it.studentId == sheetRow.student.id && it.examName == state.selectedExamFilter
        }
        if (freshResults.isEmpty()) {
            activeMarksheet = null
        } else {
            MarksheetDetailSheet(
                student = sheetRow.student,
                examName = state.selectedExamFilter,
                results = freshResults,
                onDismiss = { activeMarksheet = null },
                onDeleteSubject = { viewModel.deleteResult(it) },
                onShare = {
                    ShareHelper.shareText(
                        context,
                        "${sheetRow.student.fullName} — নম্বরপত্র",
                        shareMarksheetText(sheetRow.student, state.selectedExamFilter, freshResults)
                    )
                },
                onSms = {
                    ShareHelper.sendSms(
                        context,
                        listOf(sheetRow.student.guardianPhone),
                        buildResultSmsText(sheetRow.student, state.selectedExamFilter, freshResults)
                    )
                }
            )
        }
    }
}

@Composable
private fun MiniStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddResultSheet(
    students: List<StudentEntity>,
    preselectedStudentId: Long? = null,
    defaultExamName: String,
    defaultSubject: String = AcademicConstants.subjects.first(),
    defaultFullMarks: Double = 100.0,
    defaultExamDate: String = DateHelper.todayIso(),
    availableExams: List<String> = AcademicConstants.examNames,
    availableSubjects: List<String> = AcademicConstants.subjects,
    examSchedules: List<ExamScheduleEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (ExamResultEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialStudent = remember(students, preselectedStudentId) {
        students.firstOrNull { it.id == preselectedStudentId } ?: students.firstOrNull()
    }
    var selectedStudent by remember { mutableStateOf(initialStudent) }
    var examName by remember(defaultExamName) { mutableStateOf(defaultExamName) }
    var subject by remember(defaultSubject) { mutableStateOf(defaultSubject) }
    var obtainedText by remember { mutableStateOf("") }
    var fullMarksText by remember(defaultFullMarks) {
        mutableStateOf(
            if (defaultFullMarks % 1.0 == 0.0) defaultFullMarks.toInt().toString() else defaultFullMarks.toString()
        )
    }
    var examDate by remember(defaultExamDate) { mutableStateOf(defaultExamDate) }
    var remarks by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val studentLabels = remember(students) {
        students.map { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
    }
    val selectedLabel = selectedStudent?.let {
        "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})"
    }.orEmpty()

    val scheduleLabels = remember(examSchedules) {
        examSchedules.map { sch ->
            val cls = sch.className.ifBlank { "সব শ্রেণি" }
            "${sch.title} • ${sch.subject} (${cls}, ${sch.fullMarks.formatMarks()} মার্ক)"
        }
    }
    var pickedScheduleLabel by remember { mutableStateOf("") }

    val parsedObtained = normalizeBengaliDigitsToAscii(obtainedText.trim()).toDoubleOrNull()
    val parsedFull = normalizeBengaliDigitsToAscii(fullMarksText.trim()).toDoubleOrNull()
    val liveGrade = if (parsedObtained != null && parsedFull != null && parsedFull > 0) {
        GradeCalculator.evaluate(parsedObtained, parsedFull)
    } else null

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.add_result_title), style = MaterialTheme.typography.headlineMedium)

            if (examSchedules.isNotEmpty()) {
                DropdownSelectorField(
                    label = stringResource(R.string.exam_schedule_pick_optional),
                    value = pickedScheduleLabel,
                    options = scheduleLabels,
                    onOptionSelected = { label ->
                        pickedScheduleLabel = label
                        val idx = scheduleLabels.indexOf(label)
                        if (idx in examSchedules.indices) {
                            val sch = examSchedules[idx]
                            examName = sch.title
                            subject = sch.subject
                            fullMarksText = if (sch.fullMarks % 1.0 == 0.0) {
                                sch.fullMarks.toInt().toString()
                            } else {
                                sch.fullMarks.toString()
                            }
                            if (sch.examDate.isNotBlank()) examDate = sch.examDate
                        }
                    }
                )
            }

            DropdownSelectorField(
                label = "শিক্ষার্থী নির্বাচন *",
                value = selectedLabel,
                options = studentLabels,
                onOptionSelected = { label ->
                    val idx = studentLabels.indexOf(label)
                    if (idx in students.indices) selectedStudent = students[idx]
                }
            )

            OutlinedTextField(
                value = examName,
                onValueChange = { examName = it },
                label = { Text(stringResource(R.string.field_exam_name)) },
                singleLine = true,
                isError = showError && examName.trim().isEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_exam_name_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableExams.distinct().forEach { name ->
                    FilterChip(
                        selected = examName.trim() == name,
                        onClick = { examName = name },
                        label = { Text(name, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text(stringResource(R.string.field_subject)) },
                singleLine = true,
                isError = showError && subject.trim().isEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_subject_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableSubjects.distinct().forEach { sub ->
                    FilterChip(
                        selected = subject.trim() == sub,
                        onClick = { subject = sub },
                        label = { Text(sub, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = obtainedText,
                    onValueChange = { obtainedText = it },
                    label = { Text(stringResource(R.string.field_obtained_marks)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = showError && (parsedObtained == null || parsedObtained < 0),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("result_obtained_input")
                )
                OutlinedTextField(
                    value = fullMarksText,
                    onValueChange = { fullMarksText = it },
                    label = { Text(stringResource(R.string.field_full_marks)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = showError && (parsedFull == null || parsedFull <= 0),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("result_full_marks_input")
                )
            }

            if (liveGrade != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (liveGrade.isPass) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "স্বয়ংক্রিয় গ্রেড: ${liveGrade.letter}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (liveGrade.isPass) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                        Text(
                            "জিপিএ: ${liveGrade.gpa.formatDecimalBn(2)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (liveGrade.isPass) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it },
                label = { Text(stringResource(R.string.field_remarks)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (showError) {
                Text(
                    "সঠিক শিক্ষার্থী, পরীক্ষার নাম, বিষয়, প্রাপ্ত নম্বর ও পূর্ণমান দিন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val st = selectedStudent
                        val cleanExam = examName.trim()
                        val cleanSubject = subject.trim()
                        if (st == null || cleanExam.isEmpty() || cleanSubject.isEmpty() ||
                            parsedObtained == null || parsedFull == null ||
                            parsedFull <= 0 || parsedObtained < 0 || parsedObtained > parsedFull
                        ) {
                            showError = true
                            return@Button
                        }
                        onSave(
                            ExamResultEntity(
                                studentId = st.id,
                                examName = cleanExam,
                                subject = cleanSubject,
                                obtainedMarks = parsedObtained,
                                fullMarks = parsedFull,
                                examDate = examDate.ifBlank { DateHelper.todayIso() },
                                remarks = remarks.trim()
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("result_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarksheetDetailSheet(
    student: StudentEntity,
    examName: String,
    results: List<ExamResultEntity>,
    onDismiss: () -> Unit,
    onDeleteSubject: (Long) -> Unit,
    onShare: () -> Unit,
    onSms: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val totalObtained = results.sumOf { it.obtainedMarks }
    val totalFull = results.sumOf { it.fullMarks }
    val grade = GradeCalculator.averageGpa(results)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.marksheet_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${student.fullName} • $examName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = "${grade.letter} • ${grade.gpa.formatDecimalBn(2)}",
                    containerColor = if (grade.isPass) StatusPaidBgLight else StatusDueBgLight,
                    contentColor = if (grade.isPass) StatusPresentColor else StatusAbsentColor
                )
            }
            results.forEach { res ->
                val g = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(res.subject, style = MaterialTheme.typography.titleSmall)
                            if (res.remarks.isNotBlank()) {
                                Text(res.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            "${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()} (${g.letter})",
                            style = MaterialTheme.typography.labelLarge
                        )
                        IconButton(onClick = { onDeleteSubject(res.id) }) {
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
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("মোট নম্বর", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${totalObtained.formatMarks()} / ${totalFull.formatMarks()}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (student.guardianPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = onSms,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("marksheet_sms_button")
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sms_to_guardian), maxLines = 1)
                    }
                }
                Button(onClick = onShare, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share_marksheet), maxLines = 1)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

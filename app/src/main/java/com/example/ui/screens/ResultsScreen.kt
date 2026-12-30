package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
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
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconRose
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.ExamPositionInfo
import com.example.util.GradeCalculator
import com.example.util.ResultSheetExportHelper
import com.example.util.StudentDocumentConfigStore
import com.example.util.StudentDocumentPdfHelper
import com.example.util.StudentDocumentType
import com.example.util.buildResultSmsText
import com.example.util.formatDecimalBn
import com.example.util.formatMarks
import com.example.util.formatPositionBn
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.shareMarksheetText
import com.example.util.toBengaliDigits
import kotlin.math.roundToInt

private data class StudentMarksheetRow(
    val student: StudentEntity,
    val results: List<ExamResultEntity>,
    val totalObtained: Double,
    val totalFull: Double,
    val positionInfo: ExamPositionInfo
) {
    val percentage: Double get() = positionInfo.percentage
    val gradeInfo get() = GradeCalculator.averageGpa(results)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ResultsScreen(
    state: PathshalaUiState,
    viewModel: PathshalaViewModel,
    onAddResultClick: () -> Unit,
    onAddStudentClick: () -> Unit,
    onAddResultForSchedule: (ExamScheduleEntity) -> Unit = { onAddResultClick() },
    onSmsExamSchedule: (ExamScheduleEntity) -> Unit = {},
    onOpenSmsGatewaySettings: () -> Unit = {},
    initialSubTab: Int = 0,
    initialCombinedMode: Boolean = false,
    subTabVersion: Int = 0,
    onOpenQuickLinks: () -> Unit = {},
    recycleBinCount: Int = 0,
    onOpenRecycleBin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedClass by viewModel.selectedResultsClass.collectAsState()
    var activeTab by remember(initialSubTab, subTabVersion) {
        mutableIntStateOf(initialSubTab.coerceIn(0, 2))
    }
    var activeMarksheet by remember { mutableStateOf<StudentMarksheetRow?>(null) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ExamScheduleEntity?>(null) }
    var showBulkEntry by remember { mutableStateOf(false) }
    var bulkScheduleSeed by remember { mutableStateOf<ExamScheduleEntity?>(null) }
    var showDailyResultSms by remember { mutableStateOf(false) }
    var showScanPhotoSheet by remember { mutableStateOf(false) }
    var showPdfImportSheet by remember { mutableStateOf(false) }
    var showGoogleSheetImport by remember { mutableStateOf(false) }
    var singleEntryStudentId by remember { mutableStateOf<Long?>(null) }
    var showExportPrintSheet by remember { mutableStateOf(false) }
    var activeStudentDocRequest by remember { mutableStateOf<Triple<StudentEntity, StudentDocumentType, String?>?>(null) }
    var confirmDeleteExam by remember { mutableStateOf(false) }
    var showCombinedAllExams by remember(initialCombinedMode, subTabVersion) {
        mutableStateOf(initialCombinedMode)
    }
    var selectedSubjectFilter by remember { mutableStateOf<String?>(null) }
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedResultIds by remember { mutableStateOf(setOf<Long>()) }
    var confirmDeleteSubjectAll by remember { mutableStateOf(false) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var pendingDeleteStudentRow by remember { mutableStateOf<StudentMarksheetRow?>(null) }
    var pendingDeleteSubjectResult by remember { mutableStateOf<Pair<StudentEntity, ExamResultEntity>?>(null) }

    val studentMap = remember(state.students) { state.students.associateBy { it.id } }

    val combinedExamCount = remember(state.results, studentMap, selectedClass) {
        state.results
            .filter { res ->
                val st = studentMap[res.studentId] ?: return@filter false
                selectedClass == null || st.className == selectedClass
            }
            .map { it.examName }
            .distinct()
            .size
    }

    val examScopedResults = remember(state.results, studentMap, state.selectedExamFilter, selectedClass, showCombinedAllExams) {
        state.results.filter { res ->
            if (!showCombinedAllExams && res.examName != state.selectedExamFilter) return@filter false
            val student = studentMap[res.studentId] ?: return@filter false
            selectedClass == null || student.className == selectedClass
        }
    }

    val subjectCounts = remember(examScopedResults) {
        examScopedResults
            .groupingBy { it.subject }
            .eachCount()
            .toList()
            .sortedBy { it.first }
    }

    val effectiveSubjectFilter = selectedSubjectFilter?.takeIf { filterSub ->
        subjectCounts.any { it.first == filterSub }
    }

    val scopedResults = remember(examScopedResults, effectiveSubjectFilter) {
        if (effectiveSubjectFilter == null) {
            examScopedResults
        } else {
            examScopedResults.filter { it.subject == effectiveSubjectFilter }
        }
    }

    val marksheets = remember(scopedResults, studentMap, showCombinedAllExams) {
        val positions = GradeCalculator.computeExamPositions(scopedResults)
        scopedResults
            .groupBy { it.studentId }
            .mapNotNull { (studentId, resList) ->
                val student = studentMap[studentId] ?: return@mapNotNull null
                val pos = positions[studentId] ?: return@mapNotNull null
                StudentMarksheetRow(
                    student = student,
                    results = if (showCombinedAllExams) {
                        resList.sortedWith(compareBy<ExamResultEntity>({ it.examName }, { it.subject }))
                    } else {
                        resList.sortedBy { it.subject }
                    },
                    totalObtained = pos.totalObtained,
                    totalFull = pos.totalFull,
                    positionInfo = pos
                )
            }
            .sortedWith(
                compareBy<StudentMarksheetRow> { it.positionInfo.position }
                    .thenBy { it.student.rollNumber.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.student.fullName }
            )
    }

    val visibleResultIds = remember(scopedResults) {
        scopedResults.map { it.id }.toSet()
    }
    val activeSelectedIds = remember(selectedResultIds, visibleResultIds) {
        selectedResultIds.intersect(visibleResultIds)
    }
    val allVisibleSelected = visibleResultIds.isNotEmpty() && activeSelectedIds.size == visibleResultIds.size

    val toggleResultSelection: (Long) -> Unit = { id ->
        selectedResultIds = if (id in selectedResultIds) {
            selectedResultIds - id
        } else {
            selectedResultIds + id
        }
    }
    val toggleStudentSelection: (List<ExamResultEntity>) -> Unit = { rows ->
        val ids = rows.map { it.id }.toSet()
        selectedResultIds = if (ids.isNotEmpty() && ids.all { it in selectedResultIds }) {
            selectedResultIds - ids
        } else {
            selectedResultIds + ids
        }
    }
    val startMultiSelectWith: (Long) -> Unit = { id ->
        isMultiSelectMode = true
        selectedResultIds = selectedResultIds + id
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
            if (activeTab == 2) {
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
            } else if (activeTab == 0 && state.students.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        isMultiSelectMode = false
                        selectedResultIds = emptySet()
                        activeTab = 1
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_result_fab")
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.results_tab_add_marks)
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
                            text = stringResource(R.string.results_tab_view),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("results_tab_marksheet")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = {
                        isMultiSelectMode = false
                        selectedResultIds = emptySet()
                        activeTab = 1
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.results_tab_add_marks),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("results_tab_add_marks")
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = {
                        isMultiSelectMode = false
                        selectedResultIds = emptySet()
                        activeTab = 2
                    },
                    text = {
                        Text(
                            text = scheduleLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (activeTab == 2) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("results_tab_schedule")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))

                if (activeTab == 1) {
                    AddMarksTabContent(
                        state = state,
                        onOpenBulkEntry = {
                            bulkScheduleSeed = null
                            showBulkEntry = true
                        },
                        onOpenScanPhoto = { showScanPhotoSheet = true },
                        onOpenPdfImport = { showPdfImportSheet = true },
                        onOpenGoogleSheetImport = { showGoogleSheetImport = true },
                        onOpenSingleEntry = onAddResultClick,
                        onOpenSingleEntryForStudent = { stId -> singleEntryStudentId = stId },
                        onAddResultForSchedule = { schedule ->
                            bulkScheduleSeed = schedule
                            showBulkEntry = true
                        },
                        onAddStudentClick = onAddStudentClick,
                        onViewResultsTab = { activeTab = 0 },
                        onViewScheduleTab = { activeTab = 2 }
                    )
                } else if (activeTab == 2) {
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
                                    onAddResult = {
                                        if (state.students.isNotEmpty()) {
                                            bulkScheduleSeed = schedule
                                            showBulkEntry = true
                                        } else {
                                            onAddResultForSchedule(schedule)
                                        }
                                    },
                                    onSendSmsNotice = { onSmsExamSchedule(schedule) }
                                )
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isMultiSelectMode) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .testTag("multi_select_action_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            isMultiSelectMode = false
                                            selectedResultIds = emptySet()
                                        },
                                        modifier = Modifier.testTag("close_multi_select_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "নির্বাচন বন্ধ করুন",
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${activeSelectedIds.size.toBengaliDigits()}টি মার্ক করা",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (effectiveSubjectFilter != null) {
                                            Text(
                                                text = effectiveSubjectFilter,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            selectedResultIds = if (allVisibleSelected) {
                                                selectedResultIds - visibleResultIds
                                            } else {
                                                selectedResultIds + visibleResultIds
                                            }
                                        },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("multi_select_toggle_all_button")
                                    ) {
                                        Text(
                                            text = if (allVisibleSelected) {
                                                stringResource(R.string.multi_select_clear)
                                            } else {
                                                stringResource(R.string.multi_select_select_all)
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            maxLines = 1
                                        )
                                    }
                                    Button(
                                        onClick = { confirmDeleteSelected = true },
                                        enabled = activeSelectedIds.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .padding(end = 4.dp)
                                            .testTag("multi_select_delete_button")
                                    ) {
                                        Text(
                                            text = "বাতিল (${activeSelectedIds.size.toBengaliDigits()})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                        item(key = "results_filters_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Exam Term Chips (including Combined All Exams)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = showCombinedAllExams,
                                        onClick = { showCombinedAllExams = true },
                                        label = {
                                            Text(
                                                text = if (combinedExamCount > 0) {
                                                    "${stringResource(R.string.all_exams_combined_chip)} (${combinedExamCount.toBengaliDigits()})"
                                                } else {
                                                    stringResource(R.string.all_exams_combined_chip)
                                                },
                                                fontWeight = if (showCombinedAllExams) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = IconViolet,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("exam_filter_all_combined_chip")
                                    )
                                    state.availableExams.forEach { exam ->
                                        FilterChip(
                                            selected = !showCombinedAllExams && state.selectedExamFilter == exam,
                                            onClick = {
                                                showCombinedAllExams = false
                                                viewModel.setExamFilter(exam)
                                            },
                                            label = { Text(exam) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        )
                                    }
                                }

                                if (state.availableClasses.isNotEmpty()) {
                                    ClassFilterRow(
                                        classes = state.availableClasses,
                                        selectedClass = selectedClass,
                                        onSelectClass = { viewModel.selectedResultsClass.value = it }
                                    )
                                }

                                if (subjectCounts.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = effectiveSubjectFilter == null,
                                            onClick = { selectedSubjectFilter = null },
                                            label = {
                                                Text(
                                                    text = "${stringResource(R.string.all_subjects_chip)} (${examScopedResults.size.toBengaliDigits()})",
                                                    fontWeight = if (effectiveSubjectFilter == null) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                            ),
                                            modifier = Modifier.testTag("subject_filter_all_chip")
                                        )
                                        subjectCounts.forEach { (subjectName, count) ->
                                            val isSelected = effectiveSubjectFilter == subjectName
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    selectedSubjectFilter = if (isSelected) null else subjectName
                                                },
                                                label = {
                                                    Text(
                                                        text = "$subjectName (${count.toBengaliDigits()})",
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.error,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onError
                                                ),
                                                modifier = Modifier.testTag("subject_filter_chip_$subjectName")
                                            )
                                        }
                                    }
                                }

                                if (state.results.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CompactResultActionButton(
                                            label = "Google Sheet",
                                            icon = Icons.Outlined.TableChart,
                                            containerColor = IconGreen,
                                            onClick = { showExportPrintSheet = true },
                                            testTag = "open_export_gsheet_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                        CompactResultActionButton(
                                            label = "প্রিন্ট / PDF",
                                            icon = Icons.Outlined.Print,
                                            containerColor = IconViolet,
                                            onClick = {
                                                val targetResults = if (scopedResults.isNotEmpty()) scopedResults else state.results
                                                val exportExamLabel = if (showCombinedAllExams) "সকল পরীক্ষা" else state.selectedExamFilter
                                                val table = ResultSheetExportHelper.buildTable(
                                                    students = state.students,
                                                    results = targetResults,
                                                    examLabel = exportExamLabel,
                                                    classLabel = selectedClass,
                                                    subjectFilter = effectiveSubjectFilter,
                                                    isCombinedAllExams = showCombinedAllExams
                                                )
                                                val html = ResultSheetExportHelper.buildPrintableResultsHtml(table)
                                                ResultSheetExportHelper.printResultsHtml(
                                                    context = context,
                                                    htmlContent = html,
                                                    jobTitle = "CBS_Physics_Results",
                                                    isLandscape = table.columns.size >= 4
                                                )
                                            },
                                            testTag = "quick_print_results_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CompactResultActionButton(
                                            label = "SMS পাঠান",
                                            icon = Icons.Outlined.Sms,
                                            containerColor = IconRoyalBlue,
                                            onClick = { showDailyResultSms = true },
                                            testTag = "open_daily_result_sms_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                        CompactResultActionButton(
                                            label = "লিংক শেয়ার",
                                            icon = Icons.Outlined.Link,
                                            containerColor = IconEmerald,
                                            onClick = onOpenQuickLinks,
                                            testTag = "open_quick_links_button",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (recycleBinCount > 0) {
                                        OutlinedButton(
                                            onClick = onOpenRecycleBin,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = IconRose),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("results_open_recycle_bin_button")
                                        ) {
                                            Icon(
                                                Icons.Outlined.RestoreFromTrash,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "রিসাইকেল বিন থেকে ফিরিয়ে আনুন (${recycleBinCount.toBengaliDigits()}টি)",
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (marksheets.isNotEmpty()) {
                            item(key = "results_stats_and_cancel") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp, horizontal = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            MiniStatColumn("গড় নম্বর", "${avgPct.roundToInt().toBengaliDigits()}%")
                                            MiniStatColumn("সর্বোচ্চ", "${highestPct.roundToInt().toBengaliDigits()}%")
                                            MiniStatColumn("পাসের হার", "${passRate.roundToInt().toBengaliDigits()}%")
                                            MiniStatColumn("শিক্ষার্থী", "${marksheets.size.toBengaliDigits()} জন")
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                if (isMultiSelectMode) {
                                                    isMultiSelectMode = false
                                                    selectedResultIds = emptySet()
                                                } else {
                                                    isMultiSelectMode = true
                                                }
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = if (isMultiSelectMode) {
                                                    MaterialTheme.colorScheme.errorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                                contentColor = if (isMultiSelectMode) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                }
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("toggle_multi_select_marks_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isMultiSelectMode) Icons.Outlined.Close else Icons.Outlined.Checklist,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isMultiSelectMode) {
                                                    "নির্বাচন বন্ধ"
                                                } else {
                                                    stringResource(R.string.multi_select_marks_button)
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        if (effectiveSubjectFilter != null) {
                                            OutlinedButton(
                                                onClick = { confirmDeleteSubjectAll = true },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.error
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("delete_entire_subject_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteSweep,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "সব বাতিল (${scopedResults.size.toBengaliDigits()}টি)",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                    if (effectiveSubjectFilter != null) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "\"$effectiveSubjectFilter\" ${stringResource(R.string.cancel_selected_subject_button)} করতে উপরের \"সব বাতিল\" চাপুন অথবা নিচে টিক দিয়ে বেছে নিন।",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    } else if (!showCombinedAllExams) {
                                        OutlinedButton(
                                            onClick = { confirmDeleteExam = true },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("delete_exam_results_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteSweep,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (selectedClass != null) {
                                                    "${stringResource(R.string.cancel_exam_results_class_button)} ($selectedClass)"
                                                } else {
                                                    "${stringResource(R.string.cancel_exam_results_button)} (${state.selectedExamFilter})"
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = IconViolet.copy(alpha = 0.12f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "${stringResource(R.string.combined_results_title)} • মোট ${combinedExamCount.toBengaliDigits()}টি পরীক্ষা একসাথে হিসাব করা হয়েছে",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = IconViolet,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.students.isEmpty()) {
                            item(key = "empty_students") {
                                EmptyStatePanel(
                                    title = stringResource(R.string.empty_students_title),
                                    body = "ফলাফল সংরক্ষণ করতে প্রথমে শিক্ষার্থী নিবন্ধন করুন।",
                                    actionLabel = stringResource(R.string.add_first_student),
                                    onAction = onAddStudentClick
                                )
                            }
                        } else if (marksheets.isEmpty()) {
                            item(key = "empty_results") {
                                EmptyStatePanel(
                                    title = stringResource(R.string.empty_results_title),
                                    body = stringResource(R.string.empty_results_body),
                                    actionLabel = stringResource(R.string.results_tab_add_marks),
                                    onAction = { activeTab = 1 },
                                    showIllustration = false
                                )
                            }
                        } else {
                            if (marksheets.size >= 2) {
                                item(key = "merit_podium") {
                                    MeritPodiumCard(
                                        entries = marksheets.take(3).map {
                                            PodiumEntry(
                                                student = it.student,
                                                position = it.positionInfo.position,
                                                totalObtained = it.totalObtained,
                                                totalFull = it.totalFull,
                                                percentage = it.percentage,
                                                isPass = it.positionInfo.isPass
                                            )
                                        },
                                        onEntryClick = { stId ->
                                            activeMarksheet = marksheets.firstOrNull { it.student.id == stId }
                                        }
                                    )
                                }
                            }
                            items(marksheets, key = { it.student.id }) { row ->
                                val pos = row.positionInfo
                                val g = row.gradeInfo
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            if (pos.isPass && pos.position == 1) {
                                                IconAmber.copy(alpha = 0.65f)
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                            },
                                            RoundedCornerShape(20.dp)
                                        )
                                        .clickable {
                                            if (isMultiSelectMode) {
                                                toggleStudentSelection(row.results)
                                            } else {
                                                activeMarksheet = row
                                            }
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            PositionBadgePill(
                                                position = pos.position,
                                                isPass = pos.isPass,
                                                showOrdinalSuffix = true
                                            )
                                            Spacer(Modifier.weight(1f))
                                            StatusPill(
                                                text = "${g.letter} (${g.gpa.formatDecimalBn(2)})",
                                                containerColor = if (g.isPass) StatusPaidBgLight else StatusDueBgLight,
                                                contentColor = if (g.isPass) StatusPresentColor else StatusAbsentColor
                                            )
                                            if (isMultiSelectMode) {
                                                val allStudentSelected = row.results.isNotEmpty() && row.results.all { it.id in selectedResultIds }
                                                Checkbox(
                                                    checked = allStudentSelected,
                                                    onCheckedChange = { toggleStudentSelection(row.results) },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = MaterialTheme.colorScheme.error,
                                                        checkmarkColor = MaterialTheme.colorScheme.onError
                                                    ),
                                                    modifier = Modifier.testTag("select_student_marks_${row.student.id}")
                                                )
                                            } else {
                                                IconButton(
                                                    onClick = { pendingDeleteStudentRow = row },
                                                    modifier = Modifier.testTag("delete_student_marksheet_${row.student.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteSweep,
                                                        contentDescription = stringResource(R.string.cancel_student_marksheet_button),
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            StudentAvatar(
                                                name = row.student.fullName,
                                                photoUri = row.student.photoUri,
                                                size = 42.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = row.student.fullName,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (showCombinedAllExams) {
                                                        val stExams = row.results.map { it.examName }.distinct().size
                                                        "${row.student.className} • রোল ${row.student.rollNumber.toBengaliDigits()} • ${stExams.toBengaliDigits()}টি পরীক্ষা"
                                                    } else {
                                                        "${row.student.className} • রোল ${row.student.rollNumber.toBengaliDigits()} • মোট ${pos.totalStudents.toBengaliDigits()} জনের মধ্যে"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "${row.totalObtained.formatMarks()}/${row.totalFull.formatMarks()}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${row.percentage.roundToInt().toBengaliDigits()}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        // Direct vertical Subject History & Marks table on phone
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
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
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
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                                )
                                                if (showCombinedAllExams) {
                                                    val examGroups = row.results.groupBy { it.examName }
                                                    examGroups.entries.forEachIndexed { gIdx, (exName, exList) ->
                                                        val exObt = exList.sumOf { it.obtainedMarks }
                                                        val exFull = exList.sumOf { it.fullMarks }
                                                        val exGrade = GradeCalculator.averageGpa(exList)
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "▸ $exName",
                                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                                color = IconViolet,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Text(
                                                                text = "মোট ${exObt.formatMarks()}/${exFull.formatMarks()} (${exGrade.letter})",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = if (exGrade.isPass) StatusPresentColor else StatusAbsentColor
                                                            )
                                                        }
                                                        exList.forEach { res ->
                                                            val sg = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
                                                            val isRowSelected = isMultiSelectMode && res.id in selectedResultIds
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .background(
                                                                        if (isRowSelected) {
                                                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                                                        } else {
                                                                            androidx.compose.ui.graphics.Color.Transparent
                                                                        }
                                                                    )
                                                                    .combinedClickable(
                                                                        onClick = {
                                                                            if (isMultiSelectMode) {
                                                                                toggleResultSelection(res.id)
                                                                            } else {
                                                                                activeMarksheet = row
                                                                            }
                                                                        },
                                                                        onLongClick = { startMultiSelectWith(res.id) }
                                                                    )
                                                                    .padding(start = 16.dp, end = 2.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .padding(vertical = 6.dp)
                                                                ) {
                                                                    Text(
                                                                        text = res.subject,
                                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                                        color = MaterialTheme.colorScheme.onSurface,
                                                                        maxLines = 2,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                                Text(
                                                                    text = "${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()} (${sg.letter})",
                                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                                    color = if (sg.isPass) StatusPresentColor else StatusAbsentColor,
                                                                    maxLines = 1
                                                                )
                                                                if (isMultiSelectMode) {
                                                                    Checkbox(
                                                                        checked = isRowSelected,
                                                                        onCheckedChange = { toggleResultSelection(res.id) },
                                                                        colors = CheckboxDefaults.colors(
                                                                            checkedColor = MaterialTheme.colorScheme.error,
                                                                            checkmarkColor = MaterialTheme.colorScheme.onError
                                                                        ),
                                                                        modifier = Modifier.testTag("select_subject_mark_${res.id}")
                                                                    )
                                                                } else {
                                                                    IconButton(
                                                                        onClick = { pendingDeleteSubjectResult = row.student to res },
                                                                        modifier = Modifier.testTag("delete_subject_mark_${res.id}")
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Outlined.Delete,
                                                                            contentDescription = "${res.subject} মার্ক বাতিল",
                                                                            tint = MaterialTheme.colorScheme.error,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        if (gIdx < examGroups.size - 1) {
                                                            HorizontalDivider(
                                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                            )
                                                        }
                                                    }
                                                    HorizontalDivider(
                                                        color = IconViolet.copy(alpha = 0.35f)
                                                    )
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.grand_total_label),
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "${row.totalObtained.formatMarks()}/${row.totalFull.formatMarks()} (${row.percentage.roundToInt().toBengaliDigits()}%)",
                                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                            color = IconViolet
                                                        )
                                                    }
                                                } else {
                                                    row.results.forEachIndexed { idx, res ->
                                                        val sg = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
                                                        val isRowSelected = isMultiSelectMode && res.id in selectedResultIds
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .background(
                                                                    if (isRowSelected) {
                                                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                                                    } else {
                                                                        androidx.compose.ui.graphics.Color.Transparent
                                                                    }
                                                                )
                                                                .combinedClickable(
                                                                    onClick = {
                                                                        if (isMultiSelectMode) {
                                                                            toggleResultSelection(res.id)
                                                                        } else {
                                                                            activeMarksheet = row
                                                                        }
                                                                    },
                                                                    onLongClick = { startMultiSelectWith(res.id) }
                                                                )
                                                                .padding(start = 12.dp, end = 2.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .padding(vertical = 8.dp)
                                                            ) {
                                                                Text(
                                                                    text = res.subject,
                                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                    maxLines = 2,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                if (res.examDate.isNotBlank()) {
                                                                    Text(
                                                                        text = DateHelper.formatDisplayBn(res.examDate),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = "${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()} (${sg.letter})",
                                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                                color = if (sg.isPass) StatusPresentColor else StatusAbsentColor,
                                                                maxLines = 1
                                                            )
                                                            if (isMultiSelectMode) {
                                                                Checkbox(
                                                                    checked = isRowSelected,
                                                                    onCheckedChange = { toggleResultSelection(res.id) },
                                                                    colors = CheckboxDefaults.colors(
                                                                        checkedColor = MaterialTheme.colorScheme.error,
                                                                        checkmarkColor = MaterialTheme.colorScheme.onError
                                                                    ),
                                                                    modifier = Modifier.testTag("select_subject_mark_${res.id}")
                                                                )
                                                            } else {
                                                                IconButton(
                                                                    onClick = { pendingDeleteSubjectResult = row.student to res },
                                                                    modifier = Modifier.testTag("delete_subject_mark_${res.id}")
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Outlined.Delete,
                                                                        contentDescription = "${res.subject} মার্ক বাতিল",
                                                                        tint = MaterialTheme.colorScheme.error,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (idx < row.results.lastIndex) {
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
                    }
                }
            }
        }
    }

    if (showBulkEntry && state.students.isNotEmpty()) {
        val availableSubjects = remember(state.examSchedules, state.results) {
            (AcademicConstants.subjects +
                state.examSchedules.map { it.subject } +
                state.results.map { it.subject })
                .filter { it.isNotBlank() }
                .distinct()
        }
        val seed = bulkScheduleSeed
        BulkMarksEntrySheet(
            students = state.students,
            existingResults = state.results,
            availableClasses = state.availableClasses,
            availableExams = state.availableExams,
            availableSubjects = availableSubjects,
            examSchedules = state.examSchedules,
            initialClass = seed?.className?.takeIf { it.isNotBlank() } ?: selectedClass,
            defaultExamName = seed?.title ?: state.selectedExamFilter,
            defaultSubject = seed?.subject ?: availableSubjects.firstOrNull() ?: AcademicConstants.subjects.first(),
            defaultFullMarks = seed?.fullMarks ?: 100.0,
            defaultExamDate = seed?.examDate?.takeIf { it.isNotBlank() } ?: DateHelper.todayIso(),
            onDismiss = {
                showBulkEntry = false
                bulkScheduleSeed = null
            },
            onSaveBulk = { entries, savedExam ->
                viewModel.saveResultsBulk(entries, savedExam) {
                    showBulkEntry = false
                    bulkScheduleSeed = null
                    activeTab = 0
                }
            }
        )
    }

    if (showDailyResultSms && state.results.isNotEmpty()) {
        DailyResultSmsSheet(
            students = state.students,
            allResults = state.results,
            attendance = state.attendance,
            selectedExamFilter = state.selectedExamFilter,
            availableClasses = state.availableClasses,
            initialClass = selectedClass,
            onDismiss = { showDailyResultSms = false },
            onOpenGatewaySettings = onOpenSmsGatewaySettings
        )
    }

    if (showScanPhotoSheet && state.students.isNotEmpty()) {
        ScanResultPhotoSheet(
            students = state.students,
            existingResults = state.results,
            defaultExamName = state.selectedExamFilter,
            defaultSubject = state.examSchedules.firstOrNull()?.subject?.takeIf { it.isNotBlank() }
                ?: AcademicConstants.subjects.first(),
            defaultFullMarks = state.examSchedules.firstOrNull()?.fullMarks?.takeIf { it > 0.0 } ?: 100.0,
            onDismiss = { showScanPhotoSheet = false },
            onSaveResults = { entries, savedExam, openSmsAfter ->
                viewModel.saveResultsBulk(entries, savedExam) {
                    showScanPhotoSheet = false
                    activeTab = 0
                    if (openSmsAfter) {
                        showDailyResultSms = true
                    }
                }
            }
        )
    }

    if (showPdfImportSheet) {
        PdfResultImportSheet(
            students = state.students,
            existingResults = state.results,
            defaultExamName = state.selectedExamFilter,
            defaultSubject = state.examSchedules.firstOrNull()?.subject?.takeIf { it.isNotBlank() }
                ?: AcademicConstants.subjects.first(),
            defaultFullMarks = state.examSchedules.firstOrNull()?.fullMarks?.takeIf { it > 0.0 } ?: 100.0,
            onDismiss = { showPdfImportSheet = false },
            onSaveResultsWithNewStudents = { matchedEntries, newDrafts, savedExam, openSmsAfter ->
                viewModel.saveResultsWithAutoStudents(matchedEntries, newDrafts, savedExam) {
                    showPdfImportSheet = false
                    activeTab = 0
                    if (openSmsAfter) {
                        showDailyResultSms = true
                    }
                }
            }
        )
    }

    if (showGoogleSheetImport) {
        GoogleSheetImportSheet(
            students = state.students,
            existingResults = state.results,
            defaultExamName = state.selectedExamFilter,
            defaultSubject = state.examSchedules.firstOrNull()?.subject?.takeIf { it.isNotBlank() }
                ?: AcademicConstants.subjects.first(),
            defaultFullMarks = state.examSchedules.firstOrNull()?.fullMarks?.takeIf { it > 0.0 } ?: 100.0,
            onDismiss = { showGoogleSheetImport = false },
            onSaveResultsWithNewStudents = { matchedEntries, newDrafts, savedExam, openSmsAfter ->
                viewModel.saveResultsWithAutoStudents(matchedEntries, newDrafts, savedExam) {
                    showGoogleSheetImport = false
                    activeTab = 0
                    if (openSmsAfter) {
                        showDailyResultSms = true
                    }
                }
            }
        )
    }

    val tappedStudentId = singleEntryStudentId
    if (tappedStudentId != null && state.students.isNotEmpty()) {
        val availableSubjects = remember(state.examSchedules, state.results) {
            (AcademicConstants.subjects +
                state.examSchedules.map { it.subject } +
                state.results.map { it.subject })
                .filter { it.isNotBlank() }
                .distinct()
        }
        AddResultSheet(
            students = state.students,
            preselectedStudentId = tappedStudentId,
            defaultExamName = state.selectedExamFilter,
            defaultSubject = state.examSchedules.firstOrNull()?.subject?.takeIf { it.isNotBlank() }
                ?: AcademicConstants.subjects.first(),
            defaultFullMarks = state.examSchedules.firstOrNull()?.fullMarks?.takeIf { it > 0.0 } ?: 100.0,
            availableExams = state.availableExams,
            availableSubjects = availableSubjects,
            examSchedules = state.examSchedules,
            onDismiss = { singleEntryStudentId = null },
            onSave = { result ->
                viewModel.saveResult(result) {
                    singleEntryStudentId = null
                }
            }
        )
    }

    if (showExportPrintSheet && state.results.isNotEmpty()) {
        ResultSheetExportSheet(
            students = state.students,
            allResults = state.results,
            filteredResults = scopedResults,
            examLabel = if (showCombinedAllExams) "সকল পরীক্ষা" else state.selectedExamFilter,
            classLabel = selectedClass,
            subjectFilter = effectiveSubjectFilter,
            isCombinedCurrently = showCombinedAllExams,
            onDismiss = { showExportPrintSheet = false }
        )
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
        val freshRow = marksheets.firstOrNull { it.student.id == sheetRow.student.id }
        if (freshRow == null || freshRow.results.isEmpty()) {
            activeMarksheet = null
        } else {
            val sheetExamTitle = if (showCombinedAllExams) {
                stringResource(R.string.all_exams_combined_chip)
            } else {
                state.selectedExamFilter
            }
            val combinedShareBody = if (showCombinedAllExams) {
                com.example.util.shareCombinedMarksheetText(freshRow.student, freshRow.results, freshRow.positionInfo)
            } else {
                shareMarksheetText(freshRow.student, state.selectedExamFilter, freshRow.results, freshRow.positionInfo)
            }
            MarksheetDetailSheet(
                student = freshRow.student,
                examName = sheetExamTitle,
                results = freshRow.results,
                positionInfo = freshRow.positionInfo,
                isCombinedAllExams = showCombinedAllExams,
                onDismiss = { activeMarksheet = null },
                onDeleteSubject = { res -> pendingDeleteSubjectResult = freshRow.student to res },
                onCancelMarksheet = { pendingDeleteStudentRow = freshRow },
                onShare = {
                    ShareHelper.shareText(
                        context,
                        "${freshRow.student.fullName} — নম্বরপত্র",
                        combinedShareBody
                    )
                },
                onSms = {
                    ShareHelper.sendSms(
                        context,
                        listOf(freshRow.student.guardianPhone),
                        if (showCombinedAllExams) {
                            combinedShareBody
                        } else {
                            buildResultSmsText(freshRow.student, state.selectedExamFilter, freshRow.results)
                        }
                    )
                },
                onPrintMarksheet = {
                    val config = StudentDocumentConfigStore.getConfig(context)
                    val serial = StudentDocumentConfigStore.formatSerialNumber(
                        StudentDocumentConfigStore.consumeNextSerial(context),
                        StudentDocumentType.MARKSHEET.serialPrefix
                    )
                    val html = StudentDocumentPdfHelper.buildIndividualMarksheetHtml(
                        student = freshRow.student,
                        examTitle = sheetExamTitle,
                        results = freshRow.results,
                        positionInfo = freshRow.positionInfo,
                        config = config,
                        serialNo = serial,
                        isCombinedAllExams = showCombinedAllExams
                    )
                    StudentDocumentPdfHelper.printStudentDocument(
                        context = context,
                        html = html,
                        jobTitle = "${freshRow.student.fullName}_${sheetExamTitle}_মার্কশিট",
                        isLandscape = false
                    )
                },
                onOpenCertificates = {
                    activeMarksheet = null
                    activeStudentDocRequest = Triple(
                        freshRow.student,
                        StudentDocumentType.CHARACTER_CERTIFICATE,
                        if (showCombinedAllExams) null else state.selectedExamFilter
                    )
                }
            )
        }
    }

    val docReq = activeStudentDocRequest
    if (docReq != null) {
        StudentDocumentsSheet(
            students = state.students,
            attendance = state.attendance,
            results = state.results,
            initialStudent = docReq.first,
            initialDocType = docReq.second,
            initialExamName = docReq.third,
            onDismiss = { activeStudentDocRequest = null }
        )
    }

    if (confirmDeleteExam && marksheets.isNotEmpty()) {
        val scopedIds = marksheets.flatMap { row -> row.results.map { it.id } }
        val scopeLabel = if (selectedClass != null) {
            "\"${state.selectedExamFilter}\" পরীক্ষার \"$selectedClass\" শ্রেণির"
        } else {
            "\"${state.selectedExamFilter}\" পরীক্ষার"
        }
        AlertDialog(
            onDismissRequest = { confirmDeleteExam = false },
            title = { Text("পরীক্ষার ফলাফল বাতিল করবেন?") },
            text = {
                Text(
                    "$scopeLabel মোট ${marksheets.size.toBengaliDigits()} জন শিক্ষার্থীর ${scopedIds.size.toBengaliDigits()}টি বিষয়ের নম্বর স্থায়ীভাবে মুছে যাবে।"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteExam = false
                        activeMarksheet = null
                        if (selectedClass != null) {
                            viewModel.deleteResultsByIds(
                                scopedIds,
                                "${state.selectedExamFilter} ($selectedClass) এর ফলাফল বাতিল করা হয়েছে"
                            )
                        } else {
                            viewModel.deleteResultsForExam(state.selectedExamFilter)
                        }
                    }
                ) {
                    Text(
                        "সব বাতিল করুন",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteExam = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val deleteRow = pendingDeleteStudentRow
    if (deleteRow != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteStudentRow = null },
            title = { Text("শিক্ষার্থীর নম্বরপত্র বাতিল?") },
            text = {
                Text(
                    if (showCombinedAllExams) {
                        "${deleteRow.student.fullName}-এর সকল পরীক্ষার মোট ${deleteRow.results.size.toBengaliDigits()}টি বিষয়ের নম্বর মুছে ফেলা হবে।"
                    } else {
                        "${deleteRow.student.fullName}-এর \"${state.selectedExamFilter}\" পরীক্ষার ${deleteRow.results.size.toBengaliDigits()}টি বিষয়ের সব নম্বর মুছে ফেলা হবে।"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteStudentRow = null
                        if (activeMarksheet?.student?.id == deleteRow.student.id) {
                            activeMarksheet = null
                        }
                        if (showCombinedAllExams) {
                            viewModel.deleteResultsByIds(
                                deleteRow.results.map { it.id },
                                "${deleteRow.student.fullName}-এর সকল পরীক্ষার ফলাফল বাতিল করা হয়েছে"
                            )
                        } else {
                            viewModel.deleteResultsForStudentExam(deleteRow.student.id, state.selectedExamFilter)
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
                TextButton(onClick = { pendingDeleteStudentRow = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val deleteSubjectPair = pendingDeleteSubjectResult
    if (deleteSubjectPair != null) {
        val (st, res) = deleteSubjectPair
        AlertDialog(
            onDismissRequest = { pendingDeleteSubjectResult = null },
            title = { Text(stringResource(R.string.delete_subject_mark_title)) },
            text = {
                Text(
                    "${st.fullName}-এর \"${res.subject}\" বিষয়ের মার্ক (${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()}) মুছে ফেলা হবে।"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSubjectResult = null
                        viewModel.deleteResult(res.id)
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
                TextButton(onClick = { pendingDeleteSubjectResult = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (confirmDeleteSubjectAll && effectiveSubjectFilter != null && scopedResults.isNotEmpty()) {
        val idsToDelete = scopedResults.map { it.id }
        val scopePrefix = buildString {
            if (showCombinedAllExams) {
                append("সকল পরীক্ষার")
            } else {
                append("\"${state.selectedExamFilter}\" পরীক্ষার")
            }
            if (selectedClass != null) {
                append(" \"$selectedClass\" শ্রেণির")
            }
        }
        AlertDialog(
            onDismissRequest = { confirmDeleteSubjectAll = false },
            title = { Text(stringResource(R.string.cancel_selected_subject_confirm_title)) },
            text = {
                Text(
                    "$scopePrefix \"$effectiveSubjectFilter\" বিষয়ের মোট ${marksheets.size.toBengaliDigits()} জন শিক্ষার্থীর ${idsToDelete.size.toBengaliDigits()}টি মার্ক স্থায়ীভাবে বাতিল করা হবে।"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteSubjectAll = false
                        activeMarksheet = null
                        selectedSubjectFilter = null
                        isMultiSelectMode = false
                        selectedResultIds = emptySet()
                        viewModel.deleteResultsByIds(
                            idsToDelete,
                            "\"$effectiveSubjectFilter\" বিষয়ের ${idsToDelete.size.toBengaliDigits()}টি ফলাফল বাতিল করা হয়েছে"
                        )
                    }
                ) {
                    Text(
                        "সব বাতিল করুন",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSubjectAll = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (confirmDeleteSelected && activeSelectedIds.isNotEmpty()) {
        val idsToDelete = activeSelectedIds.toList()
        val chosenRows = scopedResults.filter { it.id in activeSelectedIds }
        val chosenSubjects = chosenRows.map { it.subject }.distinct()
        val subjectSummary = if (chosenSubjects.size == 1) {
            "\"${chosenSubjects.first()}\" বিষয়ের"
        } else {
            "${chosenSubjects.size.toBengaliDigits()}টি বিষয়ের"
        }
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text(stringResource(R.string.multi_select_delete_confirm_title)) },
            text = {
                Text(
                    "আপনার মার্ক করা $subjectSummary মোট ${idsToDelete.size.toBengaliDigits()}টি ফলাফল স্থায়ীভাবে বাতিল করা হবে।"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteSelected = false
                        activeMarksheet = null
                        isMultiSelectMode = false
                        selectedResultIds = emptySet()
                        viewModel.deleteResultsByIds(
                            idsToDelete,
                            "নির্বাচিত ${idsToDelete.size.toBengaliDigits()}টি ফলাফল বাতিল করা হয়েছে"
                        )
                    }
                ) {
                    Text(
                        "বাতিল করুন (${idsToDelete.size.toBengaliDigits()})",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelected = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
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
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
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
    positionInfo: ExamPositionInfo,
    isCombinedAllExams: Boolean = false,
    onDismiss: () -> Unit,
    onDeleteSubject: (ExamResultEntity) -> Unit,
    onCancelMarksheet: () -> Unit,
    onShare: () -> Unit,
    onSms: () -> Unit,
    onPrintMarksheet: () -> Unit,
    onOpenCertificates: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val totalObtained = results.sumOf { it.obtainedMarks }
    val totalFull = results.sumOf { it.fullMarks }
    val grade = GradeCalculator.averageGpa(results)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PositionBadgePill(
                    position = positionInfo.position,
                    isPass = positionInfo.isPass,
                    showOrdinalSuffix = true
                )
                Text(
                    text = "মোট ${positionInfo.totalStudents.toBengaliDigits()} জনের মধ্যে (${positionInfo.percentage.roundToInt().toBengaliDigits()}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (isCombinedAllExams) "${res.subject} (${res.examName})" else res.subject,
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (res.remarks.isNotBlank()) {
                                Text(res.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (res.examDate.isNotBlank()) {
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
                        IconButton(onClick = { onDeleteSubject(res) }) {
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("মোট নম্বর ও অবস্থান", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${totalObtained.formatMarks()} / ${totalFull.formatMarks()} • ${formatPositionBn(positionInfo.position)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPrintMarksheet,
                    colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("marksheet_print_pdf_button")
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("প্রিন্ট / PDF", maxLines = 1, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenCertificates,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("marksheet_open_certificates_button")
                ) {
                    Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("সনদপত্র দিন", maxLines = 1)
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
                            .height(48.dp)
                            .testTag("marksheet_sms_button")
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sms_to_guardian), maxLines = 1)
                    }
                }
                Button(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share_marksheet), maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onCancelMarksheet,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("marksheet_cancel_all_button")
            ) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.cancel_student_marksheet_button), maxLines = 1)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AttendanceStatus
import com.example.data.local.StudentEntity
import com.example.ui.PathshalaUiState
import com.example.ui.PathshalaViewModel
import com.example.ui.components.ClassFilterRow
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusExcusedBgLight
import com.example.ui.theme.StatusExcusedColor
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPartialBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.DateHelper
import com.example.util.toBengaliDigits
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    state: PathshalaUiState,
    viewModel: PathshalaViewModel,
    onAddStudentClick: () -> Unit,
    onStudentClick: (Long) -> Unit,
    onSmsAbsentStudents: (List<StudentEntity>, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedClass by viewModel.selectedAttendanceClass.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }

    val filteredStudents = remember(state.students, selectedClass) {
        if (selectedClass == null) state.students
        else state.students.filter { it.className == selectedClass }
    }

    val dayStatusMap = remember(state.attendance, state.selectedAttendanceDate) {
        state.attendance
            .filter { it.date == state.selectedAttendanceDate }
            .associate { it.studentId to (AttendanceStatus.fromKey(it.status) ?: AttendanceStatus.PRESENT) }
    }

    val presentCount = filteredStudents.count { dayStatusMap[it.id] == AttendanceStatus.PRESENT }
    val absentCount = filteredStudents.count { dayStatusMap[it.id] == AttendanceStatus.ABSENT }
    val lateCount = filteredStudents.count { dayStatusMap[it.id] == AttendanceStatus.LATE }
    val excusedCount = filteredStudents.count { dayStatusMap[it.id] == AttendanceStatus.EXCUSED }
    val isToday = state.selectedAttendanceDate == DateHelper.todayIso()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        // Date Picker Strip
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { viewModel.shiftAttendanceDate(-1) },
                    modifier = Modifier.testTag("attendance_prev_day")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "আগের দিন")
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = DateHelper.formatDisplayBn(state.selectedAttendanceDate),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isToday) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.today_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { viewModel.shiftAttendanceDate(1) },
                    modifier = Modifier.testTag("attendance_next_day")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "পরের দিন")
                }
            }
        }

        if (state.availableClasses.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ClassFilterRow(
                classes = state.availableClasses,
                selectedClass = selectedClass,
                onSelectClass = { viewModel.selectedAttendanceClass.value = it }
            )
        }

        Spacer(Modifier.height(10.dp))

        // Summary Ribbon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AttendanceCountChip("উপস্থিত", presentCount, StatusPaidBgLight, StatusPresentColor, Modifier.weight(1f))
            AttendanceCountChip("অনুপস্থিত", absentCount, StatusDueBgLight, StatusAbsentColor, Modifier.weight(1f))
            AttendanceCountChip("বিলম্ব", lateCount, StatusPartialBgLight, StatusLateColor, Modifier.weight(1f))
            AttendanceCountChip("ছুটি", excusedCount, StatusExcusedBgLight, StatusExcusedColor, Modifier.weight(1f))
        }

        if (filteredStudents.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        viewModel.markAllAttendance(
                            filteredStudents,
                            state.selectedAttendanceDate,
                            AttendanceStatus.PRESENT
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mark_all_present_button")
                ) {
                    Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.mark_all_present), maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { showReportSheet = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("attendance_report_button")
                ) {
                    Icon(Icons.Outlined.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("রিপোর্ট", maxLines = 1)
                }
            }
            val absentStudents = filteredStudents.filter { dayStatusMap[it.id] == AttendanceStatus.ABSENT }
            if (absentStudents.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onSmsAbsentStudents(absentStudents, state.selectedAttendanceDate) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_absent_students_button")
                ) {
                    Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${stringResource(R.string.sms_absent_bulk)} (${absentStudents.size.toBengaliDigits()} জন)",
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filteredStudents.isEmpty()) {
            EmptyStatePanel(
                title = stringResource(R.string.empty_students_title),
                body = stringResource(R.string.empty_attendance_body),
                actionLabel = if (state.students.isEmpty()) stringResource(R.string.add_first_student) else null,
                onAction = if (state.students.isEmpty()) onAddStudentClick else null,
                showIllustration = state.students.isEmpty()
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(filteredStudents, key = { it.id }) { student ->
                    val currentStatus = dayStatusMap[student.id]
                    AttendanceRowCard(
                        student = student,
                        selectedStatus = currentStatus,
                        onSelectStatus = { status ->
                            if (currentStatus == status) {
                                viewModel.clearAttendance(student.id, state.selectedAttendanceDate)
                            } else {
                                viewModel.setAttendance(student.id, state.selectedAttendanceDate, status)
                            }
                        },
                        onStudentClick = { onStudentClick(student.id) }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(state.selectedAttendanceDate) {
            DateHelper.isoToMillis(state.selectedAttendanceDate)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = datePickerState.selectedDateMillis
                        if (ms != null) viewModel.setAttendanceDate(DateHelper.millisToIso(ms))
                        showDatePicker = false
                    }
                ) {
                    Text("নির্বাচন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showReportSheet) {
        val yearMonthPrefix = remember(state.selectedAttendanceDate) {
            state.selectedAttendanceDate.take(7) // yyyy-MM
        }
        val yearMonth = remember(yearMonthPrefix) {
            val parts = yearMonthPrefix.split("-")
            val y = parts.getOrNull(0)?.toIntOrNull() ?: DateHelper.currentYearMonth().first
            val m = parts.getOrNull(1)?.toIntOrNull() ?: DateHelper.currentYearMonth().second
            y to m
        }
        AttendanceMonthlyReportSheet(
            students = filteredStudents,
            allAttendance = state.attendance.filter { it.date.startsWith(yearMonthPrefix) },
            monthLabel = DateHelper.formatMonthYearBn(yearMonth.first, yearMonth.second),
            onDismiss = { showReportSheet = false }
        )
    }
}

@Composable
private fun AttendanceCountChip(
    label: String,
    count: Int,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toBengaliDigits(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = fgColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AttendanceRowCard(
    student: StudentEntity,
    selectedStatus: AttendanceStatus?,
    onSelectStatus: (AttendanceStatus) -> Unit,
    onStudentClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onStudentClick)
            ) {
                StudentAvatar(name = student.fullName, photoUri = student.photoUri, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${student.className} • রোল ${student.rollNumber.toBengaliDigits()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttendanceStatus.entries.forEach { st ->
                    val isSelected = selectedStatus == st
                    val (activeBg, activeFg) = when (st) {
                        AttendanceStatus.PRESENT -> StatusPresentColor to Color.White
                        AttendanceStatus.ABSENT -> StatusAbsentColor to Color.White
                        AttendanceStatus.LATE -> StatusLateColor to Color.White
                        AttendanceStatus.EXCUSED -> StatusExcusedColor to Color.White
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) activeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectStatus(st) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = st.labelBn,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttendanceMonthlyReportSheet(
    students: List<StudentEntity>,
    allAttendance: List<com.example.data.local.AttendanceEntity>,
    monthLabel: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${stringResource(R.string.attendance_report_title)} — $monthLabel",
                style = MaterialTheme.typography.titleLarge
            )
            if (allAttendance.isEmpty()) {
                Text(
                    text = "এই মাসে এখনও কোনো উপস্থিতির তথ্য সংরক্ষিত হয়নি।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(students, key = { it.id }) { student ->
                        val recs = allAttendance.filter { it.studentId == student.id }
                        val present = recs.count { it.status == AttendanceStatus.PRESENT.key }
                        val late = recs.count { it.status == AttendanceStatus.LATE.key }
                        val absent = recs.count { it.status == AttendanceStatus.ABSENT.key }
                        val pct = if (recs.isNotEmpty()) (present + late).toFloat() / recs.size.toFloat() else 0f
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${student.fullName} (রোল ${student.rollNumber.toBengaliDigits()})",
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${(pct * 100).roundToInt().toBengaliDigits()}%",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (pct >= 0.75f) StatusPresentColor else StatusAbsentColor
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { pct },
                                    color = if (pct >= 0.75f) StatusPresentColor else StatusAbsentColor,
                                    trackColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                                Text(
                                    "উপস্থিত: ${present.toBengaliDigits()} • বিলম্ব: ${late.toBengaliDigits()} • অনুপস্থিত: ${absent.toBengaliDigits()} (মোট ${recs.size.toBengaliDigits()} দিন)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

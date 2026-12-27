package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.ExamScheduleEntity
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.formatMarks
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private val examTypeSuggestions = listOf(
    "সাপ্তাহিক টেস্ট",
    "অধ্যায়ভিত্তিক",
    "মাসিক টেস্ট",
    "১ম সাময়িক",
    "২য় সাময়িক",
    "মডেল টেস্ট",
    "বার্ষিক পরীক্ষা"
)

private val quickMarkSuggestions = listOf(20, 25, 30, 50, 100)

private fun utcIsoToMillis(isoDate: String): Long? {
    return runCatching {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        fmt.parse(isoDate)?.time
    }.getOrNull()
}

private fun utcMillisToIso(millis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = millis
    }.time)
}

private fun formatBengaliTime(hourOfDay: Int, minute: Int): String {
    val period = when {
        hourOfDay < 5 -> "রাত"
        hourOfDay < 12 -> "সকাল"
        hourOfDay < 15 -> "দুপুর"
        hourOfDay < 18 -> "বিকাল"
        hourOfDay < 20 -> "সন্ধ্যা"
        else -> "রাত"
    }
    val hour12 = when {
        hourOfDay == 0 -> 12
        hourOfDay > 12 -> hourOfDay - 12
        else -> hourOfDay
    }
    val minStr = minute.toString().padStart(2, '0')
    return "$period ${hour12.toBengaliDigits()}:${minStr.toBengaliDigits()} টা"
}

@Composable
fun ExamScheduleCard(
    schedule: ExamScheduleEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddResult: () -> Unit,
    onSendSmsNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val todayIso = remember { DateHelper.todayIso() }
    val isToday = schedule.examDate == todayIso
    val isUpcoming = schedule.examDate > todayIso

    val statusText = when {
        isToday -> "আজকের পরীক্ষা"
        isUpcoming -> "আসন্ন"
        else -> "সম্পন্ন"
    }
    val statusBg = when {
        isToday -> MaterialTheme.colorScheme.errorContainer
        isUpcoming -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusFg = when {
        isToday -> MaterialTheme.colorScheme.onErrorContainer
        isUpcoming -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = if (isToday) 1.5.dp else 1.dp,
            color = if (isToday) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("exam_schedule_card_${schedule.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = statusText,
                            containerColor = statusBg,
                            contentColor = statusFg
                        )
                        StatusPill(
                            text = "পূর্ণমান: ${schedule.fullMarks.formatMarks()}",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = schedule.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "বিষয়: ${schedule.subject} • ${schedule.className.ifBlank { stringResource(R.string.all_classes) }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("exam_schedule_edit_${schedule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.testTag("exam_schedule_delete_${schedule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = DateHelper.formatShortWithWeekdayBn(schedule.examDate),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (schedule.examTime.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = schedule.examTime,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (schedule.syllabus.isNotBlank()) {
                Text(
                    text = "সিলেবাস: ${schedule.syllabus}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSendSmsNotice,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exam_schedule_sms_${schedule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.exam_schedule_action_sms),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onAddResult,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exam_schedule_add_result_${schedule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Grade,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.exam_schedule_action_add_result),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.confirm_delete_title)) },
            text = { Text(stringResource(R.string.exam_schedule_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScheduleFormSheet(
    existingSchedule: ExamScheduleEntity?,
    allClasses: List<String>,
    onDismiss: () -> Unit,
    onSave: (ExamScheduleEntity) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allClassOption = stringResource(R.string.all_classes)
    val classOptions = remember(allClasses, allClassOption) {
        listOf(allClassOption) + allClasses
    }

    var title by remember(existingSchedule) { mutableStateOf(existingSchedule?.title.orEmpty()) }
    var subject by remember(existingSchedule) { mutableStateOf(existingSchedule?.subject.orEmpty()) }
    var selectedClass by remember(existingSchedule) {
        mutableStateOf(existingSchedule?.className?.takeIf { it.isNotBlank() } ?: allClassOption)
    }
    var fullMarksText by remember(existingSchedule) {
        val raw = existingSchedule?.fullMarks ?: 100.0
        mutableStateOf(if (raw % 1.0 == 0.0) raw.toInt().toString() else raw.toString())
    }
    var examDate by remember(existingSchedule) {
        mutableStateOf(existingSchedule?.examDate?.takeIf { it.isNotBlank() } ?: DateHelper.todayIso())
    }
    var examTime by remember(existingSchedule) { mutableStateOf(existingSchedule?.examTime.orEmpty()) }
    var syllabus by remember(existingSchedule) { mutableStateOf(existingSchedule?.syllabus.orEmpty()) }
    var showError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedMarks = normalizeBengaliDigitsToAscii(fullMarksText.trim()).toDoubleOrNull()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingSchedule == null) {
                    stringResource(R.string.exam_schedule_add_title)
                } else {
                    stringResource(R.string.exam_schedule_edit_title)
                },
                style = MaterialTheme.typography.headlineMedium
            )

            // Exam title (fully custom editable + suggestions)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.exam_schedule_title_label)) },
                placeholder = { Text(stringResource(R.string.exam_schedule_title_hint)) },
                singleLine = true,
                isError = showError && title.trim().isEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_schedule_title_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                examTypeSuggestions.forEach { suggestion ->
                    FilterChip(
                        selected = title.trim() == suggestion,
                        onClick = { title = suggestion },
                        label = { Text(suggestion, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            // Subject (fully custom editable + suggestions)
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text(stringResource(R.string.exam_schedule_subject_label)) },
                placeholder = { Text(stringResource(R.string.exam_schedule_subject_hint)) },
                singleLine = true,
                isError = showError && subject.trim().isEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_schedule_subject_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AcademicConstants.subjects.forEach { sub ->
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

            // Target class
            DropdownSelectorField(
                label = stringResource(R.string.exam_schedule_class_label),
                value = selectedClass,
                options = classOptions,
                onOptionSelected = { selectedClass = it }
            )

            // Full marks (fully custom editable + quick chips)
            OutlinedTextField(
                value = fullMarksText,
                onValueChange = { fullMarksText = it },
                label = { Text(stringResource(R.string.exam_schedule_full_marks_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = showError && (parsedMarks == null || !parsedMarks.isFinite() || parsedMarks <= 0.0),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_schedule_marks_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickMarkSuggestions.forEach { marks ->
                    FilterChip(
                        selected = parsedMarks == marks.toDouble(),
                        onClick = { fullMarksText = marks.toString() },
                        label = { Text("${marks.toBengaliDigits()} মার্ক") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }

            // Exam date picker button
            OutlinedTextField(
                value = DateHelper.formatShortWithWeekdayBn(examDate),
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.exam_schedule_date_label)) },
                trailingIcon = {
                    IconButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.testTag("exam_schedule_date_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = stringResource(R.string.exam_schedule_date_label),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ক্যালেন্ডার থেকে তারিখ বদলান")
            }

            // Exam time (free text + Android TimePickerDialog)
            OutlinedTextField(
                value = examTime,
                onValueChange = { examTime = it },
                label = { Text(stringResource(R.string.exam_schedule_time_label)) },
                placeholder = { Text(stringResource(R.string.exam_schedule_time_hint)) },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val cal = Calendar.getInstance()
                            TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    examTime = formatBengaliTime(hourOfDay, minute)
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                false
                            ).show()
                        },
                        modifier = Modifier.testTag("exam_schedule_time_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccessTime,
                            contentDescription = stringResource(R.string.exam_schedule_time_label),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_schedule_time_input")
            )

            // Syllabus / notes
            OutlinedTextField(
                value = syllabus,
                onValueChange = { syllabus = it },
                label = { Text(stringResource(R.string.exam_schedule_syllabus_label)) },
                placeholder = { Text(stringResource(R.string.exam_schedule_syllabus_hint)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_schedule_syllabus_input")
            )

            if (showError) {
                Text(
                    text = stringResource(R.string.exam_schedule_validation_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        val cleanSubject = subject.trim()
                        if (cleanTitle.isEmpty() || cleanSubject.isEmpty() || examDate.isBlank() ||
                            parsedMarks == null || !parsedMarks.isFinite() || parsedMarks <= 0.0
                        ) {
                            showError = true
                            return@Button
                        }
                        val classValue = if (selectedClass == allClassOption) "" else selectedClass.trim()
                        onSave(
                            ExamScheduleEntity(
                                id = existingSchedule?.id ?: 0L,
                                title = cleanTitle,
                                subject = cleanSubject,
                                className = classValue,
                                fullMarks = parsedMarks,
                                examDate = examDate,
                                examTime = examTime.trim(),
                                syllabus = syllabus.trim(),
                                createdAt = existingSchedule?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exam_schedule_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(examDate) { utcIsoToMillis(examDate) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            examDate = utcMillisToIso(picked)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("নির্বাচন করুন")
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
}

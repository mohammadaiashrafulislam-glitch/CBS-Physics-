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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExamScheduleEntity
import com.example.ui.PathshalaUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconRose
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.DateHelper
import com.example.util.formatMarks
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits

@Composable
fun AddMarksTabContent(
    state: PathshalaUiState,
    onOpenBulkEntry: () -> Unit,
    onOpenScanPhoto: () -> Unit,
    onOpenPdfImport: () -> Unit = {},
    onOpenGoogleSheetImport: () -> Unit,
    onOpenSingleEntry: () -> Unit,
    onOpenSingleEntryForStudent: (Long) -> Unit = { onOpenSingleEntry() },
    onAddResultForSchedule: (ExamScheduleEntity) -> Unit,
    onAddStudentClick: () -> Unit,
    onViewResultsTab: () -> Unit,
    onViewScheduleTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedStudents = remember(state.students) {
        state.students.sortedWith(
            compareBy({ it.className }, {
                normalizeBengaliDigitsToAscii(it.rollNumber).filter { c -> c.isDigit() }.toLongOrNull() ?: Long.MAX_VALUE
            }, { it.fullName })
        )
    }
    val resultsByStudentForExam = remember(state.results, state.selectedExamFilter) {
        val cleanExam = state.selectedExamFilter.trim()
        state.results
            .filter { cleanExam.isEmpty() || it.examName.trim().equals(cleanExam, ignoreCase = true) }
            .groupBy { it.studentId }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item(key = "add_marks_header") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.add_marks_section_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(R.string.add_marks_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "মোট শিক্ষার্থী: ${state.students.size.toBengaliDigits()} জন • এন্ট্রি: ${state.results.size.toBengaliDigits()}টি",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (state.results.isNotEmpty()) {
                            TextButton(
                                onClick = onViewResultsTab,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("jump_to_results_tab_button")
                            ) {
                                Text(
                                    text = "ফলাফল দেখুন",
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.students.isNotEmpty()) {
            item(key = "method_bulk") {
                AddMarksMethodCard(
                    title = stringResource(R.string.bulk_marks_button),
                    subtitle = "একটি শ্রেণির সব শিক্ষার্থীর নাম ও রোল দেখে একসাথে নম্বর বসিয়ে সেভ করুন।",
                    icon = Icons.Outlined.Grading,
                    accentColor = IconEmerald,
                    badgeText = "সবচেয়ে দ্রুত",
                    testTag = "open_bulk_marks_button",
                    onClick = onOpenBulkEntry
                )
            }

            item(key = "method_scan") {
                AddMarksMethodCard(
                    title = stringResource(R.string.scan_result_button),
                    subtitle = "খাতা বা রেজাল্ট শিটের ছবি তুলুন বা গ্যালারি থেকে আপলোড করুন — AI নম্বর আপডেট করবে।",
                    icon = Icons.Outlined.DocumentScanner,
                    accentColor = IconViolet,
                    badgeText = "AI স্ক্যান",
                    testTag = "open_scan_result_photo_button",
                    onClick = onOpenScanPhoto
                )
            }
        }

        item(key = "method_pdf") {
            AddMarksMethodCard(
                title = stringResource(R.string.pdf_import_button),
                subtitle = "PDF রেজাল্ট শিট আপলোড করুন — সকল শিক্ষার্থীর একাধিক বিষয়ের মার্ক একসাথে পড়া ও সেভ হবে।",
                icon = Icons.Outlined.PictureAsPdf,
                accentColor = IconRose,
                badgeText = "PDF",
                testTag = "open_pdf_result_import_button",
                onClick = onOpenPdfImport
            )
        }

        item(key = "method_gsheet") {
            AddMarksMethodCard(
                title = stringResource(R.string.gsheet_import_button),
                subtitle = "CSV ফাইল বা Google Sheet লিংক দিন — একাধিক কলামের মার্ক সবার জন্য একসাথে এড হবে।",
                icon = Icons.Outlined.TableChart,
                accentColor = IconGreen,
                badgeText = "Sheet",
                testTag = "open_gsheet_import_button",
                onClick = onOpenGoogleSheetImport
            )
        }

        if (state.students.isNotEmpty()) {
            item(key = "method_single") {
                AddMarksMethodCard(
                    title = stringResource(R.string.add_result_title),
                    subtitle = "একজন শিক্ষার্থীর একটি নির্দিষ্ট বিষয়ের নম্বর আলাদাভাবে যোগ বা আপডেট করুন।",
                    icon = Icons.Outlined.AddCircleOutline,
                    accentColor = IconRoyalBlue,
                    badgeText = null,
                    testTag = "open_single_mark_entry_button",
                    onClick = onOpenSingleEntry
                )
            }
        }

        if (state.students.isEmpty()) {
            item(key = "empty_students_panel") {
                EmptyStatePanel(
                    title = stringResource(R.string.empty_students_title),
                    body = "নতুন শিক্ষার্থী যোগ করুন অথবা সরাসরি Google Sheet / CSV / PDF আপলোড করুন।",
                    actionLabel = stringResource(R.string.add_first_student),
                    onAction = onAddStudentClick
                )
            }
        }

        if (state.examSchedules.isNotEmpty()) {
            item(key = "schedule_quick_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EventNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "পরীক্ষার সূচি থেকে নম্বর বসান",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    TextButton(
                        onClick = onViewScheduleTab,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("সব সূচি")
                    }
                }
            }

            val recentSchedules = state.examSchedules
                .sortedByDescending { it.examDate }
                .take(5)
            items(recentSchedules, key = { "add_sch_${it.id}" }) { schedule ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onAddResultForSchedule(schedule) }
                        .testTag("add_marks_schedule_card_${schedule.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = schedule.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildList {
                                    if (schedule.subject.isNotBlank()) add(schedule.subject)
                                    if (schedule.className.isNotBlank()) add(schedule.className)
                                    if (schedule.fullMarks > 0) add("পূর্ণমান ${schedule.fullMarks.formatMarks()}")
                                    if (schedule.examDate.isNotBlank()) add(DateHelper.formatDisplayBn(schedule.examDate))
                                }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IconEmerald.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "নম্বর বসান",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = IconEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Complete student roster + saved marks summary directly visible on the Mark Add tab
        if (orderedStudents.isNotEmpty()) {
            item(key = "all_students_overview_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = null,
                            tint = IconRoyalBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "সকল শিক্ষার্থীর তথ্য (${orderedStudents.size.toBengaliDigits()} জন)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (state.selectedExamFilter.isNotBlank()) {
                        Text(
                            text = state.selectedExamFilter,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            items(orderedStudents, key = { "add_tab_st_${it.id}" }) { student ->
                val studentMarks = resultsByStudentForExam[student.id].orEmpty()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onOpenSingleEntryForStudent(student.id) }
                        .testTag("add_marks_student_card_${student.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudentAvatar(
                                name = student.fullName,
                                photoUri = student.photoUri,
                                size = 38.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.fullName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildList {
                                        add(student.className)
                                        add("রোল ${student.rollNumber.toBengaliDigits()}")
                                        if (student.guardianPhone.isNotBlank()) add(student.guardianPhone.toBengaliDigits())
                                    }.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                text = if (studentMarks.isNotEmpty()) "${studentMarks.size.toBengaliDigits()} বিষয়" else "নম্বর বাকি",
                                containerColor = if (studentMarks.isNotEmpty()) StatusPaidBgLight else StatusDueBgLight,
                                contentColor = if (studentMarks.isNotEmpty()) StatusPresentColor else IconRose
                            )
                        }
                        if (studentMarks.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                studentMarks.forEach { res ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    ) {
                                        Text(
                                            text = "${res.subject}: ${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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

        if (state.results.isNotEmpty()) {
            item(key = "go_to_results_footer") {
                Button(
                    onClick = onViewResultsTab,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(top = 2.dp)
                        .testTag("view_results_after_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Assessment,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "সব ফলাফল ও মেধাতালিকা দেখুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AddMarksMethodCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    badgeText: String?,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                accentColor.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accentColor.copy(alpha = 0.14f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(12.dp)
                        .size(26.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

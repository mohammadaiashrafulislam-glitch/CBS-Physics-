package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.ClassFilterRow
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconIndigo
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.GradeCalculator
import com.example.util.formatMarks
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkMarksEntrySheet(
    students: List<StudentEntity>,
    existingResults: List<ExamResultEntity>,
    availableClasses: List<String>,
    availableExams: List<String>,
    availableSubjects: List<String>,
    examSchedules: List<ExamScheduleEntity>,
    initialClass: String? = null,
    defaultExamName: String,
    defaultSubject: String = AcademicConstants.subjects.first(),
    defaultFullMarks: Double = 100.0,
    defaultExamDate: String = DateHelper.todayIso(),
    onDismiss: () -> Unit,
    onSaveBulk: (results: List<ExamResultEntity>, examName: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedClass by remember(initialClass) { mutableStateOf(initialClass) }
    var examName by remember(defaultExamName) { mutableStateOf(defaultExamName) }
    var subject by remember(defaultSubject) { mutableStateOf(defaultSubject) }
    var fullMarksText by remember(defaultFullMarks) {
        mutableStateOf(
            if (defaultFullMarks % 1.0 == 0.0) defaultFullMarks.toInt().toString() else defaultFullMarks.toString()
        )
    }
    var examDate by remember(defaultExamDate) { mutableStateOf(defaultExamDate) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val scheduleLabels = remember(examSchedules) {
        examSchedules.map { sch ->
            val cls = sch.className.ifBlank { "সব শ্রেণি" }
            "${sch.title} • ${sch.subject} ($cls, ${sch.fullMarks.formatMarks()} মার্ক)"
        }
    }
    var pickedScheduleLabel by remember { mutableStateOf("") }

    // Natural numeric roll ordering so roll 2 comes before roll 10
    val filteredStudents = remember(students, selectedClass) {
        students
            .filter { selectedClass == null || it.className == selectedClass }
            .sortedWith(
                compareBy<StudentEntity> { it.className }
                    .thenBy {
                        normalizeBengaliDigitsToAscii(it.rollNumber.trim()).toLongOrNull() ?: Long.MAX_VALUE
                    }
                    .thenBy { it.rollNumber }
                    .thenBy { it.fullName }
            )
    }

    // Existing results mapped by studentId for current (examName, subject) so saves update instead of duplicating
    val existingForKey = remember(existingResults, examName, subject) {
        val cleanExam = examName.trim()
        val cleanSub = subject.trim()
        if (cleanExam.isEmpty() || cleanSub.isEmpty()) {
            emptyMap()
        } else {
            existingResults
                .filter {
                    it.examName.trim().equals(cleanExam, ignoreCase = true) &&
                        it.subject.trim().equals(cleanSub, ignoreCase = true)
                }
                .associateBy { it.studentId }
        }
    }

    val marksMap = remember { mutableStateMapOf<Long, String>() }

    // Pre-fill existing marks whenever examName or subject changes
    LaunchedEffect(examName, subject, existingResults) {
        marksMap.clear()
        existingForKey.forEach { (studentId, res) ->
            val value = if (res.obtainedMarks % 1.0 == 0.0) {
                res.obtainedMarks.toInt().toString()
            } else {
                res.obtainedMarks.toString()
            }
            marksMap[studentId] = value
        }
    }

    val parsedFullMarks = normalizeBengaliDigitsToAscii(fullMarksText.trim()).toDoubleOrNull()

    // Count valid entries & invalid entries across visible students
    val entrySummary = filteredStudents.mapNotNull { st ->
        val raw = marksMap[st.id].orEmpty().trim()
        if (raw.isEmpty()) return@mapNotNull null
        val score = normalizeBengaliDigitsToAscii(raw).toDoubleOrNull()
        val isInvalid = score == null || score < 0.0 || (parsedFullMarks != null && parsedFullMarks > 0.0 && score > parsedFullMarks)
        Triple(st, score, isInvalid)
    }
    val validEntries = entrySummary.filter { !it.third && it.second != null }
    val invalidCount = entrySummary.count { it.third }

    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (isKeyboardOpen) 0.96f else 0.92f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(IconAmber.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Grading,
                            contentDescription = null,
                            tint = IconAmber,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.bulk_marks_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.bulk_marks_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Button(
                        onClick = {
                            val cleanExam = examName.trim()
                            val cleanSubject = subject.trim()
                            val full = parsedFullMarks
                            when {
                                cleanExam.isEmpty() -> validationError = "পরীক্ষার নাম লিখুন।"
                                cleanSubject.isEmpty() -> validationError = "বিষয়ের নাম লিখুন।"
                                full == null || full <= 0.0 -> validationError = "সঠিক পূর্ণমান দিন (যেমন: 100)।"
                                invalidCount > 0 -> validationError = "লাল চিহ্নিত ঘরের নম্বর ঠিক করুন (০ থেকে ${full.formatMarks()}-এর মধ্যে)।"
                                validEntries.isEmpty() -> validationError = "সংরক্ষণের আগে কমপক্ষে ১ জন শিক্ষার্থীর নম্বর লিখুন।"
                                else -> {
                                    val now = System.currentTimeMillis()
                                    val entities = validEntries.map { (student, score, _) ->
                                        val prev = existingForKey[student.id]
                                        ExamResultEntity(
                                            id = prev?.id ?: 0L,
                                            studentId = student.id,
                                            examName = cleanExam,
                                            subject = cleanSubject,
                                            obtainedMarks = score!!,
                                            fullMarks = full,
                                            examDate = examDate,
                                            remarks = prev?.remarks.orEmpty(),
                                            createdAt = prev?.createdAt ?: now
                                        )
                                    }
                                    onSaveBulk(entities, cleanExam)
                                }
                            }
                        },
                        enabled = validEntries.isNotEmpty() && invalidCount == 0,
                        colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("bulk_marks_save_top_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (validEntries.isNotEmpty()) {
                                "সংরক্ষণ (${validEntries.size.toBengaliDigits()})"
                            } else {
                                "সংরক্ষণ"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

            // Scrollable list with exam setup header + all student rows
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "setup_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                        if (sch.className.isNotBlank()) selectedClass = sch.className
                                    }
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = examName,
                                onValueChange = {
                                    examName = it
                                    validationError = null
                                },
                                label = { Text(stringResource(R.string.field_exam_name)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .testTag("bulk_marks_exam_input")
                            )
                            OutlinedTextField(
                                value = fullMarksText,
                                onValueChange = {
                                    fullMarksText = it
                                    validationError = null
                                },
                                label = { Text("পূর্ণমান *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.75f)
                                    .testTag("bulk_marks_full_input")
                            )
                        }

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
                                        selectedContainerColor = IconIndigo.copy(alpha = 0.18f),
                                        selectedLabelColor = IconIndigo
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = subject,
                            onValueChange = {
                                subject = it
                                validationError = null
                            },
                            label = { Text(stringResource(R.string.field_subject)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bulk_marks_subject_input")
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
                                        selectedContainerColor = IconEmerald.copy(alpha = 0.18f),
                                        selectedLabelColor = IconEmerald
                                    )
                                )
                            }
                        }

                        if (availableClasses.isNotEmpty()) {
                            ClassFilterRow(
                                classes = availableClasses,
                                selectedClass = selectedClass,
                                onSelectClass = { selectedClass = it }
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IconRoyalBlue.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.bulk_marks_skip_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IconRoyalBlue,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${filteredStudents.size.toBengaliDigits()} জন",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = IconRoyalBlue
                                )
                            }
                        }
                    }
                }

                if (filteredStudents.isEmpty()) {
                    item(key = "empty_students") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp)
                        ) {
                            Text(
                                text = "এই শ্রেণিতে কোনো শিক্ষার্থী পাওয়া যায়নি।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filteredStudents,
                        key = { _, st -> st.id }
                    ) { index, student ->
                        val rawValue = marksMap[student.id].orEmpty()
                        val trimmed = rawValue.trim()
                        val score = if (trimmed.isNotEmpty()) {
                            normalizeBengaliDigitsToAscii(trimmed).toDoubleOrNull()
                        } else null
                        val isError = trimmed.isNotEmpty() && (
                            score == null ||
                                score < 0.0 ||
                                (parsedFullMarks != null && parsedFullMarks > 0.0 && score > parsedFullMarks)
                            )
                        val liveGrade = if (!isError && score != null && parsedFullMarks != null && parsedFullMarks > 0.0) {
                            GradeCalculator.evaluate(score, parsedFullMarks)
                        } else null
                        val isExisting = existingForKey.containsKey(student.id)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        isError -> StatusAbsentColor.copy(alpha = 0.7f)
                                        score != null -> IconGreen.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .testTag("bulk_mark_row_${student.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${student.className} • রোল ${student.rollNumber.toBengaliDigits()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isExisting) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(IconAmber)
                                            )
                                        }
                                    }
                                    if (liveGrade != null) {
                                        Spacer(Modifier.height(3.dp))
                                        StatusPill(
                                            text = "${liveGrade.letter} (${liveGrade.gpa.let { if (it % 1.0 == 0.0) it.toInt().toBengaliDigits() else it.toString().toBengaliDigits() }})",
                                            containerColor = if (liveGrade.isPass) StatusPaidBgLight else StatusDueBgLight,
                                            contentColor = if (liveGrade.isPass) StatusPresentColor else StatusAbsentColor
                                        )
                                    } else if (isError) {
                                        Text(
                                            text = "সঠিক নম্বর দিন",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusAbsentColor
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = rawValue,
                                    onValueChange = { input ->
                                        marksMap[student.id] = input
                                        validationError = null
                                    },
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.bulk_marks_hint),
                                            textAlign = TextAlign.Center,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    },
                                    isError = isError,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = if (index < filteredStudents.lastIndex) {
                                            ImeAction.Next
                                        } else {
                                            ImeAction.Done
                                        }
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .width(96.dp)
                                        .testTag("bulk_mark_input_${student.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Sticky Bottom Save Bar
            HorizontalDivider()
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (isKeyboardOpen) 6.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isKeyboardOpen) 4.dp else 8.dp)
                ) {
                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = StatusAbsentColor
                        )
                    }
                    if (!isKeyboardOpen) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = if (validEntries.isNotEmpty()) IconGreen else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${validEntries.size.toBengaliDigits()} / ${filteredStudents.size.toBengaliDigits()} জনের নম্বর বসানো হয়েছে",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (invalidCount > 0) {
                                Text(
                                    text = "${invalidCount.toBengaliDigits()}টি ভুল",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = StatusAbsentColor
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val cleanExam = examName.trim()
                            val cleanSubject = subject.trim()
                            val full = parsedFullMarks
                            when {
                                cleanExam.isEmpty() -> validationError = "পরীক্ষার নাম লিখুন।"
                                cleanSubject.isEmpty() -> validationError = "বিষয়ের নাম লিখুন।"
                                full == null || full <= 0.0 -> validationError = "সঠিক পূর্ণমান দিন (যেমন: 100)।"
                                invalidCount > 0 -> validationError = "লাল চিহ্নিত ঘরের নম্বর ঠিক করুন (০ থেকে ${full.formatMarks()}-এর মধ্যে)।"
                                validEntries.isEmpty() -> validationError = "সংরক্ষণের আগে কমপক্ষে ১ জন শিক্ষার্থীর নম্বর লিখুন।"
                                else -> {
                                    val now = System.currentTimeMillis()
                                    val entities = validEntries.map { (student, score, _) ->
                                        val prev = existingForKey[student.id]
                                        ExamResultEntity(
                                            id = prev?.id ?: 0L,
                                            studentId = student.id,
                                            examName = cleanExam,
                                            subject = cleanSubject,
                                            obtainedMarks = score!!,
                                            fullMarks = full,
                                            examDate = examDate,
                                            remarks = prev?.remarks.orEmpty(),
                                            createdAt = prev?.createdAt ?: now
                                        )
                                    }
                                    onSaveBulk(entities, cleanExam)
                                }
                            }
                        },
                        enabled = validEntries.isNotEmpty() && invalidCount == 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IconEmerald
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("bulk_marks_save_all_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (validEntries.isNotEmpty()) {
                                "${stringResource(R.string.bulk_marks_save_all)} (${validEntries.size.toBengaliDigits()} জন)"
                            } else {
                                stringResource(R.string.bulk_marks_save_all)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

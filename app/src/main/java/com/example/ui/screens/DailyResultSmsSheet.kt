package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AttendanceEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.ClassFilterRow
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconOrange
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconSky
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.DateHelper
import com.example.util.GradeCalculator
import com.example.util.SmsGatewayManager
import com.example.util.buildDailyResultSmsText
import com.example.util.estimateSmsSegments
import com.example.util.formatDecimalBn
import com.example.util.formatMarks
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch
import java.net.URLEncoder

private object ResultSmsTracker {
    private const val PREFS_NAME = "cbs_physics_daily_result_sms_sent"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSentIds(context: Context, bucketKey: String): Set<Long> {
        val raw = prefs(context).getStringSet(bucketKey, emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun markSent(context: Context, bucketKey: String, studentId: Long) {
        val current = prefs(context).getStringSet(bucketKey, emptySet()).orEmpty().toMutableSet()
        current.add(studentId.toString())
        prefs(context).edit().putStringSet(bucketKey, current).apply()
    }

    fun unmarkSent(context: Context, bucketKey: String, studentId: Long) {
        val current = prefs(context).getStringSet(bucketKey, emptySet()).orEmpty().toMutableSet()
        current.remove(studentId.toString())
        prefs(context).edit().putStringSet(bucketKey, current).apply()
    }

    fun clearBucket(context: Context, bucketKey: String) {
        prefs(context).edit().remove(bucketKey).apply()
    }
}

private data class DailyResultSmsRecipient(
    val student: StudentEntity,
    val results: List<ExamResultEntity>,
    val examLabel: String,
    val message: String,
    val hasValidPhone: Boolean,
    val totalObtained: Double,
    val totalFull: Double
) {
    val gradeInfo get() = GradeCalculator.averageGpa(results)
    val segments get() = estimateSmsSegments(message)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyResultSmsSheet(
    students: List<StudentEntity>,
    allResults: List<ExamResultEntity>,
    attendance: List<AttendanceEntity>,
    selectedExamFilter: String,
    availableClasses: List<String>,
    initialClass: String?,
    onDismiss: () -> Unit,
    onOpenGatewaySettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val todayIso = remember { DateHelper.todayIso() }
    val availableDates = remember(allResults, todayIso) {
        (listOf(todayIso) + allResults.map { it.examDate }.filter { it.isNotBlank() })
            .distinct()
            .sortedDescending()
            .take(7)
    }
    val hasTodayResults = remember(allResults, todayIso) {
        allResults.any { it.examDate == todayIso }
    }

    // 0 = Date-based ("আজকের ফলাফল" / date chips), 1 = Selected exam term
    var scopeMode by remember { mutableIntStateOf(if (hasTodayResults) 0 else 1) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }
    var filterClass by remember { mutableStateOf(initialClass) }
    var includeSubjects by remember { mutableStateOf(true) }
    var includeAttendance by remember { mutableStateOf(false) }
    var teacherNote by remember { mutableStateOf("") }
    var expandedStudentId by remember { mutableStateOf<Long?>(null) }
    var showOptions by remember { mutableStateOf(false) }

    val gatewayConfig = remember(Unit) { SmsGatewayManager.loadConfig(context) }

    val bucketKey = remember(scopeMode, selectedDateIso, selectedExamFilter) {
        if (scopeMode == 0) "date:$selectedDateIso" else "exam:$selectedExamFilter"
    }

    var sentIds by remember(bucketKey) {
        mutableStateOf(ResultSmsTracker.loadSentIds(context, bucketKey))
    }

    val attendanceMap = remember(attendance, selectedDateIso, todayIso, scopeMode) {
        val targetDate = if (scopeMode == 0) selectedDateIso else todayIso
        attendance.filter { it.date == targetDate }.associateBy { it.studentId }
    }

    val studentMap = remember(students) { students.associateBy { it.id } }

    val recipients = remember(
        allResults,
        studentMap,
        scopeMode,
        selectedDateIso,
        selectedExamFilter,
        filterClass,
        includeSubjects,
        includeAttendance,
        teacherNote,
        attendanceMap
    ) {
        val scopedResults = if (scopeMode == 0) {
            allResults.filter { it.examDate == selectedDateIso }
        } else {
            allResults.filter { it.examName == selectedExamFilter }
        }
        scopedResults
            .groupBy { it.studentId }
            .mapNotNull { (studentId, resList) ->
                val student = studentMap[studentId] ?: return@mapNotNull null
                if (filterClass != null && student.className != filterClass) return@mapNotNull null
                val sortedRes = resList.sortedWith(compareBy({ it.examName }, { it.subject }))
                val examLabel = sortedRes.map { it.examName }.distinct().joinToString(", ")
                val dateForMsg = if (scopeMode == 0) {
                    selectedDateIso
                } else {
                    sortedRes.maxOfOrNull { it.examDate }.orEmpty().ifBlank { todayIso }
                }
                val attStatus = if (includeAttendance) attendanceMap[studentId]?.status else null
                val msg = buildDailyResultSmsText(
                    student = student,
                    examLabel = examLabel,
                    results = sortedRes,
                    dateIso = dateForMsg,
                    includeSubjects = includeSubjects,
                    attendanceStatusKey = attStatus,
                    teacherNote = teacherNote
                )
                val normalized = SmsGatewayManager.normalizeBdNumbers(listOf(student.guardianPhone))
                DailyResultSmsRecipient(
                    student = student,
                    results = sortedRes,
                    examLabel = examLabel,
                    message = msg,
                    hasValidPhone = normalized.isNotEmpty(),
                    totalObtained = sortedRes.sumOf { it.obtainedMarks },
                    totalFull = sortedRes.sumOf { it.fullMarks }
                )
            }
            .sortedWith(
                compareBy(
                    { it.student.className },
                    { it.student.rollNumber.toIntOrNull() ?: Int.MAX_VALUE },
                    { it.student.fullName }
                )
            )
    }

    var selectedIds by remember(bucketKey, filterClass) {
        mutableStateOf(emptySet<Long>())
    }
    LaunchedEffect(recipients, sentIds) {
        // Auto-select unsent recipients with valid phone numbers whenever scope/class changes
        if (selectedIds.isEmpty()) {
            selectedIds = recipients
                .filter { it.hasValidPhone && it.student.id !in sentIds }
                .map { it.student.id }
                .toSet()
        } else {
            val validSet = recipients.map { it.student.id }.toSet()
            selectedIds = selectedIds.intersect(validSet)
        }
    }

    var isSendingBulk by remember { mutableStateOf(false) }
    var sendProgressDone by remember { mutableIntStateOf(0) }
    var sendProgressTotal by remember { mutableIntStateOf(0) }
    var bulkSummaryMessage by remember { mutableStateOf<String?>(null) }

    val selectedRecipients = remember(recipients, selectedIds) {
        recipients.filter { it.student.id in selectedIds && it.hasValidPhone }
    }
    val nextUnsentRecipient = remember(selectedRecipients, sentIds, recipients) {
        selectedRecipients.firstOrNull { it.student.id !in sentIds }
            ?: recipients.firstOrNull { it.hasValidPhone && it.student.id !in sentIds }
    }
    val sentCountInList = recipients.count { it.student.id in sentIds }
    val pendingCountInList = recipients.count { it.hasValidPhone && it.student.id !in sentIds }

    val markAsSent: (Long) -> Unit = { studentId ->
        ResultSmsTracker.markSent(context, bucketKey, studentId)
        sentIds = sentIds + studentId
    }

    val toggleSent: (Long) -> Unit = { studentId ->
        if (studentId in sentIds) {
            ResultSmsTracker.unmarkSent(context, bucketKey, studentId)
            sentIds = sentIds - studentId
        } else {
            markAsSent(studentId)
        }
    }

    val sendWhatsApp: (DailyResultSmsRecipient) -> Unit = { rec ->
        val normalized = SmsGatewayManager.normalizeBdNumbers(listOf(rec.student.guardianPhone)).firstOrNull()
        if (normalized == null) {
            Toast.makeText(context, R.string.sms_no_phone_error, Toast.LENGTH_SHORT).show()
        } else {
            val encoded = URLEncoder.encode(rec.message, "UTF-8")
            ShareHelper.openExternalUrl(context, "https://wa.me/$normalized?text=$encoded")
            markAsSent(rec.student.id)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSendingBulk) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .background(IconRoyalBlue.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = null,
                            tint = IconRoyalBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.daily_result_sms_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = stringResource(R.string.daily_result_sms_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isSendingBulk) onDismiss() },
                    modifier = Modifier.testTag("close_daily_result_sms")
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_close)
                    )
                }
            }

            // Scope Switch Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = scopeMode == 0,
                    onClick = {
                        scopeMode = 0
                        selectedIds = emptySet()
                        bulkSummaryMessage = null
                    },
                    label = { Text(stringResource(R.string.daily_result_sms_scope_today)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IconRoyalBlue,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_sms_scope_today")
                )
                FilterChip(
                    selected = scopeMode == 1,
                    onClick = {
                        scopeMode = 1
                        selectedIds = emptySet()
                        bulkSummaryMessage = null
                    },
                    label = {
                        Text(
                            text = selectedExamFilter,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IconRoyalBlue,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("daily_sms_scope_exam")
                )
            }

            // Date Selector when in Date mode
            if (scopeMode == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableDates.forEach { date ->
                        val label = if (date == todayIso) {
                            "আজ (${DateHelper.formatDisplayBn(date).substringBeforeLast(" ")})"
                        } else {
                            DateHelper.formatDisplayBn(date).substringBeforeLast(" ")
                        }
                        FilterChip(
                            selected = selectedDateIso == date,
                            onClick = {
                                selectedDateIso = date
                                selectedIds = emptySet()
                                bulkSummaryMessage = null
                            },
                            label = { Text(label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IconSky.copy(alpha = 0.2f),
                                selectedLabelColor = IconRoyalBlue
                            )
                        )
                    }
                }
            }

            // Class Filter
            if (availableClasses.isNotEmpty()) {
                ClassFilterRow(
                    classes = availableClasses,
                    selectedClass = filterClass,
                    onSelectClass = {
                        filterClass = it
                        selectedIds = emptySet()
                    }
                )
            }

            // Progress / Summary Strip
            if (recipients.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "মোট ${recipients.size.toBengaliDigits()} জন • পাঠানো ${sentCountInList.toBengaliDigits()} • বাকি ${pendingCountInList.toBengaliDigits()}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "নির্বাচিত: ${selectedRecipients.size.toBengaliDigits()} জন",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (sentCountInList > 0) {
                                TextButton(
                                    onClick = {
                                        ResultSmsTracker.clearBucket(context, bucketKey)
                                        sentIds = emptySet()
                                        selectedIds = recipients.filter { it.hasValidPhone }.map { it.student.id }.toSet()
                                    }
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("রিসেট", maxLines = 1)
                                }
                            }
                            TextButton(onClick = { showOptions = !showOptions }) {
                                Text(if (showOptions) "সেটিংস বন্ধ" else "অপশন", maxLines = 1)
                                Icon(
                                    if (showOptions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Options (subject breakdown, attendance, custom note)
            if (showOptions) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("বিষয়ভিত্তিক নম্বর যোগ করুন", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = includeSubjects, onCheckedChange = { includeSubjects = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("আজকের হাজিরা যুক্ত করুন", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = includeAttendance, onCheckedChange = { includeAttendance = it })
                        }
                        OutlinedTextField(
                            value = teacherNote,
                            onValueChange = { teacherNote = it },
                            label = { Text(stringResource(R.string.daily_result_sms_note_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_sms_note_input")
                        )
                    }
                }
            }

            // Bulk Sending Progress or Summary
            if (isSendingBulk) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = IconEmerald.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "SMS পাঠানো হচ্ছে: ${sendProgressDone.toBengaliDigits()} / ${sendProgressTotal.toBengaliDigits()} জন...",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = IconEmerald
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (sendProgressTotal > 0) sendProgressDone.toFloat() / sendProgressTotal else 0f
                            },
                            color = IconEmerald,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else if (bulkSummaryMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusPaidBgLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bulkSummaryMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = StatusPresentColor,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Empty State vs Recipient List
            if (recipients.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.daily_result_sms_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 290.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(recipients, key = { it.student.id }) { rec ->
                        val isSent = rec.student.id in sentIds
                        val isChecked = rec.student.id in selectedIds
                        val isExpanded = expandedStudentId == rec.student.id

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSent) {
                                StatusPaidBgLight.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isSent) StatusPresentColor.copy(alpha = 0.35f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    expandedStudentId = if (isExpanded) null else rec.student.id
                                }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        enabled = rec.hasValidPhone && !isSendingBulk,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) {
                                                selectedIds + rec.student.id
                                            } else {
                                                selectedIds - rec.student.id
                                            }
                                        }
                                    )
                                    StudentAvatar(
                                        name = rec.student.fullName,
                                        photoUri = rec.student.photoUri,
                                        size = 38.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rec.student.fullName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${rec.totalObtained.formatMarks()}/${rec.totalFull.formatMarks()} • ${rec.gradeInfo.letter} • ${rec.student.guardianPhone.ifBlank { "ফোন নেই" }.toBengaliDigits()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (rec.hasValidPhone) MaterialTheme.colorScheme.onSurfaceVariant else StatusAbsentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    // Sent toggle badge
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { toggleSent(rec.student.id) }
                                            .padding(horizontal = 2.dp, vertical = 6.dp)
                                    ) {
                                        StatusPill(
                                            text = if (isSent) "পাঠানো ✓" else "বাকি",
                                            containerColor = if (isSent) StatusPaidBgLight else StatusDueBgLight,
                                            contentColor = if (isSent) StatusPresentColor else IconOrange
                                        )
                                    }
                                }

                                // Quick actions row (WhatsApp + Phone SMS + Preview toggle)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isExpanded) "SMS প্রিভিউ লুকান" else "SMS দেখুন (${rec.segments.toBengaliDigits()} পার্ট)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = IconRoyalBlue
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IconButton(
                                            onClick = { sendWhatsApp(rec) },
                                            enabled = rec.hasValidPhone && !isSendingBulk
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Chat,
                                                contentDescription = "WhatsApp",
                                                tint = if (rec.hasValidPhone) IconGreen else MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val ok = ShareHelper.sendSms(
                                                    context,
                                                    listOf(rec.student.guardianPhone),
                                                    rec.message
                                                )
                                                if (ok) markAsSent(rec.student.id)
                                            },
                                            enabled = rec.hasValidPhone && !isSendingBulk
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Sms,
                                                contentDescription = stringResource(R.string.action_sms),
                                                tint = if (rec.hasValidPhone) IconRoyalBlue else MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                if (isExpanded) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = rec.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Primary Action Buttons
            if (recipients.isNotEmpty()) {
                // Option 1: Auto Bulk via SMS Gateway (if configured)
                if (gatewayConfig.isConfigured) {
                    Button(
                        onClick = {
                            if (selectedRecipients.isEmpty() || isSendingBulk) return@Button
                            isSendingBulk = true
                            bulkSummaryMessage = null
                            sendProgressDone = 0
                            sendProgressTotal = selectedRecipients.size
                            scope.launch {
                                var successCount = 0
                                var failCount = 0
                                selectedRecipients.forEach { rec ->
                                    val res = SmsGatewayManager.sendSms(
                                        context = context,
                                        config = gatewayConfig,
                                        rawPhones = listOf(rec.student.guardianPhone),
                                        message = rec.message
                                    )
                                    if (res.success) {
                                        successCount++
                                        markAsSent(rec.student.id)
                                    } else {
                                        failCount++
                                    }
                                    sendProgressDone++
                                }
                                isSendingBulk = false
                                bulkSummaryMessage = if (failCount == 0) {
                                    "সম্পন্ন! ${successCount.toBengaliDigits()} জন অভিভাবকের কাছে নিজ নিজ ফলাফল SMS পাঠানো হয়েছে।"
                                } else {
                                    "সফল: ${successCount.toBengaliDigits()} জন, ব্যর্থ: ${failCount.toBengaliDigits()} জন। ব্যালেন্স ও নম্বর যাচাই করুন।"
                                }
                                Toast.makeText(context, bulkSummaryMessage, Toast.LENGTH_LONG).show()
                            }
                        },
                        enabled = selectedRecipients.isNotEmpty() && !isSendingBulk,
                        colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("daily_sms_auto_bulk_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.daily_result_sms_auto_bulk)} (${selectedRecipients.size.toBengaliDigits()})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.daily_result_sms_gateway_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onOpenGatewaySettings()
                                },
                                modifier = Modifier.testTag("daily_sms_setup_gateway_button")
                            ) {
                                Text("সেটআপ", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Option 2: Zero-permission Phone SMS Next Queue (works immediately for everyone!)
                val next = nextUnsentRecipient
                if (next != null) {
                    OutlinedButton(
                        onClick = {
                            val ok = ShareHelper.sendSms(
                                context,
                                listOf(next.student.guardianPhone),
                                next.message
                            )
                            if (ok) {
                                markAsSent(next.student.id)
                                selectedIds = selectedIds - next.student.id
                            }
                        },
                        enabled = !isSendingBulk,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("daily_sms_send_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.daily_result_sms_send_next)}: ${next.student.fullName} (বাকি ${pendingCountInList.toBengaliDigits()})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                } else if (pendingCountInList == 0 && recipients.any { it.hasValidPhone }) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusPaidBgLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = StatusPresentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "এই তালিকার সবার ফলাফল SMS পাঠানো সম্পন্ন হয়েছে!",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = StatusPresentColor
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import com.example.ui.PathshalaViewModel
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.GoogleSheetResultParser
import com.example.util.GradeCalculator
import com.example.util.formatDecimalBn
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch

private enum class SheetViewMode {
    TABLE,
    GROUPED,
    FLAT
}

private data class EditableSheetRow(
    val key: Int,
    val studentGroupKey: String,
    val columnKey: Int,
    val selectedStudentId: Long?,
    val rawLabel: String,
    val rawName: String,
    val rawRoll: String,
    val rawClass: String,
    val rawPhone: String,
    val subject: String,
    val obtainedText: String,
    val fullMarksText: String,
    val remarks: String,
    val included: Boolean
)

private data class SheetStudentGroup(
    val groupKey: String,
    val rowIndices: List<Int>
)

private val CSV_PICKER_MIME_TYPES = arrayOf(
    "text/csv",
    "text/comma-separated-values",
    "text/x-comma-separated-values",
    "text/tab-separated-values",
    "text/plain",
    "application/csv",
    "application/vnd.ms-excel",
    "application/octet-stream"
)

private val TABLE_STUDENT_COL_WIDTH = 136.dp
private val TABLE_MARK_COL_WIDTH = 112.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleSheetImportSheet(
    students: List<StudentEntity>,
    existingResults: List<ExamResultEntity>,
    defaultExamName: String,
    defaultSubject: String = AcademicConstants.subjects.first(),
    defaultFullMarks: Double = 100.0,
    onDismiss: () -> Unit,
    onSaveResultsWithNewStudents: (
        matchedEntries: List<ExamResultEntity>,
        newStudentDrafts: List<PathshalaViewModel.NewStudentResultDraft>,
        examName: String,
        openSmsAfter: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sharedHScroll = rememberScrollState()

    var sheetUrl by remember { mutableStateOf("") }
    var examName by remember { mutableStateOf(defaultExamName) }
    var examDate by remember { mutableStateOf(DateHelper.todayIso()) }
    var fallbackFullText by remember {
        mutableStateOf(
            if (defaultFullMarks % 1.0 == 0.0) defaultFullMarks.toInt().toString() else defaultFullMarks.toString()
        )
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoBanner by remember { mutableStateOf<String?>(null) }
    var openSmsAfterSave by remember { mutableStateOf(false) }
    // Sync full marks across ALL students for ONLY the edited subject column by default
    var syncFullMarksForAll by remember { mutableStateOf(true) }
    var syncFullMarksAllSubjects by remember { mutableStateOf(false) }
    // Sync subject name across ONLY other students sharing the exact same columnKey
    var syncSubjectNameForColumn by remember { mutableStateOf(true) }
    var autoCreateMissingStudents by remember { mutableStateOf(true) }
    var viewMode by remember { mutableStateOf(SheetViewMode.TABLE) }
    var nextRowKey by remember { mutableIntStateOf(1) }
    var nextColumnKey by remember { mutableIntStateOf(5000) }

    var showAddColumnDialog by remember { mutableStateOf(false) }
    var newColumnName by remember { mutableStateOf("") }
    var newColumnFullMarks by remember { mutableStateOf(fallbackFullText) }

    val rows = remember { mutableStateListOf<EditableSheetRow>() }

    val studentLabels = remember(students) {
        students.map { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
    }
    val studentById = remember(students) { students.associateBy { it.id } }

    fun displayFallbackName(rawName: String, rawRoll: String, rawId: String, rawPhone: String): String {
        return rawName.trim().ifBlank {
            when {
                rawRoll.isNotBlank() -> "রোল ${rawRoll.toBengaliDigits()}"
                rawId.isNotBlank() -> rawId
                rawPhone.isNotBlank() -> rawPhone
                else -> ""
            }
        }
    }

    fun applySubjectRenameByColumn(targetColKey: Int, newSubject: String) {
        if (syncSubjectNameForColumn) {
            for (i in rows.indices) {
                if (rows[i].columnKey == targetColKey) {
                    rows[i] = rows[i].copy(subject = newSubject)
                }
            }
        } else {
            val firstIdx = rows.indexOfFirst { it.columnKey == targetColKey }
            if (firstIdx >= 0) rows[firstIdx] = rows[firstIdx].copy(subject = newSubject)
        }
    }

    fun applySubjectRenameAt(rowIdx: Int, newSubject: String) {
        val targetColKey = rows[rowIdx].columnKey
        if (syncSubjectNameForColumn) {
            for (i in rows.indices) {
                if (rows[i].columnKey == targetColKey) {
                    rows[i] = rows[i].copy(subject = newSubject)
                }
            }
        } else {
            rows[rowIdx] = rows[rowIdx].copy(subject = newSubject)
        }
    }

    fun applyFullMarksByColumn(targetColKey: Int, newFullMarks: String) {
        if (syncFullMarksForAll) {
            for (i in rows.indices) {
                if (syncFullMarksAllSubjects || rows[i].columnKey == targetColKey) {
                    rows[i] = rows[i].copy(fullMarksText = newFullMarks)
                }
            }
        } else {
            val firstIdx = rows.indexOfFirst { it.columnKey == targetColKey }
            if (firstIdx >= 0) rows[firstIdx] = rows[firstIdx].copy(fullMarksText = newFullMarks)
        }
    }

    fun applyFullMarksAt(rowIdx: Int, newFullMarks: String) {
        val targetColKey = rows[rowIdx].columnKey
        if (syncFullMarksForAll) {
            for (i in rows.indices) {
                if (syncFullMarksAllSubjects || rows[i].columnKey == targetColKey) {
                    rows[i] = rows[i].copy(fullMarksText = newFullMarks)
                }
            }
        } else {
            rows[rowIdx] = rows[rowIdx].copy(fullMarksText = newFullMarks)
        }
    }

    fun upsertCellMark(sample: EditableSheetRow, colKey: Int, colTitle: String, colFullMarks: String, newObtained: String) {
        val existingIdx = rows.indexOfFirst { it.studentGroupKey == sample.studentGroupKey && it.columnKey == colKey }
        if (existingIdx >= 0) {
            rows[existingIdx] = rows[existingIdx].copy(
                obtainedText = newObtained,
                included = if (newObtained.isNotBlank()) true else rows[existingIdx].included
            )
        } else if (newObtained.isNotBlank()) {
            rows.add(
                EditableSheetRow(
                    key = nextRowKey++,
                    studentGroupKey = sample.studentGroupKey,
                    columnKey = colKey,
                    selectedStudentId = sample.selectedStudentId,
                    rawLabel = sample.rawLabel,
                    rawName = sample.rawName,
                    rawRoll = sample.rawRoll,
                    rawClass = sample.rawClass,
                    rawPhone = sample.rawPhone,
                    subject = colTitle,
                    obtainedText = newObtained,
                    fullMarksText = colFullMarks,
                    remarks = "",
                    included = true
                )
            )
        }
    }

    fun applyStudentSelectionToGroup(groupKey: String, studentId: Long) {
        for (i in rows.indices) {
            if (rows[i].studentGroupKey == groupKey) {
                rows[i] = rows[i].copy(selectedStudentId = studentId, included = true)
            }
        }
    }

    fun addColumnForAllStudents(columnTitle: String, fullMarksStr: String) {
        val cleanTitle = columnTitle.trim()
        if (cleanTitle.isEmpty() || rows.isEmpty()) return
        val cleanFm = fullMarksStr.trim().ifBlank { fallbackFullText.ifBlank { "100" } }
        val newColKey = nextColumnKey++
        val uniqueStudents = rows.groupBy { it.studentGroupKey }.values.map { it.first() }
        uniqueStudents.forEach { sample ->
            rows.add(
                EditableSheetRow(
                    key = nextRowKey++,
                    studentGroupKey = sample.studentGroupKey,
                    columnKey = newColKey,
                    selectedStudentId = sample.selectedStudentId,
                    rawLabel = sample.rawLabel,
                    rawName = sample.rawName,
                    rawRoll = sample.rawRoll,
                    rawClass = sample.rawClass,
                    rawPhone = sample.rawPhone,
                    subject = cleanTitle,
                    obtainedText = "",
                    fullMarksText = cleanFm,
                    remarks = "",
                    included = true
                )
            )
        }
    }

    fun applyRawCsv(rawText: String, sourceLabel: String) {
        val parsedFull = normalizeBengaliDigitsToAscii(fallbackFullText.trim())
            .toDoubleOrNull()?.takeIf { it > 0.0 } ?: defaultFullMarks
        val res = GoogleSheetResultParser.parseCsvAndMatch(
            rawText = rawText,
            students = students,
            defaultExamName = examName.ifBlank { defaultExamName },
            defaultSubject = defaultSubject,
            defaultFullMarks = parsedFull,
            defaultDateIso = examDate.ifBlank { DateHelper.todayIso() }
        )
        res.onSuccess { parsed ->
            rows.clear()
            examName = parsed.detectedExamName
            examDate = parsed.detectedDate
            parsed.rows.forEach { r ->
                val resolvedName = displayFallbackName(r.rawName, r.rawRoll, r.rawStudentId, r.rawPhone)
                val rawInfo = buildList {
                    if (resolvedName.isNotBlank()) add(resolvedName)
                    if (r.rawRoll.isNotBlank() && !resolvedName.contains(r.rawRoll.toBengaliDigits())) {
                        add("রোল ${r.rawRoll.toBengaliDigits()}")
                    }
                    if (r.rawClass.isNotBlank()) add(r.rawClass)
                }.joinToString(" • ").ifBlank { "সারি ${r.rowNumber.toBengaliDigits()}" }

                val groupKey = r.matchedStudentId?.let { "id:$it" }
                    ?: "raw:${GoogleSheetResultParser.normalizeName(resolvedName)}|${normalizeBengaliDigitsToAscii(r.rawRoll).filter { it.isDigit() }}|${GoogleSheetResultParser.normalizeClassKey(r.rawClass)}|${r.rawPhone.filter { it.isDigit() }.takeLast(8)}"

                val obStr = if (r.obtainedMarks % 1.0 == 0.0) r.obtainedMarks.toInt().toString() else r.obtainedMarks.toString()
                val fmStr = if (r.fullMarks % 1.0 == 0.0) r.fullMarks.toInt().toString() else r.fullMarks.toString()
                rows.add(
                    EditableSheetRow(
                        key = nextRowKey++,
                        studentGroupKey = groupKey,
                        columnKey = r.columnKey,
                        selectedStudentId = r.matchedStudentId,
                        rawLabel = rawInfo,
                        rawName = resolvedName,
                        rawRoll = r.rawRoll,
                        rawClass = r.rawClass,
                        rawPhone = r.rawPhone,
                        subject = r.subject,
                        obtainedText = obStr,
                        fullMarksText = fmStr,
                        remarks = r.remarks,
                        included = r.matchedStudentId != null || resolvedName.isNotBlank()
                    )
                )
            }
            val unmatchedTotal = rows.count { it.selectedStudentId == null && it.rawName.isNotBlank() }
            if (unmatchedTotal > 0) autoCreateMissingStudents = true
            errorMessage = null
            val colCount = rows.map { it.columnKey }.distinct().size
            val studentCount = rows.map { it.studentGroupKey }.distinct().size
            infoBanner = if (unmatchedTotal > 0) {
                "$sourceLabel — ${studentCount.toBengaliDigits()} জন শিক্ষার্থী, ${colCount.toBengaliDigits()}টি কলাম ও মোট ${rows.size.toBengaliDigits()}টি মার্ক একবারে স্ক্যান হয়েছে (${parsed.matchedCount.toBengaliDigits()}টি মিলেছে, ${unmatchedTotal.toBengaliDigits()}টি নতুন)।"
            } else {
                "$sourceLabel — ${studentCount.toBengaliDigits()} জন শিক্ষার্থী, ${colCount.toBengaliDigits()}টি কলাম ও মোট ${rows.size.toBengaliDigits()}টি মার্ক একবারে স্ক্যান হয়েছে।"
            }
        }.onFailure { err ->
            rows.clear()
            infoBanner = null
            errorMessage = err.message ?: "শিটটি পড়া যায়নি। ফরম্যাটটি পরীক্ষা করুন।"
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isLoading = true
        errorMessage = null
        scope.launch {
            val readRes = GoogleSheetResultParser.readTextFromUri(context, uri)
            isLoading = false
            readRes.onSuccess { text ->
                applyRawCsv(text, "CSV ফাইল")
            }.onFailure { err ->
                errorMessage = err.message ?: "ফাইলটি খোলা যায়নি।"
            }
        }
    }

    val fetchFromUrl: () -> Unit = {
        val cleanUrl = sheetUrl.trim()
        if (cleanUrl.isEmpty()) {
            errorMessage = "অনুগ্রহ করে Google Sheet লিংকটি পেস্ট করুন।"
        } else {
            isLoading = true
            errorMessage = null
            infoBanner = null
            scope.launch {
                val res = GoogleSheetResultParser.fetchCsvFromGoogleSheetUrl(cleanUrl)
                isLoading = false
                res.onSuccess { csv ->
                    applyRawCsv(csv, "Google Sheet")
                }.onFailure { err ->
                    errorMessage = err.message ?: "Google Sheet থেকে ডেটা আনা যায়নি।"
                }
            }
        }
    }

    val rowsSnapshot = rows.toList()
    val saveBundle = remember(rowsSnapshot, examName, examDate, existingResults, autoCreateMissingStudents) {
        val cleanExam = examName.trim().ifBlank { defaultExamName }
        val cleanDate = examDate.trim().ifBlank { DateHelper.todayIso() }
        val matched = mutableListOf<ExamResultEntity>()
        val newDrafts = mutableListOf<PathshalaViewModel.NewStudentResultDraft>()
        rowsSnapshot.forEach { row ->
            if (!row.included) return@forEach
            val sub = row.subject.trim()
            val ob = normalizeBengaliDigitsToAscii(row.obtainedText.trim()).toDoubleOrNull()
            val fm = normalizeBengaliDigitsToAscii(row.fullMarksText.trim()).toDoubleOrNull()
            if (sub.isEmpty() || ob == null || fm == null || fm <= 0.0 || ob < 0.0 || ob > fm) {
                return@forEach
            }
            val stId = row.selectedStudentId
            if (stId != null) {
                val existing = existingResults.firstOrNull {
                    it.studentId == stId &&
                        it.examName.equals(cleanExam, ignoreCase = true) &&
                        it.subject.equals(sub, ignoreCase = true)
                }
                matched.add(
                    ExamResultEntity(
                        id = existing?.id ?: 0L,
                        studentId = stId,
                        examName = cleanExam,
                        subject = sub,
                        obtainedMarks = ob,
                        fullMarks = fm,
                        examDate = cleanDate,
                        remarks = row.remarks.ifBlank { existing?.remarks.orEmpty() },
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    )
                )
            } else if (autoCreateMissingStudents && row.rawName.isNotBlank()) {
                newDrafts.add(
                    PathshalaViewModel.NewStudentResultDraft(
                        rawName = row.rawName,
                        rawRoll = row.rawRoll,
                        rawClass = row.rawClass,
                        rawPhone = row.rawPhone,
                        result = ExamResultEntity(
                            id = 0L,
                            studentId = 0L,
                            examName = cleanExam,
                            subject = sub,
                            obtainedMarks = ob,
                            fullMarks = fm,
                            examDate = cleanDate,
                            remarks = row.remarks,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                )
            }
        }
        matched to newDrafts
    }
    val validEntities = saveBundle.first
    val newStudentDrafts = saveBundle.second
    val totalSaveCount = validEntities.size + newStudentDrafts.size

    val studentGroups = remember(rowsSnapshot) {
        val grouped = linkedMapOf<String, MutableList<Int>>()
        rowsSnapshot.forEachIndexed { idx, r ->
            grouped.getOrPut(r.studentGroupKey) { mutableListOf() }.add(idx)
        }
        grouped.entries.map { (k, indices) -> SheetStudentGroup(k, indices) }
    }

    // Preserve column order as encountered in the sheet
    val columnDefs = remember(rowsSnapshot) {
        val map = linkedMapOf<Int, EditableSheetRow>()
        rowsSnapshot.forEach { r ->
            if (!map.containsKey(r.columnKey)) map[r.columnKey] = r
        }
        map.entries.map { (colKey, sample) ->
            Triple(colKey, sample.subject, sample.fullMarksText)
        }
    }

    val unmatchedRowCount = remember(rowsSnapshot) {
        rowsSnapshot.count { it.selectedStudentId == null && it.rawName.isNotBlank() }
    }
    val uniqueUnmatchedStudentCount = remember(rowsSnapshot) {
        rowsSnapshot.filter { it.selectedStudentId == null && it.rawName.isNotBlank() }
            .map { it.studentGroupKey }
            .distinct().size
    }
    val matchedRowCount = remember(rowsSnapshot) {
        rowsSnapshot.count { it.selectedStudentId != null }
    }

    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    ModalBottomSheet(
        onDismissRequest = { if (!isLoading) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (rows.isNotEmpty()) {
                        Modifier.fillMaxHeight(if (isKeyboardOpen) 0.96f else 0.94f)
                    } else {
                        Modifier
                    }
                )
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Fixed Top Header + Pinned Save Button (always visible)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(IconGreen.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TableChart,
                                contentDescription = null,
                                tint = IconGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.gsheet_import_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isKeyboardOpen) {
                                Text(
                                    text = stringResource(R.string.gsheet_import_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { if (!isLoading) onDismiss() },
                        modifier = Modifier.testTag("close_gsheet_import")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                // Pinned TOP Save button
                if (rows.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (totalSaveCount > 0) {
                                    onSaveResultsWithNewStudents(
                                        validEntities,
                                        newStudentDrafts,
                                        examName.trim().ifBlank { defaultExamName },
                                        openSmsAfterSave
                                    )
                                }
                            },
                            enabled = !isLoading && totalSaveCount > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gsheet_save_all_button")
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ফলাফল সংরক্ষণ করুন (${totalSaveCount.toBengaliDigits()}টি)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                newColumnName = ""
                                newColumnFullMarks = rowsSnapshot.firstOrNull()?.fullMarksText?.ifBlank { fallbackFullText }
                                    ?: fallbackFullText
                                showAddColumnDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("gsheet_add_column_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("কলাম", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            if (rows.isEmpty()) {
                // Empty state: CSV Upload + Google Sheet URL + format help
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { filePickerLauncher.launch(CSV_PICKER_MIME_TYPES) },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = IconGreen),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("gsheet_pick_file_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.gsheet_pick_csv_button),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = sheetUrl,
                            onValueChange = { sheetUrl = it },
                            label = { Text(stringResource(R.string.gsheet_url_label)) },
                            placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        if (pasted.isNotBlank()) {
                                            sheetUrl = pasted.trim()
                                            Toast.makeText(context, "লিংক পেস্ট হয়েছে", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Outlined.ContentPaste, contentDescription = "পেস্ট করুন")
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gsheet_url_input")
                        )
                        OutlinedButton(
                            onClick = fetchFromUrl,
                            enabled = !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("gsheet_fetch_url_button")
                        ) {
                            Text("আনুন", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (isLoading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("Google Sheet পড়া ও শিক্ষার্থীদের সাথে মিলানো হচ্ছে...", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusDueBgLight,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = StatusAbsentColor, modifier = Modifier.size(20.dp))
                                Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusAbsentColor)
                            }
                        }
                    }

                    if (!isLoading) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("সমর্থিত Google Sheet ফরম্যাট:", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "• একাধিক কলাম: Name | Roll | পদার্থবিজ্ঞান | গণিত | রসায়ন | ICT\n• প্রতিটি শিক্ষার্থীর পাশে সব কলামের মার্ক এক লাইনে দেখাবে ও একসাথে সংরক্ষণ হবে।\n• লিংক দিয়ে আনতে Sheet-টি 'Anyone with the link can view' করুন অথবা CSV আপলোড করুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = examName,
                                onValueChange = { examName = it },
                                label = { Text(stringResource(R.string.field_exam_name)) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = fallbackFullText,
                                onValueChange = { fallbackFullText = it },
                                label = { Text("পূর্ণমান") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            } else {
                // In TABLE mode, pin the editable spreadsheet column header bar RIGHT under the Save button
                if (viewMode == SheetViewMode.TABLE) {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider()
                    val allChecked = rowsSnapshot.all { it.included }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(IconGreen.copy(alpha = 0.08f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.width(TABLE_STUDENT_COL_WIDTH),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = allChecked,
                                onCheckedChange = { checked ->
                                    for (i in rows.indices) rows[i] = rows[i].copy(included = checked)
                                }
                            )
                            Column {
                                Text(
                                    text = "শিক্ষার্থী",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = IconGreen
                                )
                                Text(
                                    text = "${studentGroups.size.toBengaliDigits()} জন • ${columnDefs.size.toBengaliDigits()} কলাম",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(sharedHScroll),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            columnDefs.forEach { (colKey, colTitle, colFm) ->
                                Column(
                                    modifier = Modifier
                                        .width(TABLE_MARK_COL_WIDTH)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, IconGreen.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = colTitle,
                                        onValueChange = { applySubjectRenameByColumn(colKey, it) },
                                        label = { Text("বিষয়", style = MaterialTheme.typography.labelSmall) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("gsheet_header_subject_$colKey")
                                    )
                                    OutlinedTextField(
                                        value = colFm,
                                        onValueChange = { applyFullMarksByColumn(colKey, it) },
                                        label = { Text("পূর্ণমান", style = MaterialTheme.typography.labelSmall) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("gsheet_header_fullmarks_$colKey")
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                } else {
                    HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                }

                // Scrollable body containing ALL students + controls footer/header
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = if (viewMode == SheetViewMode.TABLE) 8.dp else 14.dp,
                        vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (viewMode == SheetViewMode.TABLE) 6.dp else 10.dp)
                ) {
                    if (viewMode == SheetViewMode.TABLE) {
                        // In TABLE mode, put EVERY student row first so everyone & ALL their column marks appear right away!
                        items(studentGroups, key = { "tbl_${it.groupKey}" }) { group ->
                            val sample = rowsSnapshot[group.rowIndices.first()]
                            val groupRowByCol = group.rowIndices.associate { idx ->
                                rowsSnapshot[idx].columnKey to idx
                            }
                            val allIncluded = group.rowIndices.all { rowsSnapshot[it].included }
                            val hasError = group.rowIndices.any { idx ->
                                val r = rowsSnapshot[idx]
                                val ob = normalizeBengaliDigitsToAscii(r.obtainedText.trim()).toDoubleOrNull()
                                val fm = normalizeBengaliDigitsToAscii(r.fullMarksText.trim()).toDoubleOrNull()
                                r.included && r.obtainedText.isNotBlank() && (ob == null || fm == null || ob < 0.0 || ob > fm)
                            }
                            val studentObj = sample.selectedStudentId?.let { studentById[it] }
                            val displayName = studentObj?.fullName ?: sample.rawName.ifBlank { sample.rawLabel }
                            val displaySub = buildList {
                                val roll = studentObj?.rollNumber ?: sample.rawRoll
                                val cls = studentObj?.className ?: sample.rawClass
                                if (roll.isNotBlank()) add("রোল ${roll.toBengaliDigits()}")
                                if (cls.isNotBlank()) add(cls)
                            }.joinToString(" • ")

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        when {
                                            hasError -> StatusAbsentColor.copy(alpha = 0.6f)
                                            sample.selectedStudentId != null -> IconEmerald.copy(alpha = 0.30f)
                                            else -> IconRoyalBlue.copy(alpha = 0.30f)
                                        },
                                        RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Fixed Left Student Info Cell
                                    Row(
                                        modifier = Modifier.width(TABLE_STUDENT_COL_WIDTH),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = allIncluded,
                                            onCheckedChange = { checked ->
                                                group.rowIndices.forEach { i ->
                                                    rows[i] = rows[i].copy(included = checked)
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (displaySub.isNotBlank()) {
                                                Text(
                                                    text = displaySub,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = if (sample.selectedStudentId != null) "মিলেছে" else "নতুন",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (sample.selectedStudentId != null) IconEmerald else IconRoyalBlue
                                            )
                                        }
                                    }

                                    // Horizontally synced ALL column marks right beside the student!
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(sharedHScroll),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        columnDefs.forEach { (colKey, colTitle, colFm) ->
                                            val rowIdx = groupRowByCol[colKey]
                                            val cellRow = rowIdx?.let { rowsSnapshot[it] }
                                            val obText = cellRow?.obtainedText.orEmpty()
                                            val fmText = cellRow?.fullMarksText.orEmpty().ifBlank { colFm }
                                            val ob = normalizeBengaliDigitsToAscii(obText.trim()).toDoubleOrNull()
                                            val fm = normalizeBengaliDigitsToAscii(fmText.trim()).toDoubleOrNull()
                                            val isCellError = obText.isNotBlank() && (ob == null || fm == null || fm <= 0.0 || ob < 0.0 || ob > fm)
                                            val grade = if (!isCellError && ob != null && fm != null && fm > 0.0) {
                                                GradeCalculator.evaluate(ob, fm)
                                            } else null

                                            Column(
                                                modifier = Modifier.width(TABLE_MARK_COL_WIDTH),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                OutlinedTextField(
                                                    value = obText,
                                                    onValueChange = { input ->
                                                        upsertCellMark(sample, colKey, colTitle, colFm, input)
                                                    },
                                                    placeholder = {
                                                        Text(
                                                            text = "—",
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                    },
                                                    isError = isCellError,
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        textAlign = TextAlign.Center
                                                    ),
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("gsheet_cell_${group.groupKey}_$colKey")
                                                )
                                                if (isCellError) {
                                                    Text(
                                                        text = "পূর্ণমানের বেশি!",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = StatusAbsentColor,
                                                        maxLines = 1
                                                    )
                                                } else if (grade != null) {
                                                    Text(
                                                        text = "${grade.letter} • /${fmText.toBengaliDigits()}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (grade.isPass) StatusPresentColor else StatusAbsentColor,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Controls, Info, Exam Name/Date, Sync toggles & View Mode switch
                    item(key = "meta_and_sync_controls") {
                        Column(
                            modifier = Modifier.padding(horizontal = if (viewMode == SheetViewMode.TABLE) 6.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (infoBanner != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusPaidBgLight,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = infoBanner.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = StatusPresentColor,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (errorMessage != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusDueBgLight,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = StatusAbsentColor, modifier = Modifier.size(20.dp))
                                        Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusAbsentColor)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = viewMode == SheetViewMode.TABLE,
                                    onClick = { viewMode = SheetViewMode.TABLE },
                                    label = { Text("টেবিল ভিউ (পাশাপাশি)") },
                                    modifier = Modifier.testTag("gsheet_view_table_chip")
                                )
                                FilterChip(
                                    selected = viewMode == SheetViewMode.GROUPED,
                                    onClick = { viewMode = SheetViewMode.GROUPED },
                                    label = { Text("কার্ড ভিউ (${studentGroups.size.toBengaliDigits()} জন)") },
                                    modifier = Modifier.testTag("gsheet_view_grouped_chip")
                                )
                                FilterChip(
                                    selected = viewMode == SheetViewMode.FLAT,
                                    onClick = { viewMode = SheetViewMode.FLAT },
                                    label = { Text("সব সারি (${rows.size.toBengaliDigits()}টি)") },
                                    modifier = Modifier.testTag("gsheet_view_flat_chip")
                                )
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = examName,
                                    onValueChange = { examName = it },
                                    label = { Text(stringResource(R.string.field_exam_name)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.3f)
                                )
                                OutlinedTextField(
                                    value = examDate,
                                    onValueChange = { examDate = it },
                                    label = { Text(stringResource(R.string.field_exam_date)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = IconGreen.copy(alpha = 0.08f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "একজনের কোনো বিষয়ের পূর্ণমান বদলালে সবার শুধু ওই বিষয়ের পূর্ণমান বদলাবে",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Switch(
                                            checked = syncFullMarksForAll,
                                            onCheckedChange = { syncFullMarksForAll = it },
                                            modifier = Modifier.testTag("gsheet_sync_fullmarks_switch")
                                        )
                                    }
                                    if (syncFullMarksForAll && columnDefs.size > 1) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            FilterChip(
                                                selected = !syncFullMarksAllSubjects,
                                                onClick = { syncFullMarksAllSubjects = false },
                                                label = { Text("শুধু ওই বিষয়", style = MaterialTheme.typography.labelSmall) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = IconRoyalBlue.copy(alpha = 0.18f),
                                                    selectedLabelColor = IconRoyalBlue
                                                ),
                                                modifier = Modifier.testTag("gsheet_sync_fm_single_subject")
                                            )
                                            FilterChip(
                                                selected = syncFullMarksAllSubjects,
                                                onClick = { syncFullMarksAllSubjects = true },
                                                label = { Text("সব বিষয়ের পূর্ণমান", style = MaterialTheme.typography.labelSmall) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = IconGreen.copy(alpha = 0.2f),
                                                    selectedLabelColor = IconGreen
                                                ),
                                                modifier = Modifier.testTag("gsheet_sync_fm_all_subjects")
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = IconGreen.copy(alpha = 0.18f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "বিষয়ের নাম বদলালে শুধু ওই বিষয়ের সবার নাম বদলাবে",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Switch(
                                            checked = syncSubjectNameForColumn,
                                            onCheckedChange = { syncSubjectNameForColumn = it },
                                            modifier = Modifier.testTag("gsheet_sync_subject_switch")
                                        )
                                    }
                                }
                            }

                            if (unmatchedRowCount > 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(IconRoyalBlue.copy(alpha = 0.10f))
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "তালিকায় না থাকা শিক্ষার্থীদেরও নতুন হিসেবে যুক্ত করুন (${uniqueUnmatchedStudentCount.toBengaliDigits()} জন)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = autoCreateMissingStudents,
                                        onCheckedChange = { autoCreateMissingStudents = it },
                                        modifier = Modifier.testTag("gsheet_auto_create_switch")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${studentGroups.size.toBengaliDigits()} জন • ${rows.size.toBengaliDigits()} মার্ক • মিলেছে ${matchedRowCount.toBengaliDigits()}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { for (i in rows.indices) rows[i] = rows[i].copy(included = true) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("gsheet_select_all_button")
                                ) {
                                    Text("সব নির্বাচন", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                }
                                TextButton(
                                    onClick = { for (i in rows.indices) rows[i] = rows[i].copy(included = false) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("gsheet_deselect_all_button")
                                ) {
                                    Text("সব বাদ", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    if (viewMode == SheetViewMode.GROUPED) {
                        items(studentGroups, key = { "grp_${it.groupKey}" }) { group ->
                            val sampleIdx = group.rowIndices.first()
                            val sample = rowsSnapshot[sampleIdx]
                            val allIncluded = group.rowIndices.all { rowsSnapshot[it].included }
                            val currentLabel = sample.selectedStudentId?.let { studentById[it] }
                                ?.let { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
                                .orEmpty()
                            val hasGroupWarning = group.rowIndices.any { idx ->
                                val r = rowsSnapshot[idx]
                                val ob = normalizeBengaliDigitsToAscii(r.obtainedText.trim()).toDoubleOrNull()
                                val fm = normalizeBengaliDigitsToAscii(r.fullMarksText.trim()).toDoubleOrNull()
                                r.included && ((r.selectedStudentId == null && (!autoCreateMissingStudents || r.rawName.isBlank())) || (ob != null && fm != null && ob > fm))
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (hasGroupWarning) StatusAbsentColor.copy(alpha = 0.55f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                        RoundedCornerShape(16.dp)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = allIncluded,
                                            onCheckedChange = { checked ->
                                                group.rowIndices.forEach { i ->
                                                    rows[i] = rows[i].copy(included = checked)
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sample.rawLabel,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (sample.rawPhone.isNotBlank()) {
                                                Text(
                                                    text = "মোবাইল: ${sample.rawPhone.toBengaliDigits()}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        StatusPill(
                                            text = if (sample.selectedStudentId != null) "মিলেছে" else "নতুন শিক্ষার্থী",
                                            containerColor = if (sample.selectedStudentId != null) IconEmerald.copy(alpha = 0.14f) else IconRoyalBlue.copy(alpha = 0.14f),
                                            contentColor = if (sample.selectedStudentId != null) IconEmerald else IconRoyalBlue
                                        )
                                    }

                                    if (students.isNotEmpty()) {
                                        DropdownSelectorField(
                                            label = if (sample.selectedStudentId == null && autoCreateMissingStudents && sample.rawName.isNotBlank()) {
                                                "নতুন শিক্ষার্থী (অথবা তালিকা থেকে বাছাই করুন)"
                                            } else {
                                                "শিক্ষার্থী বাছাই করুন *"
                                            },
                                            value = currentLabel,
                                            options = studentLabels,
                                            onOptionSelected = { picked ->
                                                val stIdx = studentLabels.indexOf(picked)
                                                if (stIdx in students.indices) {
                                                    applyStudentSelectionToGroup(group.groupKey, students[stIdx].id)
                                                }
                                            }
                                        )
                                    }

                                    group.rowIndices.forEachIndexed { subPos, rowIdx ->
                                        val row = rowsSnapshot[rowIdx]
                                        val ob = normalizeBengaliDigitsToAscii(row.obtainedText.trim()).toDoubleOrNull()
                                        val fm = normalizeBengaliDigitsToAscii(row.fullMarksText.trim()).toDoubleOrNull()
                                        val liveGrade = if (ob != null && fm != null && fm > 0.0 && ob in 0.0..fm) {
                                            GradeCalculator.evaluate(ob, fm)
                                        } else null
                                        if (subPos > 0) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Checkbox(
                                                checked = row.included,
                                                onCheckedChange = { rows[rowIdx] = row.copy(included = it) }
                                            )
                                            OutlinedTextField(
                                                value = row.subject,
                                                onValueChange = { applySubjectRenameAt(rowIdx, it) },
                                                label = { Text("বিষয়") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1.25f)
                                                    .testTag("gsheet_row_subject_$rowIdx")
                                            )
                                            OutlinedTextField(
                                                value = row.obtainedText,
                                                onValueChange = { rows[rowIdx] = row.copy(obtainedText = it) },
                                                label = { Text("প্রাপ্ত") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(0.75f)
                                                    .testTag("gsheet_row_obtained_$rowIdx")
                                            )
                                            OutlinedTextField(
                                                value = row.fullMarksText,
                                                onValueChange = { applyFullMarksAt(rowIdx, it) },
                                                label = { Text("পূর্ণমান") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(0.75f)
                                                    .testTag("gsheet_row_fullmarks_$rowIdx")
                                            )
                                        }
                                        if (liveGrade != null) {
                                            StatusPill(
                                                text = "${liveGrade.letter} (${liveGrade.gpa.formatDecimalBn(1)})",
                                                containerColor = if (liveGrade.isPass) StatusPaidBgLight else StatusDueBgLight,
                                                contentColor = if (liveGrade.isPass) StatusPresentColor else StatusAbsentColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (viewMode == SheetViewMode.FLAT) {
                        itemsIndexed(rowsSnapshot, key = { _, item -> item.key }) { idx, row ->
                            val cleanExam = examName.trim().ifBlank { defaultExamName }
                            val isUpdate = row.selectedStudentId != null &&
                                existingResults.any {
                                    it.studentId == row.selectedStudentId &&
                                        it.examName.equals(cleanExam, ignoreCase = true) &&
                                        it.subject.equals(row.subject.trim(), ignoreCase = true)
                                }
                            val ob = normalizeBengaliDigitsToAscii(row.obtainedText.trim()).toDoubleOrNull()
                            val fm = normalizeBengaliDigitsToAscii(row.fullMarksText.trim()).toDoubleOrNull()
                            val liveGrade = if (ob != null && fm != null && fm > 0.0 && ob in 0.0..fm) {
                                GradeCalculator.evaluate(ob, fm)
                            } else null
                            val currentLabel = row.selectedStudentId?.let { studentById[it] }
                                ?.let { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
                                .orEmpty()

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (row.included && ((row.selectedStudentId == null && (!autoCreateMissingStudents || row.rawName.isBlank())) || (ob != null && fm != null && ob > fm))) {
                                            StatusAbsentColor.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        },
                                        RoundedCornerShape(14.dp)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = row.included,
                                            onCheckedChange = { rows[idx] = row.copy(included = it) }
                                        )
                                        Text(
                                            text = "শিটে: ${row.rawLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (liveGrade != null) {
                                            StatusPill(
                                                text = "${liveGrade.letter} (${liveGrade.gpa.formatDecimalBn(1)})",
                                                containerColor = if (liveGrade.isPass) StatusPaidBgLight else StatusDueBgLight,
                                                contentColor = if (liveGrade.isPass) StatusPresentColor else StatusAbsentColor
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        StatusPill(
                                            text = if (isUpdate) "আপডেট" else "নতুন",
                                            containerColor = if (isUpdate) IconRoyalBlue.copy(alpha = 0.14f) else IconEmerald.copy(alpha = 0.14f),
                                            contentColor = if (isUpdate) IconRoyalBlue else IconEmerald
                                        )
                                    }
                                    if (students.isNotEmpty()) {
                                        DropdownSelectorField(
                                            label = if (row.selectedStudentId == null && autoCreateMissingStudents && row.rawName.isNotBlank()) {
                                                "নতুন শিক্ষার্থী (অথবা তালিকা থেকে বাছাই করুন)"
                                            } else {
                                                "শিক্ষার্থী বাছাই করুন *"
                                            },
                                            value = currentLabel,
                                            options = studentLabels,
                                            onOptionSelected = { picked ->
                                                val stIdx = studentLabels.indexOf(picked)
                                                if (stIdx in students.indices) {
                                                    rows[idx] = row.copy(selectedStudentId = students[stIdx].id, included = true)
                                                }
                                            }
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = row.subject,
                                            onValueChange = { applySubjectRenameAt(idx, it) },
                                            label = { Text("বিষয়") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .testTag("gsheet_row_subject_$idx")
                                        )
                                        OutlinedTextField(
                                            value = row.obtainedText,
                                            onValueChange = { rows[idx] = row.copy(obtainedText = it) },
                                            label = { Text("প্রাপ্ত") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(0.75f)
                                                .testTag("gsheet_row_obtained_$idx")
                                        )
                                        OutlinedTextField(
                                            value = row.fullMarksText,
                                            onValueChange = { applyFullMarksAt(idx, it) },
                                            label = { Text("পূর্ণমান") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(0.75f)
                                                .testTag("gsheet_row_fullmarks_$idx")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "footer_actions") {
                        Column(
                            modifier = Modifier.padding(horizontal = if (viewMode == SheetViewMode.TABLE) 6.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "সংরক্ষণের পরই অভিভাবকদের ফলাফল SMS পাঠান",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(checked = openSmsAfterSave, onCheckedChange = { openSmsAfterSave = it })
                            }

                            OutlinedButton(
                                onClick = { filePickerLauncher.launch(CSV_PICKER_MIME_TYPES) },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("gsheet_reupload_file_button")
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("অন্য Google Sheet / CSV ফাইল আপলোড করুন", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddColumnDialog) {
        AlertDialog(
            onDismissRequest = { showAddColumnDialog = false },
            title = { Text("নতুন বিষয় কলাম যোগ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "তালিকার সকল শিক্ষার্থীর জন্য (${studentGroups.size.toBengaliDigits()} জন) এই বিষয়ের একটি নতুন কলাম যোগ হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newColumnName,
                        onValueChange = { newColumnName = it },
                        label = { Text("বিষয়ের নাম *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gsheet_new_column_name_input")
                    )
                    OutlinedTextField(
                        value = newColumnFullMarks,
                        onValueChange = { newColumnFullMarks = it },
                        label = { Text("পূর্ণমান") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gsheet_new_column_fullmarks_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        addColumnForAllStudents(newColumnName, newColumnFullMarks)
                        showAddColumnDialog = false
                    },
                    enabled = newColumnName.trim().isNotEmpty(),
                    modifier = Modifier.testTag("gsheet_confirm_add_column_button")
                ) {
                    Text("যোগ করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddColumnDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

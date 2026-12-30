package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.ResultPhotoScanner
import com.example.data.ai.ScanPhotoResult
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconRose
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.ui.PathshalaViewModel
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.GoogleSheetResultParser
import com.example.util.GradeCalculator
import com.example.util.formatDecimalBn
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch

private data class EditablePdfRow(
    val key: Int,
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

private sealed interface PdfImportUiState {
    data object Idle : PdfImportUiState
    data class Scanning(val currentPage: Int, val totalPages: Int) : PdfImportUiState
    data class Ready(val summaryNote: String) : PdfImportUiState
    data class Error(val messageBn: String) : PdfImportUiState
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)?.takeIf { it.isNotBlank() }
            } else null
        }
    }.getOrNull() ?: "ফলাফল.pdf"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfResultImportSheet(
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
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    var lastPdfUri by remember { mutableStateOf<Uri?>(null) }
    var lastPdfName by remember { mutableStateOf<String?>(null) }
    var uiState by remember { mutableStateOf<PdfImportUiState>(PdfImportUiState.Idle) }

    var examName by remember { mutableStateOf(defaultExamName) }
    var examDate by remember { mutableStateOf(DateHelper.todayIso()) }
    var openSmsAfterSave by remember { mutableStateOf(false) }
    var syncFullMarksForAll by remember { mutableStateOf(true) }
    var syncSubjectNameForColumn by remember { mutableStateOf(true) }
    var autoCreateMissingStudents by remember { mutableStateOf(true) }
    var nextRowKey by remember { mutableIntStateOf(1) }
    var nextManualColKey by remember { mutableIntStateOf(9000) }

    val rows = remember { mutableStateListOf<EditablePdfRow>() }

    val studentLabels = remember(students) {
        students.map { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
    }
    val studentById = remember(students) { students.associateBy { it.id } }

    fun formatCleanNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
    }

    fun runPdfScan(uri: Uri) {
        lastPdfUri = uri
        lastPdfName = resolveDisplayName(context, uri)
        uiState = PdfImportUiState.Scanning(currentPage = 1, totalPages = 1)
        rows.clear()
        scope.launch {
            val result = ResultPhotoScanner.scanResultPdf(
                context = context,
                uri = uri,
                students = students,
                defaultExamName = examName.ifBlank { defaultExamName },
                defaultSubject = defaultSubject,
                defaultFullMarks = defaultFullMarks,
                defaultDateIso = examDate.ifBlank { DateHelper.todayIso() },
                onProgress = { cur, total ->
                    uiState = PdfImportUiState.Scanning(cur, total)
                }
            )
            when (result) {
                is ScanPhotoResult.Success -> {
                    val sheet = result.sheet
                    if (sheet.examName.isNotBlank()) examName = sheet.examName
                    if (sheet.examDate.isNotBlank()) examDate = sheet.examDate
                    sheet.entries.forEach { entry ->
                        val rawParts = buildList {
                            if (entry.rawStudentName.isNotBlank()) add(entry.rawStudentName)
                            if (entry.rawRollNumber.isNotBlank()) add("রোল ${entry.rawRollNumber.toBengaliDigits()}")
                            if (entry.rawClassName.isNotBlank()) add(entry.rawClassName)
                        }.joinToString(" • ").ifBlank { "PDF সারি" }

                        rows.add(
                            EditablePdfRow(
                                key = nextRowKey++,
                                columnKey = if (entry.columnKey != 0) entry.columnKey else entry.subject.trim().lowercase().hashCode(),
                                selectedStudentId = entry.matchedStudentId,
                                rawLabel = rawParts,
                                rawName = entry.rawStudentName,
                                rawRoll = entry.rawRollNumber,
                                rawClass = entry.rawClassName,
                                rawPhone = entry.rawPhone,
                                subject = entry.subject,
                                obtainedText = formatCleanNumber(entry.obtainedMarks),
                                fullMarksText = formatCleanNumber(entry.fullMarks),
                                remarks = entry.remarks,
                                included = entry.matchedStudentId != null || entry.rawStudentName.isNotBlank()
                            )
                        )
                    }
                    if (rows.any { it.selectedStudentId == null && it.rawName.isNotBlank() }) {
                        autoCreateMissingStudents = true
                    }
                    uiState = if (rows.isEmpty()) {
                        PdfImportUiState.Error(
                            sheet.summaryNote.ifBlank { "PDF থেকে কোনো শিক্ষার্থীর ফলাফল পাওয়া যায়নি।" }
                        )
                    } else {
                        PdfImportUiState.Ready(sheet.summaryNote)
                    }
                }
                is ScanPhotoResult.Error -> {
                    uiState = PdfImportUiState.Error(result.messageBn)
                }
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runPdfScan(uri)
        }
    }

    val addManualRow: (studentId: Long?, insertAfterIndex: Int?) -> Unit = { preselectedId, afterIdx ->
        val defaultFmStr = formatCleanNumber(defaultFullMarks)
        val newRow = EditablePdfRow(
            key = nextRowKey++,
            columnKey = nextManualColKey++,
            selectedStudentId = preselectedId ?: students.firstOrNull()?.id,
            rawLabel = "ম্যানুয়াল এন্ট্রি",
            rawName = "",
            rawRoll = "",
            rawClass = "",
            rawPhone = "",
            subject = if (preselectedId != null) "" else defaultSubject,
            obtainedText = "",
            fullMarksText = defaultFmStr,
            remarks = "",
            included = true
        )
        if (afterIdx != null && afterIdx in rows.indices) {
            rows.add(afterIdx + 1, newRow)
        } else {
            rows.add(0, newRow)
        }
        if (uiState !is PdfImportUiState.Ready) {
            uiState = PdfImportUiState.Ready("নতুন বিষয়/মার্ক যোগ করে সংরক্ষণ করুন।")
        }
    }

    val saveBundle = remember(rows.toList(), examName, examDate, existingResults, autoCreateMissingStudents) {
        val cleanExam = examName.trim().ifBlank { defaultExamName }
        val cleanDate = examDate.trim().ifBlank { DateHelper.todayIso() }
        val matched = mutableListOf<ExamResultEntity>()
        val newDrafts = mutableListOf<PathshalaViewModel.NewStudentResultDraft>()
        rows.forEach { row ->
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

    val matchedRowCount = remember(rows.toList()) {
        rows.count { it.selectedStudentId != null }
    }
    val unmatchedRowCount = remember(rows.toList()) {
        rows.count { it.selectedStudentId == null && it.rawName.isNotBlank() }
    }
    val uniqueUnmatchedStudentCount = remember(rows.toList()) {
        rows.filter { it.selectedStudentId == null && it.rawName.isNotBlank() }
            .map { "${GoogleSheetResultParser.normalizeName(it.rawName)}|${normalizeBengaliDigitsToAscii(it.rawRoll).filter { c -> c.isDigit() }}|${GoogleSheetResultParser.normalizeClassKey(it.rawClass)}" }
            .distinct().size
    }
    val distinctStudentCount = remember(rows.toList()) {
        rows.map { r ->
            r.selectedStudentId?.let { "id:$it" } ?: "new:${GoogleSheetResultParser.normalizeName(r.rawName)}|${r.rawRoll}"
        }.distinct().size
    }
    val distinctSubjectCount = remember(rows.toList()) {
        rows.map { it.subject.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().size
    }

    ModalBottomSheet(
        onDismissRequest = { if (uiState !is PdfImportUiState.Scanning) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp),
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
                            .background(IconRose.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = IconRose,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.pdf_import_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        if (!isImeVisible) {
                            Text(
                                text = stringResource(R.string.pdf_import_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { if (uiState !is PdfImportUiState.Scanning) onDismiss() },
                    modifier = Modifier.testTag("close_pdf_import_sheet")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Pinned TOP Save button — always visible even when keyboard is open
            if (rows.isNotEmpty()) {
                Button(
                    onClick = {
                        if (totalSaveCount > 0) {
                            val cleanExam = examName.trim().ifBlank { defaultExamName }
                            onSaveResultsWithNewStudents(validEntities, newStudentDrafts, cleanExam, openSmsAfterSave)
                        }
                    },
                    enabled = totalSaveCount > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pdf_import_save_all_top_button")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.pdf_import_save_button)} (${totalSaveCount.toBengaliDigits()}টি)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Upload PDF + Add Subject Row buttons
            if (!isImeVisible || rows.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        enabled = uiState !is PdfImportUiState.Scanning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IconRose,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pdf_import_pick_button")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.pdf_import_pick_button),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { addManualRow(null, null) },
                        enabled = uiState !is PdfImportUiState.Scanning && students.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pdf_import_add_manual_row_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("বিষয় যোগ", maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Selected PDF summary bar
            val pdfName = lastPdfName
            if (pdfName != null && !isImeVisible) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PictureAsPdf,
                        contentDescription = null,
                        tint = IconRose,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pdfName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (rows.isNotEmpty()) {
                            Text(
                                text = "${distinctStudentCount.toBengaliDigits()} জন শিক্ষার্থী • ${distinctSubjectCount.toBengaliDigits()}টি বিষয় • ${rows.size.toBengaliDigits()}টি এন্ট্রি",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (lastPdfUri != null && uiState !is PdfImportUiState.Scanning) {
                        IconButton(
                            onClick = { lastPdfUri?.let { runPdfScan(it) } },
                            modifier = Modifier.testTag("pdf_import_retry_icon")
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.scan_result_retry),
                                tint = IconRoyalBlue
                            )
                        }
                    }
                }
            }

            when (val st = uiState) {
                is PdfImportUiState.Scanning -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = IconRose.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = IconRose,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "পৃষ্ঠা ${st.currentPage.toBengaliDigits()}/${st.totalPages.toBengaliDigits()} বিশ্লেষণ করা হচ্ছে...",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = IconRose
                                )
                                Text(
                                    text = "সকল শিক্ষার্থীর নাম, রোল এবং সব বিষয়ের মার্ক পড়া হচ্ছে।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is PdfImportUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StatusDueBgLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = StatusAbsentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = st.messageBn,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = StatusAbsentColor
                                )
                                if (lastPdfUri != null) {
                                    OutlinedButton(
                                        onClick = { lastPdfUri?.let { runPdfScan(it) } },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(stringResource(R.string.scan_result_retry))
                                    }
                                }
                            }
                        }
                    }
                }

                is PdfImportUiState.Ready -> {
                    if (!isImeVisible) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = examName,
                                onValueChange = { examName = it },
                                label = { Text(stringResource(R.string.field_exam_name)) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("pdf_import_exam_name_input")
                            )
                            OutlinedTextField(
                                value = examDate,
                                onValueChange = { examDate = it },
                                label = { Text(stringResource(R.string.field_exam_date)) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pdf_import_exam_date_input")
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(IconRoyalBlue.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                    modifier = Modifier.testTag("pdf_import_sync_fullmarks_switch")
                                )
                            }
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
                                    modifier = Modifier.testTag("pdf_import_sync_subject_switch")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "মোট ${rows.size.toBengaliDigits()} • মিলেছে ${matchedRowCount.toBengaliDigits()} • নতুন ${unmatchedRowCount.toBengaliDigits()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    for (i in rows.indices) rows[i] = rows[i].copy(included = true)
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pdf_import_select_all_button")
                            ) {
                                Text("সব নির্বাচন", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            }
                            TextButton(
                                onClick = {
                                    for (i in rows.indices) rows[i] = rows[i].copy(included = false)
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pdf_import_deselect_all_button")
                            ) {
                                Text("সব বাদ", style = MaterialTheme.typography.labelSmall)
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
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = autoCreateMissingStudents,
                                    onCheckedChange = { autoCreateMissingStudents = it },
                                    modifier = Modifier.testTag("pdf_import_auto_create_switch")
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 120.dp, max = if (isImeVisible) 240.dp else 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(rows, key = { _, item -> item.key }) { idx, row ->
                            val cleanExam = examName.trim().ifBlank { defaultExamName }
                            val isExistingUpdate = row.selectedStudentId != null &&
                                row.subject.trim().isNotEmpty() &&
                                existingResults.any {
                                    it.studentId == row.selectedStudentId &&
                                        it.examName.equals(cleanExam, ignoreCase = true) &&
                                        it.subject.equals(row.subject.trim(), ignoreCase = true)
                                }
                            val parsedOb = normalizeBengaliDigitsToAscii(row.obtainedText.trim()).toDoubleOrNull()
                            val parsedFm = normalizeBengaliDigitsToAscii(row.fullMarksText.trim()).toDoubleOrNull()
                            val liveGrade = if (parsedOb != null && parsedFm != null && parsedFm > 0.0 && parsedOb in 0.0..parsedFm) {
                                GradeCalculator.evaluate(parsedOb, parsedFm)
                            } else null

                            val currentStudentLabel = row.selectedStudentId
                                ?.let { studentById[it] }
                                ?.let { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
                                .orEmpty()

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (row.included && ((row.selectedStudentId == null && (!autoCreateMissingStudents || row.rawName.isBlank())) || (parsedOb != null && parsedFm != null && parsedOb > parsedFm))) {
                                            StatusAbsentColor.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        },
                                        RoundedCornerShape(16.dp)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Checkbox(
                                            checked = row.included,
                                            onCheckedChange = { checked ->
                                                rows[idx] = row.copy(included = checked)
                                            }
                                        )
                                        Text(
                                            text = row.rawLabel,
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
                                            text = stringResource(
                                                if (isExistingUpdate) R.string.scan_result_badge_update
                                                else R.string.scan_result_badge_new
                                            ),
                                            containerColor = if (isExistingUpdate) IconRoyalBlue.copy(alpha = 0.14f) else IconEmerald.copy(alpha = 0.14f),
                                            contentColor = if (isExistingUpdate) IconRoyalBlue else IconEmerald
                                        )
                                        IconButton(
                                            onClick = { rows.removeAt(idx) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "সারি মুছুন",
                                                tint = IconRose,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    DropdownSelectorField(
                                        label = if (row.selectedStudentId == null && autoCreateMissingStudents && row.rawName.isNotBlank()) {
                                            "নতুন শিক্ষার্থী (অথবা তালিকা থেকে বাছাই করুন)"
                                        } else {
                                            stringResource(R.string.scan_result_pick_student)
                                        },
                                        value = currentStudentLabel,
                                        options = studentLabels,
                                        onOptionSelected = { pickedLabel ->
                                            val stIdx = studentLabels.indexOf(pickedLabel)
                                            if (stIdx in students.indices) {
                                                rows[idx] = row.copy(
                                                    selectedStudentId = students[stIdx].id,
                                                    included = true
                                                )
                                            }
                                        }
                                    )
                                    val rowWarning = when {
                                        !row.included -> null
                                        row.selectedStudentId == null && (!autoCreateMissingStudents || row.rawName.isBlank()) ->
                                            "সংরক্ষণ করতে শিক্ষার্থী বাছাই করুন"
                                        row.subject.isBlank() -> "বিষয়ের নাম লিখুন"
                                        parsedOb == null || parsedFm == null || parsedFm <= 0.0 -> "সঠিক নম্বর ও পূর্ণমান দিন"
                                        parsedOb < 0.0 -> "প্রাপ্ত নম্বর ঋণাত্মক হতে পারবে না"
                                        parsedOb > parsedFm -> "প্রাপ্ত নম্বর (${row.obtainedText.toBengaliDigits()}) পূর্ণমানের (${row.fullMarksText.toBengaliDigits()}) চেয়ে বেশি!"
                                        else -> null
                                    }
                                    if (rowWarning != null) {
                                        Text(
                                            text = rowWarning,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = StatusAbsentColor
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = row.subject,
                                            onValueChange = { newSubject ->
                                                if (syncSubjectNameForColumn) {
                                                    val targetColKey = rows[idx].columnKey
                                                    for (i in rows.indices) {
                                                        if (rows[i].columnKey == targetColKey) {
                                                            rows[i] = rows[i].copy(subject = newSubject)
                                                        }
                                                    }
                                                } else {
                                                    rows[idx] = rows[idx].copy(subject = newSubject)
                                                }
                                            },
                                            label = { Text("বিষয়") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1.3f)
                                        )
                                        OutlinedTextField(
                                            value = row.obtainedText,
                                            onValueChange = { rows[idx] = rows[idx].copy(obtainedText = it) },
                                            label = { Text("প্রাপ্ত") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(0.75f)
                                        )
                                        OutlinedTextField(
                                            value = row.fullMarksText,
                                            onValueChange = { newFullMarks ->
                                                if (syncFullMarksForAll) {
                                                    val targetColKey = rows[idx].columnKey
                                                    for (i in rows.indices) {
                                                        if (rows[i].columnKey == targetColKey) {
                                                            rows[i] = rows[i].copy(fullMarksText = newFullMarks)
                                                        }
                                                    }
                                                } else {
                                                    rows[idx] = rows[idx].copy(fullMarksText = newFullMarks)
                                                }
                                            },
                                            label = { Text("পূর্ণমান") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(0.75f)
                                        )
                                    }

                                    // One-tap add another subject for the exact same student
                                    if (row.selectedStudentId != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = { addManualRow(row.selectedStudentId, idx) },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.pdf_import_add_subject_for_student),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = IconRoyalBlue
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!isImeVisible) {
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
                            Switch(
                                checked = openSmsAfterSave,
                                onCheckedChange = { openSmsAfterSave = it }
                            )
                        }
                    }
                }

                PdfImportUiState.Idle -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "কিভাবে কাজ করে?",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "১. 'PDF ফাইল বাছাই করুন' চাপুন — প্রিন্টেড বা স্ক্যান করা PDF রেজাল্ট শিট নির্বাচন করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "২. সব পৃষ্ঠা থেকে সকল শিক্ষার্থী এবং প্রতিটি বিষয়ের মার্ক আলাদাভাবে পড়া হবে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "৩. প্রয়োজনে '+ আরেকটি বিষয়' বা 'বিষয় যোগ' দিয়ে একাধিক বিষয়ের মার্ক যোগ করে উপরের 'ফলাফল সংরক্ষণ করুন' বাটনে চাপুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

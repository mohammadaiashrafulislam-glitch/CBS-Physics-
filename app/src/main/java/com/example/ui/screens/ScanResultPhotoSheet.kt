package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.ai.ResultPhotoScanner
import com.example.data.ai.ScanPhotoResult
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StatusPill
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.GradeCalculator
import com.example.util.formatDecimalBn
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch
import java.io.File

private data class EditableScanRow(
    val key: Int,
    val selectedStudentId: Long?,
    val rawLabel: String,
    val subject: String,
    val obtainedText: String,
    val fullMarksText: String,
    val remarks: String,
    val included: Boolean
)

private sealed interface ScanUiState {
    data object Idle : ScanUiState
    data object Scanning : ScanUiState
    data class Success(val summaryNote: String) : ScanUiState
    data class Error(val messageBn: String) : ScanUiState
}

private fun createTempCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "result_scans").apply { mkdirs() }
    val photoFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanResultPhotoSheet(
    students: List<StudentEntity>,
    existingResults: List<ExamResultEntity>,
    defaultExamName: String,
    defaultSubject: String = AcademicConstants.subjects.first(),
    defaultFullMarks: Double = 100.0,
    onDismiss: () -> Unit,
    onSaveResults: (entries: List<ExamResultEntity>, examName: String, openSmsAfter: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lastPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var uiState by remember { mutableStateOf<ScanUiState>(ScanUiState.Idle) }

    var examName by remember { mutableStateOf(defaultExamName) }
    var examDate by remember { mutableStateOf(DateHelper.todayIso()) }
    var openSmsAfterSave by remember { mutableStateOf(false) }
    val rows = remember { mutableStateListOf<EditableScanRow>() }

    val studentLabels = remember(students) {
        students.map { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
    }
    val studentById = remember(students) { students.associateBy { it.id } }

    fun runScan(uri: Uri) {
        lastPhotoUri = uri
        uiState = ScanUiState.Scanning
        rows.clear()
        scope.launch {
            val bmp = ResultPhotoScanner.loadScaledBitmap(context, uri)
            if (bmp == null) {
                uiState = ScanUiState.Error("ছবিটি খোলা যায়নি। অন্য একটি পরিষ্কার ছবি নির্বাচন করুন।")
                return@launch
            }
            previewBitmap = bmp

            val result = ResultPhotoScanner.scanResultPhoto(
                bitmap = bmp,
                students = students,
                defaultExamName = examName.ifBlank { defaultExamName },
                defaultSubject = defaultSubject,
                defaultFullMarks = defaultFullMarks,
                defaultDateIso = examDate.ifBlank { DateHelper.todayIso() }
            )
            when (result) {
                is ScanPhotoResult.Success -> {
                    val sheet = result.sheet
                    if (sheet.examName.isNotBlank()) examName = sheet.examName
                    if (sheet.examDate.isNotBlank()) examDate = sheet.examDate
                    sheet.entries.forEachIndexed { idx, entry ->
                        val rawParts = buildList {
                            if (entry.rawStudentName.isNotBlank()) add(entry.rawStudentName)
                            if (entry.rawRollNumber.isNotBlank()) add("রোল ${entry.rawRollNumber.toBengaliDigits()}")
                            if (entry.rawClassName.isNotBlank()) add(entry.rawClassName)
                        }.joinToString(" • ").ifBlank { "অজ্ঞাত সারি #${(idx + 1).toBengaliDigits()}" }

                        val obStr = if (entry.obtainedMarks % 1.0 == 0.0) {
                            entry.obtainedMarks.toInt().toString()
                        } else {
                            entry.obtainedMarks.toString()
                        }
                        val fullStr = if (entry.fullMarks % 1.0 == 0.0) {
                            entry.fullMarks.toInt().toString()
                        } else {
                            entry.fullMarks.toString()
                        }

                        rows.add(
                            EditableScanRow(
                                key = idx,
                                selectedStudentId = entry.matchedStudentId,
                                rawLabel = rawParts,
                                subject = entry.subject,
                                obtainedText = obStr,
                                fullMarksText = fullStr,
                                remarks = entry.remarks,
                                included = entry.matchedStudentId != null
                            )
                        )
                    }
                    uiState = if (rows.isEmpty()) {
                        ScanUiState.Error(
                            sheet.summaryNote.ifBlank {
                                context.getString(R.string.scan_result_no_entries)
                            }
                        )
                    } else {
                        ScanUiState.Success(sheet.summaryNote)
                    }
                }
                is ScanPhotoResult.Error -> {
                    uiState = ScanUiState.Error(result.messageBn)
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            runScan(uri)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runScan(uri)
        }
    }

    val launchCamera: () -> Unit = {
        runCatching {
            val uri = createTempCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            uiState = ScanUiState.Error("ক্যামেরা খোলা যায়নি। গ্যালারি থেকে ছবি আপলোড করে চেষ্টা করুন।")
        }
    }

    val launchGallery: () -> Unit = {
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // Count valid rows ready to save/update
    val validEntities = remember(rows.toList(), examName, examDate, existingResults) {
        val cleanExam = examName.trim().ifBlank { defaultExamName }
        val cleanDate = examDate.trim().ifBlank { DateHelper.todayIso() }
        rows.mapNotNull { row ->
            if (!row.included) return@mapNotNull null
            val stId = row.selectedStudentId ?: return@mapNotNull null
            val sub = row.subject.trim()
            val ob = normalizeBengaliDigitsToAscii(row.obtainedText.trim()).toDoubleOrNull()
            val fm = normalizeBengaliDigitsToAscii(row.fullMarksText.trim()).toDoubleOrNull()
            if (sub.isEmpty() || ob == null || fm == null || fm <= 0.0 || ob < 0.0 || ob > fm) {
                return@mapNotNull null
            }
            val existing = existingResults.firstOrNull {
                it.studentId == stId &&
                    it.examName.equals(cleanExam, ignoreCase = true) &&
                    it.subject.equals(sub, ignoreCase = true)
            }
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
        }
    }

    var syncAllRows by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = { if (uiState !is ScanUiState.Scanning) onDismiss() },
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
                            .background(IconViolet.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = IconViolet,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.scan_result_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = stringResource(R.string.scan_result_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                IconButton(
                    onClick = { if (uiState !is ScanUiState.Scanning) onDismiss() },
                    modifier = Modifier.testTag("close_scan_result_sheet")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Pinned top Save Results button — always visible while reviewing or typing
            if (uiState is ScanUiState.Success && rows.isNotEmpty()) {
                Button(
                    onClick = {
                        if (validEntities.isNotEmpty()) {
                            val cleanExam = examName.trim().ifBlank { defaultExamName }
                            onSaveResults(validEntities, cleanExam, openSmsAfterSave)
                        }
                    },
                    enabled = validEntities.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("scan_result_save_all_top_button")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.scan_result_apply_button)} (${validEntities.size.toBengaliDigits()}টি)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Capture / Upload Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = launchCamera,
                    enabled = uiState !is ScanUiState.Scanning,
                    colors = ButtonDefaults.buttonColors(containerColor = IconViolet),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scan_result_camera_button")
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.scan_result_camera),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                OutlinedButton(
                    onClick = launchGallery,
                    enabled = uiState !is ScanUiState.Scanning,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scan_result_gallery_button")
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.scan_result_gallery),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Thumbnail preview (compact)
            val bmp = previewBitmap
            if (bmp != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(8.dp)
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "আপলোড করা ফলাফলের ছবি",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (uiState) {
                                is ScanUiState.Scanning -> stringResource(R.string.scan_result_scanning)
                                is ScanUiState.Success -> "${rows.size.toBengaliDigits()}টি ফলাফলের সারি পাওয়া গেছে"
                                is ScanUiState.Error -> "স্ক্যান সম্পন্ন হয়নি"
                                ScanUiState.Idle -> "ছবি নির্বাচিত হয়েছে"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        val note = (uiState as? ScanUiState.Success)?.summaryNote.orEmpty()
                        if (note.isNotBlank()) {
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (lastPhotoUri != null && uiState !is ScanUiState.Scanning) {
                        IconButton(
                            onClick = { lastPhotoUri?.let { runScan(it) } },
                            modifier = Modifier.testTag("scan_result_retry_icon")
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

            // State views
            when (val st = uiState) {
                is ScanUiState.Scanning -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = IconViolet.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = IconViolet,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.scan_result_scanning),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = IconViolet
                                )
                                Text(
                                    text = "নাম, রোল, বিষয় ও নম্বর মিলিয়ে দেখা হচ্ছে...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is ScanUiState.Error -> {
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
                                if (lastPhotoUri != null) {
                                    OutlinedButton(
                                        onClick = { lastPhotoUri?.let { runScan(it) } },
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Text(stringResource(R.string.scan_result_retry))
                                    }
                                }
                            }
                        }
                    }
                }

                is ScanUiState.Success -> {
                    // Exam Name + Date header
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
                                .testTag("scan_result_exam_name_input")
                        )
                        OutlinedTextField(
                            value = examDate,
                            onValueChange = { examDate = it },
                            label = { Text(stringResource(R.string.field_exam_date)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scan_result_exam_date_input")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IconViolet.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "বিষয় অনুযায়ী পূর্ণমান ও নাম সব শিক্ষার্থীর একসাথে বদলাবে",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = syncAllRows,
                            onCheckedChange = { syncAllRows = it },
                            modifier = Modifier.testTag("scan_sync_all_switch")
                        )
                    }

                    // Editable list of extracted results
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 120.dp, max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(rows, key = { _, item -> item.key }) { idx, row ->
                            val cleanExam = examName.trim().ifBlank { defaultExamName }
                            val isExistingUpdate = row.selectedStudentId != null &&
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
                                        if (row.selectedStudentId == null && row.included) {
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "ছবিতে: ${row.rawLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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
                                    }

                                    DropdownSelectorField(
                                        label = stringResource(R.string.scan_result_pick_student),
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

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = row.subject,
                                            onValueChange = { newSubject ->
                                                if (syncAllRows) {
                                                    val oldSubject = rows[idx].subject.trim()
                                                    for (i in rows.indices) {
                                                        if (rows[i].subject.trim().equals(oldSubject, ignoreCase = true)) {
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
                                                if (syncAllRows) {
                                                    val targetSubject = rows[idx].subject.trim()
                                                    for (i in rows.indices) {
                                                        if (rows[i].subject.trim().equals(targetSubject, ignoreCase = true)) {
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
                                }
                            }
                        }
                    }

                    // Toggle to open Daily Result SMS right after saving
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

                    Button(
                        onClick = {
                            if (validEntities.isNotEmpty()) {
                                val cleanExam = examName.trim().ifBlank { defaultExamName }
                                onSaveResults(validEntities, cleanExam, openSmsAfterSave)
                            }
                        },
                        enabled = validEntities.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("scan_result_save_all_button")
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.scan_result_apply_button)} (${validEntities.size.toBengaliDigits()}টি)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                ScanUiState.Idle -> {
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
                                text = "১. খাতার পাতা, মার্কশিট বা প্রিন্টেড রেজাল্ট তালিকার পরিষ্কার ছবি তুলুন বা আপলোড করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "২. AI বাংলা ও ইংরেজি অঙ্ক পড়ে শিক্ষার্থীর নাম ও রোলের সাথে মিলিয়ে নেবে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "৩. আগে ফলাফল থাকলে সেটি স্বয়ংক্রিয়ভাবে আপডেট হবে, না থাকলে নতুন যোগ হবে।",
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

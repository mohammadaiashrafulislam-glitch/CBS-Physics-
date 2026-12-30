package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.util.ResultSheetExportHelper
import com.example.util.toBengaliDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultSheetExportSheet(
    students: List<StudentEntity>,
    allResults: List<ExamResultEntity>,
    filteredResults: List<ExamResultEntity>,
    examLabel: String,
    classLabel: String?,
    subjectFilter: String?,
    isCombinedCurrently: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var exportAllExams by remember {
        mutableStateOf(isCombinedCurrently || filteredResults.isEmpty())
    }
    var isWorking by remember { mutableStateOf(false) }

    val table = remember(
        exportAllExams,
        students,
        allResults,
        filteredResults,
        examLabel,
        classLabel,
        subjectFilter,
        isCombinedCurrently
    ) {
        if (exportAllExams) {
            ResultSheetExportHelper.buildTable(
                students = students,
                results = allResults,
                examLabel = "সকল পরীক্ষা",
                classLabel = null,
                subjectFilter = null,
                isCombinedAllExams = true
            )
        } else {
            ResultSheetExportHelper.buildTable(
                students = students,
                results = filteredResults,
                examLabel = examLabel,
                classLabel = classLabel,
                subjectFilter = subjectFilter,
                isCombinedAllExams = isCombinedCurrently
            )
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        scope.launch {
            val csv = ResultSheetExportHelper.buildMatrixResultsCsv(table)
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("ফাইল তৈরি করা যায়নি")
                }
            }
            isWorking = false
            saved.onSuccess {
                Toast.makeText(
                    context,
                    "Google Sheet (CSV) ফাইল সংরক্ষিত হয়েছে",
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.localizedMessage ?: context.getString(R.string.export_failed),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IconGreen.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TableChart,
                        contentDescription = null,
                        tint = IconGreen,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.export_print_sheet_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = stringResource(R.string.export_print_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Scope selection
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !exportAllExams,
                    onClick = { exportAllExams = false },
                    label = {
                        Text(
                            text = if (isCombinedCurrently) "বর্তমান তালিকা" else "নির্বাচিত ফিল্টার",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (!exportAllExams) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_scope_filtered_chip")
                )
                FilterChip(
                    selected = exportAllExams,
                    onClick = { exportAllExams = true },
                    label = {
                        Text(
                            text = "সকল পরীক্ষার সব ফলাফল",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (exportAllExams) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IconViolet,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_scope_all_chip")
                )
            }

            // Live summary preview card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = table.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = table.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "শিক্ষার্থী: ${table.rows.size.toBengaliDigits()} জন",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "কলাম: ${table.columns.size.toBengaliDigits()}টি",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "মোট নম্বর: ${table.resultEntryCount.toBengaliDigits()}টি",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // 1. Direct Print / Save as PDF (Android PrintManager)
            Button(
                onClick = {
                    if (table.rows.isEmpty()) return@Button
                    val html = ResultSheetExportHelper.buildPrintableResultsHtml(table)
                    val isLandscape = table.columns.size >= 4
                    val result = ResultSheetExportHelper.printResultsHtml(
                        context = context,
                        htmlContent = html,
                        jobTitle = "CBS_Physics_Results_${if (exportAllExams) "All" else "Sheet"}",
                        isLandscape = isLandscape
                    )
                    result.onFailure {
                        Toast.makeText(
                            context,
                            "প্রিন্ট সার্ভিস চালু করা যায়নি",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                enabled = !isWorking && table.rows.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = IconRoyalBlue,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("print_results_sheet_button")
            ) {
                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.print_results_pdf_button),
                    fontWeight = FontWeight.Bold
                )
            }

            // 2. Share CSV directly to Google Sheets / Drive
            Button(
                onClick = {
                    if (table.rows.isEmpty()) return@Button
                    isWorking = true
                    scope.launch {
                        val csv = ResultSheetExportHelper.buildMatrixResultsCsv(table)
                        val fileName = ResultSheetExportHelper.suggestedCsvFileName(exportAllExams)
                        val res = ResultSheetExportHelper.shareResultsCsvToGoogleSheet(
                            context = context,
                            csvContent = csv,
                            rawFileName = fileName
                        )
                        isWorking = false
                        res.onFailure {
                            Toast.makeText(
                                context,
                                "Google Sheet শেয়ার করা যায়নি",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                enabled = !isWorking && table.rows.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = IconGreen,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("share_results_gsheet_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.share_google_sheet_button),
                    fontWeight = FontWeight.Bold
                )
            }

            // 3. Save CSV to phone storage (SAF — zero storage permissions)
            OutlinedButton(
                onClick = {
                    if (table.rows.isEmpty()) return@OutlinedButton
                    saveCsvLauncher.launch(
                        ResultSheetExportHelper.suggestedCsvFileName(exportAllExams)
                    )
                },
                enabled = !isWorking && table.rows.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_results_csv_button")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.save_google_sheet_csv_button),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "টিপস: Google Sheets বা Excel-এ CSV ফাইল খুলে প্রিন্ট করতে পারবেন, অথবা সরাসরি 'প্রিন্ট করুন / PDF সেভ' চেপে A4 পেপারে প্রিন্ট বা PDF বানাতে পারবেন।",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

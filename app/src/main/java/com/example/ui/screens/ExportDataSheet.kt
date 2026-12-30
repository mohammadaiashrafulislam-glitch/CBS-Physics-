package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.PathshalaUiState
import com.example.ui.components.ShareHelper
import com.example.ui.theme.StatusPresentColor
import com.example.util.DateHelper
import com.example.util.ExportGenerator
import com.example.util.ExportOption
import com.example.util.shareSummaryReportText
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportDataSheet(
    state: PathshalaUiState,
    onMessage: (String) -> Unit,
    onRestoreBackupJson: (String, (Boolean, String) -> Unit) -> Unit,
    onRestoreCloudPayload: (com.example.util.FullBackupPayload, (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(false, "") },
    onLockApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pendingOption by remember { mutableStateOf<ExportOption?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val option = pendingOption
        pendingOption = null
        if (uri == null || option == null) return@rememberLauncherForActivityResult

        isSaving = true
        scope.launch {
            val content = ExportGenerator.generateContent(option, state)
            val result = ExportGenerator.writeTextToUri(context, uri, content)
            isSaving = false
            result.onSuccess {
                onMessage("${option.titleBn} সফলভাবে ডাউনলোড হয়েছে")
            }.onFailure {
                onMessage(context.getString(R.string.export_failed))
            }
        }
    }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isSaving = true
        scope.launch {
            val readResult = ExportGenerator.readTextFromUri(context, uri)
            val jsonText = readResult.getOrElse { err ->
                isSaving = false
                onMessage(err.message ?: "ব্যাকআপ ফাইলটি পড়া যায়নি")
                return@launch
            }
            onRestoreBackupJson(jsonText) { _, _ ->
                isSaving = false
            }
        }
    }

    val startExport: (ExportOption) -> Unit = { option ->
        pendingOption = option
        saveFileLauncher.launch(option.suggestedFileName())
    }

    val totalRecords = state.students.size + state.attendance.size +
        state.results.size + state.payments.size + state.applications.size +
        state.examSchedules.size + state.classRoutines.size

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.export_sheet_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.export_helper_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                }
            }

            Spacer(Modifier.height(2.dp))

            FirebaseCloudSyncCard(
                state = state,
                isParentBusy = isSaving,
                onRestoreCloudPayload = onRestoreCloudPayload,
                onMessage = onMessage
            )

            Spacer(Modifier.height(4.dp))

            AutoBackupSectionCard(
                state = state,
                isParentBusy = isSaving,
                onRestoreBackupJson = onRestoreBackupJson,
                onMessage = onMessage
            )

            Spacer(Modifier.height(4.dp))

            DriveBackupSectionCard(
                isBusy = isSaving,
                onSendToDrive = {
                    isSaving = true
                    scope.launch {
                        val content = ExportGenerator.buildFullBackupJson(state)
                        val result = ExportGenerator.shareBackupFileToDrive(context, content)
                        isSaving = false
                        result.onFailure {
                            onMessage(context.getString(R.string.drive_share_failed))
                        }
                    }
                },
                onRestoreBackup = {
                    restoreFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onMessage = onMessage
            )

            Spacer(Modifier.height(4.dp))

            AppTimeoutSettingsCard()

            Spacer(Modifier.height(4.dp))

            ExportRowCard(
                option = ExportOption.FULL_JSON,
                icon = Icons.Outlined.DataObject,
                countText = "মোট ${totalRecords.toBengaliDigits()}টি রেকর্ড",
                accentColor = MaterialTheme.colorScheme.primary,
                enabled = !isSaving,
                onClick = { startExport(ExportOption.FULL_JSON) },
                testTag = "export_full_json"
            )

            ExportRowCard(
                option = ExportOption.STUDENTS_CSV,
                icon = Icons.Outlined.Groups,
                countText = "${state.students.size.toBengaliDigits()} জন শিক্ষার্থী",
                accentColor = StatusPresentColor,
                enabled = !isSaving && state.students.isNotEmpty(),
                onClick = { startExport(ExportOption.STUDENTS_CSV) },
                testTag = "export_students_csv"
            )

            ExportRowCard(
                option = ExportOption.ATTENDANCE_CSV,
                icon = Icons.Outlined.FactCheck,
                countText = "${state.attendance.size.toBengaliDigits()}টি রেকর্ড",
                accentColor = MaterialTheme.colorScheme.primary,
                enabled = !isSaving && state.attendance.isNotEmpty(),
                onClick = { startExport(ExportOption.ATTENDANCE_CSV) },
                testTag = "export_attendance_csv"
            )

            ExportRowCard(
                option = ExportOption.RESULTS_CSV,
                icon = Icons.Outlined.Grade,
                countText = "${state.results.size.toBengaliDigits()}টি নম্বর",
                accentColor = MaterialTheme.colorScheme.tertiary,
                enabled = !isSaving && state.results.isNotEmpty(),
                onClick = { startExport(ExportOption.RESULTS_CSV) },
                testTag = "export_results_csv"
            )

            ExportRowCard(
                option = ExportOption.FEES_CSV,
                icon = Icons.Outlined.AccountBalanceWallet,
                countText = "${state.payments.size.toBengaliDigits()}টি রসিদ",
                accentColor = MaterialTheme.colorScheme.secondary,
                enabled = !isSaving && state.payments.isNotEmpty(),
                onClick = { startExport(ExportOption.FEES_CSV) },
                testTag = "export_fees_csv"
            )

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    val today = DateHelper.todayIso()
                    val (y, m) = DateHelper.currentYearMonth()
                    val presentToday = state.attendance.count { it.date == today && it.status == "PRESENT" }
                    val absentToday = state.attendance.count { it.date == today && it.status == "ABSENT" }
                    val expected = state.students.sumOf { it.monthlyFee }
                    val collected = state.payments.filter { it.year == y && it.month == m }.sumOf { it.amountPaid }
                    val text = shareSummaryReportText(
                        totalStudents = state.students.size,
                        presentToday = presentToday,
                        absentToday = absentToday,
                        year = y,
                        month = m,
                        expectedFee = expected,
                        collectedFee = collected
                    )
                    ShareHelper.shareText(context, "CBS Physics সারসংক্ষেপ", text)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_share_summary")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.export_share_summary))
            }

            Spacer(Modifier.height(4.dp))
            AccountSecuritySectionCard(
                onLockApp = {
                    onDismiss()
                    onLockApp()
                },
                onMessage = onMessage
            )

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ExportRowCard(
    option: ExportOption,
    icon: ImageVector,
    countText: String,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        tonalElevation = if (enabled) 1.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 0.7f else 0.35f),
                RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = if (enabled) 0.14f else 0.06f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accentColor else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.titleBn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${option.subtitleBn} • $countText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = stringResource(R.string.action_download),
                tint = if (enabled) accentColor else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.PathshalaUiState
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import androidx.compose.material3.ButtonDefaults
import com.example.ui.theme.IconGreen
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AutoBackupInterval
import com.example.util.AutoBackupManager
import com.example.util.ExportGenerator
import kotlinx.coroutines.launch

@Composable
fun AutoBackupSectionCard(
    state: PathshalaUiState,
    isParentBusy: Boolean,
    onRestoreBackupJson: (String, (Boolean, String) -> Unit) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var backupState by remember { mutableStateOf(AutoBackupManager.loadState(context)) }
    var scriptUrlInput by remember { mutableStateOf(backupState.appsScriptUrl) }
    var scriptUrlError by remember { mutableStateOf<String?>(null) }
    var showCloudSteps by remember { mutableStateOf(!backupState.hasDriveScriptTarget) }
    var isRunning by remember { mutableStateOf(false) }

    val runBackupNow: (Boolean) -> Unit = { force ->
        isRunning = true
        scope.launch {
            val json = ExportGenerator.buildFullBackupJson(state, includeTimestamp = false)
            val result = AutoBackupManager.runAutoBackup(context, json, force = force)
            isRunning = false
            backupState = AutoBackupManager.loadState(context)
            if (result.success) {
                AutoBackupManager.schedulePeriodicBackup(context)
            }
            onMessage(result.messageBn)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        AutoBackupManager.saveFolderTreeUri(context, uri)
        backupState = AutoBackupManager.loadState(context)
        runBackupNow(true)
    }

    val busy = isParentBusy || isRunning
    val isFullyActive = backupState.enabled && backupState.hasAnyAutoTarget

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isFullyActive) 1.5.dp else 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (isFullyActive) 0.55f else 0.35f),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Live Status + Master Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isFullyActive) StatusPaidBgLight
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        )
                ) {
                    Icon(
                        imageVector = if (isFullyActive) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                        contentDescription = null,
                        tint = if (isFullyActive) StatusPresentColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auto_backup_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = when {
                                isFullyActive -> "চালু ✓"
                                backupState.enabled -> "সেটআপ বাকি"
                                else -> "বন্ধ"
                            },
                            containerColor = when {
                                isFullyActive -> StatusPaidBgLight
                                backupState.enabled -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when {
                                isFullyActive -> StatusPresentColor
                                backupState.enabled -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Text(
                        text = "সর্বশেষ: ${AutoBackupManager.formatTimestampBn(backupState.lastBackupAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = backupState.enabled,
                    onCheckedChange = { checked ->
                        AutoBackupManager.setEnabled(context, checked)
                        backupState = AutoBackupManager.loadState(context)
                        onMessage(
                            if (checked) "অটো ব্যাকআপ চালু হয়েছে"
                            else "অটো ব্যাকআপ সাময়িক বন্ধ করা হয়েছে"
                        )
                    },
                    modifier = Modifier.testTag("auto_backup_switch")
                )
            }

            // Simple status result strip
            if (backupState.lastBackupStatus.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (backupState.lastBackupSuccess) StatusPaidBgLight else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = backupState.lastBackupStatus,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (backupState.lastBackupSuccess) StatusPresentColor else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            // Frequency selector (only meaningful when enabled)
            if (backupState.enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "কত পর পর অটো ব্যাকআপ নেবে:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutoBackupInterval.entries.forEach { interval ->
                            FilterChip(
                                selected = backupState.interval == interval,
                                onClick = {
                                    AutoBackupManager.setInterval(context, interval)
                                    backupState = AutoBackupManager.loadState(context)
                                    onMessage("অটো ব্যাকআপ সময়: ${interval.labelBn}")
                                },
                                label = { Text(interval.labelBn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("auto_backup_interval_${interval.key}")
                            )
                        }
                    }
                }
            }

            // Instant Backup + Restore Buttons (when any auto target connected)
            if (backupState.hasAnyAutoTarget) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { runBackupNow(true) },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auto_backup_run_now_btn")
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(stringResource(R.string.auto_backup_run_now), maxLines = 1)
                    }

                    if (backupState.hasDriveScriptTarget) {
                        FilledTonalButton(
                            onClick = {
                                isRunning = true
                                scope.launch {
                                    val fetched = AutoBackupManager.fetchLatestFromAppsScript(backupState.appsScriptUrl)
                                    val jsonText = fetched.getOrElse { err ->
                                        isRunning = false
                                        onMessage(err.message ?: "Google Drive থেকে তথ্য আনা যায়নি")
                                        return@launch
                                    }
                                    onRestoreBackupJson(jsonText) { _, _ ->
                                        isRunning = false
                                    }
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("auto_backup_restore_cloud_btn")
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.auto_backup_restore_cloud), maxLines = 1)
                        }
                    }
                }

                if (backupState.hasDriveScriptTarget && backupState.appsScriptUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val shareMessage = buildString {
                                appendLine("CBS Physics — শিক্ষার্থী লগইন লিংক")
                                appendLine()
                                appendLine("নিজের ফোনে রেজাল্ট, উপস্থিতি ও ফি দেখতে:")
                                appendLine("১. এই মেসেজটি কপি করুন।")
                                appendLine("২. CBS Physics অ্যাপ খুলে 'শিক্ষার্থী' ট্যাবে যান।")
                                appendLine("৩. নিচের Drive লিংক বক্সে Paste (পেস্ট) বাটনে চাপ দিন।")
                                appendLine("৪. আপনার আইডি/রোল ও যাচাইয়ের সংখ্যা দিয়ে 'আমার তথ্য দেখুন' চাপুন।")
                                appendLine()
                                appendLine("লিংক: ${backupState.appsScriptUrl}")
                            }.trim()
                            ShareHelper.shareText(
                                context = context,
                                title = "শিক্ষার্থীদের লগইন লিংক পাঠান",
                                content = shareMessage
                            )
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = IconGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auto_backup_share_student_link_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Chat,
                            contentDescription = null,
                            tint = IconGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "সব শিক্ষার্থীকে লগইন লিংক পাঠান",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            // Option 1: Built-in Zero-Setup Phone Google Backup
            SimpleStepCard(
                stepNumber = "১",
                title = "ফোনের Google Backup (সহজতম)",
                subtitle = "চালু রাখলে অ্যাপ বন্ধ বা ডিলিট হলেও সব তথ্য আপনার জিমেইল ড্রাইভে অটো সেভ থাকে।",
                done = false
            ) {
                TextButton(
                    onClick = { AutoBackupManager.openAndroidBackupSettings(context) },
                    modifier = Modifier.testTag("auto_backup_system_settings_btn")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.auto_backup_open_system_settings))
                }
            }

            // Option 2: 1-Tap Local / Synced Folder Auto Save
            SimpleStepCard(
                stepNumber = "২",
                title = "ফোল্ডারে অটো সেভ (১ ট্যাপ)",
                subtitle = if (backupState.hasFolderTarget) {
                    "সংযুক্ত আছে — ইন্টারনেট ছাড়াই প্রতিটি পরিবর্তনে ফাইল আপডেট হবে।"
                } else {
                    "একবার ফোল্ডার বাছাই করলে নিজে নিজেই ব্যাকআপ ফাইল সেভ ও আপডেট হবে।"
                },
                done = backupState.hasFolderTarget
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { folderPicker.launch(null) },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auto_backup_pick_folder_btn")
                    ) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (backupState.hasFolderTarget) {
                                "ফোল্ডার পরিবর্তন"
                            } else {
                                stringResource(R.string.auto_backup_pick_folder)
                            },
                            maxLines = 1
                        )
                    }
                    if (backupState.hasFolderTarget) {
                        IconButton(
                            onClick = {
                                AutoBackupManager.saveFolderTreeUri(context, null)
                                backupState = AutoBackupManager.loadState(context)
                                onMessage("অটো ব্যাকআপ ফোল্ডার বাদ দেওয়া হয়েছে")
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOff,
                                contentDescription = "ফোল্ডার বাদ দিন",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Option 3: Direct Google Drive Cloud Auto Sync (3 simple steps)
            SimpleStepCard(
                stepNumber = "৩",
                title = "সরাসরি Google Drive অটো সিংক",
                subtitle = if (backupState.hasDriveScriptTarget) {
                    "সংযুক্ত আছে — প্রতিবার তথ্য বদলালে ও ইন্টারনেট পেলেই নিজে নিজে Drive-এ আপলোড হবে।"
                } else {
                    "মাত্র ৩ ধাপে নিজের Google Drive লিংক যুক্ত করলে অন্য ফোনেও রিস্টোর করতে পারবেন।"
                },
                done = backupState.hasDriveScriptTarget
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCloudSteps = !showCloudSteps }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (backupState.hasDriveScriptTarget) {
                            "লিংক দেখুন / পরিবর্তন করুন"
                        } else {
                            "সহজ ৩ ধাপ দেখুন"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = if (showCloudSteps) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                AnimatedVisibility(visible = showCloudSteps) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    ShareHelper.copyToClipboard(
                                        context,
                                        "CBS Physics Auto Backup Code",
                                        AutoBackupManager.APPS_SCRIPT_TEMPLATE
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("১. কোড কপি", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { AutoBackupManager.openAppsScriptPortal(context) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("২. লিংক নিন", maxLines = 1)
                            }
                        }

                        Text(
                            text = "script.google.com খুলে কোড পেস্ট করুন → Deploy → New deployment → Web app (Access: Anyone) দিয়ে পাওয়া https:// লিংকটি নিচে বসান।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = scriptUrlInput,
                            onValueChange = {
                                scriptUrlInput = it
                                scriptUrlError = null
                            },
                            label = { Text("৩. Google Drive লিংক (HTTPS)") },
                            placeholder = { Text(stringResource(R.string.auto_backup_script_hint)) },
                            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                            isError = scriptUrlError != null,
                            supportingText = scriptUrlError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auto_backup_script_url_input")
                        )

                        Button(
                            onClick = {
                                val res = AutoBackupManager.saveAppsScriptUrl(context, scriptUrlInput)
                                res.onSuccess { saved ->
                                    scriptUrlInput = saved
                                    scriptUrlError = null
                                    backupState = AutoBackupManager.loadState(context)
                                    if (saved.isBlank()) {
                                        onMessage("Google Drive লিংক মুছে ফেলা হয়েছে")
                                    } else {
                                        showCloudSteps = false
                                        runBackupNow(true)
                                    }
                                }.onFailure { err ->
                                    scriptUrlError = err.message
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auto_backup_save_script_btn")
                        ) {
                            Text(
                                if (scriptUrlInput.isBlank() && backupState.hasDriveScriptTarget) {
                                    "লিংক মুছুন"
                                } else {
                                    "সেভ ও অটো ব্যাকআপ চালু করুন"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleStepCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    done: Boolean,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (done) StatusPresentColor.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (done) StatusPaidBgLight
                            else MaterialTheme.colorScheme.primaryContainer
                        )
                ) {
                    if (done) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = StatusPresentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(
                            text = stepNumber,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

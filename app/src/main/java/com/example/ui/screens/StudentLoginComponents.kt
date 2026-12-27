package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.TeacherContactCard
import com.example.util.AutoBackupManager
import com.example.util.ExportGenerator
import com.example.util.FullBackupPayload
import com.example.util.StudentLookupResult
import com.example.util.displayStudentId
import com.example.util.findStudentForLogin
import com.example.util.toBengaliDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object StudentPortalLocalStore {
    private const val PREFS_NAME = "cbs_physics_student_portal_prefs"
    private const val KEY_DRIVE_URL = "student_portal_drive_url"
    private const val KEY_SOURCE_LABEL = "student_portal_source_label"
    private const val CACHE_FILE = "student_portal_cache.json"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDriveUrl(context: Context): String =
        prefs(context).getString(KEY_DRIVE_URL, "").orEmpty()

    fun getSourceLabel(context: Context): String =
        prefs(context).getString(KEY_SOURCE_LABEL, "").orEmpty()

    fun saveCachedPayloadJson(
        context: Context,
        jsonText: String,
        sourceLabel: String,
        driveUrl: String? = null
    ) {
        val file = File(context.applicationContext.filesDir, CACHE_FILE)
        file.writeText(jsonText, Charsets.UTF_8)
        val edit = prefs(context).edit().putString(KEY_SOURCE_LABEL, sourceLabel)
        if (driveUrl != null) edit.putString(KEY_DRIVE_URL, driveUrl.trim())
        edit.apply()
    }

    fun loadCachedPayloadJson(context: Context): String? {
        val file = File(context.applicationContext.filesDir, CACHE_FILE)
        if (!file.exists()) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun clearCachedPayload(context: Context) {
        runCatching { File(context.applicationContext.filesDir, CACHE_FILE).delete() }
        prefs(context).edit().remove(KEY_SOURCE_LABEL).apply()
    }
}

@Composable
fun StudentIdLoginForm(
    localPayload: FullBackupPayload?,
    isDataLoaded: Boolean = true,
    incomingVersion: Int = 0,
    incomingStudentNotice: String? = null,
    incomingPrefillId: String? = null,
    onStudentAuthenticated: (StudentPortalSession) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var idText by remember { mutableStateOf(incomingPrefillId.orEmpty()) }
    var verifyText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(incomingStudentNotice) }
    var isSyncing by remember { mutableStateOf(false) }

    var driveUrl by remember {
        mutableStateOf(
            StudentPortalLocalStore.getDriveUrl(context)
                .ifBlank { AutoBackupManager.loadState(context).appsScriptUrl }
        )
    }
    var externalPayload by remember(incomingVersion) {
        mutableStateOf<FullBackupPayload?>(
            StudentPortalLocalStore.loadCachedPayloadJson(context)?.let {
                ExportGenerator.parseFullBackupJson(it).getOrNull()
            }
        )
    }
    var externalSourceLabel by remember(incomingVersion) {
        mutableStateOf(
            StudentPortalLocalStore.getSourceLabel(context).ifBlank { "শিক্ষার্থী কার্ড" }
        )
    }

    LaunchedEffect(incomingVersion, incomingStudentNotice, incomingPrefillId) {
        if (!incomingStudentNotice.isNullOrBlank()) {
            statusMsg = incomingStudentNotice
            errorMsg = null
        }
        if (!incomingPrefillId.isNullOrBlank()) {
            idText = incomingPrefillId
        }
    }

    val localStudentCount = localPayload?.students?.size ?: 0
    val externalStudentCount = externalPayload?.students?.size ?: 0
    val hasAnyData = localStudentCount > 0 || externalStudentCount > 0

    // Auto-open sync options whenever this device has no student records yet
    var showSyncOptions by remember(hasAnyData, isDataLoaded) {
        mutableStateOf(isDataLoaded && !hasAnyData)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isSyncing = true
        errorMsg = null
        statusMsg = null
        scope.launch {
            val readResult = ExportGenerator.readTextFromUri(context, uri)
            val text = readResult.getOrNull()
            if (text == null) {
                isSyncing = false
                errorMsg = readResult.exceptionOrNull()?.message ?: "ফাইলটি পড়া যায়নি।"
                return@launch
            }
            val parsed = withContext(Dispatchers.Default) {
                ExportGenerator.parseFullBackupJson(text)
            }
            isSyncing = false
            parsed.onSuccess { payload ->
                if (payload.students.isEmpty()) {
                    errorMsg = "এই কার্ডে কোনো শিক্ষার্থীর তথ্য পাওয়া যায়নি।"
                } else {
                    withContext(Dispatchers.IO) {
                        StudentPortalLocalStore.saveCachedPayloadJson(
                            context = context,
                            jsonText = text,
                            sourceLabel = "শিক্ষার্থী কার্ড"
                        )
                    }
                    externalPayload = payload
                    externalSourceLabel = "শিক্ষার্থী কার্ড"
                    if (payload.students.size == 1) {
                        val single = payload.students.first()
                        idText = single.displayStudentId()
                        onStudentAuthenticated(
                            StudentPortalSession(
                                student = single,
                                attendance = payload.attendance,
                                results = payload.results,
                                payments = payload.payments,
                                examSchedules = payload.examSchedules,
                                classRoutines = payload.classRoutines,
                                sourceLabelBn = "শিক্ষার্থী কার্ড",
                                refreshDriveUrl = driveUrl.trim().takeIf { AutoBackupManager.isValidHttpsUrl(it) }
                            )
                        )
                    } else {
                        statusMsg = "শিক্ষার্থীদের তালিকা লোড হয়েছে (${payload.students.size.toBengaliDigits()} জন)। এখন আপনার আইডি/রোল ও মোবাইলের শেষ ৪ সংখ্যা দিয়ে লগইন করুন।"
                    }
                }
            }.onFailure { err ->
                errorMsg = err.message ?: "এটি সঠিক CBS Physics শিক্ষার্থী কার্ড নয়।"
            }
        }
    }

    val handleStudentLogin: () -> Unit = login@{
        focusManager.clearFocus()
        errorMsg = null
        statusMsg = null

        val cleanId = idText.trim()
        val cleanVerify = verifyText.trim()
        if (cleanId.isEmpty()) {
            errorMsg = context.getString(R.string.student_login_error_id)
            return@login
        }
        if (cleanVerify.isEmpty()) {
            errorMsg = context.getString(R.string.student_login_error_verify)
            return@login
        }

        // Prefer fresh on-device Room DB when available, then imported student card / Drive snapshot
        val candidateSources = buildList<Triple<FullBackupPayload, String, String?>> {
            if (localPayload != null && localPayload.students.isNotEmpty()) {
                add(Triple(localPayload, "এই ডিভাইস", null))
            }
            if (externalPayload != null && externalPayload!!.students.isNotEmpty()) {
                val url = driveUrl.trim().takeIf {
                    externalSourceLabel == "Drive সিঙ্ক" && AutoBackupManager.isValidHttpsUrl(it)
                }
                add(Triple(externalPayload!!, externalSourceLabel, url))
            }
        }

        if (candidateSources.isEmpty()) {
            errorMsg = context.getString(R.string.student_login_error_no_data)
            showSyncOptions = true
            return@login
        }

        var sawVerificationMismatch = false
        for ((payload, label, refreshUrl) in candidateSources) {
            when (val result = findStudentForLogin(payload.students, cleanId, cleanVerify)) {
                is StudentLookupResult.Matched -> {
                    onStudentAuthenticated(
                        StudentPortalSession(
                            student = result.student,
                            attendance = payload.attendance,
                            results = payload.results,
                            payments = payload.payments,
                            examSchedules = payload.examSchedules,
                            classRoutines = payload.classRoutines,
                            sourceLabelBn = label,
                            refreshDriveUrl = refreshUrl
                        )
                    )
                    return@login
                }
                StudentLookupResult.VerificationFailed -> sawVerificationMismatch = true
                StudentLookupResult.NotFound -> Unit
            }
        }

        errorMsg = if (sawVerificationMismatch) {
            context.getString(R.string.student_login_error_verify_mismatch)
        } else {
            context.getString(R.string.student_login_error_not_found)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.student_login_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.student_login_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Clear live readiness indicator so students immediately know if data is available on this phone
        if (isDataLoaded) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasAnyData) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (hasAnyData) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                        contentDescription = null,
                        tint = if (hasAnyData) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            localStudentCount > 0 ->
                                "এই ফোনে ${localStudentCount.toBengaliDigits()} জন শিক্ষার্থীর তথ্য প্রস্তুত আছে।"
                            externalStudentCount > 0 ->
                                "$externalSourceLabel থেকে ${externalStudentCount.toBengaliDigits()} জন শিক্ষার্থীর তথ্য লোড আছে।"
                            else ->
                                "এই ফোনে এখনও আপনার কোনো তথ্য লোড হয়নি — নিচ থেকে শিক্ষার্থী কার্ড বা Drive লিংক যোগ করুন।"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (hasAnyData) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = idText,
            onValueChange = {
                idText = it
                errorMsg = null
            },
            label = { Text(stringResource(R.string.student_id_label)) },
            placeholder = { Text("CBS-0001 / রোল / 017...") },
            leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_login_id_input")
        )

        OutlinedTextField(
            value = verifyText,
            onValueChange = {
                verifyText = it
                errorMsg = null
            },
            label = { Text(stringResource(R.string.student_verify_label)) },
            placeholder = { Text("রোল অথবা শেষ ৪+ সংখ্যা") },
            leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { handleStudentLogin() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_login_verify_input")
        )

        if (!statusMsg.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        Button(
            onClick = handleStudentLogin,
            enabled = !isSyncing,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("student_login_submit_button")
        ) {
            Text(
                text = stringResource(R.string.student_login_button),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        val activeExt = externalPayload
        if (activeExt != null && activeExt.students.isNotEmpty()) {
            if (activeExt.students.size == 1) {
                val single = activeExt.students.first()
                OutlinedButton(
                    onClick = {
                        onStudentAuthenticated(
                            StudentPortalSession(
                                student = single,
                                attendance = activeExt.attendance,
                                results = activeExt.results,
                                payments = activeExt.payments,
                                examSchedules = activeExt.examSchedules,
                                classRoutines = activeExt.classRoutines,
                                sourceLabelBn = externalSourceLabel,
                                refreshDriveUrl = driveUrl.trim().takeIf {
                                    externalSourceLabel == "Drive সিঙ্ক" && AutoBackupManager.isValidHttpsUrl(it)
                                }
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("student_open_saved_card_button")
                ) {
                    Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${stringResource(R.string.student_portal_open_saved_card)} (${single.fullName})")
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeExt.students.size == 1) {
                            "${activeExt.students.first().fullName} (${activeExt.students.first().displayStudentId()}) সংরক্ষিত আছে"
                        } else {
                            "$externalSourceLabel (${activeExt.students.size.toBengaliDigits()} জন শিক্ষার্থী লোড আছে)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            StudentPortalLocalStore.clearCachedPayload(context)
                            externalPayload = null
                            statusMsg = null
                        }
                    ) {
                        Text("মুছুন", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        TextButton(
            onClick = { showSyncOptions = !showSyncOptions },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_sync_toggle_button")
        ) {
            Icon(
                imageVector = if (showSyncOptions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.student_sync_section_title))
        }

        AnimatedVisibility(visible = showSyncOptions) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.student_sync_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/json", "*/*")) },
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("student_sync_pick_file_button")
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.student_sync_pick_file))
                }

                OutlinedTextField(
                    value = driveUrl,
                    onValueChange = { driveUrl = it },
                    label = { Text(stringResource(R.string.student_sync_drive_label)) },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_sync_drive_input")
                )

                OutlinedButton(
                    onClick = {
                        val trimmed = driveUrl.trim()
                        if (!AutoBackupManager.isValidHttpsUrl(trimmed)) {
                            errorMsg = "সঠিক https:// Google Drive Apps Script লিংক দিন।"
                            return@OutlinedButton
                        }
                        isSyncing = true
                        errorMsg = null
                        statusMsg = null
                        scope.launch {
                            val fetchRes = AutoBackupManager.fetchLatestFromAppsScript(trimmed)
                            val text = fetchRes.getOrNull()
                            if (text == null) {
                                isSyncing = false
                                errorMsg = fetchRes.exceptionOrNull()?.message ?: "Drive থেকে তথ্য আনা যায়নি।"
                                return@launch
                            }
                            val parsed = withContext(Dispatchers.Default) {
                                ExportGenerator.parseFullBackupJson(text)
                            }
                            isSyncing = false
                            parsed.onSuccess { payload ->
                                if (payload.students.isEmpty()) {
                                    errorMsg = "Drive-এ কোনো শিক্ষার্থীর তথ্য পাওয়া যায়নি।"
                                } else {
                                    withContext(Dispatchers.IO) {
                                        StudentPortalLocalStore.saveCachedPayloadJson(
                                            context = context,
                                            jsonText = text,
                                            sourceLabel = "Drive সিঙ্ক",
                                            driveUrl = trimmed
                                        )
                                    }
                                    externalPayload = payload
                                    externalSourceLabel = "Drive সিঙ্ক"
                                    statusMsg = "Drive থেকে ${payload.students.size.toBengaliDigits()} জন শিক্ষার্থীর তথ্য লোড হয়েছে। এখন আপনার আইডি/রোল ও মোবাইলের শেষ ৪ সংখ্যা দিয়ে লগইন করুন।"
                                }
                            }.onFailure { err ->
                                errorMsg = err.message ?: "Drive-এর তথ্যটি সঠিক CBS Physics ব্যাকআপ নয়।"
                            }
                        }
                    },
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("student_sync_drive_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.student_sync_drive_button))
                }
            }
        }

        TeacherContactCard(compact = true)
    }
}

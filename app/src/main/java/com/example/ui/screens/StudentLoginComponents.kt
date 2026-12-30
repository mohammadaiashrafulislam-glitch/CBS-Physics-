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
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.example.R
import com.example.ui.components.ShareHelper
import com.example.ui.components.TeacherContactCard
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconSky
import com.example.util.AutoBackupManager
import com.example.util.ExportGenerator
import com.example.util.FullBackupPayload
import com.example.util.StudentLookupResult
import com.example.util.displayStudentId
import com.example.util.findStudentForLogin
import com.example.util.toBengaliDigits
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.credentials.CredentialManager
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.attemptAutoGoogleSignIn
import com.example.data.cloud.friendlyCloudErrorBn
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.cloud.signOutFromGoogle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.ui.PathshalaUiState
import com.example.util.normalizeStudentPhoneDigits
import androidx.compose.material.icons.outlined.PhoneAndroid
import kotlinx.coroutines.withContext
import java.io.File

object StudentPortalLocalStore {
    private const val PREFS_NAME = "cbs_physics_student_portal_prefs"
    private const val KEY_DRIVE_URL = "student_portal_drive_url"
    private const val KEY_SOURCE_LABEL = "student_portal_source_label"
    private const val CACHE_FILE = "student_portal_cache.json"

    private const val KEY_ACTIVE_SESSION_ACTIVE = "active_student_session_active"
    private const val KEY_ACTIVE_SESSION_SOURCE = "active_student_session_source"
    private const val KEY_ACTIVE_SESSION_DRIVE_URL = "active_student_session_drive_url"
    private const val KEY_ACTIVE_SESSION_CLOUD_HASH = "active_student_session_cloud_hash"
    private const val KEY_ACTIVE_SESSION_OWNER_UID = "active_student_session_owner_uid"
    private const val ACTIVE_SESSION_FILE = "active_student_session.json"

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

    /**
     * Persists the authenticated student session on disk so the student remains logged in
     * across app restarts until they explicitly tap Logout.
     */
    fun saveActiveStudentSession(context: Context, session: StudentPortalSession) {
        runCatching {
            val singleState = PathshalaUiState(
                students = listOf(session.student),
                attendance = session.attendance.filter { it.studentId == session.student.id },
                results = session.results.filter { it.studentId == session.student.id },
                payments = session.payments.filter { it.studentId == session.student.id },
                examSchedules = session.examSchedules,
                classRoutines = session.classRoutines,
                customClasses = listOfNotNull(session.student.className.takeIf { it.isNotBlank() })
            )
            val json = ExportGenerator.buildSingleStudentPortalJson(session.student, singleState)
            File(context.applicationContext.filesDir, ACTIVE_SESSION_FILE)
                .writeText(json, Charsets.UTF_8)
            prefs(context).edit()
                .putBoolean(KEY_ACTIVE_SESSION_ACTIVE, true)
                .putString(KEY_ACTIVE_SESSION_SOURCE, session.sourceLabelBn)
                .putString(KEY_ACTIVE_SESSION_DRIVE_URL, session.refreshDriveUrl.orEmpty())
                .putString(KEY_ACTIVE_SESSION_CLOUD_HASH, session.refreshCloudHash.orEmpty())
                .putString(KEY_ACTIVE_SESSION_OWNER_UID, session.teacherOwnerUid.orEmpty())
                .commit()
        }
    }

    fun loadActiveStudentSession(context: Context): StudentPortalSession? {
        val p = prefs(context)
        if (!p.getBoolean(KEY_ACTIVE_SESSION_ACTIVE, false)) return null
        val file = File(context.applicationContext.filesDir, ACTIVE_SESSION_FILE)
        if (!file.exists()) return null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return null
        val payload = ExportGenerator.parseFullBackupJson(text).getOrNull() ?: return null
        val student = payload.students.firstOrNull() ?: return null
        val source = p.getString(KEY_ACTIVE_SESSION_SOURCE, "").orEmpty().ifBlank { "সংরক্ষিত সেশন" }
        val driveUrl = p.getString(KEY_ACTIVE_SESSION_DRIVE_URL, "").orEmpty().ifBlank { null }
        val cloudHash = p.getString(KEY_ACTIVE_SESSION_CLOUD_HASH, "").orEmpty().ifBlank { null }
        val ownerUid = p.getString(KEY_ACTIVE_SESSION_OWNER_UID, "").orEmpty().ifBlank { null }
        return StudentPortalSession(
            student = student,
            attendance = payload.attendance,
            results = payload.results,
            payments = payload.payments,
            examSchedules = payload.examSchedules,
            classRoutines = payload.classRoutines,
            sourceLabelBn = source,
            refreshDriveUrl = driveUrl,
            refreshCloudHash = cloudHash,
            teacherOwnerUid = ownerUid
        )
    }

    fun clearActiveStudentSession(context: Context) {
        runCatching { File(context.applicationContext.filesDir, ACTIVE_SESSION_FILE).delete() }
        prefs(context).edit()
            .putBoolean(KEY_ACTIVE_SESSION_ACTIVE, false)
            .remove(KEY_ACTIVE_SESSION_SOURCE)
            .remove(KEY_ACTIVE_SESSION_DRIVE_URL)
            .remove(KEY_ACTIVE_SESSION_CLOUD_HASH)
            .remove(KEY_ACTIVE_SESSION_OWNER_UID)
            .commit()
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
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val cloudRepo = remember(context) { CloudSyncRepository(context) }

    var cloudUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isCloudSigningIn by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> cloudUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoGoogleSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { cloudUser = Firebase.auth.currentUser },
                onUnauthenticated = {}
            )
        }
    }

    var idText by remember { mutableStateOf(incomingPrefillId.orEmpty()) }
    var verifyText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(incomingStudentNotice) }
    var isSyncing by remember { mutableStateOf(false) }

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
    val hasCloudSession = cloudUser != null

    val handleStudentLogin: () -> Unit = login@{
        focusManager.clearFocus()
        errorMsg = null
        statusMsg = null

        val cleanMobile = idText.trim()
        val cleanRoll = verifyText.trim()
        val mobileDigits = normalizeStudentPhoneDigits(cleanMobile)
        if (cleanMobile.isEmpty() || mobileDigits.length < 7) {
            errorMsg = context.getString(R.string.student_login_error_id)
            return@login
        }
        if (cleanRoll.isEmpty()) {
            errorMsg = context.getString(R.string.student_login_error_verify)
            return@login
        }

        // Check on-device Room DB first (when teacher device already holds records)
        if (localPayload != null && localPayload.students.isNotEmpty()) {
            when (val result = findStudentForLogin(localPayload.students, cleanMobile, cleanRoll)) {
                is StudentLookupResult.Matched -> {
                    onStudentAuthenticated(
                        StudentPortalSession(
                            student = result.student,
                            attendance = localPayload.attendance,
                            results = localPayload.results,
                            payments = localPayload.payments,
                            examSchedules = localPayload.examSchedules,
                            classRoutines = localPayload.classRoutines,
                            sourceLabelBn = "এই ডিভাইস",
                            refreshDriveUrl = null
                        )
                    )
                    return@login
                }
                StudentLookupResult.VerificationFailed -> {
                    if (!hasCloudSession) {
                        errorMsg = context.getString(R.string.student_login_error_verify_mismatch)
                        return@login
                    }
                }
                StudentLookupResult.NotFound -> {
                    if (!hasCloudSession) {
                        errorMsg = context.getString(R.string.student_login_error_not_found)
                        return@login
                    }
                }
            }
        }

        // Direct Firebase Cloud lookup (strictly verifies mobile number AND roll number)
        if (hasCloudSession) {
            isSyncing = true
            statusMsg = "ক্লাউড সার্ভার থেকে আপনার তথ্য খোঁজা হচ্ছে..."
            scope.launch {
                val cloudRes = cloudRepo.fetchStudentPortal(cleanMobile, cleanRoll)
                val session = cloudRes.getOrNull()
                isSyncing = false
                if (session != null) {
                    statusMsg = null
                    onStudentAuthenticated(session)
                } else {
                    statusMsg = null
                    val cloudErr = cloudRes.exceptionOrNull()
                    errorMsg = if (cloudErr != null) {
                        friendlyCloudErrorBn(cloudErr)
                    } else {
                        "এই মোবাইল নম্বর ও রোল নম্বরের মিল পাওয়া যায়নি। সঠিক তথ্য দিয়ে আবার চেষ্টা করুন অথবা শিক্ষকের সাথে যোগাযোগ করুন।"
                    }
                }
            }
            return@login
        }

        errorMsg = "প্রবেশ করতে প্রথমে উপরের Google বাটনে ট্যাপ করে সংযুক্ত হোন, তারপর আপনার নিবন্ধিত মোবাইল নম্বর ও রোল নম্বর দিন।"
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

        // Clear live readiness indicator
        if (isDataLoaded) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (localStudentCount > 0 || hasCloudSession) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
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
                        imageVector = when {
                            hasCloudSession -> Icons.Outlined.CloudDone
                            localStudentCount > 0 -> Icons.Outlined.CheckCircle
                            else -> Icons.Outlined.CloudQueue
                        },
                        contentDescription = null,
                        tint = when {
                            hasCloudSession -> IconEmerald
                            localStudentCount > 0 -> MaterialTheme.colorScheme.primary
                            else -> IconRoyalBlue
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            localStudentCount > 0 ->
                                "এই ফোনে ${localStudentCount.toBengaliDigits()} জন শিক্ষার্থীর তথ্য প্রস্তুত আছে।"
                            hasCloudSession ->
                                "সংযুক্ত আছেন (${cloudUser?.email ?: "Google"})। এখন আপনার মোবাইল নম্বর ও রোল নম্বর দিন।"
                            else ->
                                "আপনার তথ্য দেখতে নিচে Google দিয়ে একবার সংযুক্ত হোন।"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (localStudentCount > 0 || hasCloudSession) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (hasCloudSession) {
                        TextButton(
                            onClick = {
                                signOutFromGoogle(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = { cloudUser = null }
                                )
                            }
                        ) {
                            Text("পরিবর্তন", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (!hasCloudSession && localStudentCount == 0) {
            Button(
                onClick = {
                    isCloudSigningIn = true
                    errorMsg = null
                    statusMsg = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = {
                            isCloudSigningIn = false
                            cloudUser = Firebase.auth.currentUser
                            statusMsg = "সংযুক্ত হয়েছে! এখন আপনার নিবন্ধিত মোবাইল নম্বর ও রোল নম্বর দিয়ে 'আমার তথ্য দেখুন' চাপুন।"
                        },
                        onAuthError = { msg ->
                            isCloudSigningIn = false
                            errorMsg = msg
                        },
                        onAuthCancelled = {
                            isCloudSigningIn = false
                        }
                    )
                },
                enabled = !isCloudSigningIn && !isSyncing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IconRoyalBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("student_google_signin_button")
            ) {
                if (isCloudSigningIn) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(
                        imageVector = Icons.Outlined.CloudDone,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (isCloudSigningIn) "সংযুক্ত হচ্ছে..." else "Google দিয়ে ক্লাউডে সংযুক্ত হোন",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        OutlinedTextField(
            value = idText,
            onValueChange = {
                idText = it
                errorMsg = null
            },
            label = { Text(stringResource(R.string.student_id_label)) },
            placeholder = { Text("017XXXXXXXX") },
            leadingIcon = { Icon(Icons.Outlined.PhoneAndroid, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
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
            placeholder = { Text("যেমন: 101") },
            leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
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
            colors = ButtonDefaults.buttonColors(
                containerColor = IconEmerald,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("student_login_submit_button")
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = if (isSyncing) "তথ্য আনা হচ্ছে..." else stringResource(R.string.student_login_button),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        TeacherContactCard(compact = true)
    }
}

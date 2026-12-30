package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.cloud.CloudSyncPreferences
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.friendlyCloudErrorBn
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.cloud.signOutFromGoogle
import com.example.ui.PathshalaUiState
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.FullBackupPayload
import com.example.util.toBengaliDigits
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun FirebaseCloudSyncCard(
    state: PathshalaUiState,
    isParentBusy: Boolean,
    onRestoreCloudPayload: (FullBackupPayload, (Boolean, String) -> Unit) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val cloudRepo = remember(context) { CloudSyncRepository(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    var autoSyncEnabled by remember { mutableStateOf(CloudSyncPreferences.isAutoSyncEnabled(context)) }
    var lastSyncLabel by remember { mutableStateOf(CloudSyncPreferences.getLastSyncLabel(context)) }
    var isSigningIn by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }

    val busy = isParentBusy || isSigningIn || isSyncing || isRestoring

    val buildPayload: () -> FullBackupPayload = {
        FullBackupPayload(
            students = state.students,
            attendance = state.attendance,
            results = state.results,
            payments = state.payments,
            applications = state.applications,
            examSchedules = state.examSchedules,
            classRoutines = state.classRoutines,
            customClasses = state.customClasses
        )
    }

    val runPushSync: (Boolean) -> Unit = { forceAll ->
        if (!busy && currentUser != null) {
            isSyncing = true
            statusError = null
            scope.launch {
                val res = cloudRepo.pushWorkspaceAndPortals(buildPayload(), forceAll = forceAll)
                isSyncing = false
                res.onSuccess { summary ->
                    val msg = if (summary.skippedUnchanged) {
                        "সব তথ্য ইতিমধ্যেই ক্লাউডে আপডেট আছে (${summary.syncedStudents.toBengaliDigits()} জন)"
                    } else {
                        "ক্লাউড সিঙ্ক সম্পন্ন! ${summary.syncedStudents.toBengaliDigits()} জন শিক্ষার্থীর তথ্য এখন যেকোনো ফোনে লগইন করেই দেখা যাবে।"
                    }
                    lastSyncLabel = CloudSyncPreferences.getLastSyncLabel(context)
                    onMessage(msg)
                }.onFailure { err ->
                    val msg = friendlyCloudErrorBn(err)
                    statusError = msg
                    onMessage(msg)
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (currentUser != null) IconEmerald.copy(alpha = 0.45f)
                else IconRoyalBlue.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (currentUser != null) IconEmerald.copy(alpha = 0.14f)
                            else IconRoyalBlue.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (currentUser != null) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                        contentDescription = null,
                        tint = if (currentUser != null) IconEmerald else IconRoyalBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Firebase ক্লাউড সিঙ্ক (সরাসরি)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (currentUser != null) {
                            "সংযুক্ত: ${currentUser?.email ?: "Google অ্যাকাউন্ট"}"
                        } else {
                            "Google দিয়ে যুক্ত হলে যেকোনো ফোন থেকে শিক্ষার্থীরা কোনো লিংক ছাড়াই লগইন করে সব তথ্য দেখতে পারবে।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (lastSyncLabel.isNotBlank() && currentUser != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusPaidBgLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lastSyncLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = StatusPresentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (!statusError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (currentUser == null) {
                Button(
                    onClick = {
                        isSigningIn = true
                        statusError = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onAuthSuccess = {
                                isSigningIn = false
                                currentUser = Firebase.auth.currentUser
                                onMessage("Google অ্যাকাউন্ট যুক্ত হয়েছে! তথ্য ক্লাউডে সিঙ্ক হচ্ছে...")
                                runPushSync(true)
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                statusError = msg
                                onMessage(msg)
                            },
                            onAuthCancelled = {
                                isSigningIn = false
                            }
                        )
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IconRoyalBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("firebase_teacher_google_signin_btn")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isSigningIn) "সংযুক্ত হচ্ছে..." else "Google দিয়ে ক্লাউড সিঙ্ক চালু করুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "পরিবর্তন হলে নিজে নিজে ক্লাউডে সিঙ্ক",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { checked ->
                            autoSyncEnabled = checked
                            CloudSyncPreferences.setAutoSyncEnabled(context, checked)
                            onMessage(if (checked) "অটো ক্লাউড সিঙ্ক চালু হয়েছে" else "অটো ক্লাউড সিঙ্ক বন্ধ করা হয়েছে")
                        },
                        modifier = Modifier.testTag("firebase_auto_sync_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { runPushSync(true) },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IconEmerald,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("firebase_sync_now_btn")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (isSyncing) "সিঙ্ক হচ্ছে..." else "এখনই সিঙ্ক", maxLines = 1, fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = {
                            isRestoring = true
                            statusError = null
                            scope.launch {
                                val res = cloudRepo.pullTeacherBackup()
                                res.onSuccess { payload ->
                                    onRestoreCloudPayload(payload) { _, _ ->
                                        isRestoring = false
                                    }
                                }.onFailure { err ->
                                    isRestoring = false
                                    val msg = friendlyCloudErrorBn(err)
                                    statusError = msg
                                    onMessage(msg)
                                }
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("firebase_restore_cloud_btn")
                    ) {
                        if (isRestoring) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("ক্লাউড রিস্টোর", maxLines = 1)
                    }
                }

                TextButton(
                    onClick = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                CloudSyncPreferences.clearSyncCache(context)
                                currentUser = null
                                onMessage("Google অ্যাকাউন্ট থেকে সাইন আউট হয়েছে")
                            }
                        )
                    },
                    enabled = !busy,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Google সাইন আউট")
                }
            }
        }
    }
}

package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import com.example.ui.PathshalaViewModel
import com.example.ui.components.CustomClassDropdownField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.TeacherContactCard
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPartialBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.AdmissionHelper
import com.example.util.AppDeepLinks
import com.example.util.AppLinkDestination
import com.example.util.DateHelper
import com.example.util.SmsGatewayManager
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineAdmissionScreen(
    applications: List<AdmissionApplicationEntity>,
    allClasses: List<String>,
    viewModel: PathshalaViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    initialTab: Int = 1,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val isSyncing by viewModel.isSyncingAdmissions.collectAsStateWithLifecycle()
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var submittedSlip by remember { mutableStateOf<AdmissionApplicationEntity?>(null) }
    var approvingApp by remember { mutableStateOf<AdmissionApplicationEntity?>(null) }
    var inspectingApp by remember { mutableStateOf<AdmissionApplicationEntity?>(null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser != null) {
            viewModel.syncOnlineAdmissionsFromCloud(showMessage = false)
        }
    }

    val pendingCount = remember(applications) {
        applications.count { it.status == AdmissionStatus.PENDING.key }
    }

    val tabs = listOf(
        stringResource(R.string.admission_tab_form),
        "${stringResource(R.string.admission_tab_requests)}${if (pendingCount > 0) " (${pendingCount.toBengaliDigits()})" else ""}",
        stringResource(R.string.admission_tab_share)
    )

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.online_admission_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.syncOnlineAdmissionsFromCloud(showMessage = true) },
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("admission_cloud_refresh_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.admission_sync_cloud)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Honest offline/link info note
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.admission_cloud_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            when (selectedTab) {
                0 -> AdmissionFormTab(
                    allClasses = allClasses,
                    onAddCustomClass = { name, onAdded -> viewModel.addCustomClass(name, onAdded) },
                    onSubmit = { app ->
                        viewModel.submitAdmission(app) { saved ->
                            submittedSlip = saved
                        }
                    }
                )
                1 -> AdmissionRequestsTab(
                    applications = applications,
                    onInspectClick = { inspectingApp = it },
                    onApproveClick = { approvingApp = it },
                    onRejectClick = { viewModel.rejectAdmission(it.id) },
                    onDeleteClick = { viewModel.deleteAdmission(it.id) },
                    onShareSlip = { app ->
                        ShareHelper.shareText(
                            context,
                            "ভর্তি আবেদন — ${app.applicationCode}",
                            AdmissionHelper.buildApplicationSlipText(app)
                        )
                    }
                )
                2 -> AdmissionShareTab(
                    allClasses = allClasses,
                    onImportApplication = { parsed ->
                        viewModel.submitAdmission(parsed) {
                            selectedTab = 1
                        }
                    }
                )
            }
        }
    }

    val slip = submittedSlip
    if (slip != null) {
        AlertDialog(
            onDismissRequest = { submittedSlip = null },
            icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusPresentColor) },
            title = { Text("আবেদন জমা সম্পন্ন!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("আবেদন আইডি: ${slip.applicationCode}", fontWeight = FontWeight.Bold)
                    Text("নাম: ${slip.fullName}")
                    Text("শ্রেণি: ${slip.className}")
                    Text("মোবাইল: ${slip.guardianPhone.toBengaliDigits()}")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "আবেদনটি 'আবেদনসমূহ' ট্যাবে সংরক্ষিত হয়েছে। চাইলে এখনই শিক্ষক/অভিভাবকের সাথে শেয়ার করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ShareHelper.shareText(
                            context,
                            "ভর্তি আবেদন — ${slip.applicationCode}",
                            AdmissionHelper.buildApplicationSlipText(slip)
                        )
                    }
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        submittedSlip = null
                        selectedTab = 1
                    }
                ) {
                    Text("আবেদন দেখুন")
                }
            }
        )
    }

    val appToApprove = approvingApp
    if (appToApprove != null) {
        ApproveAdmissionDialog(
            application = appToApprove,
            onDismiss = { approvingApp = null },
            onConfirm = { roll, fee, sendSms ->
                viewModel.approveAdmission(appToApprove, roll, fee) {
                    approvingApp = null
                    inspectingApp = null
                    if (sendSms && appToApprove.guardianPhone.isNotBlank()) {
                        ShareHelper.sendSms(
                            context,
                            listOf(appToApprove.guardianPhone),
                            AdmissionHelper.buildAdmissionApprovedSms(
                                appToApprove.fullName,
                                appToApprove.className,
                                roll,
                                fee
                            )
                        )
                    }
                }
            }
        )
    }

    val appToInspect = inspectingApp
    if (appToInspect != null) {
        AdmissionDetailReviewDialog(
            application = appToInspect,
            onDismiss = { inspectingApp = null },
            onApprove = {
                inspectingApp = null
                approvingApp = appToInspect
            },
            onReject = {
                viewModel.rejectAdmission(appToInspect.id)
                inspectingApp = null
            },
            onDelete = {
                viewModel.deleteAdmission(appToInspect.id)
                inspectingApp = null
            },
            onShare = {
                ShareHelper.shareText(
                    context,
                    "ভর্তি আবেদন — ${appToInspect.applicationCode}",
                    AdmissionHelper.buildApplicationSlipText(appToInspect)
                )
            }
        )
    }
}

@Composable
private fun AdmissionFormTab(
    allClasses: List<String>,
    onAddCustomClass: (String, (String) -> Unit) -> Unit,
    onSubmit: (AdmissionApplicationEntity) -> Unit
) {
    val context = LocalContext.current
    var fullName by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("৬ষ্ঠ শ্রেণি") }
    var section by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("ছাত্র") }
    var guardianName by remember { mutableStateOf("") }
    var guardianPhone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var bloodGroup by remember { mutableStateOf("") }
    var previousSchool by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<String?>(null) }
    var showError by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            photoUri = uri.toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudentAvatar(name = fullName.ifBlank { "শ" }, photoUri = photoUri, size = 58.dp)
            OutlinedButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (photoUri.isNullOrBlank()) stringResource(R.string.pick_photo) else stringResource(R.string.change_photo))
            }
        }

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text(stringResource(R.string.field_full_name)) },
            singleLine = true,
            isError = showError && fullName.isBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("admission_name_input")
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CustomClassDropdownField(
                label = stringResource(R.string.field_class),
                value = className,
                allClasses = allClasses,
                onOptionSelected = { className = it },
                onAddCustomClass = onAddCustomClass,
                modifier = Modifier.weight(1.3f)
            )
            DropdownSelectorField(
                label = stringResource(R.string.field_section),
                value = section,
                options = listOf("") + AcademicConstants.sections,
                onOptionSelected = { section = it },
                modifier = Modifier.weight(0.9f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DropdownSelectorField(
                label = stringResource(R.string.field_gender),
                value = gender,
                options = AcademicConstants.genders,
                onOptionSelected = { gender = it },
                modifier = Modifier.weight(1f)
            )
            DropdownSelectorField(
                label = stringResource(R.string.field_blood_group),
                value = bloodGroup,
                options = listOf("") + AcademicConstants.bloodGroups,
                onOptionSelected = { bloodGroup = it },
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = guardianName,
            onValueChange = { guardianName = it },
            label = { Text(stringResource(R.string.field_guardian_name)) },
            singleLine = true,
            isError = showError && guardianName.isBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("admission_guardian_input")
        )

        OutlinedTextField(
            value = guardianPhone,
            onValueChange = { guardianPhone = it },
            label = { Text(stringResource(R.string.field_guardian_phone)) },
            singleLine = true,
            isError = showError && guardianPhone.isBlank(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("admission_phone_input")
        )

        OutlinedTextField(
            value = dateOfBirth,
            onValueChange = { dateOfBirth = it },
            label = { Text(stringResource(R.string.field_dob)) },
            placeholder = { Text("YYYY-MM-DD") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = previousSchool,
            onValueChange = { previousSchool = it },
            label = { Text("পূর্ববর্তী স্কুল / প্রতিষ্ঠান") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text(stringResource(R.string.field_address)) },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(stringResource(R.string.field_notes)) },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (showError) {
            Text(
                "অনুগ্রহ করে শিক্ষার্থীর নাম, অভিভাবকের নাম ও মোবাইল নম্বর পূরণ করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                if (fullName.isBlank() || guardianName.isBlank() || guardianPhone.isBlank()) {
                    showError = true
                    return@Button
                }
                showError = false
                onSubmit(
                    AdmissionApplicationEntity(
                        applicationCode = AdmissionHelper.generateApplicationCode(),
                        fullName = fullName.trim(),
                        className = className,
                        section = section,
                        gender = gender,
                        guardianName = guardianName.trim(),
                        guardianPhone = guardianPhone.trim(),
                        address = address.trim(),
                        dateOfBirth = dateOfBirth.trim(),
                        bloodGroup = bloodGroup.trim(),
                        previousSchool = previousSchool.trim(),
                        photoUri = photoUri,
                        notes = notes.trim()
                    )
                )
                fullName = ""
                guardianName = ""
                guardianPhone = ""
                address = ""
                dateOfBirth = ""
                bloodGroup = ""
                previousSchool = ""
                notes = ""
                photoUri = null
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("admission_submit_button")
        ) {
            Icon(Icons.Outlined.HowToReg, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.admission_submit_button))
        }
        Spacer(Modifier.height(6.dp))
        TeacherContactCard()
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun AdmissionRequestsTab(
    applications: List<AdmissionApplicationEntity>,
    onInspectClick: (AdmissionApplicationEntity) -> Unit,
    onApproveClick: (AdmissionApplicationEntity) -> Unit,
    onRejectClick: (AdmissionApplicationEntity) -> Unit,
    onDeleteClick: (AdmissionApplicationEntity) -> Unit,
    onShareSlip: (AdmissionApplicationEntity) -> Unit
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableIntStateOf(0) } // 0=all, 1=pending, 2=approved, 3=rejected

    if (applications.isEmpty()) {
        Column(modifier = Modifier.padding(16.dp)) {
            EmptyStatePanel(
                title = "কোনো ভর্তি আবেদন নেই",
                body = "'আবেদন ফর্ম' পূরণ করে বা 'অনলাইন শেয়ার' লিংক থেকে শিক্ষার্থীরা আবেদন করলে এখানে সব তথ্যসহ অনুমোদনের জন্য দেখাবে।",
                showIllustration = false
            )
        }
        return
    }

    val pendingCount = remember(applications) { applications.count { it.status == AdmissionStatus.PENDING.key } }
    val approvedCount = remember(applications) { applications.count { it.status == AdmissionStatus.APPROVED.key } }
    val rejectedCount = remember(applications) { applications.count { it.status == AdmissionStatus.REJECTED.key } }

    val filtered = remember(applications, statusFilter) {
        when (statusFilter) {
            1 -> applications.filter { it.status == AdmissionStatus.PENDING.key }
            2 -> applications.filter { it.status == AdmissionStatus.APPROVED.key }
            3 -> applications.filter { it.status == AdmissionStatus.REJECTED.key }
            else -> applications
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = statusFilter == 0,
                onClick = { statusFilter = 0 },
                label = { Text("সব (${applications.size.toBengaliDigits()})") },
                modifier = Modifier.testTag("admission_filter_all")
            )
            FilterChip(
                selected = statusFilter == 1,
                onClick = { statusFilter = 1 },
                label = { Text("অপেক্ষমাণ (${pendingCount.toBengaliDigits()})") },
                modifier = Modifier.testTag("admission_filter_pending")
            )
            FilterChip(
                selected = statusFilter == 2,
                onClick = { statusFilter = 2 },
                label = { Text("অনুমোদিত (${approvedCount.toBengaliDigits()})") },
                modifier = Modifier.testTag("admission_filter_approved")
            )
            FilterChip(
                selected = statusFilter == 3,
                onClick = { statusFilter = 3 },
                label = { Text("বাতিল (${rejectedCount.toBengaliDigits()})") },
                modifier = Modifier.testTag("admission_filter_rejected")
            )
        }

        if (filtered.isEmpty()) {
            Column(modifier = Modifier.padding(16.dp)) {
                EmptyStatePanel(
                    title = "এই ফিল্টারে কোনো আবেদন নেই",
                    body = "অন্য স্ট্যাটাস নির্বাচন করে দেখুন।",
                    showIllustration = false
                )
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered, key = { it.id }) { app ->
                val status = AdmissionStatus.fromKey(app.status)
                val (bg, fg) = when (status) {
                    AdmissionStatus.PENDING -> StatusPartialBgLight to StatusLateColor
                    AdmissionStatus.APPROVED -> StatusPaidBgLight to StatusPresentColor
                    AdmissionStatus.REJECTED -> StatusDueBgLight to StatusAbsentColor
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (status == AdmissionStatus.PENDING) StatusLateColor.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onInspectClick(app) }
                        .testTag("admission_card_${app.applicationCode}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StudentAvatar(name = app.fullName, photoUri = app.photoUri, size = 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.fullName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sectionText = if (app.section.isNotBlank()) " (${app.section})" else ""
                                Text(
                                    text = "${app.className}$sectionText • ${app.applicationCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(status.labelBn, bg, fg)
                        }

                        // Compact key facts grid
                        val detailParts = buildList {
                            if (app.gender.isNotBlank()) add(app.gender)
                            if (app.bloodGroup.isNotBlank()) add("রক্ত: ${app.bloodGroup}")
                            if (app.dateOfBirth.isNotBlank()) add("জন্ম: ${app.dateOfBirth}")
                        }
                        if (detailParts.isNotEmpty()) {
                            Text(
                                text = detailParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "অভিভাবক: ${app.guardianName} (${app.guardianPhone.toBengaliDigits()})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (app.previousSchool.isNotBlank()) {
                            Text(
                                text = "পূর্ববর্তী স্কুল: ${app.previousSchool}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (app.address.isNotBlank()) {
                            Text(
                                text = "ঠিকানা: ${app.address}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "আবেদনের তারিখ: ${DateHelper.formatDisplayBn(DateHelper.millisToIso(app.submittedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onInspectClick(app) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("admission_inspect_${app.applicationCode}")
                            ) {
                                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("সব তথ্য")
                            }
                            if (status == AdmissionStatus.PENDING) {
                                Button(
                                    onClick = { onApproveClick(app) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.admission_approve))
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            if (app.guardianPhone.isNotBlank()) {
                                IconButton(onClick = { ShareHelper.dialPhone(context, app.guardianPhone) }) {
                                    Icon(Icons.Outlined.Call, contentDescription = "কল", modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(onClick = { onShareSlip(app) }) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share), modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onDeleteClick(app) }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdmissionDetailReviewDialog(
    application: AdmissionApplicationEntity,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    val status = AdmissionStatus.fromKey(application.status)
    val (bg, fg) = when (status) {
        AdmissionStatus.PENDING -> StatusPartialBgLight to StatusLateColor
        AdmissionStatus.APPROVED -> StatusPaidBgLight to StatusPresentColor
        AdmissionStatus.REJECTED -> StatusDueBgLight to StatusAbsentColor
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StudentAvatar(name = application.fullName, photoUri = application.photoUri, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = application.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2
                    )
                    Text(
                        text = "আইডি: ${application.applicationCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status.labelBn, bg, fg)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdmissionDetailRow("শ্রেণি", "${application.className}${if (application.section.isNotBlank()) " (${application.section})" else ""}")
                AdmissionDetailRow("লিঙ্গ", application.gender.ifBlank { "উল্লেখ নেই" })
                AdmissionDetailRow("অভিভাবকের নাম", application.guardianName)
                AdmissionDetailRow("অভিভাবকের মোবাইল", application.guardianPhone.toBengaliDigits())
                if (application.dateOfBirth.isNotBlank()) {
                    AdmissionDetailRow("জন্ম তারিখ", application.dateOfBirth)
                }
                if (application.bloodGroup.isNotBlank()) {
                    AdmissionDetailRow("রক্তের গ্রুপ", application.bloodGroup)
                }
                if (application.previousSchool.isNotBlank()) {
                    AdmissionDetailRow("পূর্ববর্তী স্কুল / প্রতিষ্ঠান", application.previousSchool)
                }
                if (application.address.isNotBlank()) {
                    AdmissionDetailRow("ঠিকানা", application.address)
                }
                if (application.notes.isNotBlank()) {
                    AdmissionDetailRow("অতিরিক্ত নোট / মন্তব্য", application.notes)
                }
                AdmissionDetailRow(
                    "আবেদনের তারিখ",
                    DateHelper.formatDisplayBn(DateHelper.millisToIso(application.submittedAt))
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                // Quick contact buttons
                if (application.guardianPhone.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { ShareHelper.dialPhone(context, application.guardianPhone) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("কল", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                ShareHelper.sendSms(
                                    context,
                                    listOf(application.guardianPhone),
                                    "আসসালামু আলাইকুম, CBS Physics-এ ${application.fullName}-এর ভর্তি আবেদন (${application.applicationCode}) সম্পর্কে যোগাযোগ করছি।"
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SMS", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val norm = SmsGatewayManager.normalizeBdNumbers(listOf(application.guardianPhone)).firstOrNull()
                                if (norm != null) {
                                    val text = "আসসালামু আলাইকুম, CBS Physics-এ ${application.fullName}-এর ভর্তি আবেদন (${application.applicationCode}) সম্পর্কে যোগাযোগ করছি।"
                                    ShareHelper.openExternalUrl(context, "https://wa.me/$norm?text=${URLEncoder.encode(text, "UTF-8")}")
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WA", maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (status == AdmissionStatus.PENDING) {
                Button(onClick = onApprove) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.admission_approve))
                }
            } else {
                Button(onClick = onShare) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share))
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (status == AdmissionStatus.PENDING) {
                    TextButton(onClick = onReject) {
                        Text(
                            stringResource(R.string.admission_reject),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    TextButton(onClick = onDelete) {
                        Text(
                            stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        }
    )
}

@Composable
private fun AdmissionDetailRow(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AdmissionShareTab(
    allClasses: List<String>,
    onImportApplication: (AdmissionApplicationEntity) -> Unit
) {
    val context = LocalContext.current
    var customUrl by remember { mutableStateOf(AdmissionHelper.getCustomFormUrl(context)) }
    var pasteText by remember { mutableStateOf("") }
    var parseError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Direct in-app online admission link card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .testTag("admission_app_link_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.HowToReg, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "অ্যাপের সরাসরি অনলাইন ভর্তি লিংক",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "নতুন শিক্ষার্থীদের এই লিংকটি দিন — অ্যাপে খুলে তথ্য পূরণ করে জমা দিলেই আপনার 'আবেদনসমূহ' ট্যাবে চলে আসবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = AppLinkDestination.ADMISSION.url,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            ShareHelper.copyToClipboard(
                                context = context,
                                label = "অনলাইন ভর্তি লিংক",
                                text = AppLinkDestination.ADMISSION.url
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admission_copy_app_link_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("কপি")
                    }
                    Button(
                        onClick = {
                            ShareHelper.shareText(
                                context = context,
                                title = AppLinkDestination.ADMISSION.titleBn,
                                content = AppDeepLinks.buildShareText(AppLinkDestination.ADMISSION)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admission_share_app_link_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("শেয়ার করুন")
                    }
                }
            }
        }

        // Custom Google Form / Website Link Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("নিজস্ব অনলাইন ভর্তি লিংক (Google Form / ওয়েবসাইট)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                OutlinedTextField(
                    value = customUrl,
                    onValueChange = {
                        customUrl = it
                        AdmissionHelper.saveCustomFormUrl(context, it)
                    },
                    placeholder = { Text("https://forms.gle/...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            ShareHelper.shareText(
                                context,
                                "CBS Physics অনলাইন ভর্তি ফর্ম",
                                AdmissionHelper.shareBlankAdmissionTemplate(customUrl)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.admission_share_form), maxLines = 1)
                    }
                    if (customUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                val normalized = if (customUrl.startsWith("http")) customUrl else "https://$customUrl"
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = "খুলুন", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Import filled application from WhatsApp / SMS
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "WhatsApp / SMS থেকে আবেদন গ্রহণ করুন",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    "শিক্ষার্থী ফর্ম পূরণ করে যে মেসেজ পাঠিয়েছে সেটি এখানে পেস্ট করুন—অ্যাপ স্বয়ংক্রিয়ভাবে তথ্য সাজিয়ে নেবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = {
                        pasteText = it
                        parseError = false
                    },
                    placeholder = { Text("নাম: ...\nশ্রেণি: ...\nঅভিভাবকের নাম: ...\nমোবাইল: ...") },
                    minLines = 4,
                    maxLines = 8,
                    isError = parseError,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (parseError) {
                    Text(
                        "অন্তত 'নাম:' এবং 'মোবাইল:' লাইন থাকা প্রয়োজন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = {
                        val parsed = AdmissionHelper.parseIncomingApplication(pasteText, allClasses)
                        if (parsed == null) {
                            parseError = true
                        } else {
                            pasteText = ""
                            onImportApplication(parsed)
                        }
                    },
                    enabled = pasteText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.admission_import_button))
                }
            }
        }
    }
}

@Composable
private fun ApproveAdmissionDialog(
    application: AdmissionApplicationEntity,
    onDismiss: () -> Unit,
    onConfirm: (roll: String, fee: Double, sendSms: Boolean) -> Unit
) {
    var rollText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("500") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${application.fullName}-এর ভর্তি অনুমোদন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "শ্রেণি: ${application.className} • অভিভাবক: ${application.guardianPhone.toBengaliDigits()}",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = rollText,
                    onValueChange = { rollText = it },
                    label = { Text(stringResource(R.string.field_roll)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = showError && rollText.isBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it },
                    label = { Text(stringResource(R.string.field_monthly_fee)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (showError) {
                    Text(
                        "একটি রোল নম্বর দিন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fee = normalizeBengaliDigitsToAscii(feeText.trim()).toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    if (rollText.isBlank()) {
                        showError = true
                        return@Button
                    }
                    onConfirm(rollText.trim(), fee, true)
                }
            ) {
                Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("অনুমোদন ও SMS")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        val fee = normalizeBengaliDigitsToAscii(feeText.trim()).toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        if (rollText.isBlank()) {
                            showError = true
                            return@TextButton
                        }
                        onConfirm(rollText.trim(), fee, false)
                    }
                ) {
                    Text("শুধু অনুমোদন")
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

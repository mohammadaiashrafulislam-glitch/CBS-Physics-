package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.util.DateHelper
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineAdmissionScreen(
    applications: List<AdmissionApplicationEntity>,
    allClasses: List<String>,
    viewModel: PathshalaViewModel,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var submittedSlip by remember { mutableStateOf<AdmissionApplicationEntity?>(null) }
    var approvingApp by remember { mutableStateOf<AdmissionApplicationEntity?>(null) }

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
    onApproveClick: (AdmissionApplicationEntity) -> Unit,
    onRejectClick: (AdmissionApplicationEntity) -> Unit,
    onDeleteClick: (AdmissionApplicationEntity) -> Unit,
    onShareSlip: (AdmissionApplicationEntity) -> Unit
) {
    if (applications.isEmpty()) {
        Column(modifier = Modifier.padding(16.dp)) {
            EmptyStatePanel(
                title = "কোনো ভর্তি আবেদন নেই",
                body = "'আবেদন ফর্ম' পূরণ করে বা 'অনলাইন শেয়ার' থেকে প্রাপ্ত আবেদন পেস্ট করে এখানে যুক্ত করুন।",
                showIllustration = false
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(applications, key = { it.id }) { app ->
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
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudentAvatar(name = app.fullName, photoUri = app.photoUri, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${app.className} • ${app.applicationCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(status.labelBn, bg, fg)
                    }
                    Text(
                        text = "অভিভাবক: ${app.guardianName} (${app.guardianPhone.toBengaliDigits()})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (app.previousSchool.isNotBlank()) {
                        Text(
                            text = "পূর্ববর্তী স্কুল: ${app.previousSchool}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "তারিখ: ${DateHelper.formatDisplayBn(DateHelper.millisToIso(app.submittedAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                            OutlinedButton(
                                onClick = { onRejectClick(app) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.admission_reject))
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        IconButton(onClick = { onShareSlip(app) }) {
                            Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share))
                        }
                        IconButton(onClick = { onDeleteClick(app) }) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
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

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.cloud.AdmissionCloudRepository
import com.example.data.cloud.CloudAdmissionRecord
import com.example.data.cloud.onGoogleSignInClicked
import com.example.data.cloud.signOutFromGoogle
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.TeacherContactCard
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPartialBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.AdmissionHelper
import com.example.util.DateHelper
import com.example.util.formatTaka
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.toBengaliDigits
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicOnlineAdmissionScreen(
    allClasses: List<String>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val repository = remember(context) { AdmissionCloudRepository(context) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Form, 1 = My Applications
    var currentUserEmail by remember { mutableStateOf(Firebase.auth.currentUser?.email) }
    var currentUserUid by remember { mutableStateOf(Firebase.auth.currentUser?.uid) }
    var isSigningIn by remember { mutableStateOf(false) }

    var myApplications by remember { mutableStateOf<List<CloudAdmissionRecord>>(emptyList()) }
    var isLoadingMyApps by remember { mutableStateOf(false) }
    var myAppsError by remember { mutableStateOf<String?>(null) }
    var submittedRecord by remember { mutableStateOf<CloudAdmissionRecord?>(null) }

    val refreshMyApplications: () -> Unit = refresh@{
        if (Firebase.auth.currentUser == null) {
            myApplications = emptyList()
            myAppsError = null
            return@refresh
        }
        scope.launch {
            isLoadingMyApps = true
            myAppsError = null
            val res = repository.fetchMyApplications()
            isLoadingMyApps = false
            res.onSuccess { list ->
                myApplications = list
            }.onFailure { err ->
                myAppsError = err.message ?: "আবেদনের তালিকা আনা যায়নি।"
            }
        }
    }

    LaunchedEffect(currentUserUid, selectedTab) {
        if (currentUserUid != null && (selectedTab == 1 || myApplications.isEmpty())) {
            refreshMyApplications()
        }
    }

    val startGoogleSignIn: () -> Unit = {
        if (!isSigningIn) {
            isSigningIn = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    isSigningIn = false
                    currentUserEmail = Firebase.auth.currentUser?.email
                    currentUserUid = Firebase.auth.currentUser?.uid
                    scope.launch {
                        snackbarHostState.showSnackbar("Google অ্যাকাউন্ট সংযুক্ত হয়েছে।")
                    }
                    refreshMyApplications()
                },
                onAuthError = { msg ->
                    isSigningIn = false
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onAuthCancelled = {
                    isSigningIn = false
                }
            )
        }
    }

    val tabs = listOf(
        stringResource(R.string.public_admission_tab_form),
        buildString {
            append(stringResource(R.string.public_admission_tab_my_apps))
            if (myApplications.isNotEmpty()) {
                append(" (${myApplications.size.toBengaliDigits()})")
            }
        }
    )

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.public_admission_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelSmall,
                            color = IconEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("public_admission_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (currentUserUid != null && selectedTab == 1) {
                        IconButton(
                            onClick = { refreshMyApplications() },
                            enabled = !isLoadingMyApps,
                            modifier = Modifier.testTag("public_admission_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.public_admission_refresh)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            IconEmerald.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                GoogleAccountStatusCard(
                    email = currentUserEmail,
                    isSignedIn = currentUserUid != null,
                    isSigningIn = isSigningIn,
                    onSignInClick = startGoogleSignIn,
                    onSignOutClick = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                currentUserEmail = null
                                currentUserUid = null
                                myApplications = emptyList()
                                myAppsError = null
                            }
                        )
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    text = label,
                                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("public_admission_tab_$idx")
                        )
                    }
                }

                when (selectedTab) {
                    0 -> PublicAdmissionFormTab(
                        allClasses = allClasses,
                        isSignedIn = currentUserUid != null,
                        repository = repository,
                        onRequireSignIn = startGoogleSignIn,
                        onSubmitted = { record ->
                            submittedRecord = record
                            myApplications = listOf(record) + myApplications.filterNot {
                                it.applicationCode == record.applicationCode
                            }
                            scope.launch {
                                snackbarHostState.showSnackbar("ভর্তি আবেদন সফলভাবে জমা হয়েছে (${record.applicationCode})")
                            }
                        },
                        onError = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )

                    1 -> PublicMyApplicationsTab(
                        isSignedIn = currentUserUid != null,
                        isLoading = isLoadingMyApps,
                        errorMessage = myAppsError,
                        applications = myApplications,
                        onSignInClick = startGoogleSignIn,
                        onRefresh = refreshMyApplications,
                        onGoToForm = { selectedTab = 0 }
                    )
                }
            }
        }
    }

    val slip = submittedRecord
    if (slip != null) {
        AlertDialog(
            onDismissRequest = { submittedRecord = null },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = StatusPresentColor,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text(stringResource(R.string.public_admission_success_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IconEmerald.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "আবেদন কোড: ${slip.applicationCode}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = IconEmerald,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Text("শিক্ষার্থী: ${slip.fullName}")
                    Text("শ্রেণি: ${slip.className}")
                    Text("অভিভাবক: ${slip.guardianName}")
                    Text("মোবাইল: ${slip.guardianPhone.toBengaliDigits()}")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.public_admission_success_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ShareHelper.shareText(
                            context = context,
                            title = "CBS Physics ভর্তি আবেদন — ${slip.applicationCode}",
                            content = AdmissionHelper.buildApplicationSlipText(slip.toEntity())
                        )
                    },
                    modifier = Modifier.testTag("public_admission_share_slip_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        submittedRecord = null
                        selectedTab = 1
                    },
                    modifier = Modifier.testTag("public_admission_view_status_button")
                ) {
                    Text(stringResource(R.string.public_admission_check_status))
                }
            }
        )
    }
}

@Composable
private fun GoogleAccountStatusCard(
    email: String?,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSignedIn) {
            IconEmerald.copy(alpha = 0.11f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        },
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isSignedIn) IconEmerald.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                RoundedCornerShape(16.dp)
            )
    ) {
        if (isSignedIn) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = IconEmerald,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.public_admission_signed_in_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = IconEmerald
                    )
                    Text(
                        text = email.orEmpty().ifBlank { "Google অ্যাকাউন্ট সংযুক্ত" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onSignOutClick,
                    modifier = Modifier.testTag("public_admission_google_signout_button")
                ) {
                    Text("পরিবর্তন", maxLines = 1)
                }
            }
        } else {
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
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        tint = IconRoyalBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = stringResource(R.string.public_admission_google_prompt),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Button(
                    onClick = onSignInClick,
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IconRoyalBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("public_admission_google_signin_button")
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
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.public_admission_google_button),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PublicAdmissionFormTab(
    allClasses: List<String>,
    isSignedIn: Boolean,
    repository: AdmissionCloudRepository,
    onRequireSignIn: () -> Unit,
    onSubmitted: (CloudAdmissionRecord) -> Unit,
    onError: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val classOptions = remember(allClasses) {
        if (allClasses.isNotEmpty()) allClasses else AcademicConstants.classes
    }

    var fullName by remember { mutableStateOf("") }
    var className by remember { mutableStateOf(classOptions.firstOrNull().orEmpty().ifBlank { "৯ম শ্রেণি" }) }
    var section by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("ছাত্র") }
    var bloodGroup by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var guardianName by remember { mutableStateOf("") }
    var guardianPhone by remember { mutableStateOf("") }
    var previousSchool by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var showValidationError by remember { mutableStateOf(false) }
    var validationText by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.public_admission_form_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = fullName,
            onValueChange = {
                fullName = it
                showValidationError = false
            },
            label = { Text(stringResource(R.string.field_full_name)) },
            singleLine = true,
            isError = showValidationError && fullName.isBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("public_adm_name_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DropdownSelectorField(
                label = stringResource(R.string.field_class),
                value = className,
                options = classOptions,
                onOptionSelected = { className = it },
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
            value = dateOfBirth,
            onValueChange = { dateOfBirth = it },
            label = { Text(stringResource(R.string.field_dob)) },
            placeholder = { Text("YYYY-MM-DD (যেমন: 2010-05-14)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("public_adm_dob_input")
        )

        OutlinedTextField(
            value = guardianName,
            onValueChange = {
                guardianName = it
                showValidationError = false
            },
            label = { Text(stringResource(R.string.field_guardian_name)) },
            singleLine = true,
            isError = showValidationError && guardianName.isBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("public_adm_guardian_input")
        )

        OutlinedTextField(
            value = guardianPhone,
            onValueChange = {
                guardianPhone = it
                showValidationError = false
            },
            label = { Text(stringResource(R.string.field_guardian_phone)) },
            placeholder = { Text("01XXXXXXXXX") },
            singleLine = true,
            isError = showValidationError && normalizeBengaliDigitsToAscii(guardianPhone.trim()).length < 7,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("public_adm_phone_input")
        )

        OutlinedTextField(
            value = previousSchool,
            onValueChange = { previousSchool = it },
            label = { Text("পূর্ববর্তী স্কুল / কলেজ / প্রতিষ্ঠান") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("public_adm_school_input")
        )

        OutlinedTextField(
            value = address,
            onValueChange = {
                address = it
                showValidationError = false
            },
            label = { Text(stringResource(R.string.public_admission_address_label)) },
            maxLines = 3,
            isError = showValidationError && address.isBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("public_adm_address_input")
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(stringResource(R.string.field_notes)) },
            placeholder = { Text("ব্যাচের সময় বা কোনো বিশেষ তথ্য (ঐচ্ছিক)") },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("public_adm_notes_input")
        )

        if (showValidationError && validationText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = validationText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        Button(
            onClick = submit@{
                focusManager.clearFocus()
                val normalizedPhone = normalizeBengaliDigitsToAscii(guardianPhone.trim())
                if (fullName.isBlank() || guardianName.isBlank() || normalizedPhone.length < 7 || address.isBlank()) {
                    showValidationError = true
                    validationText = "অনুগ্রহ করে শিক্ষার্থীর নাম, অভিভাবকের নাম, সঠিক মোবাইল নম্বর (কমপক্ষে ৭ ডিজিট) এবং ঠিকানা পূরণ করুন।"
                    return@submit
                }
                if (!isSignedIn) {
                    onError("আবেদন জমা দিতে উপরে Google অ্যাকাউন্ট দিয়ে সংযুক্ত হোন।")
                    onRequireSignIn()
                    return@submit
                }
                showValidationError = false
                validationText = ""
                isSubmitting = true
                val uniqueCode = "${AdmissionHelper.generateApplicationCode()}-${Random.nextInt(10, 99)}"
                val entity = AdmissionApplicationEntity(
                    applicationCode = uniqueCode,
                    fullName = fullName.trim(),
                    className = className.trim(),
                    section = section.trim(),
                    gender = gender.trim().ifBlank { "ছাত্র" },
                    guardianName = guardianName.trim(),
                    guardianPhone = normalizedPhone,
                    address = address.trim(),
                    dateOfBirth = dateOfBirth.trim(),
                    bloodGroup = bloodGroup.trim(),
                    previousSchool = previousSchool.trim(),
                    notes = notes.trim(),
                    status = AdmissionStatus.PENDING.key
                )
                scope.launch {
                    val result = repository.submitApplication(entity)
                    isSubmitting = false
                    result.onSuccess { record ->
                        fullName = ""
                        section = ""
                        bloodGroup = ""
                        dateOfBirth = ""
                        guardianName = ""
                        guardianPhone = ""
                        previousSchool = ""
                        address = ""
                        notes = ""
                        onSubmitted(record)
                    }.onFailure { err ->
                        onError(err.message ?: "অনলাইন আবেদন জমা দেওয়া যায়নি। ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন।")
                    }
                }
            },
            enabled = !isSubmitting,
            colors = ButtonDefaults.buttonColors(
                containerColor = IconEmerald,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("public_adm_submit_button")
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
            } else {
                Icon(Icons.Outlined.HowToReg, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = stringResource(R.string.public_admission_submit_button),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(Modifier.height(4.dp))
        TeacherContactCard(compact = true)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PublicMyApplicationsTab(
    isSignedIn: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    applications: List<CloudAdmissionRecord>,
    onSignInClick: () -> Unit,
    onRefresh: () -> Unit,
    onGoToForm: () -> Unit
) {
    val context = LocalContext.current

    if (!isSignedIn) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyStatePanel(
                title = "আবেদনের অবস্থা দেখতে সংযুক্ত হোন",
                body = "আপনার জমা দেওয়া অনলাইন ভর্তি আবেদনের অনুমোদন, রোল নম্বর ও বেতনের তথ্য দেখতে Google অ্যাকাউন্ট দিয়ে সংযুক্ত হোন।",
                showIllustration = false
            )
            Button(
                onClick = onSignInClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IconRoyalBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("public_adm_my_apps_signin_button")
            ) {
                Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.public_admission_google_button), fontWeight = FontWeight.Bold)
            }
            TeacherContactCard(compact = true)
        }
        return
    }

    if (isLoading && applications.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = IconEmerald)
                Text(
                    text = "আবেদনের তথ্য লোড হচ্ছে...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (!errorMessage.isNullOrBlank() && applications.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("public_adm_retry_button")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_retry))
            }
        }
        return
    }

    if (applications.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyStatePanel(
                title = "কোনো অনলাইন আবেদন পাওয়া যায়নি",
                body = "আপনি এখনও এই অ্যাকাউন্ট থেকে কোনো ভর্তি আবেদন জমা দেননি। 'ভর্তি ফর্ম' ট্যাবে গিয়ে নতুন আবেদন করুন।",
                showIllustration = false
            )
            Button(
                onClick = onGoToForm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IconEmerald,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("public_adm_go_form_button")
            ) {
                Icon(Icons.Outlined.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("এখনই ভর্তি আবেদন করুন", fontWeight = FontWeight.Bold)
            }
            TeacherContactCard(compact = true)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(applications, key = { it.applicationCode }) { record ->
            val status = AdmissionStatus.fromKey(record.status)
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
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        RoundedCornerShape(18.dp)
                    )
                    .testTag("public_adm_card_${record.applicationCode}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.fullName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${record.className} • ${record.applicationCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(status.labelBn, bg, fg)
                    }

                    Text(
                        text = "অভিভাবক: ${record.guardianName} (${record.guardianPhone.toBengaliDigits()})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (record.address.isNotBlank()) {
                        Text(
                            text = "ঠিকানা: ${record.address}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "জমার তারিখ: ${DateHelper.formatDisplayBn(DateHelper.millisToIso(record.submittedAtMillis))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (status == AdmissionStatus.APPROVED) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusPaidBgLight,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "অভিনন্দন! আপনার ভর্তি অনুমোদিত হয়েছে।",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StatusPresentColor
                                )
                                if (record.assignedRoll.isNotBlank()) {
                                    Text(
                                        text = "নির্ধারিত রোল নম্বর: ${record.assignedRoll.toBengaliDigits()}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (record.monthlyFee > 0.0) {
                                    Text(
                                        text = "মাসিক বেতন: ${record.monthlyFee.formatTaka()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (record.assignedRoll.isNotBlank()) {
                                    Text(
                                        text = "এখন এই মোবাইল নম্বর ও রোল নম্বর দিয়ে শিক্ষার্থী পোর্টালে লগইন করতে পারবেন।",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (record.teacherNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "শিক্ষকের মন্তব্য: ${record.teacherNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                ShareHelper.shareText(
                                    context = context,
                                    title = "CBS Physics ভর্তি আবেদন — ${record.applicationCode}",
                                    content = AdmissionHelper.buildApplicationSlipText(record.toEntity())
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("কপি শেয়ার করুন")
                        }
                    }
                }
            }
        }

        item {
            TeacherContactCard(compact = true)
            Spacer(Modifier.height(16.dp))
        }
    }
}

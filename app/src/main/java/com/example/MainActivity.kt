package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AdmissionStatus
import com.example.data.local.PathshalaDatabase
import com.example.data.local.StudentEntity
import com.example.data.repository.PathshalaRepository
import com.example.ui.PathshalaViewModel
import com.example.ui.components.AppOverflowMenu
import com.example.ui.components.ColorfulBrandTitle
import com.example.ui.components.ManageClassesDialog
import com.example.ui.components.TeacherContactDialog
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconSky
import com.example.ui.theme.IconViolet
import com.example.ui.screens.AddResultSheet
import com.example.ui.screens.AppAuthScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.ClassRoutineScreen
import com.example.ui.screens.CollectFeeSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportDataSheet
import com.example.ui.screens.FeesScreen
import com.example.ui.screens.OnlineAdmissionScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.screens.ShareStudentIdSheet
import com.example.ui.screens.SmsComposerSheet
import com.example.ui.screens.SmsGatewaySettingsSheet
import com.example.ui.screens.SmsTemplateType
import com.example.ui.screens.StudentDetailScreen
import com.example.ui.screens.StudentFormSheet
import com.example.ui.screens.StudentPortalLocalStore
import com.example.ui.screens.StudentPortalScreen
import com.example.ui.screens.StudentPortalSession
import com.example.ui.screens.StudentsScreen
import com.example.ui.theme.PathshalaTheme
import com.example.util.AcademicConstants
import com.example.util.AutoBackupManager
import com.example.util.CustomClassesStore
import com.example.util.DateHelper
import com.example.util.ExportGenerator
import com.example.util.FullBackupPayload
import com.example.util.SmsGatewayManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.components.ShareHelper
import com.example.util.buildAbsenceSmsText
import com.example.util.buildClassRoutineSmsText
import com.example.util.buildExamScheduleSmsText
import com.example.util.buildFeeDueSmsText
import com.example.util.buildFullStudentReportCardText
import com.example.util.buildStudentIdShareText
import com.example.util.displayStudentId
import com.example.util.toBengaliDigits

private data class SmsComposerRequest(
    val recipients: List<StudentEntity>,
    val message: String,
    val template: SmsTemplateType
)

private data class ResultFormRequest(
    val studentId: Long? = null,
    val examName: String? = null,
    val subject: String? = null,
    val fullMarks: Double? = null,
    val examDate: String? = null
)

enum class PathshalaTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accentColor: Color
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, IconEmerald),
    STUDENTS("students", R.string.nav_students, Icons.Filled.Groups, Icons.Outlined.Groups, IconRoyalBlue),
    ATTENDANCE("attendance", R.string.nav_attendance, Icons.Filled.FactCheck, Icons.Outlined.FactCheck, IconGreen),
    RESULTS("results", R.string.nav_results, Icons.Filled.Grade, Icons.Outlined.Grade, IconAmber),
    FEES("fees", R.string.nav_fees, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, IconViolet)
}

class MainActivity : ComponentActivity() {
    private var incomingCardUri by mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_VIEW) {
            incomingCardUri = intent.data
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.action == Intent.ACTION_VIEW) {
            incomingCardUri = intent?.data
        }

        val db = PathshalaDatabase.getInstance(applicationContext)
        val repository = PathshalaRepository(db.pathshalaDao())

        setContent {
            PathshalaTheme {
                val vm: PathshalaViewModel = viewModel(
                    factory = PathshalaViewModel.factory(
                        repository = repository,
                        initialCustomClasses = CustomClassesStore.load(applicationContext),
                        onSaveCustomClasses = { list -> CustomClassesStore.save(applicationContext, list) }
                    )
                )
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val localPayload = remember(
                    uiState.students,
                    uiState.attendance,
                    uiState.results,
                    uiState.payments,
                    uiState.examSchedules,
                    uiState.classRoutines
                ) {
                    FullBackupPayload(
                        students = uiState.students,
                        attendance = uiState.attendance,
                        results = uiState.results,
                        payments = uiState.payments,
                        applications = uiState.applications,
                        examSchedules = uiState.examSchedules,
                        classRoutines = uiState.classRoutines,
                        customClasses = uiState.customClasses
                    )
                }

                var isUnlocked by remember { mutableStateOf(false) }
                var activeStudentPortal by remember { mutableStateOf<StudentPortalSession?>(null) }
                var authInitialTab by remember { mutableIntStateOf(0) }
                var incomingVersion by remember { mutableIntStateOf(0) }
                var incomingStudentNotice by remember { mutableStateOf<String?>(null) }
                var incomingPrefillId by remember { mutableStateOf<String?>(null) }

                val incomingUri = incomingCardUri

                LaunchedEffect(incomingUri) {
                    val uri = incomingUri ?: return@LaunchedEffect
                    incomingCardUri = null
                    val readRes = ExportGenerator.readTextFromUri(applicationContext, uri)
                    val text = readRes.getOrNull() ?: return@LaunchedEffect
                    val parsed = withContext(Dispatchers.Default) {
                        ExportGenerator.parseFullBackupJson(text)
                    }.getOrNull() ?: return@LaunchedEffect
                    if (parsed.students.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            StudentPortalLocalStore.saveCachedPayloadJson(
                                context = applicationContext,
                                jsonText = text,
                                sourceLabel = "শিক্ষার্থী কার্ড"
                            )
                        }
                        if (parsed.students.size == 1) {
                            val single = parsed.students.first()
                            activeStudentPortal = StudentPortalSession(
                                student = single,
                                attendance = parsed.attendance,
                                results = parsed.results,
                                payments = parsed.payments,
                                examSchedules = parsed.examSchedules,
                                classRoutines = parsed.classRoutines,
                                sourceLabelBn = "শিক্ষার্থী কার্ড",
                                refreshDriveUrl = StudentPortalLocalStore.getDriveUrl(applicationContext)
                                    .takeIf { AutoBackupManager.isValidHttpsUrl(it) }
                            )
                        } else {
                            authInitialTab = 1
                            incomingPrefillId = null
                            incomingStudentNotice = "শিক্ষার্থীদের তালিকা লোড হয়েছে (${parsed.students.size.toBengaliDigits()} জন)। এখন আপনার আইডি/রোল ও মোবাইলের শেষ ৪+ সংখ্যা দিয়ে প্রবেশ করুন।"
                            incomingVersion += 1
                        }
                    }
                }

                val rootMode = when {
                    activeStudentPortal != null -> "student_portal"
                    isUnlocked -> "teacher_app"
                    else -> "auth_gate"
                }

                Crossfade(
                    targetState = rootMode,
                    label = "auth_gate_crossfade"
                ) { mode ->
                    when (mode) {
                        "student_portal" -> {
                            val session = activeStudentPortal
                            if (session != null) {
                                StudentPortalScreen(
                                    initialSession = session,
                                    onLogout = { activeStudentPortal = null }
                                )
                            }
                        }
                        "teacher_app" -> PathshalaApp(
                            viewModel = vm,
                            onLockApp = { isUnlocked = false }
                        )
                        else -> AppAuthScreen(
                            localPayload = localPayload,
                            isDataLoaded = uiState.isLoaded,
                            initialTab = authInitialTab,
                            incomingVersion = incomingVersion,
                            incomingStudentNotice = incomingStudentNotice,
                            incomingPrefillId = incomingPrefillId,
                            onUnlocked = { isUnlocked = true },
                            onStudentAuthenticated = { session ->
                                activeStudentPortal = session
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PathshalaApp(
    viewModel: PathshalaViewModel,
    onLockApp: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(PathshalaTab.DASHBOARD) }
    var activeStudentDetailId by remember { mutableStateOf<Long?>(null) }

    // Global Modal Sheets
    var showStudentForm by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentEntity?>(null) }

    var resultFormRequest by remember { mutableStateOf<ResultFormRequest?>(null) }

    var showFeeForm by remember { mutableStateOf(false) }
    var preselectedFeeStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var suggestedFeeAmount by remember { mutableStateOf<Double?>(null) }

    var smsRequest by remember { mutableStateOf<SmsComposerRequest?>(null) }
    var shareIdStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showOnlineAdmission by remember { mutableStateOf(false) }
    var showClassRoutine by remember { mutableStateOf(false) }
    var showManageClasses by remember { mutableStateOf(false) }
    var showSmsGatewaySettings by remember { mutableStateOf(false) }
    var showTeacherContact by remember { mutableStateOf(false) }
    var resultsInitialSubTab by remember { mutableIntStateOf(0) }
    var resultsSubTabVersion by remember { mutableIntStateOf(0) }
    var statusRefreshTick by remember { mutableIntStateOf(0) }
    val uiScope = rememberCoroutineScope()
    val context = LocalContext.current
    val autoBackupState = remember(statusRefreshTick, showExportSheet, state.students.size) {
        AutoBackupManager.loadState(context)
    }
    val smsGatewayReady = remember(statusRefreshTick, showSmsGatewaySettings) {
        SmsGatewayManager.loadConfig(context).isConfigured
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Schedule reliable periodic background backup whenever app starts
    LaunchedEffect(Unit) {
        AutoBackupManager.schedulePeriodicBackup(context)
    }

    // Automatic debounced Google Drive / folder backup whenever data changes
    LaunchedEffect(
        state.isLoaded,
        state.students,
        state.attendance,
        state.results,
        state.payments,
        state.applications,
        state.examSchedules,
        state.classRoutines,
        state.customClasses
    ) {
        if (!state.isLoaded) return@LaunchedEffect
        val autoState = AutoBackupManager.loadState(context)
        if (!autoState.enabled || !autoState.hasAnyAutoTarget) return@LaunchedEffect
        delay(1500L)
        val deterministicJson = ExportGenerator.buildFullBackupJson(state, includeTimestamp = false)
        val res = AutoBackupManager.runAutoBackup(context, deterministicJson, force = false)
        if (!res.success && !res.skippedUnchanged) {
            // Queue background retry for when network becomes available
            AutoBackupManager.enqueueOneShotBackup(context, delayMillis = 5_000L)
        }
    }

    val openStudentForm: (StudentEntity?) -> Unit = { student ->
        editingStudent = student
        showStudentForm = true
    }

    val openResultForm: (ResultFormRequest) -> Unit = { request ->
        if (state.students.isEmpty()) {
            openStudentForm(null)
        } else {
            resultFormRequest = request
        }
    }

    val openFeeForm: (StudentEntity?, Double?) -> Unit = { student, amount ->
        if (state.students.isEmpty()) {
            openStudentForm(null)
        } else {
            preselectedFeeStudent = student
            suggestedFeeAmount = amount
            showFeeForm = true
        }
    }

    val activeStudent = activeStudentDetailId?.let { id ->
        state.students.firstOrNull { it.id == id }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        if (showClassRoutine) {
            ClassRoutineScreen(
                routines = state.classRoutines,
                allClasses = state.allClasses,
                snackbarHostState = snackbarHostState,
                onBack = { showClassRoutine = false },
                onSaveRoutines = { entries, onSaved ->
                    viewModel.saveClassRoutines(entries, onSaved)
                },
                onUpdateRoutine = { updated, onSaved ->
                    viewModel.saveClassRoutine(updated, onSaved)
                },
                onDeleteRoutine = { id ->
                    viewModel.deleteClassRoutine(id)
                },
                onShareRoutineSms = { list, label ->
                    val matchingStudents = if (label == "সকল শ্রেণি") {
                        state.students
                    } else {
                        state.students.filter { it.className == label }
                    }
                    smsRequest = SmsComposerRequest(
                        recipients = matchingStudents,
                        message = buildClassRoutineSmsText(list, label),
                        template = SmsTemplateType.CUSTOM
                    )
                }
            )
        } else if (showOnlineAdmission) {
            OnlineAdmissionScreen(
                applications = state.applications,
                allClasses = state.allClasses,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
                onBack = { showOnlineAdmission = false }
            )
        } else if (activeStudent != null) {
            StudentDetailScreen(
                student = activeStudent,
                attendance = state.attendance,
                results = state.results,
                payments = state.payments,
                snackbarHostState = snackbarHostState,
                onBack = { activeStudentDetailId = null },
                onEditStudent = { openStudentForm(activeStudent) },
                onDeleteStudent = {
                    viewModel.deleteStudent(activeStudent.id) {
                        activeStudentDetailId = null
                    }
                },
                onAddResult = { openResultForm(ResultFormRequest(studentId = activeStudent.id)) },
                onCollectFee = {
                    val (y, m) = DateHelper.currentYearMonth()
                    val paidThisMonth = state.payments
                        .filter { it.studentId == activeStudent.id && it.year == y && it.month == m }
                        .sumOf { it.amountPaid }
                    val due = (activeStudent.monthlyFee - paidThisMonth).coerceAtLeast(0.0)
                    openFeeForm(activeStudent, if (due > 0) due else activeStudent.monthlyFee)
                },
                onSmsStudent = {
                    smsRequest = SmsComposerRequest(
                        recipients = listOf(activeStudent),
                        message = "সম্মানিত অভিভাবক, ",
                        template = SmsTemplateType.CUSTOM
                    )
                },
                onDeleteResult = { viewModel.deleteResult(it) },
                onDeletePayment = { viewModel.deletePayment(it) },
                onShareStudentId = { shareIdStudent = activeStudent }
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Spacer(Modifier.height(12.dp))
                        PathshalaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                        tint = if (selected) tab.accentColor else tab.accentColor.copy(alpha = 0.72f)
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(tab.labelRes),
                                        color = if (selected) tab.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                    selectedIconColor = tab.accentColor,
                                    selectedTextColor = tab.accentColor,
                                    indicatorColor = tab.accentColor.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                if (currentTab == PathshalaTab.DASHBOARD) {
                                    androidx.compose.foundation.layout.Column {
                                        ColorfulBrandTitle(
                                            text = stringResource(R.string.app_name),
                                            showAccentBar = true
                                        )
                                        Text(
                                            text = "স্মার্ট ডিজিটাল কোচিং ম্যানেজমেন্ট",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = IconRoyalBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(currentTab.accentColor.copy(alpha = 0.15f))
                                        ) {
                                            Icon(
                                                imageVector = currentTab.selectedIcon,
                                                contentDescription = null,
                                                tint = currentTab.accentColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = stringResource(currentTab.labelRes),
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = currentTab.accentColor
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showExportSheet = true },
                                    modifier = Modifier.testTag("topbar_export_button")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(IconSky.copy(alpha = 0.14f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Download,
                                            contentDescription = stringResource(R.string.action_download),
                                            tint = IconSky,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                AppOverflowMenu(
                                    currentTab = currentTab,
                                    pendingApplicationsCount = state.applications.count {
                                        it.status == AdmissionStatus.PENDING.key
                                    },
                                    onSelectTab = { tab ->
                                        if (tab == PathshalaTab.RESULTS) {
                                            resultsInitialSubTab = 0
                                            resultsSubTabVersion += 1
                                        }
                                        currentTab = tab
                                    },
                                    onOpenClassRoutine = { showClassRoutine = true },
                                    onOpenExamSchedule = {
                                        resultsInitialSubTab = 1
                                        resultsSubTabVersion += 1
                                        currentTab = PathshalaTab.RESULTS
                                    },
                                    onOpenOnlineAdmission = { showOnlineAdmission = true },
                                    onAddStudent = { openStudentForm(null) },
                                    onAddResult = { openResultForm(ResultFormRequest()) },
                                    onCollectFee = { openFeeForm(null, null) },
                                    onOpenSmsComposer = {
                                        smsRequest = SmsComposerRequest(
                                            recipients = emptyList(),
                                            message = "সম্মানিত অভিভাবক, ",
                                            template = SmsTemplateType.CUSTOM
                                        )
                                    },
                                    onManageClasses = { showManageClasses = true },
                                    onOpenSmsGatewaySettings = { showSmsGatewaySettings = true },
                                    onOpenBackupExport = { showExportSheet = true },
                                    onOpenTeacherContact = { showTeacherContact = true },
                                    onLockApp = onLockApp
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp
                            ) {
                                PathshalaTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                                tint = if (selected) tab.accentColor else tab.accentColor.copy(alpha = 0.72f)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = tab.accentColor,
                                            selectedTextColor = tab.accentColor,
                                            unselectedIconColor = tab.accentColor.copy(alpha = 0.72f),
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = tab.accentColor.copy(alpha = 0.16f)
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Crossfade(
                            targetState = currentTab,
                            label = "main_tab_crossfade",
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                        ) { tab ->
                            when (tab) {
                                PathshalaTab.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onAddStudentClick = { openStudentForm(null) },
                                    onTakeAttendanceClick = { currentTab = PathshalaTab.ATTENDANCE },
                                    onAddResultClick = { openResultForm(ResultFormRequest()) },
                                    onCollectFeeClick = { openFeeForm(null, null) },
                                    onSendSmsClick = {
                                        smsRequest = SmsComposerRequest(
                                            recipients = emptyList(),
                                            message = "সম্মানিত অভিভাবক, ",
                                            template = SmsTemplateType.CUSTOM
                                        )
                                    },
                                    onExportDataClick = { showExportSheet = true },
                                    onOpenAdmissionClick = { showOnlineAdmission = true },
                                    onOpenClassRoutineClick = { showClassRoutine = true },
                                    onOpenExamScheduleClick = {
                                        resultsInitialSubTab = 1
                                        resultsSubTabVersion += 1
                                        currentTab = PathshalaTab.RESULTS
                                    },
                                    onOpenSmsGatewayClick = { showSmsGatewaySettings = true },
                                    onNavigateToStudents = { currentTab = PathshalaTab.STUDENTS },
                                    onStudentClick = { activeStudentDetailId = it },
                                    onQuickPayStudent = { student, due ->
                                        val (y, m) = DateHelper.currentYearMonth()
                                        viewModel.setFeeYearMonth(y, m)
                                        openFeeForm(student, due)
                                    },
                                    onNavigateToFees = { currentTab = PathshalaTab.FEES },
                                    isAutoBackupActive = autoBackupState.enabled && autoBackupState.hasAnyAutoTarget,
                                    isSmsGatewayReady = smsGatewayReady
                                )
                                PathshalaTab.STUDENTS -> StudentsScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onAddStudentClick = { openStudentForm(null) },
                                    onStudentClick = { activeStudentDetailId = it },
                                    onSmsStudent = { st ->
                                        smsRequest = SmsComposerRequest(
                                            recipients = listOf(st),
                                            message = "সম্মানিত অভিভাবক, ",
                                            template = SmsTemplateType.CUSTOM
                                        )
                                    },
                                    onBulkSms = { list ->
                                        smsRequest = SmsComposerRequest(
                                            recipients = list,
                                            message = "সম্মানিত অভিভাবক, ",
                                            template = SmsTemplateType.CUSTOM
                                        )
                                    }
                                )
                                PathshalaTab.ATTENDANCE -> AttendanceScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onAddStudentClick = { openStudentForm(null) },
                                    onStudentClick = { activeStudentDetailId = it },
                                    onSmsAbsentStudents = { list, isoDate ->
                                        smsRequest = SmsComposerRequest(
                                            recipients = list,
                                            message = buildAbsenceSmsText(list.singleOrNull(), isoDate),
                                            template = SmsTemplateType.ABSENT
                                        )
                                    }
                                )
                                PathshalaTab.RESULTS -> ResultsScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onAddResultClick = { openResultForm(ResultFormRequest()) },
                                    onAddStudentClick = { openStudentForm(null) },
                                    onAddResultForSchedule = { schedule ->
                                        openResultForm(
                                            ResultFormRequest(
                                                examName = schedule.title,
                                                subject = schedule.subject,
                                                fullMarks = schedule.fullMarks,
                                                examDate = schedule.examDate
                                            )
                                        )
                                    },
                                    onSmsExamSchedule = { schedule ->
                                        val matchingStudents = if (schedule.className.isBlank()) {
                                            state.students
                                        } else {
                                            state.students.filter { it.className == schedule.className }
                                        }
                                        smsRequest = SmsComposerRequest(
                                            recipients = matchingStudents,
                                            message = buildExamScheduleSmsText(schedule),
                                            template = SmsTemplateType.CUSTOM
                                        )
                                    },
                                    initialSubTab = resultsInitialSubTab,
                                    subTabVersion = resultsSubTabVersion
                                )
                                PathshalaTab.FEES -> FeesScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onAddStudentClick = { openStudentForm(null) },
                                    onCollectForStudent = { st, amt -> openFeeForm(st, amt) },
                                    onStudentClick = { activeStudentDetailId = it },
                                    onSmsStudentDue = { st, due, y, m ->
                                        smsRequest = SmsComposerRequest(
                                            recipients = listOf(st),
                                            message = buildFeeDueSmsText(st, y, m, due),
                                            template = SmsTemplateType.FEE_DUE
                                        )
                                    },
                                    onSmsAllDue = { list, y, m ->
                                        smsRequest = SmsComposerRequest(
                                            recipients = list,
                                            message = buildFeeDueSmsText(list.singleOrNull(), y, m),
                                            template = SmsTemplateType.FEE_DUE
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStudentForm) {
        StudentFormSheet(
            existingStudent = editingStudent,
            allClasses = state.allClasses,
            onAddCustomClass = { name, onAdded -> viewModel.addCustomClass(name, onAdded) },
            onDismiss = {
                showStudentForm = false
                editingStudent = null
            },
            onSave = { student ->
                viewModel.saveStudent(student) {
                    showStudentForm = false
                    editingStudent = null
                }
            }
        )
    }

    val activeResultReq = resultFormRequest
    if (activeResultReq != null && state.students.isNotEmpty()) {
        val availableSubjects = remember(state.examSchedules, state.results) {
            (AcademicConstants.subjects +
                state.examSchedules.map { it.subject } +
                state.results.map { it.subject })
                .filter { it.isNotBlank() }
                .distinct()
        }
        AddResultSheet(
            students = state.students,
            preselectedStudentId = activeResultReq.studentId,
            defaultExamName = activeResultReq.examName ?: state.selectedExamFilter,
            defaultSubject = activeResultReq.subject ?: AcademicConstants.subjects.first(),
            defaultFullMarks = activeResultReq.fullMarks ?: 100.0,
            defaultExamDate = activeResultReq.examDate ?: DateHelper.todayIso(),
            availableExams = state.availableExams,
            availableSubjects = availableSubjects,
            examSchedules = state.examSchedules,
            onDismiss = { resultFormRequest = null },
            onSave = { result ->
                viewModel.saveResult(result) {
                    resultFormRequest = null
                }
            }
        )
    }

    if (showFeeForm && state.students.isNotEmpty()) {
        CollectFeeSheet(
            students = state.students,
            preselectedStudent = preselectedFeeStudent,
            suggestedAmount = suggestedFeeAmount,
            year = state.selectedFeeYear,
            month = state.selectedFeeMonth,
            onDismiss = {
                showFeeForm = false
                preselectedFeeStudent = null
                suggestedFeeAmount = null
            },
            onSave = { payment ->
                viewModel.recordFeePayment(payment) {
                    showFeeForm = false
                    preselectedFeeStudent = null
                    suggestedFeeAmount = null
                }
            }
        )
    }

    val activeSms = smsRequest
    if (activeSms != null) {
        SmsComposerSheet(
            allStudents = state.students,
            initialRecipients = activeSms.recipients,
            initialMessage = activeSms.message,
            initialTemplate = activeSms.template,
            selectedFeeYear = state.selectedFeeYear,
            selectedFeeMonth = state.selectedFeeMonth,
            selectedAttendanceDate = state.selectedAttendanceDate,
            onDismiss = { smsRequest = null }
        )
    }

    if (showExportSheet) {
        ExportDataSheet(
            state = state,
            onMessage = { msg ->
                uiScope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onRestoreBackupJson = { jsonText, onComplete ->
                viewModel.restoreBackupJson(jsonText, onComplete)
            },
            onLockApp = {
                showExportSheet = false
                onLockApp()
            },
            onDismiss = {
                showExportSheet = false
                statusRefreshTick += 1
            }
        )
    }

    val idStudent = shareIdStudent
    if (idStudent != null) {
        ShareStudentIdSheet(
            student = idStudent,
            onShareReportCard = {
                val report = buildFullStudentReportCardText(
                    student = idStudent,
                    attendance = state.attendance,
                    results = state.results,
                    payments = state.payments,
                    classRoutines = state.classRoutines,
                    examSchedules = state.examSchedules
                )
                ShareHelper.shareText(
                    context,
                    "রিপোর্ট কার্ড — ${idStudent.fullName}",
                    report
                )
            },
            onSendSmsWithId = {
                smsRequest = SmsComposerRequest(
                    recipients = listOf(idStudent),
                    message = buildStudentIdShareText(idStudent),
                    template = SmsTemplateType.CUSTOM
                )
            },
            onSharePersonalJson = {
                uiScope.launch {
                    val json = ExportGenerator.buildSingleStudentPortalJson(idStudent, state)
                    ExportGenerator.shareSingleStudentJson(context, idStudent, json)
                        .onFailure {
                            snackbarHostState.showSnackbar("শিক্ষার্থী কার্ড তৈরি করা যায়নি।")
                        }
                }
            },
            onDismiss = { shareIdStudent = null }
        )
    }

    if (showManageClasses) {
        ManageClassesDialog(
            customClasses = state.customClasses,
            onAddCustomClass = { name -> viewModel.addCustomClass(name) },
            onRemoveCustomClass = { name -> viewModel.removeCustomClass(name) },
            onDismiss = { showManageClasses = false }
        )
    }

    if (showSmsGatewaySettings) {
        SmsGatewaySettingsSheet(
            initialConfig = remember(showSmsGatewaySettings) {
                SmsGatewayManager.loadConfig(context)
            },
            onConfigChanged = {
                statusRefreshTick += 1
                uiScope.launch {
                    snackbarHostState.showSnackbar("SMS গেটওয়ে সেটিংস হালনাগাদ হয়েছে")
                }
            },
            onDismiss = {
                showSmsGatewaySettings = false
                statusRefreshTick += 1
            }
        )
    }

    if (showTeacherContact) {
        TeacherContactDialog(onDismiss = { showTeacherContact = false })
    }
}

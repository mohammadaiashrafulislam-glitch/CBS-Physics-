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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bloodtype
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.RoutineDays
import com.example.data.local.StudentEntity
import com.example.ui.components.ColorfulBrandTitle
import com.example.ui.components.ProgressRingChart
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StyledMenuButton
import com.example.ui.components.TeacherContactCard
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconCyan
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconIndigo
import com.example.ui.theme.IconPink
import com.example.ui.theme.IconRose
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconSky
import com.example.ui.theme.IconViolet
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusExcusedBgLight
import com.example.ui.theme.StatusExcusedColor
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPartialBgLight
import com.example.ui.theme.StatusPresentColor
import androidx.compose.ui.unit.sp
import com.example.util.AcademicConstants
import com.example.util.AutoBackupManager
import com.example.util.DateHelper
import com.example.util.ExportGenerator
import com.example.util.GradeCalculator
import com.example.util.StudentDocumentConfigStore
import com.example.util.StudentDocumentPdfHelper
import com.example.util.StudentDocumentType
import com.example.util.buildFullStudentReportCardText
import com.example.util.buildStudentIdShareText
import com.example.util.displayStudentId
import com.example.util.formatDecimalBn
import com.example.util.formatMarks
import com.example.util.formatTaka
import com.example.util.shareMarksheetText
import com.example.util.shareReceiptText
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class StudentPortalSession(
    val student: StudentEntity,
    val attendance: List<AttendanceEntity>,
    val results: List<ExamResultEntity>,
    val payments: List<FeePaymentEntity>,
    val examSchedules: List<ExamScheduleEntity>,
    val classRoutines: List<ClassRoutineEntity> = emptyList(),
    val sourceLabelBn: String,
    val refreshDriveUrl: String? = null,
    val refreshCloudHash: String? = null,
    val teacherOwnerUid: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentPortalScreen(
    initialSession: StudentPortalSession,
    onLogout: () -> Unit,
    initialTab: Int = 0,
    tabVersion: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var session by remember(initialSession) { mutableStateOf(initialSession) }
    var selectedTab by remember(initialTab, tabVersion) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }

    BackHandler {
        if (selectedTab != 0) {
            selectedTab = 0
        } else {
            activity?.moveTaskToBack(true)
        }
    }
    var isRefreshing by remember { mutableStateOf(false) }
    var showPortalMenu by remember { mutableStateOf(false) }
    var showFeedbackSheet by remember { mutableStateOf(false) }

    val student = session.student
    val studentIdCode = remember(student.id) { student.displayStudentId() }

    val studentAttendance = remember(session.attendance, student.id) {
        session.attendance.filter { it.studentId == student.id }.sortedByDescending { it.date }
    }
    val studentResults = remember(session.results, student.id) {
        session.results.filter { it.studentId == student.id }.sortedByDescending { it.createdAt }
    }
    val studentPayments = remember(session.payments, student.id) {
        session.payments
            .filter { it.studentId == student.id }
            .sortedWith(
                compareByDescending<FeePaymentEntity> { it.year }
                    .thenByDescending { it.month }
                    .thenByDescending { it.id }
            )
    }
    val studentSchedules = remember(session.examSchedules, student.className) {
        session.examSchedules
            .filter { it.className.isBlank() || it.className == student.className }
            .sortedWith(compareBy<ExamScheduleEntity>({ it.examDate }, { it.examTime }, { it.title }))
    }
    val studentRoutines = remember(session.classRoutines, student.className) {
        session.classRoutines
            .filter { it.className.isBlank() || it.className == student.className }
            .sortedWith(compareBy<ClassRoutineEntity>({ it.dayOfWeek }, { it.startTime }, { it.id }))
    }

    val tabLabels = listOf(
        stringResource(R.string.student_portal_tab_profile),
        stringResource(R.string.student_portal_tab_results),
        stringResource(R.string.student_portal_tab_schedule),
        stringResource(R.string.student_portal_tab_attendance),
        stringResource(R.string.student_portal_tab_fees)
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ID: $studentIdCode • ${session.sourceLabelBn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showFeedbackSheet = true },
                        modifier = Modifier.testTag("student_portal_topbar_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Forum,
                            contentDescription = stringResource(R.string.feedback_send_title),
                            tint = IconPink
                        )
                    }
                    val driveUrl = session.refreshDriveUrl
                    val cloudHash = session.refreshCloudHash
                    val canRefresh = !cloudHash.isNullOrBlank() || !driveUrl.isNullOrBlank()
                    val runRefresh: () -> Unit = {
                        if (canRefresh && !isRefreshing) {
                            isRefreshing = true
                            scope.launch {
                                if (!cloudHash.isNullOrBlank() && com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) {
                                    val cloudRes = com.example.data.cloud.CloudSyncRepository(context)
                                        .refreshStudentPortalByHash(cloudHash)
                                    val refreshed = cloudRes.getOrNull()
                                    isRefreshing = false
                                    if (refreshed != null) {
                                        session = refreshed
                                        snackbarHostState.showSnackbar("ক্লাউড থেকে সর্বশেষ তথ্য হালনাগাদ হয়েছে")
                                    } else {
                                        snackbarHostState.showSnackbar("হালনাগাদ করা যায়নি। ইন্টারনেট সংযোগ যাচাই করুন।")
                                    }
                                    return@launch
                                }
                                if (!driveUrl.isNullOrBlank()) {
                                    val res = AutoBackupManager.fetchLatestFromAppsScript(driveUrl)
                                    val payload = res.getOrNull()?.let {
                                        ExportGenerator.parseFullBackupJson(it).getOrNull()
                                    }
                                    val refreshedStudent = payload?.students?.firstOrNull { it.id == student.id }
                                    isRefreshing = false
                                    if (payload != null && refreshedStudent != null) {
                                        session = session.copy(
                                            student = refreshedStudent,
                                            attendance = payload.attendance,
                                            results = payload.results,
                                            payments = payload.payments,
                                            examSchedules = payload.examSchedules,
                                            classRoutines = payload.classRoutines
                                        )
                                        snackbarHostState.showSnackbar("সর্বশেষ তথ্য হালনাগাদ হয়েছে")
                                    } else {
                                        snackbarHostState.showSnackbar("হালনাগাদ করা যায়নি। ইন্টারনেট বা লিংক যাচাই করুন।")
                                    }
                                } else {
                                    isRefreshing = false
                                }
                            }
                        }
                    }
                    if (canRefresh) {
                        IconButton(
                            onClick = runRefresh,
                            modifier = Modifier.testTag("student_portal_refresh_button")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.student_portal_refresh),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Box {
                        StyledMenuButton(
                            onClick = { showPortalMenu = true },
                            testTag = "student_portal_more_menu_button"
                        )
                        DropdownMenu(
                            expanded = showPortalMenu,
                            onDismissRequest = { showPortalMenu = false },
                            shape = RoundedCornerShape(22.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 6.dp,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .widthIn(min = 256.dp, max = 292.dp)
                                .border(
                                    1.2.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            IconEmerald.copy(alpha = 0.4f),
                                            IconRoyalBlue.copy(alpha = 0.4f),
                                            IconViolet.copy(alpha = 0.4f),
                                            IconPink.copy(alpha = 0.35f)
                                        )
                                    ),
                                    RoundedCornerShape(22.dp)
                                )
                                .testTag("student_portal_overflow_menu")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                IconEmerald.copy(alpha = 0.12f),
                                                IconRoyalBlue.copy(alpha = 0.12f),
                                                IconViolet.copy(alpha = 0.14f)
                                            )
                                        ),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Column {
                                    ColorfulBrandTitle(fontSize = 18.sp, showAccentBar = true)
                                    Text(
                                        text = "শিক্ষার্থী পোর্টাল মেনু",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                            com.example.ui.components.MenuSectionLabel(
                                stringResource(R.string.menu_section_pages),
                                accentColor = IconRoyalBlue
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.student_portal_tab_profile),
                                icon = Icons.Outlined.Person,
                                iconColor = IconRoyalBlue,
                                selected = selectedTab == 0,
                                testTag = "student_menu_profile",
                                onClick = { showPortalMenu = false; selectedTab = 0 }
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.student_portal_tab_results),
                                icon = Icons.Outlined.Grade,
                                iconColor = IconAmber,
                                selected = selectedTab == 1,
                                testTag = "student_menu_results",
                                onClick = { showPortalMenu = false; selectedTab = 1 }
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.student_portal_tab_schedule),
                                icon = Icons.Outlined.EventNote,
                                iconColor = IconIndigo,
                                selected = selectedTab == 2,
                                testTag = "student_menu_schedule",
                                onClick = { showPortalMenu = false; selectedTab = 2 }
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.student_portal_tab_attendance),
                                icon = Icons.Outlined.FactCheck,
                                iconColor = IconGreen,
                                selected = selectedTab == 3,
                                testTag = "student_menu_attendance",
                                onClick = { showPortalMenu = false; selectedTab = 3 }
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.student_portal_tab_fees),
                                icon = Icons.Outlined.AccountBalanceWallet,
                                iconColor = IconViolet,
                                selected = selectedTab == 4,
                                testTag = "student_menu_fees",
                                onClick = { showPortalMenu = false; selectedTab = 4 }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.student_portal_share_my_report),
                                icon = Icons.Outlined.Share,
                                iconColor = IconCyan,
                                testTag = "student_menu_share_report",
                                onClick = {
                                    showPortalMenu = false
                                    val report = buildFullStudentReportCardText(
                                        student = student,
                                        attendance = studentAttendance,
                                        results = studentResults,
                                        payments = studentPayments,
                                        classRoutines = studentRoutines,
                                        examSchedules = studentSchedules
                                    )
                                    ShareHelper.shareText(
                                        context,
                                        "রিপোর্ট কার্ড — ${student.fullName}",
                                        report
                                    )
                                }
                            )
                            if (!driveUrl.isNullOrBlank()) {
                                com.example.ui.components.OverflowItem(
                                    label = stringResource(R.string.student_portal_refresh),
                                    icon = Icons.Outlined.Refresh,
                                    iconColor = IconSky,
                                    testTag = "student_menu_refresh",
                                    onClick = { showPortalMenu = false; runRefresh() }
                                )
                            }
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.feedback_send_title),
                                icon = Icons.Outlined.Forum,
                                iconColor = IconPink,
                                testTag = "student_menu_feedback",
                                onClick = { showPortalMenu = false; showFeedbackSheet = true }
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                            com.example.ui.components.MenuSectionLabel(
                                stringResource(R.string.menu_section_account),
                                accentColor = IconEmerald
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.menu_item_call_teacher),
                                icon = Icons.Outlined.Call,
                                iconColor = IconEmerald,
                                testTag = "student_menu_call_teacher",
                                onClick = {
                                    showPortalMenu = false
                                    ShareHelper.dialPhone(context, AcademicConstants.TEACHER_PHONE_RAW)
                                }
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.menu_item_whatsapp_teacher),
                                icon = Icons.Outlined.Chat,
                                iconColor = IconGreen,
                                testTag = "student_menu_whatsapp_teacher",
                                onClick = {
                                    showPortalMenu = false
                                    ShareHelper.openExternalUrl(context, AcademicConstants.TEACHER_WHATSAPP_URL)
                                }
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.menu_item_facebook_page),
                                icon = Icons.Outlined.Language,
                                iconColor = IconRoyalBlue,
                                testTag = "student_menu_facebook_page",
                                onClick = {
                                    showPortalMenu = false
                                    ShareHelper.openExternalUrl(context, AcademicConstants.TEACHER_FACEBOOK_URL)
                                }
                            )
                            com.example.ui.components.OverflowItem(
                                label = stringResource(R.string.student_portal_logout),
                                icon = Icons.AutoMirrored.Outlined.Logout,
                                iconColor = IconRose,
                                tint = IconRose,
                                testTag = "student_menu_logout",
                                onClick = {
                                    showPortalMenu = false
                                    onLogout()
                                }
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
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                val tabSpecs = listOf(
                    Triple(tabLabels[0], Icons.Outlined.Person, IconRoyalBlue),
                    Triple(tabLabels[1], Icons.Outlined.Grade, IconAmber),
                    Triple(tabLabels[2], Icons.Outlined.EventNote, IconIndigo),
                    Triple(tabLabels[3], Icons.Outlined.FactCheck, IconGreen),
                    Triple(tabLabels[4], Icons.Outlined.AccountBalanceWallet, IconViolet)
                )
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    tabSpecs.forEachIndexed { idx, (label, icon, accent) ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selectedTab == idx) accent else accent.copy(alpha = 0.72f),
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selectedTab == idx) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("student_portal_tab_$idx")
                        )
                    }
                }

                when (selectedTab) {
                    0 -> PortalProfileTab(
                        student = student,
                        attendance = studentAttendance,
                        results = studentResults,
                        payments = studentPayments,
                        upcomingExamsCount = studentSchedules.count { it.examDate >= DateHelper.todayIso() },
                        onSendFeedback = { showFeedbackSheet = true }
                    )
                    1 -> PortalResultsTab(
                        student = student,
                        results = studentResults,
                        onShareExam = { examName, list ->
                            ShareHelper.shareText(
                                context,
                                "${student.fullName} — নম্বরপত্র",
                                shareMarksheetText(student, examName, list)
                            )
                        }
                    )
                    2 -> PortalScheduleTab(
                        routines = studentRoutines,
                        schedules = studentSchedules
                    )
                    3 -> PortalAttendanceTab(records = studentAttendance)
                    4 -> PortalFeesTab(
                        student = student,
                        payments = studentPayments,
                        onShareReceipt = { pay ->
                            ShareHelper.shareText(
                                context,
                                "বেতন রসিদ",
                                shareReceiptText(student, pay)
                            )
                        }
                    )
                }
            }
        }
    }

    if (showFeedbackSheet) {
        StudentChatSheet(
            student = student,
            teacherOwnerUid = session.teacherOwnerUid,
            onDismiss = { showFeedbackSheet = false }
        )
    }
}

@Composable
private fun PortalProfileTab(
    student: StudentEntity,
    attendance: List<AttendanceEntity>,
    results: List<ExamResultEntity>,
    payments: List<FeePaymentEntity>,
    upcomingExamsCount: Int,
    onSendFeedback: () -> Unit = {}
) {
    val (y, m) = remember { DateHelper.currentYearMonth() }
    val presentCount = attendance.count {
        it.status == AttendanceStatus.PRESENT.key || it.status == AttendanceStatus.LATE.key
    }
    val attendancePct = if (attendance.isNotEmpty()) {
        ((presentCount.toDouble() / attendance.size.toDouble()) * 100.0).roundToInt()
    } else 0
    val overallGpa = remember(results) { GradeCalculator.averageGpa(results) }
    val paidThisMonth = remember(payments, y, m) {
        payments.filter { it.year == y && it.month == m }.sumOf { it.amountPaid }
    }
    val dueThisMonth = (student.monthlyFee - paidThisMonth).coerceAtLeast(0.0)
    val sec = if (student.section.isNotBlank()) " (${student.section})" else ""

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StudentAvatar(
                            name = student.fullName,
                            photoUri = student.photoUri,
                            size = 64.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "ID: ${student.displayStudentId()}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = student.fullName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${student.className}$sec • রোল ${student.rollNumber.toBengaliDigits()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }

        item {
            TeacherContactCard()
        }

        item {
            Surface(
                onClick = onSendFeedback,
                shape = RoundedCornerShape(16.dp),
                color = IconPink.copy(alpha = 0.10f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        IconPink.copy(alpha = 0.35f),
                        RoundedCornerShape(16.dp)
                    )
                    .testTag("student_portal_feedback_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IconPink.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Forum,
                                contentDescription = stringResource(R.string.feedback_send_title),
                                tint = IconPink,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.feedback_send_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "পড়াশোনা, ফলাফল বা যেকোনো প্রশ্ন সরাসরি শিক্ষকের সাথে চ্যাট করুন (ব্যক্তিগত)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PortalMiniStatCard(
                    label = "উপস্থিতির হার",
                    value = "${attendancePct.toBengaliDigits()}%",
                    modifier = Modifier.weight(1f)
                )
                PortalMiniStatCard(
                    label = "গড় জিপিএ",
                    value = if (results.isNotEmpty()) "${overallGpa.gpa.formatDecimalBn(2)} (${overallGpa.letter})" else "-",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PortalMiniStatCard(
                    label = "আসন্ন পরীক্ষা",
                    value = "${upcomingExamsCount.toBengaliDigits()}টি",
                    modifier = Modifier.weight(1f)
                )
                PortalMiniStatCard(
                    label = "চলতি মাসের বকেয়া",
                    value = if (dueThisMonth > 0.0) dueThisMonth.formatTaka() else "পরিশোধিত",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text(
                text = "ব্যক্তিগত ও অভিভাবকের তথ্য",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item { PortalInfoRow(Icons.Outlined.Badge, "স্টুডেন্ট আইডি", student.displayStudentId()) }
        item { PortalInfoRow(Icons.Outlined.Person, "অভিভাবকের নাম", student.guardianName) }
        item { PortalInfoRow(Icons.Outlined.Call, "অভিভাবকের মোবাইল", student.guardianPhone.toBengaliDigits()) }
        item { PortalInfoRow(Icons.Outlined.Payments, "মাসিক বেতন", student.monthlyFee.formatTaka()) }
        if (student.bloodGroup.isNotBlank()) {
            item { PortalInfoRow(Icons.Outlined.Bloodtype, "রক্তের গ্রুপ", student.bloodGroup) }
        }
        if (student.dateOfBirth.isNotBlank()) {
            item { PortalInfoRow(Icons.Outlined.Cake, "জন্ম তারিখ", DateHelper.formatDisplayBn(student.dateOfBirth)) }
        }
        if (student.admissionDate.isNotBlank()) {
            item { PortalInfoRow(Icons.Outlined.CalendarMonth, "ভর্তির তারিখ", DateHelper.formatDisplayBn(student.admissionDate)) }
        }
        if (student.address.isNotBlank()) {
            item { PortalInfoRow(Icons.Outlined.LocationOn, "ঠিকানা", student.address) }
        }
    }
}

@Composable
private fun PortalMiniStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            RoundedCornerShape(16.dp)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PortalInfoRow(icon: ImageVector, label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun PortalResultsTab(
    student: StudentEntity,
    results: List<ExamResultEntity>,
    onShareExam: (String, List<ExamResultEntity>) -> Unit
) {
    val grouped = remember(results) { results.groupBy { it.examName } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (grouped.isEmpty()) {
            item {
                Text(
                    text = "এখনও কোনো পরীক্ষার ফলাফল প্রকাশিত হয়নি।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            grouped.forEach { (examName, examResults) ->
                val grade = GradeCalculator.averageGpa(examResults)
                val obtained = examResults.sumOf { it.obtainedMarks }
                val full = examResults.sumOf { it.fullMarks }
                val pct = GradeCalculator.percentage(obtained, full)

                item(key = "portal_exam_$examName") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = examName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "মোট ${obtained.formatMarks()}/${full.formatMarks()} (${pct.roundToInt().toBengaliDigits()}%) • জিপিএ ${grade.gpa.formatDecimalBn(2)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = grade.letter,
                                        containerColor = if (grade.isPass) StatusPaidBgLight else StatusDueBgLight,
                                        contentColor = if (grade.isPass) StatusPresentColor else StatusAbsentColor
                                    )
                                    val portalContext = LocalContext.current
                                    IconButton(
                                        onClick = {
                                            val config = StudentDocumentConfigStore.getConfig(portalContext)
                                            val serial = StudentDocumentConfigStore.formatSerialNumber(
                                                config.nextSerialNumber,
                                                StudentDocumentType.MARKSHEET.serialPrefix
                                            )
                                            val html = StudentDocumentPdfHelper.buildIndividualMarksheetHtml(
                                                student = student,
                                                examTitle = examName,
                                                results = examResults,
                                                positionInfo = null,
                                                config = config,
                                                serialNo = serial
                                            )
                                            StudentDocumentPdfHelper.printStudentDocument(
                                                context = portalContext,
                                                html = html,
                                                jobTitle = "${student.fullName}_${examName}_মার্কশিট",
                                                isLandscape = false
                                            )
                                        },
                                        modifier = Modifier.testTag("portal_print_exam_$examName")
                                    ) {
                                        Icon(
                                            Icons.Outlined.Print,
                                            contentDescription = "মার্কশিট প্রিন্ট / PDF",
                                            tint = IconEmerald
                                        )
                                    }
                                    IconButton(onClick = { onShareExam(examName, examResults) }) {
                                        Icon(
                                            Icons.Outlined.Share,
                                            contentDescription = stringResource(R.string.share_marksheet),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            examResults.forEach { res ->
                                val g = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(res.subject, style = MaterialTheme.typography.bodyMedium)
                                            if (res.remarks.isNotBlank()) {
                                                Text(
                                                    res.remarks,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${res.obtainedMarks.formatMarks()}/${res.fullMarks.formatMarks()} (${g.letter})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (g.isPass) StatusPresentColor else StatusAbsentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalScheduleTab(
    routines: List<ClassRoutineEntity>,
    schedules: List<ExamScheduleEntity>
) {
    val todayIso = remember { DateHelper.todayIso() }
    val todayDayIdx = remember { RoutineDays.todayDayIndex() }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.portal_section_class_routine),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (routines.isEmpty()) {
            item {
                Text(
                    text = "আপনার শ্রেণির জন্য এখনও কোনো ক্লাস রুটিন যোগ করা হয়নি।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(routines, key = { "rt_${it.id}" }) { rt ->
                ClassRoutineCard(
                    routine = rt,
                    isToday = rt.dayOfWeek == todayDayIdx,
                    showDayBadge = true
                )
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.portal_section_exam_schedule),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (schedules.isEmpty()) {
            item {
                Text(
                    text = "আপনার শ্রেণির জন্য এখনও কোনো পরীক্ষার সূচি যোগ করা হয়নি।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(schedules, key = { it.id }) { sch ->
                val isToday = sch.examDate == todayIso
                val isUpcoming = sch.examDate > todayIso
                val statusLabel = when {
                    isToday -> "আজকের পরীক্ষা"
                    isUpcoming -> "আসন্ন"
                    else -> "সম্পন্ন"
                }
                val bg = when {
                    isToday -> MaterialTheme.colorScheme.errorContainer
                    isUpcoming -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val fg = when {
                    isToday -> MaterialTheme.colorScheme.onErrorContainer
                    isUpcoming -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(text = statusLabel, containerColor = bg, contentColor = fg)
                            StatusPill(
                                text = "পূর্ণমান: ${sch.fullMarks.formatMarks()}",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = sch.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "বিষয়: ${sch.subject}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(DateHelper.formatShortWithWeekdayBn(sch.examDate), style = MaterialTheme.typography.labelLarge)
                            }
                            if (sch.examTime.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                    Text(sch.examTime, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        if (sch.syllabus.isNotBlank()) {
                            Text(
                                text = "সিলেবাস: ${sch.syllabus}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalAttendanceTab(records: List<AttendanceEntity>) {
    val present = records.count { it.status == AttendanceStatus.PRESENT.key }
    val absent = records.count { it.status == AttendanceStatus.ABSENT.key }
    val late = records.count { it.status == AttendanceStatus.LATE.key }
    val excused = records.count { it.status == AttendanceStatus.EXCUSED.key }
    val rate = if (records.isNotEmpty()) (present + late).toFloat() / records.size.toFloat() else 0f

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ProgressRingChart(
                        progress = rate,
                        ringColor = StatusPresentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        size = 76.dp,
                        strokeWidth = 8.dp,
                        centerTitle = "${(rate * 100).roundToInt().toBengaliDigits()}%"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("মোট রেকর্ড: ${records.size.toBengaliDigits()} দিন", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "উপ: ${present.toBengaliDigits()} • অনু: ${absent.toBengaliDigits()} • বি: ${late.toBengaliDigits()} • ছু: ${excused.toBengaliDigits()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (records.isEmpty()) {
            item {
                Text(
                    text = "এখনও কোনো উপস্থিতির রেকর্ড নেই।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(records, key = { it.id }) { rec ->
                val st = AttendanceStatus.fromKey(rec.status) ?: AttendanceStatus.PRESENT
                val (bg, fg) = when (st) {
                    AttendanceStatus.PRESENT -> StatusPaidBgLight to StatusPresentColor
                    AttendanceStatus.ABSENT -> StatusDueBgLight to StatusAbsentColor
                    AttendanceStatus.LATE -> StatusPartialBgLight to StatusLateColor
                    AttendanceStatus.EXCUSED -> StatusExcusedBgLight to StatusExcusedColor
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(DateHelper.formatShortWithWeekdayBn(rec.date), style = MaterialTheme.typography.bodyMedium)
                            if (rec.note.isNotBlank()) {
                                Text(rec.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(text = st.labelBn, containerColor = bg, contentColor = fg)
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalFeesTab(
    student: StudentEntity,
    payments: List<FeePaymentEntity>,
    onShareReceipt: (FeePaymentEntity) -> Unit
) {
    val (y, m) = remember { DateHelper.currentYearMonth() }
    val totalPaid = payments.sumOf { it.amountPaid }
    val paidThisMonth = payments.filter { it.year == y && it.month == m }.sumOf { it.amountPaid }
    val dueThisMonth = (student.monthlyFee - paidThisMonth).coerceAtLeast(0.0)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("মোট পরিশোধিত", style = MaterialTheme.typography.labelMedium)
                        Text(
                            totalPaid.formatTaka(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(DateHelper.formatMonthYearBn(y, m), style = MaterialTheme.typography.labelSmall)
                        StatusPill(
                            text = if (dueThisMonth > 0.0) "বকেয়া ${dueThisMonth.formatTaka()}" else "পরিশোধিত",
                            containerColor = if (dueThisMonth > 0.0) StatusDueBgLight else StatusPaidBgLight,
                            contentColor = if (dueThisMonth > 0.0) StatusAbsentColor else StatusPresentColor
                        )
                    }
                }
            }
        }

        if (payments.isEmpty()) {
            item {
                Text(
                    text = "এখনও কোনো বেতন পরিশোধের রেকর্ড নেই।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(payments, key = { it.id }) { pay ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                DateHelper.formatMonthYearBn(pay.year, pay.month),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "${pay.paymentMethod} • ${DateHelper.formatDisplayBn(pay.paymentDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pay.receiptNo.isNotBlank()) {
                                Text(
                                    "রসিদ: ${pay.receiptNo}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            pay.amountPaid.formatTaka(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = StatusPresentColor
                        )
                        IconButton(onClick = { onShareReceipt(pay) }) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.share_receipt),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareStudentIdSheet(
    student: StudentEntity,
    onShareReportCard: () -> Unit,
    onSendSmsWithId: () -> Unit,
    onSharePersonalJson: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val studentId = student.displayStudentId()
    val shareText = remember(student) { buildStudentIdShareText(student) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.student_id_share_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = stringResource(R.string.student_id_share_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "স্টুডেন্ট আইডি: $studentId",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${student.className} • রোল: ${student.rollNumber.toBengaliDigits()} • যাচাই: রোল অথবা মোবাইলের শেষ ৪ সংখ্যা",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onShareReportCard()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("share_student_report_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.student_id_share_report))
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onSharePersonalJson()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_student_json_button")
            ) {
                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.student_id_share_file))
            }

            if (student.guardianPhone.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSendSmsWithId()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_student_id_sms_button")
                ) {
                    Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.student_id_share_sms))
                }
            }

            OutlinedButton(
                onClick = {
                    ShareHelper.shareText(context, "স্টুডেন্ট আইডি — ${student.fullName}", shareText)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_student_id_text_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.student_id_share_text))
            }

            val savedDriveUrl = remember(context) { AutoBackupManager.loadState(context).appsScriptUrl }
            if (savedDriveUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        val withDrive = "$shareText\n\nGoogle Drive সিঙ্ক লিংক:\n$savedDriveUrl"
                        ShareHelper.shareText(context, "স্টুডেন্ট পোর্টাল ও Drive লিংক", withDrive)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_student_drive_link_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ID ও Drive লিংক একসাথে শেয়ার")
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

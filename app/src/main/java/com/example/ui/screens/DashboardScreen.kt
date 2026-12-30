package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AdmissionStatus
import com.example.data.local.AttendanceStatus
import com.example.data.local.StudentEntity
import com.example.ui.AttendanceSummary
import com.example.ui.PathshalaUiState
import com.example.ui.StudentFeeRow
import com.example.ui.components.DigitalHubGrid
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProgressRingChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareHelper
import com.example.ui.components.SmartSystemStatusStrip
import com.example.ui.components.StudentAvatar
import com.example.ui.components.TeacherContactCard
import com.example.ui.components.TodaySmartAgendaCard
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconOrange
import com.example.ui.theme.IconPink
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusExcusedColor
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.data.local.RoutineDays
import com.example.util.DateHelper
import com.example.util.formatTaka
import com.example.util.shareSummaryReportText
import com.example.util.toBengaliDigits
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: PathshalaUiState,
    onAddStudentClick: () -> Unit,
    onTakeAttendanceClick: () -> Unit,
    onAddResultClick: () -> Unit,
    onCollectFeeClick: () -> Unit,
    onSendSmsClick: () -> Unit,
    onExportDataClick: () -> Unit,
    onOpenAdmissionClick: () -> Unit,
    onOpenClassRoutineClick: () -> Unit = {},
    onOpenExamScheduleClick: () -> Unit = {},
    onOpenSmsGatewayClick: () -> Unit = {},
    onNavigateToStudents: () -> Unit = {},
    onStudentClick: (Long) -> Unit,
    onQuickPayStudent: (StudentEntity, Double) -> Unit,
    onNavigateToFees: () -> Unit,
    isAutoBackupActive: Boolean = false,
    isSmsGatewayReady: Boolean = false,
    unreadChatCount: Int = 0,
    onOpenChatInbox: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayIso = remember { DateHelper.todayIso() }
    val (currentYear, currentMonth) = remember { DateHelper.currentYearMonth() }

    val todaySummary = remember(state.students, state.attendance, todayIso) {
        val activeIds = state.students.map { it.id }.toSet()
        val records = state.attendance.filter { it.date == todayIso && it.studentId in activeIds }
        AttendanceSummary(
            total = state.students.size,
            present = records.count { it.status == AttendanceStatus.PRESENT.key },
            absent = records.count { it.status == AttendanceStatus.ABSENT.key },
            late = records.count { it.status == AttendanceStatus.LATE.key },
            excused = records.count { it.status == AttendanceStatus.EXCUSED.key }
        )
    }

    val feeSnapshot = remember(state.students, state.payments, currentYear, currentMonth) {
        val monthPayments = state.payments.filter { it.year == currentYear && it.month == currentMonth }
        val byStudent = monthPayments.groupBy { it.studentId }
        val rows = state.students.map { student ->
            val list = byStudent[student.id].orEmpty()
            val paid = list.sumOf { it.amountPaid }
            val due = (student.monthlyFee - paid).coerceAtLeast(0.0)
            StudentFeeRow(student, student.monthlyFee, paid, due, list)
        }
        Triple(
            rows.sumOf { it.expected },
            rows.sumOf { it.paid },
            rows.filter { it.due > 0.0 }
        )
    }

    val expectedFee = feeSnapshot.first
    val collectedFee = feeSnapshot.second
    val pendingRows = feeSnapshot.third
    val totalDue = (expectedFee - collectedFee).coerceAtLeast(0.0)

    val todayDayIdx = remember { RoutineDays.todayDayIndex() }
    val todayRoutines = remember(state.classRoutines, todayDayIdx) {
        state.classRoutines
            .filter { it.dayOfWeek == todayDayIdx }
            .sortedWith(compareBy({ it.startTime }, { it.id }))
    }
    val upcomingExams = remember(state.examSchedules, todayIso) {
        state.examSchedules
            .filter { it.examDate >= todayIso }
            .sortedWith(compareBy({ it.examDate }, { it.examTime }, { it.title }))
    }
    val pendingApplications = remember(state.applications) {
        state.applications.count { it.status == AdmissionStatus.PENDING.key }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial Hero Card
        item {
            DashboardHeroCard(
                todayDisplay = DateHelper.formatShortWithWeekdayBn(todayIso),
                isAutoBackupActive = isAutoBackupActive,
                studentCount = state.students.size,
                todayClassesCount = todayRoutines.size,
                onShareClick = {
                    val report = shareSummaryReportText(
                        totalStudents = state.students.size,
                        presentToday = todaySummary.present,
                        absentToday = todaySummary.absent,
                        year = currentYear,
                        month = currentMonth,
                        expectedFee = expectedFee,
                        collectedFee = collectedFee
                    )
                    ShareHelper.shareText(context, "CBS Physics সারসংক্ষেপ", report)
                }
            )
        }

        // Live Digital System Status Strip
        item {
            SmartSystemStatusStrip(
                isAutoBackupActive = isAutoBackupActive,
                isSmsGatewayReady = isSmsGatewayReady,
                pendingAdmissionsCount = pendingApplications,
                todayClassesCount = todayRoutines.size,
                unreadChatCount = unreadChatCount,
                onBackupClick = onExportDataClick,
                onSmsGatewayClick = onOpenSmsGatewayClick,
                onAdmissionClick = onOpenAdmissionClick,
                onRoutineClick = onOpenClassRoutineClick,
                onChatClick = onOpenChatInbox
            )
        }

        // Interactive 2x2 KPI Grid
        item {
            val attendancePct = if (todaySummary.marked > 0) {
                "${(todaySummary.presentRate * 100).roundToInt().toBengaliDigits()}%"
            } else {
                "—"
            }
            val attendanceSubtitle = if (todaySummary.marked > 0) {
                "উপ: ${todaySummary.present.toBengaliDigits()} • অনু: ${todaySummary.absent.toBengaliDigits()}"
            } else {
                "আজ নেওয়া হয়নি"
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = stringResource(R.string.stat_total_students),
                        value = "${state.students.size.toBengaliDigits()} জন",
                        subtitle = "${state.availableClasses.size.toBengaliDigits()}টি শ্রেণি",
                        icon = Icons.Outlined.Groups,
                        accentColor = IconRoyalBlue,
                        onClick = onNavigateToStudents,
                        modifier = Modifier.weight(1f).testTag("kpi_students_card")
                    )
                    KpiCard(
                        title = stringResource(R.string.stat_today_attendance),
                        value = attendancePct,
                        subtitle = attendanceSubtitle,
                        icon = Icons.Outlined.FactCheck,
                        accentColor = IconGreen,
                        onClick = onTakeAttendanceClick,
                        modifier = Modifier.weight(1f).testTag("kpi_attendance_card")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = stringResource(R.string.stat_month_collection),
                        value = collectedFee.formatTaka(),
                        subtitle = DateHelper.formatMonthYearBn(currentYear, currentMonth),
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = IconViolet,
                        onClick = onNavigateToFees,
                        modifier = Modifier.weight(1f).testTag("kpi_collection_card")
                    )
                    KpiCard(
                        title = stringResource(R.string.stat_pending_dues),
                        value = totalDue.formatTaka(),
                        subtitle = "${pendingRows.size.toBengaliDigits()} জনের বকেয়া",
                        icon = Icons.Outlined.WarningAmber,
                        accentColor = IconOrange,
                        onClick = onNavigateToFees,
                        modifier = Modifier.weight(1f).testTag("kpi_dues_card")
                    )
                }
            }
        }

        // Today's Smart Agenda (Classes + Upcoming Exam)
        item {
            TodaySmartAgendaCard(
                todayDayIndex = todayDayIdx,
                todayRoutines = todayRoutines,
                upcomingExams = upcomingExams,
                onOpenRoutine = onOpenClassRoutineClick,
                onOpenExams = onOpenExamScheduleClick
            )
        }

        // Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = stringResource(R.string.quick_actions_title))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        label = stringResource(R.string.quick_add_student),
                        icon = Icons.Outlined.PersonAdd,
                        containerColor = IconRoyalBlue.copy(alpha = 0.13f),
                        contentColor = IconRoyalBlue,
                        onClick = onAddStudentClick,
                        testTag = "quick_add_student",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = stringResource(R.string.quick_take_attendance),
                        icon = Icons.Outlined.FactCheck,
                        containerColor = IconGreen.copy(alpha = 0.13f),
                        contentColor = IconGreen,
                        onClick = onTakeAttendanceClick,
                        testTag = "quick_take_attendance",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = stringResource(R.string.quick_add_result),
                        icon = Icons.Outlined.Grade,
                        containerColor = IconAmber.copy(alpha = 0.14f),
                        contentColor = IconAmber,
                        onClick = onAddResultClick,
                        testTag = "quick_add_result",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = stringResource(R.string.quick_collect_fee),
                        icon = Icons.Outlined.AccountBalanceWallet,
                        containerColor = IconPink.copy(alpha = 0.13f),
                        contentColor = IconPink,
                        onClick = onCollectFeeClick,
                        testTag = "quick_collect_fee",
                        modifier = Modifier.weight(1f)
                    )
                }
                DigitalHubGrid(
                    todayClassesCount = todayRoutines.size,
                    pendingAdmissionsCount = pendingApplications,
                    isAutoBackupActive = isAutoBackupActive,
                    isSmsGatewayReady = isSmsGatewayReady,
                    onOpenRoutine = onOpenClassRoutineClick,
                    onOpenAdmission = onOpenAdmissionClick,
                    onOpenSms = onSendSmsClick,
                    onOpenBackup = onExportDataClick,
                    unreadChatCount = unreadChatCount,
                    onOpenChat = onOpenChatInbox,
                    onOpenDocuments = onOpenDocuments
                )
            }
        }

        if (state.students.isEmpty()) {
            item {
                EmptyStatePanel(
                    title = stringResource(R.string.empty_students_title),
                    body = stringResource(R.string.empty_students_body),
                    actionLabel = stringResource(R.string.add_first_student),
                    onAction = onAddStudentClick
                )
            }
        } else {
            // Attendance Breakdown Card with Canvas Ring
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            RoundedCornerShape(22.dp)
                        )
                        .clickable { onTakeAttendanceClick() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val pctText = if (todaySummary.marked > 0) {
                            "${(todaySummary.presentRate * 100).roundToInt().toBengaliDigits()}%"
                        } else {
                            "০%"
                        }
                        ProgressRingChart(
                            progress = todaySummary.presentRate,
                            ringColor = StatusPresentColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            size = 86.dp,
                            strokeWidth = 9.dp,
                            centerTitle = pctText,
                            centerSubtitle = "উপস্থিত"
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.today_attendance_breakdown),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            AttendanceLegendRow("উপস্থিত", todaySummary.present, StatusPresentColor)
                            AttendanceLegendRow("অনুপস্থিত", todaySummary.absent, StatusAbsentColor)
                            AttendanceLegendRow("বিলম্ব / ছুটি", todaySummary.late + todaySummary.excused, StatusLateColor)
                            if (todaySummary.unmarked > 0) {
                                AttendanceLegendRow("বাকি আছে", todaySummary.unmarked, MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }

            // Pending Dues Spotlight
            item {
                SectionHeader(
                    title = stringResource(R.string.pending_dues_spotlight),
                    actionLabel = if (pendingRows.isNotEmpty()) stringResource(R.string.action_view_all) else null,
                    onActionClick = onNavigateToFees
                )
            }

            if (pendingRows.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = StatusPaidBgLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = StatusPresentColor
                            )
                            Text(
                                text = stringResource(R.string.no_pending_dues),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = StatusPresentColor
                            )
                        }
                    }
                }
            } else {
                items(pendingRows.take(5), key = { it.student.id }) { row ->
                    PendingDueItemCard(
                        row = row,
                        onOpenStudent = { onStudentClick(row.student.id) },
                        onCollect = { onQuickPayStudent(row.student, row.due) }
                    )
                }
            }
        }

        // Quick Teacher Contact Footer
        item {
            TeacherContactCard(compact = true)
        }
    }
}

@Composable
private fun DashboardHeroCard(
    todayDisplay: String,
    isAutoBackupActive: Boolean,
    studentCount: Int,
    todayClassesCount: Int,
    onShareClick: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_banner)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 7.8f)
            .clip(RoundedCornerShape(24.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_hero_banner,
            contentDescription = "CBS Physics ব্যানার",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xE80D6E6E),
                            Color(0xD22563EB),
                            Color(0xBC6D28D9),
                            Color(0x70DB2777)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .matchParentSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.2f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Smartphone,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isAutoBackupActive) "ড্রাইভ অটো সিংক চালু" else stringResource(R.string.local_storage_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier.testTag("dashboard_share_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.dashboard_greeting),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$todayDisplay • ${studentCount.toBengaliDigits()} শিক্ষার্থী • আজ ${todayClassesCount.toBengaliDigits()} ক্লাস",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                RoundedCornerShape(20.dp)
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.13f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AttendanceLegendRow(label: String, count: Int, dotColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "${count.toBengaliDigits()} জন",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PendingDueItemCard(
    row: StudentFeeRow,
    onOpenStudent: () -> Unit,
    onCollect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onOpenStudent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudentAvatar(name = row.student.fullName, photoUri = row.student.photoUri, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.student.fullName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.student.className} • রোল ${row.student.rollNumber.toBengaliDigits()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = row.due.formatTaka(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = StatusAbsentColor
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = StatusDueBgLight,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onCollect)
                ) {
                    Text(
                        text = stringResource(R.string.action_collect),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = StatusAbsentColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

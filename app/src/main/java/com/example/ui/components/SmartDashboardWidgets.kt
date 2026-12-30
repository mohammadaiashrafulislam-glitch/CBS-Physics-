package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.RoutineDays
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconCyan
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconIndigo
import com.example.ui.theme.IconPink
import com.example.ui.theme.IconSky
import com.example.ui.theme.IconViolet
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.DateHelper
import com.example.util.formatMarks
import com.example.util.toBengaliDigits

@Composable
fun SmartSystemStatusStrip(
    isAutoBackupActive: Boolean,
    isSmsGatewayReady: Boolean,
    pendingAdmissionsCount: Int,
    todayClassesCount: Int,
    unreadChatCount: Int = 0,
    onBackupClick: () -> Unit,
    onSmsGatewayClick: () -> Unit,
    onAdmissionClick: () -> Unit,
    onRoutineClick: () -> Unit,
    onChatClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusPillChip(
            label = if (unreadChatCount > 0) {
                "নতুন চ্যাট (${unreadChatCount.toBengaliDigits()})"
            } else {
                "শিক্ষার্থী চ্যাট"
            },
            icon = Icons.Outlined.Forum,
            active = unreadChatCount > 0,
            iconTint = IconEmerald,
            activeBg = IconEmerald.copy(alpha = 0.16f),
            activeFg = IconEmerald,
            testTag = "smart_chip_chat",
            onClick = onChatClick
        )
        StatusPillChip(
            label = if (pendingAdmissionsCount > 0) {
                "নতুন ভর্তি (${pendingAdmissionsCount.toBengaliDigits()})"
            } else {
                "ভর্তি অনুমোদন"
            },
            icon = Icons.Outlined.HowToReg,
            active = pendingAdmissionsCount > 0,
            iconTint = IconPink,
            activeBg = IconPink.copy(alpha = 0.15f),
            activeFg = IconPink,
            testTag = "smart_chip_admission",
            onClick = onAdmissionClick
        )
        StatusPillChip(
            label = if (todayClassesCount > 0) {
                "আজ ${todayClassesCount.toBengaliDigits()}টি ক্লাস"
            } else {
                "ক্লাস রুটিন"
            },
            icon = Icons.Outlined.CalendarMonth,
            active = todayClassesCount > 0,
            iconTint = IconIndigo,
            activeBg = IconIndigo.copy(alpha = 0.15f),
            activeFg = IconIndigo,
            testTag = "smart_chip_routine",
            onClick = onRoutineClick
        )
        StatusPillChip(
            label = if (isAutoBackupActive) "ড্রাইভ ব্যাকআপ চালু" else "ব্যাকআপ সেটআপ",
            icon = if (isAutoBackupActive) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
            active = isAutoBackupActive,
            iconTint = if (isAutoBackupActive) IconGreen else IconSky,
            activeBg = StatusPaidBgLight,
            activeFg = IconGreen,
            testTag = "smart_chip_backup",
            onClick = onBackupClick
        )
        StatusPillChip(
            label = if (isSmsGatewayReady) "SMS গেটওয়ে চালু" else "SMS গেটওয়ে",
            icon = Icons.Outlined.Key,
            active = isSmsGatewayReady,
            iconTint = IconAmber,
            activeBg = IconAmber.copy(alpha = 0.16f),
            activeFg = IconAmber,
            testTag = "smart_chip_sms_gateway",
            onClick = onSmsGatewayClick
        )
    }
}

@Composable
private fun StatusPillChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    iconTint: Color,
    activeBg: Color,
    activeFg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = if (active) activeBg else MaterialTheme.colorScheme.surface
    val fg = if (active) activeFg else MaterialTheme.colorScheme.onSurface
    val borderColor = if (active) activeFg.copy(alpha = 0.35f) else iconTint.copy(alpha = 0.32f)

    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) activeFg else iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TodaySmartAgendaCard(
    todayDayIndex: Int,
    todayRoutines: List<ClassRoutineEntity>,
    upcomingExams: List<ExamScheduleEntity>,
    onOpenRoutine: () -> Unit,
    onOpenExams: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nextExam = upcomingExams.firstOrNull()
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                RoundedCornerShape(22.dp)
            )
            .testTag("today_smart_agenda_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(IconIndigo.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = IconIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "আজকের স্মার্ট সূচি",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${RoutineDays.labelBn(todayDayIndex)} • ${todayRoutines.size.toBengaliDigits()}টি ক্লাস",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onOpenRoutine,
                    modifier = Modifier.testTag("agenda_open_routine_button")
                ) {
                    Text(if (todayRoutines.isEmpty()) "রুটিন যোগ" else "সব দেখুন")
                }
            }

            if (todayRoutines.isNotEmpty()) {
                todayRoutines.take(3).forEach { rt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable(onClick = onOpenRoutine)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccessTime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = rt.startTime,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rt.subject,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val detail = listOfNotNull(
                                rt.className.ifBlank { "সকল শ্রেণি" },
                                rt.roomOrBatch.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (nextExam != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable(onClick = onOpenExams)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "আসন্ন পরীক্ষা: ${nextExam.title}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${nextExam.subject} • ${DateHelper.formatDisplayBn(nextExam.examDate)} • পূর্ণমান ${nextExam.fullMarks.formatMarks()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (todayRoutines.isEmpty()) {
                Text(
                    text = "আজ কোনো ক্লাস বা আসন্ন পরীক্ষা সেট করা হয়নি। রুটিন যোগ করলে এখানেই প্রতিদিন দেখাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DigitalHubGrid(
    todayClassesCount: Int,
    pendingAdmissionsCount: Int,
    isAutoBackupActive: Boolean,
    isSmsGatewayReady: Boolean,
    onOpenRoutine: () -> Unit,
    onOpenAdmission: () -> Unit,
    onOpenSms: () -> Unit,
    onOpenBackup: () -> Unit,
    unreadChatCount: Int = 0,
    onOpenChat: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HubGridTile(
                title = "শিক্ষার্থী চ্যাট",
                subtitle = if (unreadChatCount > 0) "${unreadChatCount.toBengaliDigits()}টি নতুন বার্তা" else "সরাসরি কথোপকথন",
                badge = if (unreadChatCount > 0) "${unreadChatCount.toBengaliDigits()}" else null,
                badgeIsAlert = unreadChatCount > 0,
                icon = Icons.Outlined.Forum,
                accentColor = IconEmerald,
                testTag = "dashboard_chat_inbox_button",
                onClick = onOpenChat,
                modifier = Modifier.weight(1f)
            )
            HubGridTile(
                title = "ভর্তি অনুমোদন",
                subtitle = if (pendingAdmissionsCount > 0) "${pendingAdmissionsCount.toBengaliDigits()}টি আবেদন অপেক্ষমাণ" else "সব আবেদন দেখুন ও অনুমোদন",
                badge = if (pendingAdmissionsCount > 0) "${pendingAdmissionsCount.toBengaliDigits()}" else null,
                badgeIsAlert = pendingAdmissionsCount > 0,
                icon = Icons.Outlined.HowToReg,
                accentColor = IconPink,
                testTag = "dashboard_online_admission_button",
                onClick = onOpenAdmission,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HubGridTile(
                title = "মার্কশিট ও সনদ",
                subtitle = "প্রিন্ট, প্রত্যয়ন ও সার্টিফিকেট",
                badge = null,
                icon = Icons.Outlined.WorkspacePremium,
                accentColor = IconViolet,
                testTag = "dashboard_documents_button",
                onClick = onOpenDocuments,
                modifier = Modifier.weight(1f)
            )
            HubGridTile(
                title = "ক্লাস রুটিন",
                subtitle = if (todayClassesCount > 0) "আজ ${todayClassesCount.toBengaliDigits()}টি ক্লাস" else "সাপ্তাহিক সময়সূচি",
                badge = if (todayClassesCount > 0) "আজ" else null,
                icon = Icons.Outlined.CalendarMonth,
                accentColor = IconIndigo,
                testTag = "dashboard_class_routine_button",
                onClick = onOpenRoutine,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HubGridTile(
                title = "ডিজিটাল SMS",
                subtitle = if (isSmsGatewayReady) "গেটওয়ে সংযুক্ত ✓" else "নোটিশ ও বকেয়া বার্তা",
                badge = if (isSmsGatewayReady) "চালু" else null,
                icon = Icons.Outlined.Sms,
                accentColor = IconCyan,
                testTag = "dashboard_send_sms_button",
                onClick = onOpenSms,
                modifier = Modifier.weight(1f)
            )
            HubGridTile(
                title = "ব্যাকআপ ও ড্রাইভ",
                subtitle = if (isAutoBackupActive) "অটো ব্যাকআপ চালু ✓" else "ডাউনলোড ও রিস্টোর",
                badge = if (isAutoBackupActive) "অটো" else null,
                icon = if (isAutoBackupActive) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                accentColor = IconSky,
                testTag = "dashboard_export_data_button",
                onClick = onOpenBackup,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HubGridTile(
    title: String,
    subtitle: String,
    badge: String?,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    badgeIsAlert: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 96.dp)
            .border(
                1.dp,
                accentColor.copy(alpha = 0.22f),
                RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.13f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (!badge.isNullOrBlank()) {
                    StatusPill(
                        text = badge,
                        containerColor = if (badgeIsAlert) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            accentColor.copy(alpha = 0.14f)
                        },
                        contentColor = if (badgeIsAlert) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            accentColor
                        }
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.PathshalaTab
import com.example.R
import com.example.util.AcademicConstants
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconCyan
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconIndigo
import com.example.ui.theme.IconOrange
import com.example.ui.theme.IconPink
import com.example.ui.theme.IconPurple
import com.example.ui.theme.IconRose
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconSky
import com.example.ui.theme.IconViolet

@Composable
fun AppOverflowMenu(
    currentTab: PathshalaTab,
    pendingApplicationsCount: Int,
    onSelectTab: (PathshalaTab) -> Unit,
    onOpenClassRoutine: () -> Unit,
    onOpenExamSchedule: () -> Unit,
    onOpenOnlineAdmission: () -> Unit,
    onAddStudent: () -> Unit,
    onAddResult: () -> Unit,
    onCollectFee: () -> Unit,
    onOpenSmsComposer: () -> Unit,
    onManageClasses: () -> Unit,
    onOpenSmsGatewaySettings: () -> Unit,
    onOpenBackupExport: () -> Unit,
    onOpenTeacherContact: () -> Unit,
    onLockApp: () -> Unit,
    unreadFeedbackCount: Int = 0,
    onOpenFeedbackInbox: () -> Unit = {},
    onOpenQuickLinks: () -> Unit = {},
    recycleBinCount: Int = 0,
    onOpenRecycleBin: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    val closeAndRun: (() -> Unit) -> () -> Unit = { action ->
        {
            expanded = false
            action()
        }
    }

    Box(modifier = modifier) {
        StyledMenuButton(
            onClick = { expanded = true },
            testTag = "topbar_more_menu_button"
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(min = 272.dp, max = 312.dp)
                .heightIn(max = 560.dp)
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
                .testTag("app_overflow_dropdown_menu")
        ) {
            // Colorful Brand Header inside Menu
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                IconEmerald.copy(alpha = 0.12f),
                                IconRoyalBlue.copy(alpha = 0.12f),
                                IconViolet.copy(alpha = 0.14f)
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        ColorfulBrandTitle(fontSize = 18.sp, showAccentBar = true)
                        Text(
                            text = "সকল বিভাগ ও স্মার্ট কন্ট্রোল",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    ColorfulBrandDots()
                }
            }

            MenuSectionLabel(stringResource(R.string.menu_section_pages), accentColor = IconRoyalBlue)
            OverflowItem(
                label = stringResource(R.string.nav_dashboard),
                icon = Icons.Outlined.Dashboard,
                iconColor = IconEmerald,
                selected = currentTab == PathshalaTab.DASHBOARD,
                testTag = "menu_item_dashboard",
                onClick = closeAndRun { onSelectTab(PathshalaTab.DASHBOARD) }
            )
            OverflowItem(
                label = stringResource(R.string.nav_students),
                icon = Icons.Outlined.Groups,
                iconColor = IconRoyalBlue,
                selected = currentTab == PathshalaTab.STUDENTS,
                testTag = "menu_item_students",
                onClick = closeAndRun { onSelectTab(PathshalaTab.STUDENTS) }
            )
            OverflowItem(
                label = stringResource(R.string.nav_attendance),
                icon = Icons.Outlined.FactCheck,
                iconColor = IconGreen,
                selected = currentTab == PathshalaTab.ATTENDANCE,
                testTag = "menu_item_attendance",
                onClick = closeAndRun { onSelectTab(PathshalaTab.ATTENDANCE) }
            )
            OverflowItem(
                label = stringResource(R.string.results_tab_marksheet),
                icon = Icons.Outlined.Grade,
                iconColor = IconAmber,
                selected = currentTab == PathshalaTab.RESULTS,
                testTag = "menu_item_results",
                onClick = closeAndRun { onSelectTab(PathshalaTab.RESULTS) }
            )
            OverflowItem(
                label = stringResource(R.string.class_routine_title),
                icon = Icons.Outlined.CalendarMonth,
                iconColor = IconIndigo,
                testTag = "menu_item_class_routine",
                onClick = closeAndRun(onOpenClassRoutine)
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_exam_schedule),
                icon = Icons.Outlined.EventNote,
                iconColor = IconPurple,
                testTag = "menu_item_exam_schedule",
                onClick = closeAndRun(onOpenExamSchedule)
            )
            OverflowItem(
                label = stringResource(R.string.nav_fees),
                icon = Icons.Outlined.AccountBalanceWallet,
                iconColor = IconViolet,
                selected = currentTab == PathshalaTab.FEES,
                testTag = "menu_item_fees",
                onClick = closeAndRun { onSelectTab(PathshalaTab.FEES) }
            )
            OverflowItem(
                label = if (pendingApplicationsCount > 0) {
                    "${stringResource(R.string.menu_item_online_admission)} ($pendingApplicationsCount)"
                } else {
                    stringResource(R.string.menu_item_online_admission)
                },
                icon = Icons.Outlined.HowToReg,
                iconColor = IconPink,
                testTag = "menu_item_online_admission",
                onClick = closeAndRun(onOpenOnlineAdmission)
            )
            OverflowItem(
                label = if (unreadFeedbackCount > 0) {
                    "${stringResource(R.string.feedback_inbox_menu)} ($unreadFeedbackCount)"
                } else {
                    stringResource(R.string.feedback_inbox_menu)
                },
                icon = Icons.Outlined.Forum,
                iconColor = IconPink,
                testTag = "menu_item_feedback_inbox",
                onClick = closeAndRun(onOpenFeedbackInbox)
            )
            OverflowItem(
                label = "মার্কশিট ও সনদপত্র",
                icon = Icons.Outlined.WorkspacePremium,
                iconColor = IconEmerald,
                testTag = "menu_item_documents",
                onClick = closeAndRun(onOpenDocuments)
            )
            OverflowItem(
                label = stringResource(R.string.quick_links_menu_item),
                icon = Icons.Outlined.Link,
                iconColor = IconCyan,
                testTag = "menu_item_quick_links",
                onClick = closeAndRun(onOpenQuickLinks)
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            MenuSectionLabel(stringResource(R.string.menu_section_quick_actions), accentColor = IconOrange)
            OverflowItem(
                label = stringResource(R.string.menu_item_add_student),
                icon = Icons.Outlined.PersonAdd,
                iconColor = IconRoyalBlue,
                testTag = "menu_item_add_student",
                onClick = closeAndRun(onAddStudent)
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_add_result),
                icon = Icons.Outlined.PostAdd,
                iconColor = IconPink,
                testTag = "menu_item_add_result",
                onClick = closeAndRun(onAddResult)
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_collect_fee),
                icon = Icons.Outlined.Payments,
                iconColor = IconOrange,
                testTag = "menu_item_collect_fee",
                onClick = closeAndRun(onCollectFee)
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_send_sms),
                icon = Icons.Outlined.Sms,
                iconColor = IconCyan,
                testTag = "menu_item_send_sms",
                onClick = closeAndRun(onOpenSmsComposer)
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            MenuSectionLabel(stringResource(R.string.menu_section_settings), accentColor = IconSky)
            OverflowItem(
                label = stringResource(R.string.menu_item_manage_classes),
                icon = Icons.Outlined.Class,
                iconColor = IconIndigo,
                testTag = "menu_item_manage_classes",
                onClick = closeAndRun(onManageClasses)
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_sms_gateway),
                icon = Icons.Outlined.Key,
                iconColor = IconAmber,
                testTag = "menu_item_sms_gateway",
                onClick = closeAndRun(onOpenSmsGatewaySettings)
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_backup_export),
                icon = Icons.Outlined.CloudUpload,
                iconColor = IconSky,
                testTag = "menu_item_backup_export",
                onClick = closeAndRun(onOpenBackupExport)
            )
            OverflowItem(
                label = if (recycleBinCount > 0) {
                    "${stringResource(R.string.recycle_bin_menu_item)} ($recycleBinCount)"
                } else {
                    stringResource(R.string.recycle_bin_menu_item)
                },
                icon = Icons.Outlined.RestoreFromTrash,
                iconColor = IconRose,
                testTag = "menu_item_recycle_bin",
                onClick = closeAndRun(onOpenRecycleBin)
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            MenuSectionLabel(stringResource(R.string.menu_section_account), accentColor = IconRose)
            OverflowItem(
                label = stringResource(R.string.menu_item_teacher_contact),
                icon = Icons.Outlined.SupportAgent,
                iconColor = IconGreen,
                testTag = "menu_item_teacher_contact",
                onClick = closeAndRun(onOpenTeacherContact)
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_facebook_page),
                icon = Icons.Outlined.Language,
                iconColor = IconRoyalBlue,
                testTag = "menu_item_facebook_page",
                onClick = closeAndRun {
                    ShareHelper.openExternalUrl(context, AcademicConstants.TEACHER_FACEBOOK_URL)
                }
            )
            OverflowItem(
                label = stringResource(R.string.menu_item_lock_app),
                icon = Icons.Outlined.Lock,
                iconColor = IconRose,
                tint = IconRose,
                testTag = "menu_item_lock_app",
                onClick = closeAndRun(onLockApp)
            )
        }
    }
}

@Composable
fun MenuSectionLabel(
    text: String,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OverflowItem(
    label: String,
    icon: ImageVector,
    testTag: String,
    selected: Boolean = false,
    iconColor: Color? = null,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val badgeColor = tint ?: iconColor ?: MaterialTheme.colorScheme.primary
    val textColor = when {
        tint != null -> tint
        selected -> badgeColor
        else -> MaterialTheme.colorScheme.onSurface
    }
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeColor.copy(alpha = if (selected) 0.22f else 0.13f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        onClick = onClick,
        colors = MenuDefaults.itemColors(
            textColor = textColor,
            leadingIconColor = badgeColor
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) badgeColor.copy(alpha = 0.08f) else Color.Transparent)
            .testTag(testTag)
    )
}

@Composable
fun TeacherContactDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.contact_teacher_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            TeacherContactCard(compact = true)
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

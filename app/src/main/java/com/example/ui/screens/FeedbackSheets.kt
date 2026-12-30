package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.cloud.FeedbackCloudRepository
import com.example.data.cloud.FeedbackLocalStore
import com.example.data.cloud.StudentFeedbackItem
import com.example.data.local.StudentEntity
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconOrange
import com.example.ui.theme.IconPink
import com.example.ui.theme.IconRose
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.SmsGatewayManager
import com.example.util.displayStudentId
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FEEDBACK_CATEGORIES = listOf(
    "পরামর্শ",
    "পড়াশোনা / প্রশ্ন",
    "ফলাফল / নম্বর",
    "অভিযোগ",
    "প্রশংসা"
)

private fun formatFeedbackTime(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
    return sdf.format(Date(millis)).toBengaliDigits()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitFeedbackSheet(
    student: StudentEntity,
    teacherOwnerUid: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { FeedbackCloudRepository(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var senderType by remember { mutableStateOf("guardian") }
    var category by remember { mutableStateOf(FEEDBACK_CATEGORIES.first()) }
    var rating by remember { mutableIntStateOf(5) }
    var message by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var submittedNote by remember { mutableStateOf<String?>(null) }
    var showError by remember { mutableStateOf(false) }

    val buildWhatsAppText: () -> String = {
        val role = if (senderType == "guardian") "অভিভাবক" else "শিক্ষার্থী"
        buildString {
            appendLine("CBS Physics — $category ($role মতামত)")
            appendLine("শিক্ষার্থী: ${student.fullName} (${student.className}, রোল ${student.rollNumber.toBengaliDigits()}, ${student.displayStudentId()})")
            if (rating > 0) appendLine("রেটিং: ${rating.toBengaliDigits()}/৫")
            appendLine("বার্তা: ${message.trim()}")
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(IconPink.copy(alpha = 0.14f))
                    ) {
                        Icon(Icons.Outlined.Feedback, contentDescription = null, tint = IconPink, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.feedback_send_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = stringResource(R.string.feedback_send_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { if (!isSubmitting) onDismiss() }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            if (submittedNote != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusPaidBgLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusPresentColor, modifier = Modifier.size(36.dp))
                        Text(
                            text = submittedNote.orEmpty(),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = StatusPresentColor
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    val encoded = URLEncoder.encode(buildWhatsAppText(), "UTF-8")
                                    ShareHelper.openExternalUrl(context, "https://wa.me/88${AcademicConstants.TEACHER_PHONE_RAW}?text=$encoded")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                            Button(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                                Text("ঠিক আছে")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            } else {
                // Sender role toggle
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = senderType == "guardian",
                        onClick = { senderType = "guardian" },
                        label = { Text("অভিভাবক") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IconPink,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("feedback_sender_guardian")
                    )
                    FilterChip(
                        selected = senderType == "student",
                        onClick = { senderType = "student" },
                        label = { Text("শিক্ষার্থী") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IconRoyalBlue,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("feedback_sender_student")
                    )
                }

                // Category chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FEEDBACK_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                // Star rating row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "রেটিং:",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    for (star in 1..5) {
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star তারা",
                                tint = if (star <= rating) IconAmber else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        if (it.length <= 1500) {
                            message = it
                            showError = false
                        }
                    },
                    label = { Text("আপনার মতামত / প্রশ্ন / অভিযোগ লিখুন *") },
                    isError = showError && message.trim().isEmpty(),
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    supportingText = { Text("${message.length.toBengaliDigits()}/১৫০০") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_message_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (message.trim().isEmpty()) {
                                showError = true
                                return@OutlinedButton
                            }
                            val encoded = URLEncoder.encode(buildWhatsAppText(), "UTF-8")
                            ShareHelper.openExternalUrl(context, "https://wa.me/88${AcademicConstants.TEACHER_PHONE_RAW}?text=$encoded")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                    Button(
                        onClick = {
                            if (message.trim().isEmpty()) {
                                showError = true
                                return@Button
                            }
                            isSubmitting = true
                            val item = StudentFeedbackItem(
                                studentLocalId = student.id,
                                studentDisplayId = student.displayStudentId(),
                                studentName = student.fullName,
                                className = student.className,
                                rollNumber = student.rollNumber,
                                senderName = if (senderType == "guardian") student.guardianName else student.fullName,
                                senderPhone = student.guardianPhone,
                                senderType = senderType,
                                category = category,
                                message = message.trim(),
                                rating = rating,
                                status = "new"
                            )
                            scope.launch {
                                val res = repo.submitFeedback(teacherOwnerUid, item)
                                isSubmitting = false
                                res.onSuccess { syncedCloud ->
                                    submittedNote = if (syncedCloud) {
                                        "ধন্যবাদ! আপনার মতামত সরাসরি শিক্ষকের অ্যাপ ইনবক্সে পৌঁছেছে।"
                                    } else {
                                        "আপনার মতামত অ্যাপে সংরক্ষিত হয়েছে। চাইলে সরাসরি WhatsApp-এও পাঠাতে পারেন।"
                                    }
                                }.onFailure {
                                    submittedNote = "মতামতটি এই ডিভাইসে সংরক্ষিত হয়েছে (অনলাইন সিঙ্ক হয়নি)। চাইলে WhatsApp-এ পাঠাতে পারেন।"
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = IconEmerald),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("feedback_submit_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.feedback_send_button),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherFeedbackInboxSheet(
    onDismiss: () -> Unit,
    onUnreadCountChanged: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { FeedbackCloudRepository(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var items by remember { mutableStateOf(FeedbackLocalStore.loadAll(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var filterMode by remember { mutableIntStateOf(0) } // 0 = all, 1 = new, 2 = handled
    var replyingItemId by remember { mutableStateOf<String?>(null) }
    var replyText by remember { mutableStateOf("") }

    fun refreshInbox() {
        isRefreshing = true
        scope.launch {
            val res = repo.fetchTeacherInbox()
            isRefreshing = false
            res.onSuccess { list ->
                items = list
                onUnreadCountChanged(list.count { it.status == "new" })
            }
        }
    }

    LaunchedEffect(Unit) { refreshInbox() }

    val filteredItems = remember(items, filterMode) {
        when (filterMode) {
            1 -> items.filter { it.status == "new" }
            2 -> items.filter { it.status != "new" }
            else -> items
        }
    }
    val unreadCount = items.count { it.status == "new" }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(IconPink.copy(alpha = 0.14f))
                    ) {
                        Icon(Icons.Outlined.Forum, contentDescription = null, tint = IconPink, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.feedback_inbox_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "মোট ${items.size.toBengaliDigits()}টি • নতুন ${unreadCount.toBengaliDigits()}টি",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { refreshInbox() }, enabled = !isRefreshing) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "রিফ্রেশ")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterMode == 0,
                    onClick = { filterMode = 0 },
                    label = { Text("সব (${items.size.toBengaliDigits()})") }
                )
                FilterChip(
                    selected = filterMode == 1,
                    onClick = { filterMode = 1 },
                    label = { Text("নতুন (${unreadCount.toBengaliDigits()})") }
                )
                FilterChip(
                    selected = filterMode == 2,
                    onClick = { filterMode = 2 },
                    label = { Text("পঠিত (${(items.size - unreadCount).coerceAtLeast(0).toBengaliDigits()})") }
                )
            }

            if (isRefreshing && items.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                }
            } else if (filteredItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
                        Text(stringResource(R.string.feedback_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        val isNew = item.status == "new"
                        val isReplying = replyingItemId == item.id
                        val roleLabel = if (item.senderType == "guardian") "অভিভাবক" else "শিক্ষার্থী"

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isNew) IconPink.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.studentName} (${roleLabel})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "${item.className} • রোল ${item.rollNumber.toBengaliDigits()} • ${formatFeedbackTime(item.createdAtMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = when (item.status) {
                                            "new" -> "নতুন"
                                            "replied" -> "উত্তরিত"
                                            else -> "পঠিত"
                                        },
                                        containerColor = if (isNew) StatusDueBgLight else StatusPaidBgLight,
                                        contentColor = if (isNew) IconOrange else StatusPresentColor
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(
                                        text = item.category,
                                        containerColor = IconRoyalBlue.copy(alpha = 0.12f),
                                        contentColor = IconRoyalBlue
                                    )
                                    if (item.rating > 0) {
                                        Text(
                                            text = "★".repeat(item.rating) + " (${item.rating.toBengaliDigits()}/৫)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = IconAmber
                                        )
                                    }
                                }

                                Text(text = item.message, style = MaterialTheme.typography.bodyMedium)

                                if (item.teacherReply.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = StatusPaidBgLight.copy(alpha = 0.6f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "আপনার উত্তর: ${item.teacherReply}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = StatusPresentColor,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                if (isReplying) {
                                    OutlinedTextField(
                                        value = replyText,
                                        onValueChange = { replyText = it },
                                        label = { Text("উত্তর / নোট লিখুন") },
                                        singleLine = false,
                                        maxLines = 3,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { replyingItemId = null; replyText = "" }) {
                                            Text("বাতিল")
                                        }
                                        Button(
                                            onClick = {
                                                val cleanReply = replyText.trim()
                                                val newStatus = if (cleanReply.isNotEmpty()) "replied" else "read"
                                                scope.launch {
                                                    repo.updateStatusAndReply(item.id, newStatus, cleanReply)
                                                    items = items.map {
                                                        if (it.id == item.id) it.copy(status = newStatus, teacherReply = cleanReply) else it
                                                    }
                                                    onUnreadCountChanged(items.count { it.status == "new" })
                                                    replyingItemId = null
                                                    replyText = ""
                                                    Toast.makeText(context, "আপডেট হয়েছে", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        ) {
                                            Text("সংরক্ষণ")
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row {
                                            if (isNew) {
                                                IconButton(onClick = {
                                                    scope.launch {
                                                        repo.updateStatusAndReply(item.id, "read", item.teacherReply)
                                                        items = items.map { if (it.id == item.id) it.copy(status = "read") else it }
                                                        onUnreadCountChanged(items.count { it.status == "new" })
                                                    }
                                                }) {
                                                    Icon(Icons.Outlined.MarkEmailRead, contentDescription = "পঠিত করুন", tint = IconEmerald)
                                                }
                                            }
                                            TextButton(onClick = {
                                                replyingItemId = item.id
                                                replyText = item.teacherReply
                                            }) {
                                                Text("উত্তর লিখুন")
                                            }
                                        }
                                        Row {
                                            if (item.senderPhone.isNotBlank()) {
                                                IconButton(onClick = { ShareHelper.dialPhone(context, item.senderPhone) }) {
                                                    Icon(Icons.Outlined.Call, contentDescription = "কল", tint = IconRoyalBlue, modifier = Modifier.size(20.dp))
                                                }
                                                IconButton(onClick = {
                                                    val norm = SmsGatewayManager.normalizeBdNumbers(listOf(item.senderPhone)).firstOrNull()
                                                    if (norm != null) {
                                                        val text = "CBS Physics — আপনার মতামতের উত্তর:\n${item.teacherReply.ifBlank { "ধন্যবাদ, আপনার বার্তাটি পেয়েছি।" }}"
                                                        ShareHelper.openExternalUrl(context, "https://wa.me/$norm?text=${URLEncoder.encode(text, "UTF-8")}")
                                                    }
                                                }) {
                                                    Icon(Icons.Outlined.Chat, contentDescription = "WhatsApp", tint = IconGreen, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                            IconButton(onClick = {
                                                scope.launch {
                                                    repo.deleteFeedback(item.id)
                                                    items = items.filterNot { it.id == item.id }
                                                    onUnreadCountChanged(items.count { it.status == "new" })
                                                }
                                            }) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "মুছুন", tint = IconRose, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

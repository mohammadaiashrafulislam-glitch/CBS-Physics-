package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.cloud.FeedbackCloudRepository
import com.example.data.cloud.FeedbackLocalStore
import com.example.data.cloud.StudentFeedbackItem
import com.example.data.local.StudentEntity
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconGreen
import com.example.ui.theme.IconPink
import com.example.ui.theme.IconRose
import com.example.ui.theme.IconRoyalBlue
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

private val STUDENT_QUICK_CHATS = listOf(
    "আজকের পড়া কী?",
    "আমার নম্বর সম্পর্কে জানতে চাই",
    "পরীক্ষার সময় কখন?",
    "আজ ক্লাসে আসতে পারব না"
)

private val TEACHER_QUICK_REPLIES = listOf(
    "পেয়েছি, ধন্যবাদ।",
    "আগামীকাল ক্লাসে এসো।",
    "নম্বর যাচাই করে জানাচ্ছি।",
    "ঠিক আছে, কোনো সমস্যা নেই।"
)

private val CHAT_TOPICS = listOf("চ্যাট বার্তা", "পড়াশোনা", "ফলাফল", "পরীক্ষা", "ছুটি")

private data class ChatBubble(
    val id: String,
    val fromTeacher: Boolean,
    val senderLabel: String,
    val text: String,
    val timeMillis: Long,
    val isSynced: Boolean,
    val topic: String = ""
)

private data class StudentChatThread(
    val threadKey: String,
    val sample: StudentFeedbackItem,
    val messages: List<StudentFeedbackItem>,
    val latestMillis: Long,
    val latestPreview: String,
    val unreadCount: Int
)

private fun formatChatTime(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
    return sdf.format(Date(millis)).toBengaliDigits()
}

private fun expandToBubbles(items: List<StudentFeedbackItem>): List<ChatBubble> {
    val sorted = items.sortedBy { it.createdAtMillis }
    return buildList {
        sorted.forEach { item ->
            val isTeacherItem = item.senderType == "teacher"
            val senderLabel = when {
                isTeacherItem -> "শিক্ষক"
                item.senderType == "guardian" -> "অভিভাবক"
                else -> item.studentName.ifBlank { "শিক্ষার্থী" }
            }
            add(
                ChatBubble(
                    id = item.id,
                    fromTeacher = isTeacherItem,
                    senderLabel = senderLabel,
                    text = item.message,
                    timeMillis = item.createdAtMillis,
                    isSynced = item.isFromCloud,
                    topic = if (!isTeacherItem && item.category != "চ্যাট বার্তা") item.category else ""
                )
            )
            // Legacy/inline reply saved on the student's cloud feedback item
            if (!isTeacherItem && item.teacherReply.isNotBlank()) {
                add(
                    ChatBubble(
                        id = "${item.id}_reply",
                        fromTeacher = true,
                        senderLabel = "শিক্ষক",
                        text = item.teacherReply,
                        timeMillis = item.createdAtMillis + 1L,
                        isSynced = true
                    )
                )
            }
        }
    }
}

private fun groupIntoThreads(items: List<StudentFeedbackItem>): List<StudentChatThread> {
    return items
        .groupBy { it.threadKey() }
        .mapNotNull { (key, list) ->
            val ordered = list.sortedBy { it.createdAtMillis }
            val sample = ordered.lastOrNull { it.senderType != "teacher" } ?: ordered.lastOrNull() ?: return@mapNotNull null
            val latest = ordered.last()
            val unread = ordered.count { it.status == "new" && it.senderType != "teacher" }
            val preview = if (latest.teacherReply.isNotBlank() && latest.senderType != "teacher") {
                "আপনি: ${latest.teacherReply}"
            } else if (latest.senderType == "teacher") {
                "আপনি: ${latest.message}"
            } else {
                latest.message
            }
            StudentChatThread(
                threadKey = key,
                sample = sample,
                messages = ordered,
                latestMillis = latest.createdAtMillis,
                latestPreview = preview,
                unreadCount = unread
            )
        }
        .sortedByDescending { it.latestMillis }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentChatSheet(
    student: StudentEntity,
    teacherOwnerUid: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { FeedbackCloudRepository(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val studentDisplayId = remember(student.id) { student.displayStudentId() }
    var messages by remember(student.id) {
        mutableStateOf(FeedbackLocalStore.loadForStudent(context, student.id, studentDisplayId))
    }
    var senderType by remember { mutableStateOf("student") }
    var selectedTopic by remember { mutableStateOf(CHAT_TOPICS.first()) }
    var draft by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

    val bubbles = remember(messages) { expandToBubbles(messages) }

    LaunchedEffect(bubbles.size) {
        if (bubbles.isNotEmpty()) {
            listState.animateScrollToItem(bubbles.lastIndex)
        }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || isSending) return
        isSending = true
        val item = StudentFeedbackItem(
            studentLocalId = student.id,
            studentDisplayId = studentDisplayId,
            studentName = student.fullName,
            className = student.className,
            rollNumber = student.rollNumber,
            senderName = if (senderType == "guardian") student.guardianName else student.fullName,
            senderPhone = student.guardianPhone,
            senderType = senderType,
            category = selectedTopic,
            message = text,
            rating = 0,
            status = "new"
        )
        draft = ""
        scope.launch {
            val res = repo.submitFeedback(teacherOwnerUid, item)
            isSending = false
            messages = FeedbackLocalStore.loadForStudent(context, student.id, studentDisplayId)
            res.onSuccess { syncedCloud ->
                if (!syncedCloud) {
                    Toast.makeText(
                        context,
                        "বার্তাটি সংরক্ষিত হয়েছে। দ্রুত উত্তরের জন্য WhatsApp ব্যবহার করতে পারেন।",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(IconPink.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = IconPink,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.feedback_send_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${student.fullName} • রোল ${student.rollNumber.toBengaliDigits()} (ব্যক্তিগত চ্যাট)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { ShareHelper.dialPhone(context, AcademicConstants.TEACHER_PHONE_RAW) },
                    modifier = Modifier.testTag("student_chat_call_teacher")
                ) {
                    Icon(Icons.Outlined.Call, contentDescription = "শিক্ষককে কল", tint = IconRoyalBlue)
                }
                IconButton(
                    onClick = {
                        val preview = draft.trim().ifBlank { "আসসালামু আলাইকুম স্যার, আমি ${student.fullName} (রোল ${student.rollNumber.toBengaliDigits()})।" }
                        val encoded = URLEncoder.encode(preview, "UTF-8")
                        ShareHelper.openExternalUrl(context, "https://wa.me/88${AcademicConstants.TEACHER_PHONE_RAW}?text=$encoded")
                    },
                    modifier = Modifier.testTag("student_chat_whatsapp_teacher")
                ) {
                    Icon(Icons.Outlined.Chat, contentDescription = "WhatsApp", tint = IconGreen)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Role + topic chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = senderType == "student",
                    onClick = { senderType = "student" },
                    label = { Text("শিক্ষার্থী") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IconRoyalBlue,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("chat_role_student")
                )
                FilterChip(
                    selected = senderType == "guardian",
                    onClick = { senderType = "guardian" },
                    label = { Text("অভিভাবক") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IconPink,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("chat_role_guardian")
                )
                CHAT_TOPICS.forEach { topic ->
                    FilterChip(
                        selected = selectedTopic == topic,
                        onClick = { selectedTopic = topic },
                        label = { Text(topic) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Messages area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 330.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(10.dp)
            ) {
                if (bubbles.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Forum,
                            contentDescription = null,
                            tint = IconPink.copy(alpha = 0.7f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "সরাসরি শিক্ষকের সাথে কথোপকথন শুরু করুন",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "আপনার এই চ্যাট সম্পূর্ণ ব্যক্তিগত — অন্য কোনো শিক্ষার্থী দেখতে পারবে না।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(bubbles, key = { it.id }) { bubble ->
                            ChatMessageBubble(
                                bubble = bubble,
                                isOwnMessage = !bubble.fromTeacher
                            )
                        }
                    }
                }
            }

            // Quick starter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                STUDENT_QUICK_CHATS.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { draft = preset }
                    ) {
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Composer bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1500) draft = it },
                    placeholder = { Text("বার্তা লিখুন...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("student_chat_message_input")
                )
                Surface(
                    onClick = { sendMessage(draft) },
                    enabled = draft.isNotBlank() && !isSending,
                    shape = CircleShape,
                    color = if (draft.isNotBlank()) IconEmerald else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("student_chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSending) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = stringResource(R.string.feedback_send_button),
                                tint = if (draft.isNotBlank()) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherChatInboxSheet(
    onDismiss: () -> Unit,
    onUnreadCountChanged: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { FeedbackCloudRepository(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    var allItems by remember { mutableStateOf(FeedbackLocalStore.loadAll(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var filterMode by remember { mutableIntStateOf(0) } // 0 = all, 1 = unread, 2 = replied
    var activeThreadKey by remember { mutableStateOf<String?>(null) }
    var replyDraft by remember { mutableStateOf("") }
    var isSendingReply by remember { mutableStateOf(false) }

    fun reloadLocal() {
        val list = FeedbackLocalStore.loadAll(context)
        allItems = list
        onUnreadCountChanged(list.count { it.status == "new" && it.senderType != "teacher" })
    }

    fun refreshInbox() {
        isRefreshing = true
        scope.launch {
            val res = repo.fetchTeacherInbox()
            isRefreshing = false
            res.onSuccess { list ->
                allItems = list
                onUnreadCountChanged(list.count { it.status == "new" && it.senderType != "teacher" })
            }
        }
    }

    LaunchedEffect(Unit) { refreshInbox() }

    val threads = remember(allItems) { groupIntoThreads(allItems) }
    val filteredThreads = remember(threads, filterMode) {
        when (filterMode) {
            1 -> threads.filter { it.unreadCount > 0 }
            2 -> threads.filter { it.unreadCount == 0 }
            else -> threads
        }
    }
    val activeThread = activeThreadKey?.let { key -> threads.firstOrNull { it.threadKey == key } }
    val totalUnread = remember(threads) { threads.sumOf { it.unreadCount } }

    LaunchedEffect(activeThread?.messages?.size) {
        if (activeThread != null) {
            val bSize = expandToBubbles(activeThread.messages).size
            if (bSize > 0) listState.animateScrollToItem(bSize - 1)
        }
    }

    fun sendTeacherReply(thread: StudentChatThread, rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty() || isSendingReply) return
        isSendingReply = true
        replyDraft = ""
        scope.launch {
            // Update the latest student message in Firestore so cloud record reflects replied status
            val latestStudentMsg = thread.messages.lastOrNull { it.senderType != "teacher" }
            if (latestStudentMsg != null) {
                if (latestStudentMsg.teacherReply.isBlank()) {
                    repo.updateStatusAndReply(latestStudentMsg.id, "replied", clean)
                } else {
                    repo.updateStatusAndReply(latestStudentMsg.id, "replied", latestStudentMsg.teacherReply)
                    FeedbackLocalStore.addTeacherChatMessage(context, thread.sample, clean)
                }
            } else {
                FeedbackLocalStore.addTeacherChatMessage(context, thread.sample, clean)
            }
            FeedbackLocalStore.markThreadRead(context, thread.threadKey)
            isSendingReply = false
            reloadLocal()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeThread == null) {
                // THREAD INBOX LIST VIEW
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
                                text = "মোট ${threads.size.toBengaliDigits()}টি চ্যাট • নতুন ${totalUnread.toBengaliDigits()}টি",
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
                        label = { Text("সব (${threads.size.toBengaliDigits()})") }
                    )
                    FilterChip(
                        selected = filterMode == 1,
                        onClick = { filterMode = 1 },
                        label = { Text("নতুন (${threads.count { it.unreadCount > 0 }.toBengaliDigits()})") }
                    )
                    FilterChip(
                        selected = filterMode == 2,
                        onClick = { filterMode = 2 },
                        label = { Text("পঠিত (${threads.count { it.unreadCount == 0 }.toBengaliDigits()})") }
                    )
                }

                if (isRefreshing && threads.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    }
                } else if (filteredThreads.isEmpty()) {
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
                            Icon(
                                Icons.Outlined.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = stringResource(R.string.feedback_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredThreads, key = { it.threadKey }) { thread ->
                            val sample = thread.sample
                            val hasUnread = thread.unreadCount > 0
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (hasUnread) IconPink.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        FeedbackLocalStore.markThreadRead(context, thread.threadKey)
                                        reloadLocal()
                                        activeThreadKey = thread.threadKey
                                    }
                                    .testTag("chat_thread_item_${thread.threadKey}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    StudentAvatar(name = sample.studentName.ifBlank { "শ" }, photoUri = null, size = 46.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = sample.studentName.ifBlank { "শিক্ষার্থী" },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = formatChatTime(thread.latestMillis),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${sample.className} • রোল ${sample.rollNumber.toBengaliDigits()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = thread.latestPreview,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (hasUnread) {
                                                Spacer(Modifier.width(6.dp))
                                                StatusPill(
                                                    text = "${thread.unreadCount.toBengaliDigits()} নতুন",
                                                    containerColor = IconPink.copy(alpha = 0.16f),
                                                    contentColor = IconPink
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ACTIVE STUDENT CHAT CONVERSATION VIEW
                val sample = activeThread.sample
                val bubbles = remember(activeThread.messages) { expandToBubbles(activeThread.messages) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { activeThreadKey = null; replyDraft = "" }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    StudentAvatar(name = sample.studentName.ifBlank { "শ" }, photoUri = null, size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sample.studentName.ifBlank { "শিক্ষার্থী" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${sample.className} • রোল ${sample.rollNumber.toBengaliDigits()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (sample.senderPhone.isNotBlank()) {
                        IconButton(onClick = { ShareHelper.dialPhone(context, sample.senderPhone) }) {
                            Icon(Icons.Outlined.Call, contentDescription = "কল", tint = IconRoyalBlue, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = {
                            val norm = SmsGatewayManager.normalizeBdNumbers(listOf(sample.senderPhone)).firstOrNull()
                            if (norm != null) {
                                val text = replyDraft.trim().ifBlank { "CBS Physics — ${sample.studentName}-এর বার্তার উত্তর:" }
                                ShareHelper.openExternalUrl(context, "https://wa.me/$norm?text=${URLEncoder.encode(text, "UTF-8")}")
                            }
                        }) {
                            Icon(Icons.Outlined.Chat, contentDescription = "WhatsApp", tint = IconGreen, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = {
                        scope.launch {
                            activeThread.messages.filter { it.isFromCloud }.forEach { msg ->
                                repo.deleteFeedback(msg.id)
                            }
                            FeedbackLocalStore.deleteThread(context, activeThread.threadKey)
                            activeThreadKey = null
                            reloadLocal()
                            Toast.makeText(context, "কথোপকথন মুছে ফেলা হয়েছে", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "চ্যাট মুছুন", tint = IconRose, modifier = Modifier.size(20.dp))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp, max = 330.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(10.dp)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(bubbles, key = { it.id }) { bubble ->
                            ChatMessageBubble(
                                bubble = bubble,
                                isOwnMessage = bubble.fromTeacher
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TEACHER_QUICK_REPLIES.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = StatusPaidBgLight,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { replyDraft = preset }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusPresentColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { if (it.length <= 1000) replyDraft = it },
                        placeholder = { Text("উত্তর লিখুন...") },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teacher_chat_reply_input")
                    )
                    Surface(
                        onClick = { sendTeacherReply(activeThread, replyDraft) },
                        enabled = replyDraft.isNotBlank() && !isSendingReply,
                        shape = CircleShape,
                        color = if (replyDraft.isNotBlank()) IconEmerald else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("teacher_chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSendingReply) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = "উত্তর পাঠান",
                                    tint = if (replyDraft.isNotBlank()) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ChatMessageBubble(
    bubble: ChatBubble,
    isOwnMessage: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOwnMessage) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isOwnMessage) 16.dp else 4.dp,
                bottomEnd = if (isOwnMessage) 4.dp else 16.dp
            ),
            color = if (isOwnMessage) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            tonalElevation = if (isOwnMessage) 0.dp else 1.dp,
            modifier = Modifier
                .widthIn(max = 278.dp)
                .then(
                    if (!isOwnMessage) {
                        Modifier.border(
                            0.8.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = bubble.senderLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isOwnMessage) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        } else {
                            if (bubble.fromTeacher) IconEmerald else IconRoyalBlue
                        }
                    )
                    if (bubble.topic.isNotBlank()) {
                        Text(
                            text = "• ${bubble.topic}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOwnMessage) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Text(
                    text = bubble.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isOwnMessage) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = formatChatTime(bubble.timeMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOwnMessage) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (isOwnMessage && bubble.isSynced) {
                        Icon(
                            imageVector = Icons.Outlined.DoneAll,
                            contentDescription = "পাঠানো হয়েছে",
                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

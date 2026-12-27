package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.StudentEntity
import com.example.ui.components.ShareHelper
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.DateHelper
import com.example.util.SmsGatewayManager
import com.example.util.buildAbsenceSmsText
import com.example.util.buildFeeDueSmsText
import com.example.util.estimateSmsSegments
import com.example.util.toBengaliDigits
import kotlinx.coroutines.launch

enum class SmsTemplateType(val labelBn: String) {
    CUSTOM("সাধারণ নোটিশ"),
    ABSENT("অনুপস্থিতি"),
    FEE_DUE("বেতন বকেয়া")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsComposerSheet(
    allStudents: List<StudentEntity>,
    initialRecipients: List<StudentEntity>,
    initialMessage: String,
    initialTemplate: SmsTemplateType = SmsTemplateType.CUSTOM,
    selectedFeeYear: Int = DateHelper.currentYearMonth().first,
    selectedFeeMonth: Int = DateHelper.currentYearMonth().second,
    selectedAttendanceDate: String = DateHelper.todayIso(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var gatewayConfig by remember { mutableStateOf(SmsGatewayManager.loadConfig(context)) }
    var showGatewaySettings by remember { mutableStateOf(false) }
    var isRefreshingBalance by remember { mutableStateOf(false) }
    var isSendingGateway by remember { mutableStateOf(false) }
    var gatewayFeedback by remember { mutableStateOf<String?>(null) }
    var gatewayFeedbackIsError by remember { mutableStateOf(false) }

    val selectableStudents = remember(allStudents) {
        allStudents.filter { it.guardianPhone.isNotBlank() }
    }

    var selectedIds by remember(initialRecipients) {
        mutableStateOf(initialRecipients.filter { it.guardianPhone.isNotBlank() }.map { it.id }.toSet())
    }
    var showRecipientPicker by remember { mutableStateOf(initialRecipients.isEmpty()) }
    var activeTemplate by remember(initialTemplate) { mutableStateOf(initialTemplate) }
    var message by remember(initialMessage) { mutableStateOf(initialMessage) }

    val selectedStudents = remember(selectableStudents, selectedIds) {
        selectableStudents.filter { it.id in selectedIds }
    }
    val smsSegments = remember(message) { estimateSmsSegments(message.trim()) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sms,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.sms_composer_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { showGatewaySettings = true },
                    modifier = Modifier.testTag("sms_open_gateway_settings_icon")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.sms_gateway_settings_btn),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Gateway status / bKash top-up setup banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        RoundedCornerShape(16.dp)
                    )
            ) {
                if (gatewayConfig.isConfigured) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudQueue,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${gatewayConfig.provider.shortName} সংযুক্ত",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (gatewayConfig.lastBalanceText.isNotBlank()) {
                                    "ব্যালেন্স: ${gatewayConfig.lastBalanceText}"
                                } else {
                                    "ব্যালেন্স দেখতে রিফ্রেশ ট্যাপ করুন"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            enabled = !isRefreshingBalance && !isSendingGateway,
                            onClick = {
                                isRefreshingBalance = true
                                gatewayFeedback = null
                                scope.launch {
                                    val res = SmsGatewayManager.fetchBalance(context, gatewayConfig)
                                    isRefreshingBalance = false
                                    gatewayConfig = SmsGatewayManager.loadConfig(context)
                                    gatewayFeedbackIsError = !res.success
                                    gatewayFeedback = res.messageBn
                                }
                            },
                            modifier = Modifier.testTag("sms_refresh_balance_button")
                        ) {
                            if (isRefreshingBalance) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.sms_gateway_check_balance),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudQueue,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.sms_gateway_setup_cta),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { showGatewaySettings = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("sms_setup_gateway_button")
                        ) {
                            Text(stringResource(R.string.sms_gateway_setup_btn))
                        }
                    }
                }
            }

            // Recipients Card (Expandable for bulk selection)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRecipientPicker = !showRecipientPicker }
                    .testTag("sms_recipients_toggle")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "প্রাপক (${selectedStudents.size.toBengaliDigits()} জন)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val preview = when {
                                selectedStudents.isEmpty() -> "প্রাপক নির্বাচন করতে ট্যাপ করুন"
                                selectedStudents.size == 1 -> {
                                    val st = selectedStudents.first()
                                    "${st.fullName} • ${st.guardianPhone.toBengaliDigits()}"
                                }
                                else -> selectedStudents.take(3).joinToString(", ") { it.fullName } +
                                    if (selectedStudents.size > 3) " +${(selectedStudents.size - 3).toBengaliDigits()} জন" else ""
                            }
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (showRecipientPicker) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null
                        )
                    }
                }
            }

            if (showRecipientPicker) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { selectedIds = selectableStudents.map { it.id }.toSet() }
                        ) {
                            Text("সবাই নির্বাচন")
                        }
                        TextButton(
                            onClick = { selectedIds = emptySet() }
                        ) {
                            Text("বাতিল")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                    ) {
                        LazyColumn {
                            items(selectableStudents, key = { it.id }) { st ->
                                val checked = st.id in selectedIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedIds = if (checked) selectedIds - st.id else selectedIds + st.id
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedIds = if (isChecked) selectedIds + st.id else selectedIds - st.id
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = st.fullName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${st.className} • রোল ${st.rollNumber.toBengaliDigits()} • ${st.guardianPhone.toBengaliDigits()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Template Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmsTemplateType.entries.forEach { tpl ->
                    FilterChip(
                        selected = activeTemplate == tpl,
                        onClick = {
                            activeTemplate = tpl
                            val single = selectedStudents.singleOrNull()
                            message = when (tpl) {
                                SmsTemplateType.ABSENT -> buildAbsenceSmsText(single, selectedAttendanceDate)
                                SmsTemplateType.FEE_DUE -> buildFeeDueSmsText(single, selectedFeeYear, selectedFeeMonth)
                                SmsTemplateType.CUSTOM -> "সম্মানিত অভিভাবক, "
                            }
                        },
                        label = { Text(tpl.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            // Editable Message Input
            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    gatewayFeedback = null
                },
                label = { Text(stringResource(R.string.sms_message_hint)) },
                minLines = 4,
                maxLines = 7,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_message_input")
            )

            Text(
                text = "অক্ষর: ${message.trim().length.toBengaliDigits()} • আনুমানিক ${smsSegments.toBengaliDigits()}টি SMS (প্রতি জন)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!gatewayFeedback.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (gatewayFeedbackIsError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        StatusPaidBgLight
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = gatewayFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (gatewayFeedbackIsError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            StatusPresentColor
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            if (gatewayConfig.isConfigured) {
                Button(
                    onClick = {
                        isSendingGateway = true
                        gatewayFeedback = null
                        val phones = selectedStudents.map { it.guardianPhone }
                        val body = message.trim()
                        scope.launch {
                            val res = SmsGatewayManager.sendSms(context, gatewayConfig, phones, body)
                            isSendingGateway = false
                            gatewayFeedbackIsError = !res.success
                            gatewayFeedback = res.messageBn
                            if (res.success) {
                                // Refresh real balance after successful send
                                val bal = SmsGatewayManager.fetchBalance(context, gatewayConfig)
                                if (bal.success) {
                                    gatewayConfig = SmsGatewayManager.loadConfig(context)
                                }
                            }
                        }
                    },
                    enabled = !isSendingGateway && selectedStudents.isNotEmpty() && message.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sms_gateway_send_button")
                ) {
                    if (isSendingGateway) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "${stringResource(R.string.sms_gateway_send_direct)} (${gatewayConfig.provider.shortName})",
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (message.isNotBlank()) {
                            ShareHelper.copyToClipboard(context, "CBS Physics SMS", message.trim())
                        }
                    },
                    enabled = message.isNotBlank(),
                    modifier = Modifier.testTag("sms_copy_button")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.sms_copy_button))
                }
                if (gatewayConfig.isConfigured) {
                    OutlinedButton(
                        onClick = {
                            val phones = selectedStudents.map { it.guardianPhone }
                            val sent = ShareHelper.sendSms(context, phones, message.trim())
                            if (sent) onDismiss()
                        },
                        enabled = selectedStudents.isNotEmpty() && message.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sms_send_button")
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.sms_gateway_send_phone), maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = {
                            val phones = selectedStudents.map { it.guardianPhone }
                            val sent = ShareHelper.sendSms(context, phones, message.trim())
                            if (sent) onDismiss()
                        },
                        enabled = selectedStudents.isNotEmpty() && message.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sms_send_button")
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.sms_send_button), maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showGatewaySettings) {
        SmsGatewaySettingsSheet(
            initialConfig = gatewayConfig,
            onConfigChanged = { updated -> gatewayConfig = updated },
            onDismiss = { showGatewaySettings = false }
        )
    }
}

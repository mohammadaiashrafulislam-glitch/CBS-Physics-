package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DropdownSelectorField
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.SmsGatewayConfig
import com.example.util.SmsGatewayManager
import com.example.util.SmsGatewayProvider
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsGatewaySettingsSheet(
    initialConfig: SmsGatewayConfig,
    onConfigChanged: (SmsGatewayConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedProvider by remember { mutableStateOf(initialConfig.provider) }
    var apiKey by remember { mutableStateOf(initialConfig.apiKey) }
    var senderId by remember { mutableStateOf(initialConfig.senderId) }
    var showKey by remember { mutableStateOf(false) }

    var isCheckingBalance by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val providerLabels = remember { SmsGatewayProvider.entries.map { it.labelBn } }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudQueue,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.sms_gateway_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Honest explanation card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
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
                        text = stringResource(R.string.sms_gateway_honest_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Simple 3-step quick guide
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "কীভাবে চালু করবেন:",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "১. নিচের প্রোভাইডারের ওয়েবসাইটে অ্যাকাউন্ট খুলে বিকাশ দিয়ে টাকা রিচার্জ করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "২. ড্যাশবোর্ড থেকে API Key (ও BulkSMSBD হলে Sender ID) কপি করে নিচে বসান।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "৩. 'ব্যালেন্স' যাচাই করে 'সংরক্ষণ করুন' ট্যাপ করুন—এরপর সরাসরি অ্যাপ থেকেই SMS যাবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DropdownSelectorField(
                label = stringResource(R.string.sms_gateway_provider_label),
                value = selectedProvider.labelBn,
                options = providerLabels,
                onOptionSelected = { label ->
                    selectedProvider = SmsGatewayProvider.entries.firstOrNull { it.labelBn == label }
                        ?: SmsGatewayProvider.BULKSMSBD
                    statusMessage = null
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = { SmsGatewayManager.openProviderPortal(context, selectedProvider) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sms_gateway_open_portal_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("${selectedProvider.shortName} — ${stringResource(R.string.sms_gateway_open_recharge)}")
            }

            OutlinedTextField(
                value = apiKey,
                onValueChange = {
                    apiKey = it
                    statusMessage = null
                },
                label = {
                    Text(
                        if (selectedProvider == SmsGatewayProvider.GREENWEB) {
                            "API Token *"
                        } else {
                            stringResource(R.string.sms_gateway_api_key_label)
                        }
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "API Key দেখুন বা লুকান"
                        )
                    }
                },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_gateway_api_key_input")
            )

            if (selectedProvider != SmsGatewayProvider.GREENWEB) {
                OutlinedTextField(
                    value = senderId,
                    onValueChange = {
                        senderId = it
                        statusMessage = null
                    },
                    label = {
                        Text(
                            if (selectedProvider.needsSenderId) {
                                "${stringResource(R.string.sms_gateway_sender_id_label)} *"
                            } else {
                                "${stringResource(R.string.sms_gateway_sender_id_label)} (ঐচ্ছিক)"
                            }
                        )
                    },
                    placeholder = { Text("যেমন: 8809617612345 বা BrandName") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_gateway_sender_id_input")
                )
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (statusIsError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        StatusPaidBgLight
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (statusIsError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            StatusPresentColor
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    enabled = !isCheckingBalance && apiKey.isNotBlank(),
                    onClick = {
                        isCheckingBalance = true
                        statusMessage = null
                        val testConfig = SmsGatewayConfig(
                            provider = selectedProvider,
                            apiKey = apiKey.trim(),
                            senderId = senderId.trim()
                        )
                        scope.launch {
                            val result = SmsGatewayManager.fetchBalance(context, testConfig)
                            isCheckingBalance = false
                            statusIsError = !result.success
                            statusMessage = result.messageBn
                            if (result.success) {
                                SmsGatewayManager.saveConfig(
                                    context,
                                    selectedProvider,
                                    apiKey,
                                    senderId
                                ).onSuccess { updated -> onConfigChanged(updated) }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sms_gateway_test_balance_button")
                ) {
                    if (isCheckingBalance) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.sms_gateway_check_balance))
                }

                Button(
                    enabled = !isCheckingBalance,
                    onClick = {
                        val saved = SmsGatewayManager.saveConfig(
                            context,
                            selectedProvider,
                            apiKey,
                            senderId
                        )
                        saved.onSuccess { updated ->
                            onConfigChanged(updated)
                            statusIsError = false
                            statusMessage = context.getString(R.string.sms_gateway_saved)
                            onDismiss()
                        }.onFailure { err ->
                            statusIsError = true
                            statusMessage = err.message
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sms_gateway_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            if (initialConfig.apiKey.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(
                        onClick = {
                            SmsGatewayManager.clearConfig(context)
                            apiKey = ""
                            senderId = ""
                            onConfigChanged(SmsGatewayManager.loadConfig(context))
                            statusIsError = false
                            statusMessage = context.getString(R.string.sms_gateway_cleared)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sms_gateway_clear),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

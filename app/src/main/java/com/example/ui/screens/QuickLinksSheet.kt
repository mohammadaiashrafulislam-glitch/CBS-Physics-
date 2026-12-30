package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ShareHelper
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconCyan
import com.example.ui.theme.IconEmerald
import com.example.ui.theme.IconRoyalBlue
import com.example.ui.theme.IconViolet
import com.example.util.AcademicConstants
import com.example.util.AppDeepLinks
import com.example.util.AppLinkDestination
import com.example.util.WebAppLinkStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLinksSheet(
    onOpenDestination: (AppLinkDestination) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.quick_links_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "ফলাফল, মেধা তালিকা, অনলাইন ভর্তি এবং ডাটা এন্ট্রির জন্য আলাদা লিংক। কপি বা শেয়ার করে সরাসরি নির্দিষ্ট পাতায় প্রবেশ করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            WebBrowserLinkCard()

            LinkActionCard(
                destination = AppLinkDestination.RESULTS,
                icon = Icons.Outlined.Grade,
                accentColor = IconRoyalBlue,
                onCopy = {
                    ShareHelper.copyToClipboard(
                        context = context,
                        label = AppLinkDestination.RESULTS.titleBn,
                        text = AppLinkDestination.RESULTS.url
                    )
                },
                onShare = {
                    ShareHelper.shareText(
                        context = context,
                        title = AppLinkDestination.RESULTS.titleBn,
                        content = AppDeepLinks.buildShareText(AppLinkDestination.RESULTS)
                    )
                },
                onOpen = {
                    onDismiss()
                    onOpenDestination(AppLinkDestination.RESULTS)
                }
            )

            LinkActionCard(
                destination = AppLinkDestination.MERIT,
                icon = Icons.Outlined.EmojiEvents,
                accentColor = IconAmber,
                onCopy = {
                    ShareHelper.copyToClipboard(
                        context = context,
                        label = AppLinkDestination.MERIT.titleBn,
                        text = AppLinkDestination.MERIT.url
                    )
                },
                onShare = {
                    ShareHelper.shareText(
                        context = context,
                        title = AppLinkDestination.MERIT.titleBn,
                        content = AppDeepLinks.buildShareText(AppLinkDestination.MERIT)
                    )
                },
                onOpen = {
                    onDismiss()
                    onOpenDestination(AppLinkDestination.MERIT)
                }
            )

            LinkActionCard(
                destination = AppLinkDestination.DATA_ENTRY,
                icon = Icons.Outlined.EditNote,
                accentColor = IconViolet,
                onCopy = {
                    ShareHelper.copyToClipboard(
                        context = context,
                        label = AppLinkDestination.DATA_ENTRY.titleBn,
                        text = AppLinkDestination.DATA_ENTRY.url
                    )
                },
                onShare = {
                    ShareHelper.shareText(
                        context = context,
                        title = AppLinkDestination.DATA_ENTRY.titleBn,
                        content = AppDeepLinks.buildShareText(AppLinkDestination.DATA_ENTRY)
                    )
                },
                onOpen = {
                    onDismiss()
                    onOpenDestination(AppLinkDestination.DATA_ENTRY)
                }
            )

            LinkActionCard(
                destination = AppLinkDestination.ADMISSION,
                icon = Icons.Outlined.HowToReg,
                accentColor = IconEmerald,
                onCopy = {
                    ShareHelper.copyToClipboard(
                        context = context,
                        label = AppLinkDestination.ADMISSION.titleBn,
                        text = AppLinkDestination.ADMISSION.url
                    )
                },
                onShare = {
                    ShareHelper.shareText(
                        context = context,
                        title = AppLinkDestination.ADMISSION.titleBn,
                        content = AppDeepLinks.buildShareText(AppLinkDestination.ADMISSION)
                    )
                },
                onOpen = {
                    onDismiss()
                    onOpenDestination(AppLinkDestination.ADMISSION)
                }
            )

            Button(
                onClick = {
                    ShareHelper.shareText(
                        context = context,
                        title = "CBS Physics — ফলাফল ও মেধা তালিকা লিংক",
                        content = AppDeepLinks.buildPublicLinksShareText()
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = IconEmerald,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("share_public_links_button")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "শিক্ষার্থীদের জন্য ফলাফল ও মেধা লিংক একসাথে শেয়ার",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Official Facebook Page Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        IconRoyalBlue.copy(alpha = 0.42f),
                        RoundedCornerShape(18.dp)
                    )
                    .testTag("quick_link_card_facebook")
            ) {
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IconRoyalBlue.copy(alpha = 0.14f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = IconRoyalBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.quick_link_facebook_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.quick_link_facebook_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IconRoyalBlue.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = AcademicConstants.TEACHER_FACEBOOK_URL,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = IconRoyalBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                ShareHelper.copyToClipboard(
                                    context = context,
                                    label = "CBS Physics ফেসবুক পেজ",
                                    text = AcademicConstants.TEACHER_FACEBOOK_URL
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_link_facebook_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("কপি", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                ShareHelper.shareText(
                                    context = context,
                                    title = "CBS Physics ফেসবুক পেজ",
                                    content = "CBS Physics-এর অফিসিয়াল ফেসবুক পেজ:\n${AcademicConstants.TEACHER_FACEBOOK_URL}"
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_link_facebook_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("শেয়ার", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                ShareHelper.openExternalUrl(context, AcademicConstants.TEACHER_FACEBOOK_URL)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IconRoyalBlue,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_link_facebook_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("খুলুন", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun WebBrowserLinkCard() {
    val context = LocalContext.current
    var savedUrl by remember { mutableStateOf(WebAppLinkStore.getUrl(context)) }
    var draftUrl by remember { mutableStateOf(savedUrl) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val savedToast = stringResource(R.string.quick_link_webapp_saved_msg)
    val clearedToast = stringResource(R.string.quick_link_webapp_cleared_msg)
    val invalidError = stringResource(R.string.quick_link_webapp_invalid_error)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.2.dp,
                IconCyan.copy(alpha = 0.55f),
                RoundedCornerShape(18.dp)
            )
            .testTag("quick_link_card_webapp")
    ) {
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IconCyan.copy(alpha = 0.14f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = IconCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.quick_link_webapp_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.quick_link_webapp_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = draftUrl,
                onValueChange = {
                    draftUrl = it
                    errorMsg = null
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.quick_link_webapp_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                isError = errorMsg != null,
                supportingText = if (errorMsg != null) {
                    { Text(errorMsg.orEmpty()) }
                } else if (savedUrl.isEmpty()) {
                    { Text(stringResource(R.string.quick_link_webapp_empty_hint)) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("webapp_url_input")
            )

            Button(
                onClick = {
                    WebAppLinkStore.saveUrl(context, draftUrl)
                        .onSuccess { normalized ->
                            savedUrl = normalized
                            draftUrl = normalized
                            errorMsg = null
                            Toast.makeText(
                                context,
                                if (normalized.isEmpty()) clearedToast else savedToast,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .onFailure {
                            errorMsg = invalidError
                        }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = IconCyan,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_webapp_url_button")
            ) {
                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.quick_link_webapp_save),
                    fontWeight = FontWeight.Bold
                )
            }

            if (savedUrl.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IconCyan.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = savedUrl,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = IconCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            ShareHelper.copyToClipboard(
                                context = context,
                                label = "CBS Physics Web App",
                                text = savedUrl
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_link_webapp_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("কপি", maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            ShareHelper.shareText(
                                context = context,
                                title = "CBS Physics — Chrome ওয়েব অ্যাপ",
                                content = WebAppLinkStore.buildShareText(savedUrl)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_link_webapp_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("শেয়ার", maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { ShareHelper.openExternalUrl(context, savedUrl) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IconCyan,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_link_webapp_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.quick_link_webapp_open_chrome),
                            maxLines = 1,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkActionCard(
    destination: AppLinkDestination,
    icon: ImageVector,
    accentColor: Color,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                accentColor.copy(alpha = 0.42f),
                RoundedCornerShape(18.dp)
            )
            .testTag("quick_link_card_${destination.host}")
    ) {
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = destination.titleBn,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (destination.teacherOnly) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "শুধু শিক্ষকের জন্য",
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = destination.subtitleBn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = destination.url,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_link_${destination.host}_button")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("কপি", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onShare,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_link_${destination.host}_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("শেয়ার", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onOpen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_link_${destination.host}_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("খুলুন", maxLines = 1, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

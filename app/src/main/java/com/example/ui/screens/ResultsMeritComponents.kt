package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.StudentEntity
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.IconAmber
import com.example.ui.theme.IconOrange
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusPresentColor
import com.example.util.ExamPositionInfo
import com.example.util.formatDecimalBn
import com.example.util.formatMarks
import com.example.util.formatPositionBn
import com.example.util.toBengaliDigits
import kotlin.math.roundToInt

data class MeritBadgeColors(
    val container: Color,
    val content: Color,
    val border: Color
)

@Composable
fun meritBadgeColorsFor(position: Int, isPass: Boolean): MeritBadgeColors {
    return when {
        !isPass -> MeritBadgeColors(
            container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            content = MaterialTheme.colorScheme.onErrorContainer,
            border = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        )
        position == 1 -> MeritBadgeColors(
            container = IconAmber.copy(alpha = 0.22f),
            content = Color(0xFF92400E),
            border = IconAmber.copy(alpha = 0.65f)
        )
        position == 2 -> MeritBadgeColors(
            container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
            content = MaterialTheme.colorScheme.onSecondaryContainer,
            border = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
        position == 3 -> MeritBadgeColors(
            container = IconOrange.copy(alpha = 0.20f),
            content = Color(0xFF9A3412),
            border = IconOrange.copy(alpha = 0.55f)
        )
        else -> MeritBadgeColors(
            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            border = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        )
    }
}

@Composable
fun PositionBadgePill(
    position: Int,
    isPass: Boolean,
    showOrdinalSuffix: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = meritBadgeColorsFor(position, isPass)
    val label = if (showOrdinalSuffix) "${formatPositionBn(position)} স্থান" else formatPositionBn(position)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.container,
        modifier = modifier.border(1.dp, colors.border, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isPass && position in 1..3) {
                Icon(
                    imageVector = Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = colors.content,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.content,
                maxLines = 1
            )
        }
    }
}

data class PodiumEntry(
    val student: StudentEntity,
    val position: Int,
    val totalObtained: Double,
    val totalFull: Double,
    val percentage: Double,
    val isPass: Boolean
)

@Composable
fun MeritPodiumCard(
    entries: List<PodiumEntry>,
    onEntryClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(
                        IconAmber.copy(alpha = 0.5f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        IconOrange.copy(alpha = 0.45f)
                    )
                ),
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            IconAmber.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = IconAmber,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.merit_top_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                entries.take(3).forEach { entry ->
                    val colors = meritBadgeColorsFor(entry.position, entry.isPass)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.container.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .clickable { onEntryClick(entry.student.id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colors.container
                            ) {
                                Text(
                                    text = formatPositionBn(entry.position),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = colors.content,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            StudentAvatar(
                                name = entry.student.fullName,
                                photoUri = entry.student.photoUri,
                                size = 34.dp
                            )
                            Text(
                                text = entry.student.fullName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${entry.totalObtained.formatMarks()}/${entry.totalFull.formatMarks()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.content,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(0.dp))
                            Text(
                                text = "${entry.percentage.roundToInt().toBengaliDigits()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CombinedExamSummaryCard(
    examCount: Int,
    subjectEntryCount: Int,
    totalObtained: Double,
    totalFull: Double,
    percentage: Double,
    gpaLetter: String,
    gpaValue: Double,
    isPass: Boolean,
    positionInfo: ExamPositionInfo? = null,
    examBreakdown: List<Triple<String, String, Boolean>> = emptyList(),
    onShare: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.2.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.combined_results_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${examCount.toBengaliDigits()}টি পরীক্ষা • ${subjectEntryCount.toBengaliDigits()}টি বিষয়ের নম্বর একসাথে",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onShare != null) {
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.share_marksheet),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (positionInfo != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PositionBadgePill(
                        position = positionInfo.position,
                        isPass = positionInfo.isPass,
                        showOrdinalSuffix = true
                    )
                    Text(
                        text = "মোট ${positionInfo.totalStudents.toBengaliDigits()} জনের মধ্যে (সম্মিলিত মেধাতালিকা)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CombinedMiniStat(
                        label = "মোট প্রাপ্ত",
                        value = "${totalObtained.formatMarks()}/${totalFull.formatMarks()}"
                    )
                    CombinedMiniStat(
                        label = "শতকরা",
                        value = "${percentage.roundToInt().toBengaliDigits()}%"
                    )
                    CombinedMiniStat(
                        label = "জিপিএ",
                        value = gpaValue.formatDecimalBn(2)
                    )
                    CombinedMiniStat(
                        label = "গ্রেড",
                        value = gpaLetter,
                        valueColor = if (isPass) StatusPresentColor else StatusAbsentColor
                    )
                }
            }

            if (examBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    examBreakdown.forEach { (examName, scoreLabel, exPass) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "• $examName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = scoreLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (exPass) StatusPresentColor else StatusAbsentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CombinedMiniStat(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun CompactResultActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor
        ),
        shape = RoundedCornerShape(13.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

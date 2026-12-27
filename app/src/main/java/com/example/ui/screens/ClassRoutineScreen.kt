package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.RoutineDays
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.util.toBengaliDigits
import java.util.Calendar

private const val ALL_CLASSES_LABEL = "সকল শ্রেণি"

private val quickRoutineSubjects = listOf(
    "পদার্থবিজ্ঞান",
    "পদার্থবিজ্ঞান ১ম পত্র",
    "পদার্থবিজ্ঞান ২য় পত্র",
    "ম্যাথ সলভ",
    "প্রশ্ন সমাধান",
    "গণিত"
)

private fun formatBengaliTime(hourOfDay: Int, minute: Int): String {
    val period = when (hourOfDay) {
        in 4..11 -> "সকাল"
        in 12..14 -> "দুপুর"
        in 15..17 -> "বিকাল"
        in 18..19 -> "সন্ধ্যা"
        else -> "রাত"
    }
    val hour12 = when {
        hourOfDay == 0 -> 12
        hourOfDay > 12 -> hourOfDay - 12
        else -> hourOfDay
    }
    val hh = hour12.toString().padStart(2, '0')
    val mm = minute.toString().padStart(2, '0')
    return "$period ${hh.toBengaliDigits()}:${mm.toBengaliDigits()}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassRoutineScreen(
    routines: List<ClassRoutineEntity>,
    allClasses: List<String>,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveRoutines: (List<ClassRoutineEntity>, onSaved: () -> Unit) -> Unit,
    onUpdateRoutine: (ClassRoutineEntity, onSaved: () -> Unit) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onShareRoutineSms: (List<ClassRoutineEntity>, String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val todayIndex = remember { RoutineDays.todayDayIndex() }
    var selectedDayFilter by remember { mutableStateOf<Int?>(null) } // null = all days
    var selectedClassFilter by remember { mutableStateOf<String?>(null) } // null = all classes

    var showFormSheet by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<ClassRoutineEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<ClassRoutineEntity?>(null) }

    val availableClassFilters = remember(routines, allClasses) {
        val fromRoutines = routines.map { it.className }.filter { it.isNotBlank() }
        (fromRoutines + allClasses).distinct()
    }

    val filteredRoutines = remember(routines, selectedDayFilter, selectedClassFilter) {
        routines.filter { rt ->
            val matchDay = selectedDayFilter == null || rt.dayOfWeek == selectedDayFilter
            val matchClass = selectedClassFilter == null ||
                rt.className.isBlank() ||
                rt.className == selectedClassFilter
            matchDay && matchClass
        }.sortedWith(compareBy<ClassRoutineEntity>({ it.dayOfWeek }, { it.startTime }, { it.id }))
    }

    val groupedByDay = remember(filteredRoutines) {
        filteredRoutines.groupBy { it.dayOfWeek }.toSortedMap()
    }

    val todayCount = remember(routines, todayIndex) {
        routines.count { it.dayOfWeek == todayIndex }
    }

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
                            text = stringResource(R.string.class_routine_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "আজ ${RoutineDays.labelBn(todayIndex)} • ${todayCount.toBengaliDigits()}টি ক্লাস",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("class_routine_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (filteredRoutines.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val label = selectedClassFilter ?: ALL_CLASSES_LABEL
                                onShareRoutineSms(filteredRoutines, label)
                            },
                            modifier = Modifier.testTag("class_routine_sms_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Sms,
                                contentDescription = stringResource(R.string.class_routine_share_tooltip),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            editingRoutine = null
                            showFormSheet = true
                        },
                        modifier = Modifier.testTag("class_routine_topbar_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.class_routine_add_button),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingRoutine = null
                    showFormSheet = true
                },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = { Text(stringResource(R.string.class_routine_add_button)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("class_routine_fab")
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
                // Day Filter Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedDayFilter == null,
                        onClick = { selectedDayFilter = null },
                        label = { Text("সব দিন (${routines.size.toBengaliDigits()})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("routine_day_filter_all")
                    )
                    (0..6).forEach { day ->
                        val isToday = day == todayIndex
                        val count = routines.count { it.dayOfWeek == day }
                        val chipLabel = buildString {
                            append(RoutineDays.shortLabelBn(day))
                            if (isToday) append(" ★")
                            if (count > 0) append(" (${count.toBengaliDigits()})")
                        }
                        FilterChip(
                            selected = selectedDayFilter == day,
                            onClick = {
                                selectedDayFilter = if (selectedDayFilter == day) null else day
                            },
                            label = { Text(chipLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (isToday) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                selectedLabelColor = if (isToday) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            ),
                            modifier = Modifier.testTag("routine_day_filter_$day")
                        )
                    }
                }

                // Class Filter Row
                if (routines.isNotEmpty() && availableClassFilters.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedClassFilter == null,
                            onClick = { selectedClassFilter = null },
                            label = { Text(ALL_CLASSES_LABEL) },
                            modifier = Modifier.testTag("routine_class_filter_all")
                        )
                        availableClassFilters.forEach { cls ->
                            FilterChip(
                                selected = selectedClassFilter == cls,
                                onClick = {
                                    selectedClassFilter = if (selectedClassFilter == cls) null else cls
                                },
                                label = { Text(cls) }
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filteredRoutines.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = stringResource(R.string.class_routine_empty_title),
                                body = stringResource(R.string.class_routine_empty_body),
                                actionLabel = stringResource(R.string.class_routine_add_button),
                                onAction = {
                                    editingRoutine = null
                                    showFormSheet = true
                                }
                            )
                        }
                    } else {
                        groupedByDay.forEach { (dayIdx, dayList) ->
                            val isToday = dayIdx == todayIndex
                            item(key = "day_header_$dayIdx") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarMonth,
                                        contentDescription = null,
                                        tint = if (isToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = RoutineDays.labelBn(dayIdx),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (isToday) {
                                        StatusPill(
                                            text = stringResource(R.string.class_routine_today_badge),
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = "${dayList.size.toBengaliDigits()}টি ক্লাস",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            items(dayList, key = { it.id }) { rt ->
                                ClassRoutineCard(
                                    routine = rt,
                                    isToday = isToday,
                                    onEdit = {
                                        editingRoutine = rt
                                        showFormSheet = true
                                    },
                                    onDelete = { pendingDelete = rt }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        ClassRoutineFormSheet(
            existing = editingRoutine,
            defaultDayIndex = selectedDayFilter ?: todayIndex,
            defaultClassName = selectedClassFilter.orEmpty(),
            allClasses = allClasses,
            onDismiss = {
                showFormSheet = false
                editingRoutine = null
            },
            onSaveNew = { newEntries ->
                onSaveRoutines(newEntries) {
                    showFormSheet = false
                    editingRoutine = null
                }
            },
            onUpdateExisting = { updated ->
                onUpdateRoutine(updated) {
                    showFormSheet = false
                    editingRoutine = null
                }
            }
        )
    }

    val deleting = pendingDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("রুটিন মুছে ফেলবেন?") },
            text = {
                Text(
                    "${RoutineDays.labelBn(deleting.dayOfWeek)} • ${deleting.startTime} — ${deleting.subject}\n${stringResource(R.string.class_routine_delete_confirm)}"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRoutine(deleting.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("class_routine_confirm_delete_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
fun ClassRoutineCard(
    routine: ClassRoutineEntity,
    isToday: Boolean,
    showDayBadge: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isToday) 1.5.dp else 1.dp,
                color = if (isToday) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                },
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("class_routine_card_${routine.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left Time Pill Block
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .widthIn(min = 86.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isToday) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccessTime,
                    contentDescription = null,
                    tint = if (isToday) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = routine.startTime,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isToday) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (routine.endTime.isNotBlank()) {
                    Text(
                        text = routine.endTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Middle Info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showDayBadge) {
                        StatusPill(
                            text = RoutineDays.shortLabelBn(routine.dayOfWeek),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    StatusPill(
                        text = routine.className.ifBlank { ALL_CLASSES_LABEL },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = routine.subject,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (routine.roomOrBatch.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MeetingRoom,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = routine.roomOrBatch,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (routine.note.isNotBlank()) {
                    Text(
                        text = routine.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right Action Buttons (48dp touch targets)
            if (onEdit != null || onDelete != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (onEdit != null) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("routine_edit_button_${routine.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("routine_delete_button_${routine.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ClassRoutineFormSheet(
    existing: ClassRoutineEntity?,
    defaultDayIndex: Int,
    defaultClassName: String,
    allClasses: List<String>,
    onDismiss: () -> Unit,
    onSaveNew: (List<ClassRoutineEntity>) -> Unit,
    onUpdateExisting: (ClassRoutineEntity) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existing != null

    var selectedDays by remember(existing) {
        mutableStateOf(
            if (existing != null) setOf(existing.dayOfWeek) else setOf(defaultDayIndex.coerceIn(0, 6))
        )
    }
    var startTime by remember(existing) { mutableStateOf(existing?.startTime.orEmpty()) }
    var endTime by remember(existing) { mutableStateOf(existing?.endTime.orEmpty()) }
    var subject by remember(existing) { mutableStateOf(existing?.subject.orEmpty()) }
    var selectedClassLabel by remember(existing) {
        val raw = existing?.className ?: defaultClassName
        mutableStateOf(raw.ifBlank { ALL_CLASSES_LABEL })
    }
    var roomOrBatch by remember(existing) { mutableStateOf(existing?.roomOrBatch.orEmpty()) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val classOptions = remember(allClasses) { listOf(ALL_CLASSES_LABEL) + allClasses }

    val openTimePicker: (Boolean) -> Unit = { isStart ->
        val cal = Calendar.getInstance()
        val initHour = cal.get(Calendar.HOUR_OF_DAY)
        val initMin = if (isStart) 0 else 0
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val formatted = formatBengaliTime(hour, minute)
                if (isStart) startTime = formatted else endTime = formatted
                errorMsg = null
            },
            initHour,
            initMin,
            false
        ).show()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEditing) {
                    stringResource(R.string.class_routine_edit_title)
                } else {
                    stringResource(R.string.class_routine_add_title)
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Day Selector Chips
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.class_routine_day_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                if (!isEditing) {
                    Text(
                        text = stringResource(R.string.class_routine_days_multi_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (0..6).forEach { day ->
                        val selected = day in selectedDays
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedDays = if (isEditing) {
                                    setOf(day)
                                } else {
                                    if (selected && selectedDays.size > 1) {
                                        selectedDays - day
                                    } else {
                                        selectedDays + day
                                    }
                                }
                                errorMsg = null
                            },
                            label = { Text(RoutineDays.shortLabelBn(day)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("routine_form_day_$day")
                        )
                    }
                }
            }

            // Start & End Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = {
                        startTime = it
                        errorMsg = null
                    },
                    label = { Text(stringResource(R.string.class_routine_start_time_label)) },
                    placeholder = { Text("বিকাল ০৪:০০") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { openTimePicker(true) }) {
                            Icon(
                                imageVector = Icons.Outlined.AccessTime,
                                contentDescription = "সময় বাছাই"
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("routine_form_start_time")
                )
                OutlinedTextField(
                    value = endTime,
                    onValueChange = { endTime = it },
                    label = { Text(stringResource(R.string.class_routine_end_time_label)) },
                    placeholder = { Text("বিকাল ০৫:০০") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { openTimePicker(false) }) {
                            Icon(
                                imageVector = Icons.Outlined.AccessTime,
                                contentDescription = "শেষের সময় বাছাই"
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("routine_form_end_time")
                )
            }

            // Subject Input + Quick Chips
            OutlinedTextField(
                value = subject,
                onValueChange = {
                    subject = it
                    errorMsg = null
                },
                label = { Text(stringResource(R.string.class_routine_subject_label)) },
                placeholder = { Text(stringResource(R.string.class_routine_subject_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_form_subject")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickRoutineSubjects.forEach { preset ->
                    FilterChip(
                        selected = subject == preset,
                        onClick = {
                            subject = preset
                            errorMsg = null
                        },
                        label = { Text(preset) }
                    )
                }
            }

            DropdownSelectorField(
                label = stringResource(R.string.class_routine_class_label),
                value = selectedClassLabel,
                options = classOptions,
                onOptionSelected = { selectedClassLabel = it },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = roomOrBatch,
                onValueChange = { roomOrBatch = it },
                label = { Text(stringResource(R.string.class_routine_room_label)) },
                placeholder = { Text(stringResource(R.string.class_routine_room_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_form_room")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.class_routine_note_label)) },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_form_note")
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val cleanStart = startTime.trim()
                        val cleanSubject = subject.trim()
                        if (selectedDays.isEmpty() || cleanStart.isEmpty() || cleanSubject.isEmpty()) {
                            errorMsg = context.getString(R.string.class_routine_validation_error)
                            return@Button
                        }
                        val savedClass = if (selectedClassLabel == ALL_CLASSES_LABEL) "" else selectedClassLabel.trim()
                        if (existing != null) {
                            onUpdateExisting(
                                existing.copy(
                                    dayOfWeek = selectedDays.first(),
                                    startTime = cleanStart,
                                    endTime = endTime.trim(),
                                    subject = cleanSubject,
                                    className = savedClass,
                                    roomOrBatch = roomOrBatch.trim(),
                                    note = note.trim()
                                )
                            )
                        } else {
                            val entries = selectedDays.sorted().map { day ->
                                ClassRoutineEntity(
                                    dayOfWeek = day,
                                    startTime = cleanStart,
                                    endTime = endTime.trim(),
                                    subject = cleanSubject,
                                    className = savedClass,
                                    roomOrBatch = roomOrBatch.trim(),
                                    note = note.trim()
                                )
                            }
                            onSaveNew(entries)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("routine_form_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

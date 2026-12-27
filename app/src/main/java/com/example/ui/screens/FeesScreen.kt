package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FeePaymentEntity
import com.example.data.local.StudentEntity
import com.example.ui.FeeFilterStatus
import com.example.ui.PathshalaUiState
import com.example.ui.PathshalaViewModel
import com.example.ui.StudentFeeRow
import com.example.ui.components.ClassFilterRow
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProgressRingChart
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPartialBgLight
import com.example.ui.theme.StatusPresentColor
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.buildFeePaidSmsText
import com.example.util.formatTaka
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.shareReceiptText
import com.example.util.toBengaliDigits
import kotlin.math.roundToInt

@Composable
fun FeesScreen(
    state: PathshalaUiState,
    viewModel: PathshalaViewModel,
    onAddStudentClick: () -> Unit,
    onCollectForStudent: (StudentEntity, Double) -> Unit,
    onStudentClick: (Long) -> Unit,
    onSmsStudentDue: (StudentEntity, Double, Int, Int) -> Unit,
    onSmsAllDue: (List<StudentEntity>, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedClass by viewModel.selectedFeeClass.collectAsState()
    val selectedFilter by viewModel.selectedFeeFilter.collectAsState()
    var receiptDialogData by remember { mutableStateOf<Pair<StudentEntity, FeePaymentEntity>?>(null) }

    val classFilteredStudents = remember(state.students, selectedClass) {
        if (selectedClass == null) state.students
        else state.students.filter { it.className == selectedClass }
    }

    val allRows = remember(classFilteredStudents, state.payments, state.selectedFeeYear, state.selectedFeeMonth) {
        val monthPayments = state.payments
            .filter { it.year == state.selectedFeeYear && it.month == state.selectedFeeMonth }
            .groupBy { it.studentId }
        classFilteredStudents.map { student ->
            val list = monthPayments[student.id].orEmpty()
            val paid = list.sumOf { it.amountPaid }
            val due = (student.monthlyFee - paid).coerceAtLeast(0.0)
            StudentFeeRow(student, student.monthlyFee, paid, due, list)
        }
    }

    val expectedTotal = allRows.sumOf { it.expected }
    val collectedTotal = allRows.sumOf { it.paid }
    val dueTotal = (expectedTotal - collectedTotal).coerceAtLeast(0.0)
    val collectionRate = if (expectedTotal > 0) (collectedTotal / expectedTotal).toFloat() else 0f

    val visibleRows = remember(allRows, selectedFilter) {
        when (selectedFilter) {
            FeeFilterStatus.ALL -> allRows
            else -> allRows.filter { it.status == selectedFilter }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        // Month & Year Selector
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { viewModel.shiftFeeMonth(-1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "আগের মাস")
                }
                Text(
                    text = DateHelper.formatMonthYearBn(state.selectedFeeYear, state.selectedFeeMonth),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = { viewModel.shiftFeeMonth(1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "পরের মাস")
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Financial Summary Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF0A473B), Color(0xFF14725F))
                    ),
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProgressRingChart(
                    progress = collectionRate,
                    ringColor = Color(0xFFEEC65E),
                    trackColor = Color.White.copy(alpha = 0.22f),
                    size = 82.dp,
                    strokeWidth = 9.dp,
                    centerTitle = "${(collectionRate * 100).roundToInt().toBengaliDigits()}%",
                    centerSubtitle = "আদায়",
                    centerTitleColor = Color.White,
                    centerSubtitleColor = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.background(Color.Transparent)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FeeHeroStatLine(stringResource(R.string.fee_expected), expectedTotal.formatTaka(), Color.White.copy(alpha = 0.85f))
                    FeeHeroStatLine(stringResource(R.string.fee_collected), collectedTotal.formatTaka(), Color(0xFFA7F3D0))
                    FeeHeroStatLine(stringResource(R.string.fee_due), dueTotal.formatTaka(), Color(0xFFFED7AA))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Status Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeeFilterStatus.entries.forEach { st ->
                FilterChip(
                    selected = selectedFilter == st,
                    onClick = { viewModel.selectedFeeFilter.value = st },
                    label = { Text(st.labelBn) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        if (state.availableClasses.isNotEmpty()) {
            ClassFilterRow(
                classes = state.availableClasses,
                selectedClass = selectedClass,
                onSelectClass = { viewModel.selectedFeeClass.value = it }
            )
        }

        Spacer(Modifier.height(8.dp))

        val dueStudents = remember(allRows) { allRows.filter { it.due > 0.0 }.map { it.student } }
        if (dueStudents.isNotEmpty()) {
            OutlinedButton(
                onClick = { onSmsAllDue(dueStudents, state.selectedFeeYear, state.selectedFeeMonth) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_due_students_button")
            ) {
                Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${stringResource(R.string.sms_due_bulk)} (${dueStudents.size.toBengaliDigits()} জন)")
            }
            Spacer(Modifier.height(6.dp))
        }

        if (state.students.isEmpty()) {
            EmptyStatePanel(
                title = stringResource(R.string.empty_students_title),
                body = stringResource(R.string.empty_fees_body),
                actionLabel = stringResource(R.string.add_first_student),
                onAction = onAddStudentClick
            )
        } else if (visibleRows.isEmpty()) {
            EmptyStatePanel(
                title = "এই তালিকায় কোনো শিক্ষার্থী নেই",
                body = "অন্য ফিল্টার বা শ্রেণি নির্বাচন করে দেখুন।",
                showIllustration = false
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(visibleRows, key = { it.student.id }) { row ->
                    FeeStudentRowCard(
                        row = row,
                        onOpenStudent = { onStudentClick(row.student.id) },
                        onCollect = { onCollectForStudent(row.student, if (row.due > 0) row.due else row.expected) },
                        onSmsDue = {
                            onSmsStudentDue(row.student, row.due, state.selectedFeeYear, state.selectedFeeMonth)
                        },
                        onViewReceipt = {
                            val latest = row.payments.maxByOrNull { it.id }
                            if (latest != null) receiptDialogData = row.student to latest
                        }
                    )
                }
            }
        }
    }

    val receipt = receiptDialogData
    if (receipt != null) {
        val (st, pay) = receipt
        AlertDialog(
            onDismissRequest = { receiptDialogData = null },
            icon = { Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.fee_receipt_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (pay.receiptNo.isNotBlank()) Text("রসিদ নং: ${pay.receiptNo}", style = MaterialTheme.typography.labelLarge)
                    Text("শিক্ষার্থী: ${st.fullName}")
                    Text("শ্রেণি: ${st.className} • রোল ${st.rollNumber.toBengaliDigits()}")
                    Text("মাস: ${DateHelper.formatMonthYearBn(pay.year, pay.month)}")
                    Text("পরিমাণ: ${pay.amountPaid.formatTaka()}", fontWeight = FontWeight.Bold, color = StatusPresentColor)
                    Text("মাধ্যম: ${pay.paymentMethod}")
                    Text("তারিখ: ${DateHelper.formatDisplayBn(pay.paymentDate)}")
                    if (pay.notes.isNotBlank()) Text("নোট: ${pay.notes}")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ShareHelper.shareText(context, "বেতন রসিদ", shareReceiptText(st, pay))
                    }
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.share_receipt))
                }
            },
            dismissButton = {
                Row {
                    if (st.guardianPhone.isNotBlank()) {
                        TextButton(
                            onClick = {
                                ShareHelper.sendSms(
                                    context,
                                    listOf(st.guardianPhone),
                                    buildFeePaidSmsText(st, pay)
                                )
                            }
                        ) {
                            Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_sms))
                        }
                    }
                    TextButton(onClick = { receiptDialogData = null }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        )
    }
}

@Composable
private fun FeeHeroStatLine(label: String, amount: String, amountColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
        Text(
            amount,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = amountColor
        )
    }
}

@Composable
private fun FeeStudentRowCard(
    row: StudentFeeRow,
    onOpenStudent: () -> Unit,
    onCollect: () -> Unit,
    onSmsDue: () -> Unit,
    onViewReceipt: () -> Unit
) {
    val (badgeLabel, badgeBg, badgeFg) = when (row.status) {
        FeeFilterStatus.PAID -> Triple("পরিশোধিত", StatusPaidBgLight, StatusPresentColor)
        FeeFilterStatus.PARTIAL -> Triple("আংশিক", StatusPartialBgLight, StatusLateColor)
        else -> Triple("বকেয়া", StatusDueBgLight, StatusAbsentColor)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenStudent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudentAvatar(name = row.student.fullName, photoUri = row.student.photoUri, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = row.student.fullName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(badgeLabel, badgeBg, badgeFg)
                }
                Text(
                    text = "${row.student.className} • রোল ${row.student.rollNumber.toBengaliDigits()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "প্রাপ্য: ${row.expected.formatTaka()} • আদায়: ${row.paid.formatTaka()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            if (row.due > 0.0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row.student.guardianPhone.isNotBlank()) {
                        IconButton(onClick = onSmsDue) {
                            Icon(
                                imageVector = Icons.Outlined.Sms,
                                contentDescription = stringResource(R.string.action_sms),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Button(
                        onClick = onCollect,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("collect_fee_btn_${row.student.id}")
                    ) {
                        Text(stringResource(R.string.action_collect))
                    }
                }
            } else if (row.payments.isNotEmpty()) {
                OutlinedButton(
                    onClick = onViewReceipt,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.action_receipt))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectFeeSheet(
    students: List<StudentEntity>,
    preselectedStudent: StudentEntity? = null,
    suggestedAmount: Double? = null,
    year: Int,
    month: Int,
    onDismiss: () -> Unit,
    onSave: (FeePaymentEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedStudent by remember { mutableStateOf(preselectedStudent ?: students.firstOrNull()) }
    var amountText by remember {
        val defaultAmt = suggestedAmount ?: selectedStudent?.monthlyFee ?: 500.0
        mutableStateOf(
            if (defaultAmt % 1.0 == 0.0) defaultAmt.toInt().toString() else defaultAmt.toString()
        )
    }
    var paymentMethod by remember { mutableStateOf(AcademicConstants.paymentMethods.first()) }
    var notes by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val labels = remember(students) {
        students.map { "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})" }
    }
    val selectedLabel = selectedStudent?.let {
        "${it.fullName} (${it.className}, রোল ${it.rollNumber.toBengaliDigits()})"
    }.orEmpty()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${stringResource(R.string.collect_fee_title)} — ${DateHelper.formatMonthYearBn(year, month)}",
                style = MaterialTheme.typography.titleLarge
            )

            DropdownSelectorField(
                label = "শিক্ষার্থী *",
                value = selectedLabel,
                options = labels,
                onOptionSelected = { label ->
                    val idx = labels.indexOf(label)
                    if (idx in students.indices) {
                        selectedStudent = students[idx]
                        if (preselectedStudent == null) {
                            val fee = students[idx].monthlyFee
                            amountText = if (fee % 1.0 == 0.0) fee.toInt().toString() else fee.toString()
                        }
                    }
                }
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(stringResource(R.string.field_amount)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = showError,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fee_amount_input")
            )

            DropdownSelectorField(
                label = stringResource(R.string.field_payment_method),
                value = paymentMethod,
                options = AcademicConstants.paymentMethods,
                onOptionSelected = { paymentMethod = it }
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.field_notes)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (showError) {
                Text(
                    "সঠিক টাকার পরিমাণ দিন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val st = selectedStudent
                        val amount = normalizeBengaliDigitsToAscii(amountText.trim()).toDoubleOrNull()
                        if (st == null || amount == null || amount <= 0.0) {
                            showError = true
                            return@Button
                        }
                        onSave(
                            FeePaymentEntity(
                                studentId = st.id,
                                year = year,
                                month = month,
                                amountPaid = amount,
                                paymentDate = DateHelper.todayIso(),
                                paymentMethod = paymentMethod,
                                receiptNo = DateHelper.generateReceiptNo(st.id, year, month),
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fee_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

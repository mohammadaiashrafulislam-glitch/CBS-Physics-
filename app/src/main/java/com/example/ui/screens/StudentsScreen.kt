package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.TextButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.ui.PathshalaUiState
import com.example.ui.PathshalaViewModel
import com.example.ui.components.ClassFilterRow
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ManageClassesDialog
import com.example.ui.components.ShareHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.StatusAbsentColor
import com.example.ui.theme.StatusDueBgLight
import com.example.ui.theme.StatusPaidBgLight
import com.example.ui.theme.StatusPartialBgLight
import com.example.ui.theme.StatusLateColor
import com.example.ui.theme.StatusPresentColor
import com.example.util.DateHelper
import com.example.util.displayStudentId
import com.example.util.formatTaka
import com.example.util.parseStudentIdInput
import com.example.util.toBengaliDigits

@Composable
fun StudentsScreen(
    state: PathshalaUiState,
    viewModel: PathshalaViewModel,
    onAddStudentClick: () -> Unit,
    onStudentClick: (Long) -> Unit,
    onSmsStudent: (StudentEntity) -> Unit,
    onBulkSms: (List<StudentEntity>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val searchQuery by viewModel.studentSearchQuery.collectAsState()
    val selectedClass by viewModel.selectedStudentClass.collectAsState()
    val (currentYear, currentMonth) = remember { DateHelper.currentYearMonth() }

    val paymentsByStudent = remember(state.payments, currentYear, currentMonth) {
        state.payments
            .filter { it.year == currentYear && it.month == currentMonth }
            .groupBy { it.studentId }
            .mapValues { (_, list) -> list.sumOf { it.amountPaid } }
    }

    val filteredStudents = remember(state.students, searchQuery, selectedClass) {
        val q = searchQuery.trim().lowercase()
        val parsedId = parseStudentIdInput(searchQuery)
        state.students.filter { student ->
            val matchesClass = selectedClass == null || student.className == selectedClass
            val matchesQuery = q.isEmpty() ||
                student.displayStudentId().lowercase().contains(q) ||
                (parsedId != null && student.id == parsedId) ||
                student.fullName.lowercase().contains(q) ||
                student.rollNumber.lowercase().contains(q) ||
                student.guardianPhone.lowercase().contains(q) ||
                student.guardianName.lowercase().contains(q)
            matchesClass && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddStudentClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_student_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.quick_add_student)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.studentSearchQuery.value = it },
                placeholder = {
                    Text(
                        stringResource(R.string.search_students_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.studentSearchQuery.value = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "মুছুন")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("students_search_input")
            )

            Spacer(Modifier.height(10.dp))
            var showManageClasses by remember { mutableStateOf(false) }
            ClassFilterRow(
                classes = state.availableClasses,
                selectedClass = selectedClass,
                onSelectClass = { viewModel.selectedStudentClass.value = it },
                onManageClassesClick = { showManageClasses = true }
            )
            if (showManageClasses) {
                ManageClassesDialog(
                    customClasses = state.customClasses,
                    onAddCustomClass = { name -> viewModel.addCustomClass(name) },
                    onRemoveCustomClass = { name -> viewModel.removeCustomClass(name) },
                    onDismiss = { showManageClasses = false }
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "মোট ${filteredStudents.size.toBengaliDigits()} জন শিক্ষার্থী",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (filteredStudents.isNotEmpty()) {
                    TextButton(
                        onClick = { onBulkSms(filteredStudents) },
                        modifier = Modifier.testTag("students_bulk_sms_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sms_all_bulk))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filteredStudents.isEmpty()) {
                EmptyStatePanel(
                    title = if (state.students.isEmpty()) {
                        stringResource(R.string.empty_students_title)
                    } else {
                        "কোনো শিক্ষার্থী মেলেনি"
                    },
                    body = if (state.students.isEmpty()) {
                        stringResource(R.string.empty_students_body)
                    } else {
                        "অন্য নাম, রোল নম্বর বা শ্রেণি দিয়ে খুঁজে দেখুন।"
                    },
                    actionLabel = if (state.students.isEmpty()) {
                        stringResource(R.string.add_first_student)
                    } else {
                        null
                    },
                    onAction = if (state.students.isEmpty()) onAddStudentClick else null,
                    showIllustration = state.students.isEmpty()
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 90.dp)
                ) {
                    items(filteredStudents, key = { it.id }) { student ->
                        val paidThisMonth = paymentsByStudent[student.id] ?: 0.0
                        StudentDirectoryCard(
                            student = student,
                            paidThisMonth = paidThisMonth,
                            onClick = { onStudentClick(student.id) },
                            onSmsClick = { onSmsStudent(student) },
                            onCallClick = { ShareHelper.dialPhone(context, student.guardianPhone) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentDirectoryCard(
    student: StudentEntity,
    paidThisMonth: Double,
    onClick: () -> Unit,
    onSmsClick: () -> Unit,
    onCallClick: () -> Unit
) {
    val (feeLabel, feeBg, feeFg) = when {
        student.monthlyFee <= 0.0 || paidThisMonth >= student.monthlyFee ->
            Triple("পরিশোধিত", StatusPaidBgLight, StatusPresentColor)
        paidThisMonth > 0.0 ->
            Triple("আংশিক", StatusPartialBgLight, StatusLateColor)
        else ->
            Triple("বকেয়া", StatusDueBgLight, StatusAbsentColor)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .testTag("student_card_${student.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudentAvatar(
                name = student.fullName,
                photoUri = student.photoUri,
                size = 50.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(
                        text = feeLabel,
                        containerColor = feeBg,
                        contentColor = feeFg
                    )
                }
                val secText = if (student.section.isNotBlank()) " (${student.section})" else ""
                Text(
                    text = "ID: ${student.displayStudentId()} • ${student.className}$secText • রোল ${student.rollNumber.toBengaliDigits()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "বেতন: ${student.monthlyFee.formatTaka()} • ${student.guardianPhone.toBengaliDigits()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "অভিভাবক: ${student.guardianName} (${student.guardianPhone.toBengaliDigits()})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (student.guardianPhone.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSmsClick,
                        modifier = Modifier.testTag("student_sms_btn_${student.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = stringResource(R.string.action_sms),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onCallClick) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = stringResource(R.string.action_call),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

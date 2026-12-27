package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.StudentEntity
import com.example.ui.components.CustomClassDropdownField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.StudentAvatar
import com.example.util.AcademicConstants
import com.example.util.DateHelper
import com.example.util.normalizeBengaliDigitsToAscii

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentFormSheet(
    existingStudent: StudentEntity? = null,
    allClasses: List<String> = AcademicConstants.classes,
    onAddCustomClass: (String, (String) -> Unit) -> Unit = { name, cb -> cb(name) },
    onDismiss: () -> Unit,
    onSave: (StudentEntity) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var fullName by remember(existingStudent) { mutableStateOf(existingStudent?.fullName.orEmpty()) }
    var className by remember(existingStudent) {
        mutableStateOf(existingStudent?.className ?: "৬ষ্ঠ শ্রেণি")
    }
    var section by remember(existingStudent) { mutableStateOf(existingStudent?.section.orEmpty()) }
    var rollNumber by remember(existingStudent) { mutableStateOf(existingStudent?.rollNumber.orEmpty()) }
    var gender by remember(existingStudent) { mutableStateOf(existingStudent?.gender ?: "ছাত্র") }
    var guardianName by remember(existingStudent) { mutableStateOf(existingStudent?.guardianName.orEmpty()) }
    var guardianPhone by remember(existingStudent) { mutableStateOf(existingStudent?.guardianPhone.orEmpty()) }
    var address by remember(existingStudent) { mutableStateOf(existingStudent?.address.orEmpty()) }
    var dateOfBirth by remember(existingStudent) { mutableStateOf(existingStudent?.dateOfBirth.orEmpty()) }
    var bloodGroup by remember(existingStudent) { mutableStateOf(existingStudent?.bloodGroup.orEmpty()) }
    var monthlyFeeText by remember(existingStudent) {
        mutableStateOf(
            if (existingStudent != null) {
                if (existingStudent.monthlyFee % 1.0 == 0.0) existingStudent.monthlyFee.toInt().toString()
                else existingStudent.monthlyFee.toString()
            } else {
                "500"
            }
        )
    }
    var admissionDate by remember(existingStudent) {
        mutableStateOf(existingStudent?.admissionDate?.ifBlank { DateHelper.todayIso() } ?: DateHelper.todayIso())
    }
    var photoUri by remember(existingStudent) { mutableStateOf(existingStudent?.photoUri) }
    var notes by remember(existingStudent) { mutableStateOf(existingStudent?.notes.orEmpty()) }
    var showValidationError by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            photoUri = uri.toString()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(
                text = if (existingStudent == null) {
                    stringResource(R.string.add_student_title)
                } else {
                    stringResource(R.string.edit_student_title)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Zero-permission Android Photo Picker
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StudentAvatar(name = fullName.ifBlank { "শ" }, photoUri = photoUri, size = 60.dp)
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (photoUri.isNullOrBlank()) stringResource(R.string.pick_photo)
                        else stringResource(R.string.change_photo)
                    )
                }
                if (!photoUri.isNullOrBlank()) {
                    TextButton(onClick = { photoUri = null }) {
                        Text("ছবি বাদ")
                    }
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(stringResource(R.string.field_full_name)) },
                singleLine = true,
                isError = showValidationError && fullName.isBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CustomClassDropdownField(
                    label = stringResource(R.string.field_class),
                    value = className,
                    allClasses = allClasses,
                    onOptionSelected = { className = it },
                    onAddCustomClass = onAddCustomClass,
                    modifier = Modifier.weight(1.3f)
                )
                DropdownSelectorField(
                    label = stringResource(R.string.field_section),
                    value = section,
                    options = listOf("") + AcademicConstants.sections,
                    onOptionSelected = { section = it },
                    modifier = Modifier.weight(0.9f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = rollNumber,
                    onValueChange = { rollNumber = it },
                    label = { Text(stringResource(R.string.field_roll)) },
                    singleLine = true,
                    isError = showValidationError && rollNumber.isBlank(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("student_roll_input")
                )
                DropdownSelectorField(
                    label = stringResource(R.string.field_gender),
                    value = gender,
                    options = AcademicConstants.genders,
                    onOptionSelected = { gender = it },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = guardianName,
                onValueChange = { guardianName = it },
                label = { Text(stringResource(R.string.field_guardian_name)) },
                singleLine = true,
                isError = showValidationError && guardianName.isBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_guardian_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = guardianPhone,
                    onValueChange = { guardianPhone = it },
                    label = { Text(stringResource(R.string.field_guardian_phone)) },
                    singleLine = true,
                    isError = showValidationError && guardianPhone.isBlank(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("student_guardian_phone_input")
                )
                OutlinedTextField(
                    value = monthlyFeeText,
                    onValueChange = { monthlyFeeText = it },
                    label = { Text(stringResource(R.string.field_monthly_fee)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("student_fee_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DropdownSelectorField(
                    label = stringResource(R.string.field_blood_group),
                    value = bloodGroup,
                    options = listOf("") + AcademicConstants.bloodGroups,
                    onOptionSelected = { bloodGroup = it },
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = dateOfBirth,
                    onValueChange = { dateOfBirth = it },
                    label = { Text(stringResource(R.string.field_dob)) },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.2f)
                )
            }

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.field_address)) },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.field_notes)) },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (showValidationError) {
                Text(
                    text = "অনুগ্রহ করে শিক্ষার্থীর নাম, রোল, অভিভাবকের নাম ও মোবাইল নম্বর পূরণ করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        val validFee = normalizeBengaliDigitsToAscii(monthlyFeeText.trim())
                            .toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        if (fullName.isBlank() || rollNumber.isBlank() || guardianName.isBlank() || guardianPhone.isBlank()) {
                            showValidationError = true
                            return@Button
                        }
                        onSave(
                            StudentEntity(
                                id = existingStudent?.id ?: 0L,
                                fullName = fullName.trim(),
                                className = className.trim(),
                                section = section.trim(),
                                rollNumber = rollNumber.trim(),
                                gender = gender,
                                guardianName = guardianName.trim(),
                                guardianPhone = guardianPhone.trim(),
                                address = address.trim(),
                                dateOfBirth = dateOfBirth.trim(),
                                bloodGroup = bloodGroup.trim(),
                                monthlyFee = validFee,
                                admissionDate = admissionDate.trim(),
                                photoUri = photoUri,
                                notes = notes.trim(),
                                createdAt = existingStudent?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("student_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

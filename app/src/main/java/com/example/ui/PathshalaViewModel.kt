package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.AdmissionCloudRepository
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.StudentEntity
import com.example.data.repository.PathshalaRepository
import com.example.util.AcademicConstants
import com.example.util.CustomClassesStore
import com.example.util.DateHelper
import com.example.util.formatMarks
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FeeFilterStatus(val labelBn: String) {
    ALL("সব"),
    PAID("পরিশোধিত"),
    PARTIAL("আংশিক"),
    DUE("বকেয়া")
}

data class PathshalaUiState(
    val students: List<StudentEntity> = emptyList(),
    val attendance: List<AttendanceEntity> = emptyList(),
    val results: List<ExamResultEntity> = emptyList(),
    val payments: List<FeePaymentEntity> = emptyList(),
    val applications: List<AdmissionApplicationEntity> = emptyList(),
    val examSchedules: List<ExamScheduleEntity> = emptyList(),
    val classRoutines: List<ClassRoutineEntity> = emptyList(),
    val selectedAttendanceDate: String = DateHelper.todayIso(),
    val selectedFeeYear: Int = DateHelper.currentYearMonth().first,
    val selectedFeeMonth: Int = DateHelper.currentYearMonth().second,
    val selectedExamFilter: String = AcademicConstants.examNames.first(),
    val customClasses: List<String> = emptyList(),
    val isLoaded: Boolean = false
) {
    val allClasses: List<String>
        get() = CustomClassesStore.mergeWithDefaults(customClasses)

    val availableClasses: List<String>
        get() {
            val existing = students.map { it.className }.filter { it.isNotBlank() }.distinct()
            val orderedDefaults = AcademicConstants.classes.filter { it in existing }
            val orderedCustom = customClasses.filter { it.isNotBlank() }
            val extra = existing.filter { name ->
                AcademicConstants.classes.none { it.equals(name, ignoreCase = true) } &&
                    orderedCustom.none { it.equals(name, ignoreCase = true) }
            }.sorted()
            return (orderedDefaults + orderedCustom + extra).distinct()
        }

    val availableExams: List<String>
        get() {
            val scheduled = examSchedules.map { it.title }.filter { it.isNotBlank() }
            val existing = results.map { it.examName }.filter { it.isNotBlank() }
            return (AcademicConstants.examNames + scheduled + existing).distinct()
        }
}

data class StudentFeeRow(
    val student: StudentEntity,
    val expected: Double,
    val paid: Double,
    val due: Double,
    val payments: List<FeePaymentEntity>
) {
    val status: FeeFilterStatus
        get() = when {
            expected > 0 && paid >= expected -> FeeFilterStatus.PAID
            paid > 0 && paid < expected -> FeeFilterStatus.PARTIAL
            expected <= 0 -> FeeFilterStatus.PAID
            else -> FeeFilterStatus.DUE
        }
}

data class AttendanceSummary(
    val total: Int,
    val present: Int,
    val absent: Int,
    val late: Int,
    val excused: Int
) {
    val marked: Int get() = present + absent + late + excused
    val unmarked: Int get() = (total - marked).coerceAtLeast(0)
    val presentRate: Float
        get() = if (marked > 0) ((present + late).toFloat() / marked.toFloat()) else 0f
}

class PathshalaViewModel(
    private val repository: PathshalaRepository,
    initialCustomClasses: List<String> = emptyList(),
    private val onSaveCustomClasses: (List<String>) -> Unit = {},
    private val recycleBinStore: com.example.util.RecycleBinStore? = null,
    private val admissionCloudRepo: AdmissionCloudRepository? = null
) : ViewModel() {

    val recycleBinEntries: StateFlow<List<com.example.util.RecycleBinEntry>> =
        recycleBinStore?.entries ?: MutableStateFlow(emptyList())

    private val _isSyncingAdmissions = MutableStateFlow(false)
    val isSyncingAdmissions: StateFlow<Boolean> = _isSyncingAdmissions.asStateFlow()

    private val _selectedAttendanceDate = MutableStateFlow(DateHelper.todayIso())
    private val _selectedFeeYearMonth = MutableStateFlow(DateHelper.currentYearMonth())
    private val _selectedExamFilter = MutableStateFlow(AcademicConstants.examNames.first())
    private val _customClasses = MutableStateFlow(initialCustomClasses)

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    val studentSearchQuery = MutableStateFlow("")
    val selectedStudentClass = MutableStateFlow<String?>(null)
    val selectedAttendanceClass = MutableStateFlow<String?>(null)
    val selectedResultsClass = MutableStateFlow<String?>(null)
    val selectedFeeClass = MutableStateFlow<String?>(null)
    val selectedFeeFilter = MutableStateFlow(FeeFilterStatus.ALL)

    private val _selectedDateState = _selectedAttendanceDate.asStateFlow()

    private val dbPart1 = combine(
        repository.allStudents,
        repository.allAttendance,
        repository.allResults
    ) { students, attendance, results ->
        Triple(students, attendance, results)
    }

    private val dbPart2 = combine(
        repository.allPayments,
        repository.allApplications,
        repository.allExamSchedules,
        repository.allClassRoutines
    ) { payments, applications, examSchedules, classRoutines ->
        DbPart2(payments, applications, examSchedules, classRoutines)
    }

    private data class DbPart2(
        val payments: List<FeePaymentEntity>,
        val applications: List<AdmissionApplicationEntity>,
        val examSchedules: List<ExamScheduleEntity>,
        val classRoutines: List<ClassRoutineEntity>
    )

    private val dbCombined = combine(dbPart1, dbPart2) { part1, part2 ->
        DbSnapshot(
            students = part1.first,
            attendance = part1.second,
            results = part1.third,
            payments = part2.payments,
            applications = part2.applications,
            examSchedules = part2.examSchedules,
            classRoutines = part2.classRoutines
        )
    }

    val uiState: StateFlow<PathshalaUiState> = combine(
        dbCombined,
        _selectedDateState,
        _selectedFeeYearMonth,
        _selectedExamFilter,
        _customClasses
    ) { snapshot, date, ym, exam, customClasses ->
        PathshalaUiState(
            students = snapshot.students,
            attendance = snapshot.attendance,
            results = snapshot.results,
            payments = snapshot.payments,
            applications = snapshot.applications,
            examSchedules = snapshot.examSchedules,
            classRoutines = snapshot.classRoutines,
            selectedAttendanceDate = date,
            selectedFeeYear = ym.first,
            selectedFeeMonth = ym.second,
            selectedExamFilter = exam,
            customClasses = customClasses,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PathshalaUiState(customClasses = initialCustomClasses)
    )

    private data class DbSnapshot(
        val students: List<StudentEntity>,
        val attendance: List<AttendanceEntity>,
        val results: List<ExamResultEntity>,
        val payments: List<FeePaymentEntity>,
        val applications: List<AdmissionApplicationEntity>,
        val examSchedules: List<ExamScheduleEntity>,
        val classRoutines: List<ClassRoutineEntity>
    )

    fun setAttendanceDate(isoDate: String) {
        _selectedAttendanceDate.value = isoDate
    }

    fun shiftAttendanceDate(deltaDays: Int) {
        _selectedAttendanceDate.value = DateHelper.shiftDate(_selectedAttendanceDate.value, deltaDays)
    }

    fun goToTodayAttendance() {
        _selectedAttendanceDate.value = DateHelper.todayIso()
    }

    fun shiftFeeMonth(deltaMonths: Int) {
        val (y, m) = _selectedFeeYearMonth.value
        _selectedFeeYearMonth.value = DateHelper.shiftMonth(y, m, deltaMonths)
    }

    fun setFeeYearMonth(year: Int, month: Int) {
        _selectedFeeYearMonth.value = year to month
    }

    fun setExamFilter(examName: String) {
        _selectedExamFilter.value = examName
    }

    fun addCustomClass(rawName: String, onAdded: (String) -> Unit = {}) {
        val clean = CustomClassesStore.normalize(rawName)
        if (clean.isEmpty()) return
        val existing = CustomClassesStore.mergeWithDefaults(_customClasses.value)
        val matched = existing.firstOrNull { it.equals(clean, ignoreCase = true) }
        if (matched != null) {
            onAdded(matched)
            return
        }
        val updated = _customClasses.value + clean
        _customClasses.value = updated
        onSaveCustomClasses(updated)
        _snackbarMessage.tryEmit("'$clean' শ্রেণি যোগ করা হয়েছে")
        onAdded(clean)
    }

    fun removeCustomClass(name: String) {
        val updated = _customClasses.value.filterNot { it.equals(name, ignoreCase = true) }
        if (updated.size == _customClasses.value.size) return
        _customClasses.value = updated
        onSaveCustomClasses(updated)
        if (selectedStudentClass.value.equals(name, ignoreCase = true)) selectedStudentClass.value = null
        if (selectedAttendanceClass.value.equals(name, ignoreCase = true)) selectedAttendanceClass.value = null
        if (selectedResultsClass.value.equals(name, ignoreCase = true)) selectedResultsClass.value = null
        if (selectedFeeClass.value.equals(name, ignoreCase = true)) selectedFeeClass.value = null
        _snackbarMessage.tryEmit("'$name' শ্রেণি তালিকা থেকে সরানো হয়েছে")
    }

    fun saveStudent(student: StudentEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                val id = repository.saveStudent(student)
                val msg = if (student.id == 0L) "নতুন শিক্ষার্থী সফলভাবে যোগ হয়েছে" else "শিক্ষার্থীর তথ্য হালনাগাদ হয়েছে"
                _snackbarMessage.tryEmit(msg)
                onSaved(id)
            }.onFailure {
                _snackbarMessage.tryEmit("শিক্ষার্থীর তথ্য সংরক্ষণ করা যায়নি")
            }
        }
    }

    fun deleteStudent(studentId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                val snap = uiState.value
                val student = snap.students.firstOrNull { it.id == studentId }
                if (student != null) {
                    recycleBinStore?.add(
                        com.example.util.RecycleBinStore.createStudentEntry(
                            student = student,
                            attendance = snap.attendance.filter { it.studentId == studentId },
                            results = snap.results.filter { it.studentId == studentId },
                            payments = snap.payments.filter { it.studentId == studentId }
                        )
                    )
                }
                repository.deleteStudent(studentId)
                _snackbarMessage.tryEmit("শিক্ষার্থী রিসাইকেল বিনে পাঠানো হয়েছে")
                onDeleted()
            }.onFailure {
                _snackbarMessage.tryEmit("শিক্ষার্থী মুছতে সমস্যা হয়েছে")
            }
        }
    }

    fun setAttendance(studentId: Long, date: String, status: AttendanceStatus, note: String = "") {
        viewModelScope.launch {
            runCatching {
                repository.setAttendance(studentId, date, status, note)
            }.onFailure {
                _snackbarMessage.tryEmit("উপস্থিতি সংরক্ষণে সমস্যা হয়েছে")
            }
        }
    }

    fun markAllAttendance(students: List<StudentEntity>, date: String, status: AttendanceStatus) {
        if (students.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.markAllAttendance(students.map { it.id }, date, status)
                _snackbarMessage.tryEmit("সকল শিক্ষার্থীকে '${status.labelBn}' হিসেবে চিহ্নিত করা হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("একসাথে উপস্থিতি সংরক্ষণে সমস্যা হয়েছে")
            }
        }
    }

    fun clearAttendance(studentId: Long, date: String) {
        viewModelScope.launch {
            runCatching {
                repository.clearAttendance(studentId, date)
            }
        }
    }

    fun saveResult(result: ExamResultEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.saveResult(result)
                _selectedExamFilter.value = result.examName
                val msg = if (result.id == 0L) "পরীক্ষার ফলাফল সংরক্ষিত হয়েছে" else "ফলাফল হালনাগাদ হয়েছে"
                _snackbarMessage.tryEmit(msg)
                onSaved()
            }.onFailure {
                _snackbarMessage.tryEmit("ফলাফল সংরক্ষণে সমস্যা হয়েছে")
            }
        }
    }

    fun saveResultsBulk(
        results: List<ExamResultEntity>,
        examName: String,
        onSaved: () -> Unit = {}
    ) {
        if (results.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.saveResultsBulk(results)
                _selectedExamFilter.value = examName
                _snackbarMessage.tryEmit("${results.size} জনের ফলাফল একসাথে সংরক্ষিত হয়েছে")
                onSaved()
            }.onFailure {
                _snackbarMessage.tryEmit("একসাথে ফলাফল সংরক্ষণে সমস্যা হয়েছে")
            }
        }
    }

    data class NewStudentResultDraft(
        val rawName: String,
        val rawRoll: String,
        val rawClass: String,
        val rawPhone: String,
        val result: ExamResultEntity
    )

    fun saveResultsWithAutoStudents(
        matchedResults: List<ExamResultEntity>,
        newStudentDrafts: List<NewStudentResultDraft>,
        examName: String,
        onSaved: () -> Unit = {}
    ) {
        if (matchedResults.isEmpty() && newStudentDrafts.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val snap = uiState.value
                val defaultClass = snap.allClasses.firstOrNull().orEmpty().ifBlank { "৯ম শ্রেণি" }
                val existingStudentsByKey = snap.students.associateBy { st ->
                    "${com.example.util.GoogleSheetResultParser.normalizeName(st.fullName)}|${com.example.util.normalizeBengaliDigitsToAscii(st.rollNumber).filter { it.isDigit() }}|${com.example.util.GoogleSheetResultParser.normalizeClassKey(st.className)}"
                }
                val createdStudentIdByKey = mutableMapOf<String, Long>()
                var newlyCreatedCount = 0
                var autoRollCounter = (snap.students.mapNotNull {
                    com.example.util.normalizeBengaliDigitsToAscii(it.rollNumber).filter { ch -> ch.isDigit() }.toIntOrNull()
                }.maxOrNull() ?: 0) + 1

                val resolvedNewResults = newStudentDrafts.mapNotNull { draft ->
                    val cleanName = draft.rawName.trim()
                    if (cleanName.isBlank()) return@mapNotNull null
                    val cleanRoll = com.example.util.normalizeBengaliDigitsToAscii(draft.rawRoll.trim())
                    val cleanClass = draft.rawClass.trim().ifBlank { defaultClass }
                    val cleanPhone = com.example.util.normalizeBengaliDigitsToAscii(draft.rawPhone.trim())
                    val key = "${com.example.util.GoogleSheetResultParser.normalizeName(cleanName)}|${cleanRoll.filter { it.isDigit() }}|${com.example.util.GoogleSheetResultParser.normalizeClassKey(cleanClass)}"

                    val studentId = createdStudentIdByKey[key]
                        ?: existingStudentsByKey[key]?.id
                        ?: run {
                            val assignedRoll = cleanRoll.ifBlank { (autoRollCounter++).toString() }
                            val newId = repository.saveStudent(
                                StudentEntity(
                                    fullName = cleanName,
                                    className = cleanClass,
                                    rollNumber = assignedRoll,
                                    guardianName = "",
                                    guardianPhone = cleanPhone,
                                    monthlyFee = 0.0,
                                    admissionDate = DateHelper.todayIso()
                                )
                            )
                            createdStudentIdByKey[key] = newId
                            newlyCreatedCount++
                            newId
                        }

                    draft.result.copy(studentId = studentId)
                }

                // Deduplicate same student + exam + subject within this batch (keep latest entry)
                val dedupedByKey = linkedMapOf<String, ExamResultEntity>()
                (matchedResults + resolvedNewResults).forEach { entity ->
                    val k = "${entity.studentId}::${entity.examName.trim().lowercase()}::${entity.subject.trim().lowercase()}"
                    dedupedByKey[k] = entity
                }
                val finalList = dedupedByKey.values.toList()
                if (finalList.isEmpty()) {
                    _snackbarMessage.tryEmit("সংরক্ষণ করার মতো বৈধ ফলাফল পাওয়া যায়নি")
                    return@runCatching
                }

                repository.saveResultsBulk(finalList)
                _selectedExamFilter.value = examName
                val msg = if (newlyCreatedCount > 0) {
                    "${finalList.size}টি ফলাফল সংরক্ষিত হয়েছে ($newlyCreatedCount জন নতুন শিক্ষার্থী যুক্ত)"
                } else {
                    "${finalList.size}টি ফলাফল একসাথে সংরক্ষিত হয়েছে"
                }
                _snackbarMessage.tryEmit(msg)
                onSaved()
            }.onFailure {
                _snackbarMessage.tryEmit("একসাথে ফলাফল সংরক্ষণে সমস্যা হয়েছে")
            }
        }
    }

    fun deleteResult(resultId: Long) {
        viewModelScope.launch {
            runCatching {
                val snap = uiState.value
                val target = snap.results.firstOrNull { it.id == resultId }
                if (target != null) {
                    val studentName = snap.students.firstOrNull { it.id == target.studentId }?.fullName.orEmpty()
                    recycleBinStore?.add(
                        com.example.util.RecycleBinStore.createResultsEntry(
                            results = listOf(target),
                            title = "${target.subject} — ${studentName.ifBlank { "শিক্ষার্থী" }}",
                            subtitle = "${target.examName} • প্রাপ্ত ${target.obtainedMarks.formatMarks()}/${target.fullMarks.formatMarks()}"
                        )
                    )
                }
                repository.deleteResult(resultId)
                _snackbarMessage.tryEmit("বিষয়ের মার্ক রিসাইকেল বিনে পাঠানো হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("ফলাফল মুছতে সমস্যা হয়েছে")
            }
        }
    }

    fun deleteResultsByIds(resultIds: List<Long>, successMessage: String) {
        if (resultIds.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val idSet = resultIds.toSet()
                val snap = uiState.value
                val targets = snap.results.filter { it.id in idSet }
                if (targets.isNotEmpty()) {
                    val subjects = targets.map { it.subject }.distinct()
                    val exams = targets.map { it.examName }.distinct()
                    val title = if (subjects.size == 1) {
                        "${subjects.first()} (${targets.size}টি মার্ক)"
                    } else {
                        "নির্বাচিত ${targets.size}টি ফলাফল"
                    }
                    val subtitle = "${exams.joinToString(", ")} • ${subjects.joinToString(", ")}"
                    recycleBinStore?.add(
                        com.example.util.RecycleBinStore.createResultsEntry(
                            results = targets,
                            title = title,
                            subtitle = subtitle
                        )
                    )
                }
                repository.deleteResultsByIds(resultIds)
                _snackbarMessage.tryEmit("$successMessage (রিসাইকেল বিনে সংরক্ষিত)")
            }.onFailure {
                _snackbarMessage.tryEmit("ফলাফল বাতিল করতে সমস্যা হয়েছে")
            }
        }
    }

    fun deleteResultsForStudentExam(studentId: Long, examName: String) {
        viewModelScope.launch {
            runCatching {
                val snap = uiState.value
                val targets = snap.results.filter { it.studentId == studentId && it.examName == examName }
                if (targets.isNotEmpty()) {
                    val studentName = snap.students.firstOrNull { it.id == studentId }?.fullName.orEmpty()
                    recycleBinStore?.add(
                        com.example.util.RecycleBinStore.createResultsEntry(
                            results = targets,
                            title = "${studentName.ifBlank { "শিক্ষার্থী" }} — $examName",
                            subtitle = "${targets.size}টি বিষয়: ${targets.map { it.subject }.distinct().joinToString(", ")}"
                        )
                    )
                }
                repository.deleteResultsForStudentExam(studentId, examName)
                _snackbarMessage.tryEmit("$examName পরীক্ষার ফলাফল রিসাইকেল বিনে পাঠানো হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("ফলাফল বাতিল করতে সমস্যা হয়েছে")
            }
        }
    }

    fun deleteResultsForExam(examName: String) {
        viewModelScope.launch {
            runCatching {
                val snap = uiState.value
                val targets = snap.results.filter { it.examName == examName }
                if (targets.isNotEmpty()) {
                    val subjects = targets.map { it.subject }.distinct()
                    recycleBinStore?.add(
                        com.example.util.RecycleBinStore.createResultsEntry(
                            results = targets,
                            title = "$examName (সম্পূর্ণ পরীক্ষা)",
                            subtitle = "${targets.size}টি মার্ক • বিষয়: ${subjects.joinToString(", ")}"
                        )
                    )
                }
                repository.deleteResultsForExam(examName)
                _snackbarMessage.tryEmit("$examName পরীক্ষার সব ফলাফল রিসাইকেল বিনে পাঠানো হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("পরীক্ষার ফলাফল বাতিল করতে সমস্যা হয়েছে")
            }
        }
    }

    fun saveExamSchedule(schedule: ExamScheduleEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.saveExamSchedule(schedule)
                val msg = if (schedule.id == 0L) "নতুন পরীক্ষার সূচি সংরক্ষিত হয়েছে" else "পরীক্ষার সূচি হালনাগাদ হয়েছে"
                _snackbarMessage.tryEmit(msg)
                onSaved()
            }.onFailure {
                _snackbarMessage.tryEmit("পরীক্ষার সূচি সংরক্ষণে সমস্যা হয়েছে")
            }
        }
    }

    fun deleteExamSchedule(scheduleId: Long) {
        viewModelScope.launch {
            runCatching {
                val target = uiState.value.examSchedules.firstOrNull { it.id == scheduleId }
                if (target != null) {
                    recycleBinStore?.add(com.example.util.RecycleBinStore.createExamScheduleEntry(target))
                }
                repository.deleteExamSchedule(scheduleId)
                _snackbarMessage.tryEmit("পরীক্ষার সূচি রিসাইকেল বিনে পাঠানো হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("পরীক্ষার সূচি মুছতে সমস্যা হয়েছে")
            }
        }
    }

    fun recordFeePayment(payment: FeePaymentEntity, onSaved: (FeePaymentEntity) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                val id = repository.recordPayment(payment)
                _snackbarMessage.tryEmit("বেতন আদায় সফলভাবে সংরক্ষিত হয়েছে")
                onSaved(payment.copy(id = id))
            }.onFailure {
                _snackbarMessage.tryEmit("বেতন সংরক্ষণে সমস্যা হয়েছে")
            }
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            runCatching {
                val snap = uiState.value
                val target = snap.payments.firstOrNull { it.id == paymentId }
                if (target != null) {
                    val studentName = snap.students.firstOrNull { it.id == target.studentId }?.fullName.orEmpty()
                    recycleBinStore?.add(com.example.util.RecycleBinStore.createPaymentEntry(target, studentName))
                }
                repository.deletePayment(paymentId)
                _snackbarMessage.tryEmit("বেতনের রসিদ রিসাইকেল বিনে পাঠানো হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("রসিদ মুছতে সমস্যা হয়েছে")
            }
        }
    }

    fun syncOnlineAdmissionsFromCloud(showMessage: Boolean = false) {
        val repo = admissionCloudRepo ?: return
        if (_isSyncingAdmissions.value) return
        viewModelScope.launch {
            _isSyncingAdmissions.value = true
            val result = repo.fetchAllApplicationsForTeacher()
            _isSyncingAdmissions.value = false
            result.onSuccess { cloudRecords ->
                val existingByCode = uiState.value.applications.associateBy { it.applicationCode }
                var addedCount = 0
                var updatedCount = 0
                cloudRecords.forEach { cloud ->
                    val existing = existingByCode[cloud.applicationCode]
                    if (existing == null) {
                        runCatching {
                            repository.submitApplication(cloud.toEntity())
                            addedCount += 1
                        }
                    } else if (
                        existing.status == AdmissionStatus.PENDING.key &&
                        cloud.status != AdmissionStatus.PENDING.key
                    ) {
                        runCatching {
                            repository.updateApplicationStatus(
                                existing.id,
                                AdmissionStatus.fromKey(cloud.status)
                            )
                            updatedCount += 1
                        }
                    }
                }
                if (showMessage || addedCount > 0) {
                    val msg = when {
                        addedCount > 0 -> "অনলাইন থেকে $addedCount টি নতুন ভর্তি আবেদন যুক্ত হয়েছে!"
                        updatedCount > 0 -> "$updatedCount টি আবেদনের অবস্থা হালনাগাদ হয়েছে।"
                        else -> "নতুন কোনো অনলাইন ভর্তি আবেদন নেই।"
                    }
                    _snackbarMessage.tryEmit(msg)
                }
            }.onFailure { err ->
                if (showMessage) {
                    _snackbarMessage.tryEmit(
                        err.message ?: "ক্লাউড থেকে ভর্তি আবেদন আনা যায়নি।"
                    )
                }
            }
        }
    }

    fun submitAdmission(
        application: AdmissionApplicationEntity,
        onSubmitted: (AdmissionApplicationEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                val id = repository.submitApplication(application)
                val saved = application.copy(id = id)
                _snackbarMessage.tryEmit("ভর্তি আবেদন জমা হয়েছে (${saved.applicationCode})")
                onSubmitted(saved)
            }.onFailure {
                _snackbarMessage.tryEmit("ভর্তি আবেদন জমা দেওয়া যায়নি")
            }
        }
    }

    fun approveAdmission(
        application: AdmissionApplicationEntity,
        rollNumber: String,
        monthlyFee: Double,
        onApproved: (StudentEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                val newStudent = StudentEntity(
                    fullName = application.fullName,
                    className = application.className,
                    section = application.section,
                    rollNumber = rollNumber.trim(),
                    gender = application.gender,
                    guardianName = application.guardianName,
                    guardianPhone = application.guardianPhone,
                    address = application.address,
                    dateOfBirth = application.dateOfBirth,
                    bloodGroup = application.bloodGroup,
                    monthlyFee = monthlyFee,
                    admissionDate = DateHelper.todayIso(),
                    photoUri = application.photoUri,
                    notes = listOfNotNull(
                        application.previousSchool.takeIf { it.isNotBlank() }?.let { "পূর্ববর্তী স্কুল: $it" },
                        application.notes.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                )
                val studentId = repository.saveStudent(newStudent)
                repository.updateApplicationStatus(application.id, AdmissionStatus.APPROVED)
                admissionCloudRepo?.updateApplicationDecision(
                    applicationCode = application.applicationCode,
                    status = AdmissionStatus.APPROVED,
                    assignedRoll = rollNumber.trim(),
                    monthlyFee = monthlyFee
                )
                _snackbarMessage.tryEmit("${application.fullName} শিক্ষার্থী তালিকায় যুক্ত হয়েছে")
                onApproved(newStudent.copy(id = studentId))
            }.onFailure {
                _snackbarMessage.tryEmit("ভর্তি অনুমোদন করতে সমস্যা হয়েছে")
            }
        }
    }

    fun rejectAdmission(applicationId: Long) {
        viewModelScope.launch {
            runCatching {
                val target = uiState.value.applications.firstOrNull { it.id == applicationId }
                repository.updateApplicationStatus(applicationId, AdmissionStatus.REJECTED)
                if (target != null) {
                    admissionCloudRepo?.updateApplicationDecision(
                        applicationCode = target.applicationCode,
                        status = AdmissionStatus.REJECTED
                    )
                }
                _snackbarMessage.tryEmit("ভর্তি আবেদন বাতিল করা হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("আবেদন বাতিল করতে সমস্যা হয়েছে")
            }
        }
    }

    fun deleteAdmission(applicationId: Long) {
        viewModelScope.launch {
            runCatching {
                val target = uiState.value.applications.firstOrNull { it.id == applicationId }
                if (target != null) {
                    recycleBinStore?.add(com.example.util.RecycleBinStore.createAdmissionEntry(target))
                    admissionCloudRepo?.deleteApplication(target.applicationCode)
                }
                repository.deleteApplication(applicationId)
                _snackbarMessage.tryEmit("ভর্তি আবেদন রিসাইকেল বিনে পাঠানো হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("আবেদন মুছতে সমস্যা হয়েছে")
            }
        }
    }

    fun saveClassRoutine(routine: ClassRoutineEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.saveClassRoutine(routine)
                val msg = if (routine.id == 0L) "নতুন ক্লাস রুটিন যোগ হয়েছে" else "ক্লাস রুটিন হালনাগাদ হয়েছে"
                _snackbarMessage.tryEmit(msg)
                onSaved()
            }.onFailure {
                _snackbarMessage.tryEmit("রুটিন সংরক্ষণ করা যায়নি")
            }
        }
    }

    fun saveClassRoutines(routines: List<ClassRoutineEntity>, onSaved: () -> Unit = {}) {
        if (routines.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.saveClassRoutines(routines)
                val msg = if (routines.size == 1) {
                    "নতুন ক্লাস রুটিন যোগ হয়েছে"
                } else {
                    "${routines.size}টি দিনের ক্লাস রুটিন যোগ হয়েছে"
                }
                _snackbarMessage.tryEmit(msg)
                onSaved()
            }.onFailure {
                _snackbarMessage.tryEmit("রুটিন সংরক্ষণ করা যায়নি")
            }
        }
    }

    fun deleteClassRoutine(routineId: Long) {
        viewModelScope.launch {
            runCatching {
                val target = uiState.value.classRoutines.firstOrNull { it.id == routineId }
                if (target != null) {
                    val dayLabel = com.example.data.local.RoutineDays.labelBn(target.dayOfWeek)
                    recycleBinStore?.add(com.example.util.RecycleBinStore.createClassRoutineEntry(target, dayLabel))
                }
                repository.deleteClassRoutine(routineId)
                _snackbarMessage.tryEmit("ক্লাস রুটিন রিসাইকেল বিনে পাঠানো হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("রুটিন মুছতে সমস্যা হয়েছে")
            }
        }
    }

    fun restoreFromRecycleBin(entry: com.example.util.RecycleBinEntry) {
        viewModelScope.launch {
            runCatching {
                when (entry.type) {
                    com.example.util.RecycleBinItemType.STUDENT -> {
                        val bundle = com.example.util.RecycleBinStore.parseStudentBundle(entry.payloadJson)
                            ?: error("শিক্ষার্থীর তথ্য পড়া যায়নি")
                        repository.restoreStudentBundle(bundle)
                    }
                    com.example.util.RecycleBinItemType.RESULTS -> {
                        val results = com.example.util.RecycleBinStore.parseResults(entry.payloadJson)
                        if (results.isEmpty()) error("ফলাফল তথ্য পড়া যায়নি")
                        repository.saveResultsBulk(results)
                        results.firstOrNull()?.examName?.takeIf { it.isNotBlank() }?.let {
                            _selectedExamFilter.value = it
                        }
                    }
                    com.example.util.RecycleBinItemType.PAYMENT -> {
                        val payment = com.example.util.RecycleBinStore.parsePayment(entry.payloadJson)
                            ?: error("বেতনের রসিদ পড়া যায়নি")
                        repository.recordPayment(payment)
                    }
                    com.example.util.RecycleBinItemType.EXAM_SCHEDULE -> {
                        val schedule = com.example.util.RecycleBinStore.parseExamSchedule(entry.payloadJson)
                            ?: error("পরীক্ষার সূচি পড়া যায়নি")
                        repository.saveExamSchedule(schedule)
                    }
                    com.example.util.RecycleBinItemType.CLASS_ROUTINE -> {
                        val routine = com.example.util.RecycleBinStore.parseClassRoutine(entry.payloadJson)
                            ?: error("ক্লাস রুটিন পড়া যায়নি")
                        repository.saveClassRoutine(routine)
                    }
                    com.example.util.RecycleBinItemType.ADMISSION -> {
                        val app = com.example.util.RecycleBinStore.parseAdmission(entry.payloadJson)
                            ?: error("ভর্তি আবেদন পড়া যায়নি")
                        repository.restoreApplication(app)
                    }
                }
                recycleBinStore?.remove(entry.id)
                _snackbarMessage.tryEmit("\"${entry.title}\" সফলভাবে পুনরুদ্ধার হয়েছে")
            }.onFailure {
                _snackbarMessage.tryEmit("পুনরুদ্ধার করতে সমস্যা হয়েছে (সংশ্লিষ্ট শিক্ষার্থী না থাকলে আগে শিক্ষার্থী ফিরিয়ে আনুন)")
            }
        }
    }

    fun deleteForeverFromRecycleBin(entryId: String) {
        recycleBinStore?.remove(entryId)
        _snackbarMessage.tryEmit("রিসাইকেল বিন থেকে স্থায়ীভাবে মুছে ফেলা হয়েছে")
    }

    fun emptyRecycleBin() {
        recycleBinStore?.clearAll()
        _snackbarMessage.tryEmit("রিসাইকেল বিন খালি করা হয়েছে")
    }

    fun restoreBackupPayload(
        payload: com.example.util.FullBackupPayload,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (payload.totalRecords == 0) {
                val msg = "ক্লাউডে কোনো রেকর্ড পাওয়া যায়নি"
                _snackbarMessage.tryEmit(msg)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(false, msg)
                }
                return@launch
            }
            runCatching {
                val summary = repository.restoreBackupPayload(payload)
                if (payload.customClasses.isNotEmpty()) {
                    val mergedCustom = buildList<String> {
                        addAll(_customClasses.value)
                        payload.customClasses.forEach { cls ->
                            val clean = cls.trim()
                            if (clean.isNotEmpty() && none { it.equals(clean, ignoreCase = true) }) add(clean)
                        }
                    }
                    _customClasses.value = mergedCustom
                    onSaveCustomClasses(mergedCustom)
                }
                "ক্লাউড রিস্টোর সফল: ${summary.students} জন শিক্ষার্থী, ${summary.results}টি ফলাফল, ${summary.payments}টি রসিদ"
            }.onSuccess { msg ->
                _snackbarMessage.tryEmit(msg)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(true, msg)
                }
            }.onFailure { err ->
                val msg = err.message ?: "ক্লাউড রিস্টোর ব্যর্থ হয়েছে"
                _snackbarMessage.tryEmit(msg)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(false, msg)
                }
            }
        }
    }

    fun restoreBackupJson(
        jsonText: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val parseResult = com.example.util.ExportGenerator.parseFullBackupJson(jsonText)
            val payload = parseResult.getOrElse { err ->
                val msg = err.message ?: "ব্যাকআপ ফাইলটি পড়া যায়নি"
                _snackbarMessage.tryEmit(msg)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(false, msg)
                }
                return@launch
            }
            if (payload.totalRecords == 0) {
                val msg = "ব্যাকআপ ফাইলে কোনো রেকর্ড পাওয়া যায়নি"
                _snackbarMessage.tryEmit(msg)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(false, msg)
                }
                return@launch
            }
            runCatching {
                val summary = repository.restoreBackupPayload(payload)
                if (payload.customClasses.isNotEmpty()) {
                    val mergedCustom = buildList<String> {
                        addAll(_customClasses.value)
                        payload.customClasses.forEach { cls ->
                            val clean = CustomClassesStore.normalize(cls)
                            if (clean.isNotEmpty() &&
                                AcademicConstants.classes.none { it.equals(clean, ignoreCase = true) } &&
                                none { it.equals(clean, ignoreCase = true) }
                            ) {
                                add(clean)
                            }
                        }
                    }
                    _customClasses.value = mergedCustom
                    onSaveCustomClasses(mergedCustom)
                }
                val scheduleSuffix = if (summary.examSchedules > 0) ", ${summary.examSchedules} পরীক্ষার সূচি" else ""
                val routineSuffix = if (summary.classRoutines > 0) ", ${summary.classRoutines} ক্লাস রুটিন" else ""
                val msg = "ব্যাকআপ রিস্টোর হয়েছে: ${summary.students} শিক্ষার্থী, ${summary.attendance} উপস্থিতি, ${summary.results} ফলাফল, ${summary.payments} বেতন$scheduleSuffix$routineSuffix"
                _snackbarMessage.tryEmit(msg)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(true, msg)
                }
            }.onFailure {
                val msg = "ব্যাকআপ রিস্টোর করতে সমস্যা হয়েছে"
                _snackbarMessage.tryEmit(msg)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onComplete(false, msg)
                }
            }
        }
    }

    companion object {
        fun factory(
            repository: PathshalaRepository,
            initialCustomClasses: List<String> = emptyList(),
            onSaveCustomClasses: (List<String>) -> Unit = {},
            recycleBinStore: com.example.util.RecycleBinStore? = null,
            admissionCloudRepo: AdmissionCloudRepository? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PathshalaViewModel(
                        repository = repository,
                        initialCustomClasses = initialCustomClasses,
                        onSaveCustomClasses = onSaveCustomClasses,
                        recycleBinStore = recycleBinStore,
                        admissionCloudRepo = admissionCloudRepo
                    ) as T
                }
            }
    }
}

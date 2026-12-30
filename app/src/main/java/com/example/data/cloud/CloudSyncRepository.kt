package com.example.data.cloud

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import com.example.data.local.AttendanceEntity
import com.example.data.local.ClassRoutineEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamScheduleEntity
import com.example.data.local.FeePaymentEntity
import com.example.data.local.StudentEntity
import com.example.ui.screens.StudentPortalSession
import com.example.util.FullBackupPayload
import com.example.util.displayStudentId
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class CloudSyncSummary(
    val syncedStudents: Int = 0,
    val updatedPortals: Int = 0,
    val totalPortals: Int = 0,
    val skippedUnchanged: Boolean = false
)

object CloudSyncPreferences {
    private const val PREFS_NAME = "cbs_physics_cloud_sync_prefs"
    private const val KEY_AUTO_SYNC = "cloud_auto_sync_enabled"
    private const val KEY_LAST_SYNC_LABEL = "cloud_last_sync_label"
    private const val KEY_LAST_SYNC_MILLIS = "cloud_last_sync_millis"
    private const val KEY_LAST_WORKSPACE_DIGEST = "cloud_last_workspace_digest"
    private const val KEY_PORTAL_DIGESTS_JSON = "cloud_portal_digests_json"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoSyncEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_SYNC, true)

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
    }

    fun getLastSyncLabel(context: Context): String =
        prefs(context).getString(KEY_LAST_SYNC_LABEL, "").orEmpty()

    fun getLastSyncMillis(context: Context): Long =
        prefs(context).getLong(KEY_LAST_SYNC_MILLIS, 0L)

    fun saveLastSync(context: Context, label: String) {
        prefs(context).edit()
            .putString(KEY_LAST_SYNC_LABEL, label)
            .putLong(KEY_LAST_SYNC_MILLIS, System.currentTimeMillis())
            .apply()
    }

    fun getLastWorkspaceDigest(context: Context): String =
        prefs(context).getString(KEY_LAST_WORKSPACE_DIGEST, "").orEmpty()

    fun setLastWorkspaceDigest(context: Context, digest: String) {
        prefs(context).edit().putString(KEY_LAST_WORKSPACE_DIGEST, digest).apply()
    }

    fun loadPortalDigests(context: Context): MutableMap<String, String> {
        val raw = prefs(context).getString(KEY_PORTAL_DIGESTS_JSON, null).orEmpty()
        val map = mutableMapOf<String, String>()
        if (raw.isNotBlank()) {
            runCatching {
                val obj = JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optString(k, "")
                }
            }
        }
        return map
    }

    fun savePortalDigests(context: Context, digests: Map<String, String>) {
        val obj = JSONObject()
        digests.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit().putString(KEY_PORTAL_DIGESTS_JSON, obj.toString()).apply()
    }

    fun clearSyncCache(context: Context) {
        prefs(context).edit()
            .remove(KEY_LAST_WORKSPACE_DIGEST)
            .remove(KEY_PORTAL_DIGESTS_JSON)
            .apply()
    }
}

class CloudSyncRepository(
    private val context: Context,
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("ক্লাউড সিঙ্কের জন্য আগে Google দিয়ে সাইন ইন করুন।")
    }

    /**
     * Pushes the teacher's full backup chunks to /workspaces/{uid}/backup/{chunkId}
     * and publishes non-listable hashed portal documents to /studentPortals/{lookupHash}
     * so students on any phone can log in with zero card/Drive link setup.
     */
    suspend fun pushWorkspaceAndPortals(
        payload: FullBackupPayload,
        forceAll: Boolean = false
    ): Result<CloudSyncSummary> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val workspaceRef = db.collection("workspaces").document(uid)
        return try {
            val digestSource = buildString {
                append(payload.students.size).append('|')
                append(payload.attendance.size).append('|')
                append(payload.results.size).append('|')
                append(payload.payments.size).append('|')
                append(payload.applications.size).append('|')
                append(payload.examSchedules.size).append('|')
                append(payload.classRoutines.size).append('|')
                append(payload.customClasses.joinToString(","))
                append('|')
                append(payload.students.joinToString(";") { "${it.id}:${it.fullName}:${it.rollNumber}:${it.guardianPhone}:${it.monthlyFee}:${it.className}:${it.section}" })
                append('|')
                append(payload.attendance.joinToString(";") { "${it.studentId}:${it.date}:${it.status}:${it.note}" })
                append('|')
                append(payload.results.joinToString(";") { "${it.studentId}:${it.examName}:${it.subject}:${it.obtainedMarks}:${it.fullMarks}" })
                append('|')
                append(payload.payments.joinToString(";") { "${it.studentId}:${it.year}:${it.month}:${it.amountPaid}:${it.receiptNo}" })
                append('|')
                append(payload.examSchedules.joinToString(";") { "${it.title}:${it.examDate}:${it.subject}:${it.className}" })
                append('|')
                append(payload.classRoutines.joinToString(";") { "${it.dayOfWeek}:${it.startTime}:${it.subject}:${it.className}" })
                append('|')
                append(payload.applications.joinToString(";") { "${it.applicationCode}:${it.status}" })
            }
            val workspaceDigest = StudentLookupHash.contentDigest(digestSource)
            if (!forceAll && workspaceDigest == CloudSyncPreferences.getLastWorkspaceDigest(context)) {
                return Result.success(
                    CloudSyncSummary(
                        syncedStudents = payload.students.size,
                        updatedPortals = 0,
                        totalPortals = CloudSyncPreferences.loadPortalDigests(context).size,
                        skippedUnchanged = true
                    )
                )
            }

            // 1. Upsert workspace metadata (preserve createdAt on update)
            val ownerEmail = auth.currentUser?.email.orEmpty().take(200)
            val workspaceExists = workspaceRef.get().await().exists()
            if (workspaceExists) {
                workspaceRef.update(
                    mapOf(
                        "ownerEmail" to ownerEmail,
                        "appName" to "CBS Physics",
                        "studentCount" to payload.students.size,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                workspaceRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "ownerEmail" to ownerEmail,
                        "appName" to "CBS Physics",
                        "studentCount" to payload.students.size,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 2. Upsert teacher-private backup chunks
            val chunks: List<Pair<String, Map<String, Any>>> = listOf(
                "students" to mapOf(
                    "chunkType" to "students",
                    "items" to payload.students.take(3000).map(::studentToMap)
                ),
                "attendance" to mapOf(
                    "chunkType" to "attendance",
                    "items" to payload.attendance.take(3000).map(::attendanceToMap)
                ),
                "results" to mapOf(
                    "chunkType" to "results",
                    "items" to payload.results.take(3000).map(::resultToMap)
                ),
                "payments" to mapOf(
                    "chunkType" to "payments",
                    "items" to payload.payments.take(3000).map(::paymentToMap)
                ),
                "applications" to mapOf(
                    "chunkType" to "applications",
                    "items" to payload.applications.take(3000).map(::applicationToMap)
                ),
                "schedules" to mapOf(
                    "chunkType" to "schedules",
                    "items" to payload.examSchedules.take(3000).map(::scheduleToMap)
                ),
                "routines" to mapOf(
                    "chunkType" to "routines",
                    "items" to payload.classRoutines.take(3000).map(::routineToMap)
                ),
                "classes" to mapOf(
                    "chunkType" to "classes",
                    "customClasses" to payload.customClasses.take(100)
                )
            )
            for ((chunkId, chunkBody) in chunks) {
                val chunkRef = workspaceRef.collection("backup").document(chunkId)
                val exists = chunkRef.get().await().exists()
                if (exists) {
                    val updateFields = chunkBody.filterKeys { it != "chunkType" }.toMutableMap()
                    updateFields["updatedAt"] = FieldValue.serverTimestamp()
                    chunkRef.update(updateFields).await()
                } else {
                    val createFields = chunkBody.toMutableMap()
                    createFields["ownerUid"] = uid
                    createFields["createdAt"] = FieldValue.serverTimestamp()
                    createFields["updatedAt"] = FieldValue.serverTimestamp()
                    chunkRef.set(createFields).await()
                }
            }

            // 3. Publish hashed single-student portal snapshots (only changed students write!)
            val attByStudent = payload.attendance.groupBy { it.studentId }
            val resByStudent = payload.results.groupBy { it.studentId }
            val payByStudent = payload.payments.groupBy { it.studentId }

            val savedDigests = CloudSyncPreferences.loadPortalDigests(context)
            val newDigests = mutableMapOf<String, String>()
            var updatedPortals = 0

            for (student in payload.students) {
                val myAtt = attByStudent[student.id].orEmpty().takeLast(500).map(::attendanceToMap)
                val myRes = resByStudent[student.id].orEmpty().takeLast(300).map(::resultToMap)
                val myPay = payByStudent[student.id].orEmpty().takeLast(300).map(::paymentToMap)
                val mySchedules = payload.examSchedules
                    .filter { it.className.isBlank() || it.className.equals(student.className, ignoreCase = true) }
                    .takeLast(150)
                    .map(::scheduleToMap)
                val myRoutines = payload.classRoutines
                    .filter { it.className.isBlank() || it.className.equals(student.className, ignoreCase = true) }
                    .takeLast(150)
                    .map(::routineToMap)

                val portalBase = linkedMapOf<String, Any?>(
                    "studentLocalId" to student.id,
                    "studentName" to student.fullName.take(160).ifBlank { "Student" },
                    "displayId" to student.displayStudentId().take(64),
                    "className" to student.className.take(100),
                    "section" to student.section.take(60),
                    "rollNumber" to student.rollNumber.take(40),
                    "gender" to student.gender.take(32),
                    "guardianName" to student.guardianName.take(160),
                    "guardianPhone" to student.guardianPhone.take(40),
                    "address" to student.address.take(300),
                    "dateOfBirth" to student.dateOfBirth.take(40),
                    "bloodGroup" to student.bloodGroup.take(16),
                    "monthlyFee" to student.monthlyFee.coerceIn(0.0, 1_000_000.0),
                    "admissionDate" to student.admissionDate.take(40),
                    "notes" to student.notes.take(1000),
                    "attendanceList" to myAtt,
                    "resultsList" to myRes,
                    "paymentsList" to myPay,
                    "examSchedulesList" to mySchedules,
                    "classRoutinesList" to myRoutines
                ).filterValues { it != null }

                val studentDigest = StudentLookupHash.contentDigest(portalBase.toString())
                val hashes = StudentLookupHash.hashesForStudent(student)
                for (hash in hashes) {
                    newDigests[hash] = studentDigest
                    if (!forceAll && savedDigests[hash] == studentDigest) continue

                    val docRef = db.collection("studentPortals").document(hash)
                    val docSnap = docRef.get().await()
                    if (docSnap.exists()) {
                        val existingOwner = docSnap.getString("ownerUid")
                        if (existingOwner == null || existingOwner == uid) {
                            val updateMap = portalBase.toMutableMap()
                            updateMap["updatedAt"] = FieldValue.serverTimestamp()
                            docRef.update(updateMap).await()
                            updatedPortals++
                        }
                    } else {
                        val createMap = portalBase.toMutableMap()
                        createMap["ownerUid"] = uid
                        createMap["createdAt"] = FieldValue.serverTimestamp()
                        createMap["updatedAt"] = FieldValue.serverTimestamp()
                        docRef.set(createMap).await()
                        updatedPortals++
                    }
                }
            }

            // 4. Delete stale portal hashes that no longer belong to any active student
            val staleHashes = savedDigests.keys - newDigests.keys
            for (staleHash in staleHashes) {
                runCatching {
                    val staleRef = db.collection("studentPortals").document(staleHash)
                    val snap = staleRef.get().await()
                    if (snap.exists() && snap.getString("ownerUid") == uid) {
                        staleRef.delete().await()
                    }
                }
            }

            CloudSyncPreferences.savePortalDigests(context, newDigests)
            CloudSyncPreferences.setLastWorkspaceDigest(context, workspaceDigest)
            CloudSyncPreferences.saveLastSync(
                context,
                "সিঙ্ক সফল (${payload.students.size} জন শিক্ষার্থী)"
            )

            Result.success(
                CloudSyncSummary(
                    syncedStudents = payload.students.size,
                    updatedPortals = updatedPortals,
                    totalPortals = newDigests.size,
                    skippedUnchanged = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "workspaces/$uid")
            Result.failure(e)
        }
    }

    /**
     * Restores the teacher's full backup from /workspaces/{uid}/backup/{chunkId}.
     */
    suspend fun pullTeacherBackup(): Result<FullBackupPayload> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val backupPath = "workspaces/$uid/backup"
        return try {
            val snap = db.collection("workspaces").document(uid).collection("backup").get().await()
            if (snap.isEmpty) {
                return Result.failure(IllegalStateException("এই Google অ্যাকাউন্টে এখনও কোনো ক্লাউড ব্যাকআপ নেই।"))
            }
            var students = emptyList<StudentEntity>()
            var attendance = emptyList<AttendanceEntity>()
            var results = emptyList<ExamResultEntity>()
            var payments = emptyList<FeePaymentEntity>()
            var applications = emptyList<AdmissionApplicationEntity>()
            var schedules = emptyList<ExamScheduleEntity>()
            var routines = emptyList<ClassRoutineEntity>()
            var customClasses = emptyList<String>()

            for (doc in snap.documents) {
                val itemsRaw = doc.get("items") as? List<*> ?: emptyList<Any>()
                val maps = itemsRaw.mapNotNull { it as? Map<*, *> }
                when (doc.getString("chunkType") ?: doc.id) {
                    "students" -> students = maps.map(::mapToStudent)
                    "attendance" -> attendance = maps.map(::mapToAttendance)
                    "results" -> results = maps.map(::mapToResult)
                    "payments" -> payments = maps.map(::mapToPayment)
                    "applications" -> applications = maps.map(::mapToApplication)
                    "schedules" -> schedules = maps.map(::mapToSchedule)
                    "routines" -> routines = maps.map(::mapToRoutine)
                    "classes" -> {
                        customClasses = (doc.get("customClasses") as? List<*>)
                            ?.mapNotNull { it as? String }
                            ?: emptyList()
                    }
                }
            }
            Result.success(
                FullBackupPayload(
                    students = students,
                    attendance = attendance,
                    results = results,
                    payments = payments,
                    applications = applications,
                    examSchedules = schedules,
                    classRoutines = routines,
                    customClasses = customClasses
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, backupPath)
            Result.failure(e)
        }
    }

    /**
     * Looks up a single student's portal snapshot in Firestore using deterministic SHA-256 keys.
     * Requires the student to be signed in with Google; never lists/scrapes the collection.
     */
    suspend fun fetchStudentPortal(
        identifierRaw: String,
        verifyRaw: String
    ): Result<StudentPortalSession?> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val candidates = StudentLookupHash.candidateHashesForLogin(identifierRaw, verifyRaw)
        if (candidates.isEmpty()) return Result.success(null)

        var lastError: Exception? = null
        for (hash in candidates) {
            val docPath = "studentPortals/$hash"
            try {
                val snap = db.collection("studentPortals").document(hash).get().await()
                if (snap.exists()) {
                    val session = snapshotToSession(snap, hash)
                    val phoneOk = com.example.util.isStudentPhoneMatch(session.student.guardianPhone, identifierRaw)
                    val rollOk = com.example.util.isStudentRollMatch(session.student.rollNumber, verifyRaw)
                    if (phoneOk && rollOk) {
                        return Result.success(session)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, docPath)
                lastError = e
            }
        }
        return if (lastError != null) Result.failure(lastError) else Result.success(null)
    }

    /**
     * Refreshes an active student portal session directly from Firestore by its exact lookup hash.
     */
    suspend fun refreshStudentPortalByHash(lookupHash: String): Result<StudentPortalSession?> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docPath = "studentPortals/$lookupHash"
        return try {
            val snap = db.collection("studentPortals").document(lookupHash).get().await()
            if (!snap.exists()) Result.success(null)
            else Result.success(snapshotToSession(snap, lookupHash))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    private fun snapshotToSession(snap: DocumentSnapshot, lookupHash: String): StudentPortalSession {
        val localId = (snap.get("studentLocalId") as? Number)?.toLong() ?: 0L
        val student = StudentEntity(
            id = localId,
            fullName = snap.getString("studentName").orEmpty(),
            className = snap.getString("className").orEmpty(),
            section = snap.getString("section").orEmpty(),
            rollNumber = snap.getString("rollNumber").orEmpty(),
            gender = snap.getString("gender").orEmpty().ifBlank { "ছাত্র" },
            guardianName = snap.getString("guardianName").orEmpty(),
            guardianPhone = snap.getString("guardianPhone").orEmpty(),
            address = snap.getString("address").orEmpty(),
            dateOfBirth = snap.getString("dateOfBirth").orEmpty(),
            bloodGroup = snap.getString("bloodGroup").orEmpty(),
            monthlyFee = (snap.get("monthlyFee") as? Number)?.toDouble() ?: 0.0,
            admissionDate = snap.getString("admissionDate").orEmpty(),
            notes = snap.getString("notes").orEmpty()
        )
        fun readMaps(key: String): List<Map<*, *>> =
            (snap.get(key) as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()

        return StudentPortalSession(
            student = student,
            attendance = readMaps("attendanceList").map(::mapToAttendance),
            results = readMaps("resultsList").map(::mapToResult),
            payments = readMaps("paymentsList").map(::mapToPayment),
            examSchedules = readMaps("examSchedulesList").map(::mapToSchedule),
            classRoutines = readMaps("classRoutinesList").map(::mapToRoutine),
            sourceLabelBn = "Firebase ক্লাউড সিঙ্ক",
            refreshCloudHash = lookupHash,
            teacherOwnerUid = snap.getString("ownerUid")
        )
    }

    // --- Safe Entity <-> Firestore Map Converters ---

    private fun studentToMap(st: StudentEntity): Map<String, Any> = linkedMapOf<String, Any?>(
        "studentLocalId" to st.id,
        "fullName" to st.fullName.take(160),
        "className" to st.className.take(100),
        "section" to st.section.take(60),
        "rollNumber" to st.rollNumber.take(40),
        "gender" to st.gender.take(32),
        "guardianName" to st.guardianName.take(160),
        "guardianPhone" to st.guardianPhone.take(40),
        "address" to st.address.take(300),
        "dateOfBirth" to st.dateOfBirth.take(40),
        "bloodGroup" to st.bloodGroup.take(16),
        "monthlyFee" to st.monthlyFee.coerceIn(0.0, 1_000_000.0),
        "admissionDate" to st.admissionDate.take(40),
        "notes" to st.notes.take(1000),
        "createdAtMs" to st.createdAt
    ).filterValues { it != null }.mapValues { it.value!! }

    private fun attendanceToMap(a: AttendanceEntity): Map<String, Any> = linkedMapOf<String, Any>(
        "localId" to a.id,
        "studentId" to a.studentId,
        "date" to a.date.take(20),
        "status" to a.status.take(24),
        "note" to a.note.take(300),
        "updatedAtMs" to a.updatedAt
    )

    private fun resultToMap(r: ExamResultEntity): Map<String, Any> = linkedMapOf<String, Any>(
        "localId" to r.id,
        "studentId" to r.studentId,
        "examName" to r.examName.take(120),
        "subject" to r.subject.take(100),
        "obtainedMarks" to r.obtainedMarks,
        "fullMarks" to r.fullMarks,
        "examDate" to r.examDate.take(30),
        "remarks" to r.remarks.take(300),
        "createdAtMs" to r.createdAt
    )

    private fun paymentToMap(p: FeePaymentEntity): Map<String, Any> = linkedMapOf<String, Any>(
        "localId" to p.id,
        "studentId" to p.studentId,
        "year" to p.year,
        "month" to p.month,
        "amountPaid" to p.amountPaid,
        "paymentDate" to p.paymentDate.take(30),
        "paymentMethod" to p.paymentMethod.take(40),
        "receiptNo" to p.receiptNo.take(60),
        "notes" to p.notes.take(300),
        "createdAtMs" to p.createdAt
    )

    private fun applicationToMap(a: AdmissionApplicationEntity): Map<String, Any> = linkedMapOf<String, Any>(
        "localId" to a.id,
        "applicationCode" to a.applicationCode.take(60),
        "fullName" to a.fullName.take(160),
        "className" to a.className.take(100),
        "section" to a.section.take(60),
        "gender" to a.gender.take(32),
        "guardianName" to a.guardianName.take(160),
        "guardianPhone" to a.guardianPhone.take(40),
        "address" to a.address.take(300),
        "dateOfBirth" to a.dateOfBirth.take(40),
        "bloodGroup" to a.bloodGroup.take(16),
        "previousSchool" to a.previousSchool.take(160),
        "notes" to a.notes.take(500),
        "status" to a.status.take(32),
        "submittedAtMs" to a.submittedAt
    )

    private fun scheduleToMap(s: ExamScheduleEntity): Map<String, Any> = linkedMapOf<String, Any>(
        "localId" to s.id,
        "title" to s.title.take(120),
        "subject" to s.subject.take(100),
        "className" to s.className.take(100),
        "fullMarks" to s.fullMarks,
        "examDate" to s.examDate.take(30),
        "examTime" to s.examTime.take(40),
        "syllabus" to s.syllabus.take(400),
        "createdAtMs" to s.createdAt
    )

    private fun routineToMap(c: ClassRoutineEntity): Map<String, Any> = linkedMapOf<String, Any>(
        "localId" to c.id,
        "dayOfWeek" to c.dayOfWeek,
        "startTime" to c.startTime.take(40),
        "endTime" to c.endTime.take(40),
        "subject" to c.subject.take(100),
        "className" to c.className.take(100),
        "roomOrBatch" to c.roomOrBatch.take(80),
        "note" to c.note.take(300),
        "createdAtMs" to c.createdAt
    )

    private fun mapToStudent(m: Map<*, *>): StudentEntity = StudentEntity(
        id = (m["studentLocalId"] as? Number)?.toLong() ?: 0L,
        fullName = (m["fullName"] as? String).orEmpty(),
        className = (m["className"] as? String).orEmpty(),
        section = (m["section"] as? String).orEmpty(),
        rollNumber = (m["rollNumber"] as? String).orEmpty(),
        gender = (m["gender"] as? String).orEmpty().ifBlank { "ছাত্র" },
        guardianName = (m["guardianName"] as? String).orEmpty(),
        guardianPhone = (m["guardianPhone"] as? String).orEmpty(),
        address = (m["address"] as? String).orEmpty(),
        dateOfBirth = (m["dateOfBirth"] as? String).orEmpty(),
        bloodGroup = (m["bloodGroup"] as? String).orEmpty(),
        monthlyFee = (m["monthlyFee"] as? Number)?.toDouble() ?: 0.0,
        admissionDate = (m["admissionDate"] as? String).orEmpty(),
        notes = (m["notes"] as? String).orEmpty(),
        createdAt = (m["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    private fun mapToAttendance(m: Map<*, *>): AttendanceEntity = AttendanceEntity(
        id = (m["localId"] as? Number)?.toLong() ?: 0L,
        studentId = (m["studentId"] as? Number)?.toLong() ?: 0L,
        date = (m["date"] as? String).orEmpty(),
        status = (m["status"] as? String).orEmpty(),
        note = (m["note"] as? String).orEmpty(),
        updatedAt = (m["updatedAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    private fun mapToResult(m: Map<*, *>): ExamResultEntity = ExamResultEntity(
        id = (m["localId"] as? Number)?.toLong() ?: 0L,
        studentId = (m["studentId"] as? Number)?.toLong() ?: 0L,
        examName = (m["examName"] as? String).orEmpty(),
        subject = (m["subject"] as? String).orEmpty(),
        obtainedMarks = (m["obtainedMarks"] as? Number)?.toDouble() ?: 0.0,
        fullMarks = (m["fullMarks"] as? Number)?.toDouble() ?: 100.0,
        examDate = (m["examDate"] as? String).orEmpty(),
        remarks = (m["remarks"] as? String).orEmpty(),
        createdAt = (m["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    private fun mapToPayment(m: Map<*, *>): FeePaymentEntity = FeePaymentEntity(
        id = (m["localId"] as? Number)?.toLong() ?: 0L,
        studentId = (m["studentId"] as? Number)?.toLong() ?: 0L,
        year = (m["year"] as? Number)?.toInt() ?: 2026,
        month = (m["month"] as? Number)?.toInt() ?: 1,
        amountPaid = (m["amountPaid"] as? Number)?.toDouble() ?: 0.0,
        paymentDate = (m["paymentDate"] as? String).orEmpty(),
        paymentMethod = (m["paymentMethod"] as? String).orEmpty().ifBlank { "নগদ" },
        receiptNo = (m["receiptNo"] as? String).orEmpty(),
        notes = (m["notes"] as? String).orEmpty(),
        createdAt = (m["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    private fun mapToApplication(m: Map<*, *>): AdmissionApplicationEntity = AdmissionApplicationEntity(
        id = (m["localId"] as? Number)?.toLong() ?: 0L,
        applicationCode = (m["applicationCode"] as? String).orEmpty(),
        fullName = (m["fullName"] as? String).orEmpty(),
        className = (m["className"] as? String).orEmpty(),
        section = (m["section"] as? String).orEmpty(),
        gender = (m["gender"] as? String).orEmpty().ifBlank { "ছাত্র" },
        guardianName = (m["guardianName"] as? String).orEmpty(),
        guardianPhone = (m["guardianPhone"] as? String).orEmpty(),
        address = (m["address"] as? String).orEmpty(),
        dateOfBirth = (m["dateOfBirth"] as? String).orEmpty(),
        bloodGroup = (m["bloodGroup"] as? String).orEmpty(),
        previousSchool = (m["previousSchool"] as? String).orEmpty(),
        notes = (m["notes"] as? String).orEmpty(),
        status = (m["status"] as? String).orEmpty().ifBlank { AdmissionStatus.PENDING.key },
        submittedAt = (m["submittedAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    private fun mapToSchedule(m: Map<*, *>): ExamScheduleEntity = ExamScheduleEntity(
        id = (m["localId"] as? Number)?.toLong() ?: 0L,
        title = (m["title"] as? String).orEmpty(),
        subject = (m["subject"] as? String).orEmpty(),
        className = (m["className"] as? String).orEmpty(),
        fullMarks = (m["fullMarks"] as? Number)?.toDouble() ?: 100.0,
        examDate = (m["examDate"] as? String).orEmpty(),
        examTime = (m["examTime"] as? String).orEmpty(),
        syllabus = (m["syllabus"] as? String).orEmpty(),
        createdAt = (m["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )

    private fun mapToRoutine(m: Map<*, *>): ClassRoutineEntity = ClassRoutineEntity(
        id = (m["localId"] as? Number)?.toLong() ?: 0L,
        dayOfWeek = (m["dayOfWeek"] as? Number)?.toInt() ?: 0,
        startTime = (m["startTime"] as? String).orEmpty(),
        endTime = (m["endTime"] as? String).orEmpty(),
        subject = (m["subject"] as? String).orEmpty(),
        className = (m["className"] as? String).orEmpty(),
        roomOrBatch = (m["roomOrBatch"] as? String).orEmpty(),
        note = (m["note"] as? String).orEmpty(),
        createdAt = (m["createdAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )
}

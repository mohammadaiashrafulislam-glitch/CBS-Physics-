package com.example.data.cloud

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import com.example.util.AppAuthManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudAdmissionRecord(
    val applicationCode: String = "",
    val applicantUid: String = "",
    val fullName: String = "",
    val className: String = "",
    val section: String = "",
    val gender: String = "ছাত্র",
    val guardianName: String = "",
    val guardianPhone: String = "",
    val address: String = "",
    val dateOfBirth: String = "",
    val bloodGroup: String = "",
    val previousSchool: String = "",
    val notes: String = "",
    val status: String = AdmissionStatus.PENDING.key,
    val assignedRoll: String = "",
    val monthlyFee: Double = 0.0,
    val teacherNote: String = "",
    val submittedAtMillis: Long = System.currentTimeMillis()
) {
    fun toEntity(): AdmissionApplicationEntity = AdmissionApplicationEntity(
        id = 0L,
        applicationCode = applicationCode,
        fullName = fullName,
        className = className,
        section = section,
        gender = gender.ifBlank { "ছাত্র" },
        guardianName = guardianName,
        guardianPhone = guardianPhone,
        address = address,
        dateOfBirth = dateOfBirth,
        bloodGroup = bloodGroup,
        previousSchool = previousSchool,
        photoUri = null,
        notes = notes,
        status = status.ifBlank { AdmissionStatus.PENDING.key },
        submittedAt = submittedAtMillis
    )
}

class AdmissionCloudRepository(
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
    private val collection get() = db.collection("admissionApplications")

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("অনলাইনে ভর্তি আবেদন জমা দিতে আগে Google দিয়ে সংযুক্ত হোন।")
    }

    private fun sanitizeCode(raw: String): String {
        val cleaned = raw.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(60)
        return if (cleaned.length >= 4) cleaned else "ADM-${System.currentTimeMillis()}"
    }

    suspend fun submitApplication(application: AdmissionApplicationEntity): Result<CloudAdmissionRecord> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val code = sanitizeCode(application.applicationCode)
        val cleanName = application.fullName.trim().take(160)
        val cleanClass = application.className.trim().take(100)
        val cleanGuardian = application.guardianName.trim().take(160)
        val cleanPhone = application.guardianPhone.trim().take(40)

        if (cleanName.isEmpty() || cleanClass.isEmpty() || cleanGuardian.isEmpty() || cleanPhone.length < 7) {
            return Result.failure(IllegalArgumentException("নাম, শ্রেণি, অভিভাবকের নাম ও সঠিক মোবাইল নম্বর দিন।"))
        }

        val docPath = "admissionApplications/$code"
        return try {
            val payload = hashMapOf<String, Any>(
                "applicationCode" to code,
                "applicantUid" to uid,
                "fullName" to cleanName,
                "className" to cleanClass,
                "section" to application.section.trim().take(60),
                "gender" to application.gender.trim().ifBlank { "ছাত্র" }.take(32),
                "guardianName" to cleanGuardian,
                "guardianPhone" to cleanPhone,
                "address" to application.address.trim().take(300),
                "dateOfBirth" to application.dateOfBirth.trim().take(40),
                "bloodGroup" to application.bloodGroup.trim().take(16),
                "previousSchool" to application.previousSchool.trim().take(160),
                "notes" to application.notes.trim().take(500),
                "status" to AdmissionStatus.PENDING.key,
                "assignedRoll" to "",
                "monthlyFee" to 0.0,
                "teacherNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            collection.document(code).set(payload).await()
            Result.success(
                CloudAdmissionRecord(
                    applicationCode = code,
                    applicantUid = uid,
                    fullName = cleanName,
                    className = cleanClass,
                    section = application.section.trim().take(60),
                    gender = application.gender.trim().ifBlank { "ছাত্র" }.take(32),
                    guardianName = cleanGuardian,
                    guardianPhone = cleanPhone,
                    address = application.address.trim().take(300),
                    dateOfBirth = application.dateOfBirth.trim().take(40),
                    bloodGroup = application.bloodGroup.trim().take(16),
                    previousSchool = application.previousSchool.trim().take(160),
                    notes = application.notes.trim().take(500),
                    status = AdmissionStatus.PENDING.key,
                    submittedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchMyApplications(): Result<List<CloudAdmissionRecord>> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "admissionApplications?applicantUid=$uid"
        return try {
            val snap = collection
                .whereEqualTo("applicantUid", uid)
                .get()
                .await()
            val items = snap.documents
                .mapNotNull(::docToRecord)
                .sortedByDescending { it.submittedAtMillis }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAllApplicationsForTeacher(): Result<List<CloudAdmissionRecord>> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("ক্লাউড আবেদন আনতে শিক্ষক হিসেবে Google দিয়ে সাইন ইন করুন।"))
        if (!AppAuthManager.isAuthorizedTeacherEmail(user.email.orEmpty())) {
            return Result.failure(IllegalStateException("শুধুমাত্র অনুমোদিত শিক্ষক সকল ভর্তি আবেদন দেখতে পারবেন।"))
        }
        val path = "admissionApplications"
        return try {
            val snap = collection.get().await()
            val items = snap.documents
                .mapNotNull(::docToRecord)
                .sortedByDescending { it.submittedAtMillis }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun updateApplicationDecision(
        applicationCode: String,
        status: AdmissionStatus,
        assignedRoll: String = "",
        monthlyFee: Double = 0.0,
        teacherNote: String = ""
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!AppAuthManager.isAuthorizedTeacherEmail(user.email.orEmpty())) {
            return Result.success(Unit)
        }
        val code = sanitizeCode(applicationCode)
        val docPath = "admissionApplications/$code"
        return try {
            val docRef = collection.document(code)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            docRef.update(
                mapOf(
                    "status" to status.key,
                    "assignedRoll" to assignedRoll.trim().take(40),
                    "monthlyFee" to monthlyFee.coerceIn(0.0, 1_000_000.0),
                    "teacherNote" to teacherNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteApplication(applicationCode: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!AppAuthManager.isAuthorizedTeacherEmail(user.email.orEmpty())) {
            return Result.success(Unit)
        }
        val code = sanitizeCode(applicationCode)
        val docPath = "admissionApplications/$code"
        return try {
            val docRef = collection.document(code)
            if (docRef.get().await().exists()) {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun docToRecord(doc: DocumentSnapshot): CloudAdmissionRecord? {
        val name = doc.getString("fullName").orEmpty().trim()
        val code = doc.getString("applicationCode").orEmpty().ifBlank { doc.id }
        if (name.isEmpty() || code.isEmpty()) return null
        val createdMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
        return CloudAdmissionRecord(
            applicationCode = code,
            applicantUid = doc.getString("applicantUid").orEmpty(),
            fullName = name,
            className = doc.getString("className").orEmpty(),
            section = doc.getString("section").orEmpty(),
            gender = doc.getString("gender").orEmpty().ifBlank { "ছাত্র" },
            guardianName = doc.getString("guardianName").orEmpty(),
            guardianPhone = doc.getString("guardianPhone").orEmpty(),
            address = doc.getString("address").orEmpty(),
            dateOfBirth = doc.getString("dateOfBirth").orEmpty(),
            bloodGroup = doc.getString("bloodGroup").orEmpty(),
            previousSchool = doc.getString("previousSchool").orEmpty(),
            notes = doc.getString("notes").orEmpty(),
            status = doc.getString("status").orEmpty().ifBlank { AdmissionStatus.PENDING.key },
            assignedRoll = doc.getString("assignedRoll").orEmpty(),
            monthlyFee = (doc.get("monthlyFee") as? Number)?.toDouble() ?: 0.0,
            teacherNote = doc.getString("teacherNote").orEmpty(),
            submittedAtMillis = createdMs
        )
    }
}

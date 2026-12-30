package com.example.data.cloud

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class StudentFeedbackItem(
    val id: String = UUID.randomUUID().toString().replace("-", ""),
    val ownerUid: String = "",
    val studentLocalId: Long = 0L,
    val studentDisplayId: String = "",
    val studentName: String = "",
    val className: String = "",
    val rollNumber: String = "",
    val senderName: String = "",
    val senderPhone: String = "",
    val senderType: String = "guardian", // "student" | "guardian"
    val category: String = "পরামর্শ",
    val message: String = "",
    val rating: Int = 0,
    val status: String = "new", // "new" | "read" | "replied"
    val teacherReply: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isFromCloud: Boolean = false
) {
    fun threadKey(): String {
        val disp = studentDisplayId.trim().uppercase()
        return if (disp.isNotEmpty() && disp != "CBS-0000") disp else "local_$studentLocalId"
    }
}

object FeedbackLocalStore {
    private const val PREFS_NAME = "cbs_physics_feedback_prefs"
    private const val KEY_ITEMS = "feedback_items_json"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(context: Context): List<StudentFeedbackItem> {
        val raw = prefs(context).getString(KEY_ITEMS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        StudentFeedbackItem(
                            id = o.optString("id"),
                            ownerUid = o.optString("ownerUid"),
                            studentLocalId = o.optLong("studentLocalId", 0L),
                            studentDisplayId = o.optString("studentDisplayId"),
                            studentName = o.optString("studentName"),
                            className = o.optString("className"),
                            rollNumber = o.optString("rollNumber"),
                            senderName = o.optString("senderName"),
                            senderPhone = o.optString("senderPhone"),
                            senderType = o.optString("senderType", "guardian"),
                            category = o.optString("category", "পরামর্শ"),
                            message = o.optString("message"),
                            rating = o.optInt("rating", 0),
                            status = o.optString("status", "new"),
                            teacherReply = o.optString("teacherReply"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            isFromCloud = o.optBoolean("isFromCloud", false)
                        )
                    )
                }
            }.sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())
    }

    fun loadForStudent(
        context: Context,
        studentLocalId: Long,
        studentDisplayId: String
    ): List<StudentFeedbackItem> {
        val cleanDisplay = studentDisplayId.trim().uppercase()
        return loadAll(context)
            .filter { item ->
                val sameId = studentLocalId > 0L && item.studentLocalId == studentLocalId
                val sameDisplay = cleanDisplay.isNotEmpty() &&
                    cleanDisplay != "CBS-0000" &&
                    item.studentDisplayId.trim().uppercase() == cleanDisplay
                sameId || sameDisplay
            }
            .sortedBy { it.createdAtMillis }
    }

    fun upsert(context: Context, item: StudentFeedbackItem) {
        val current = loadAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            current[idx] = item
        } else {
            current.add(0, item)
        }
        saveList(context, current.take(400))
    }

    fun addTeacherChatMessage(
        context: Context,
        sample: StudentFeedbackItem,
        text: String
    ): StudentFeedbackItem {
        val msg = StudentFeedbackItem(
            id = "tmsg_${UUID.randomUUID().toString().replace("-", "").take(20)}",
            ownerUid = sample.ownerUid,
            studentLocalId = sample.studentLocalId,
            studentDisplayId = sample.studentDisplayId,
            studentName = sample.studentName,
            className = sample.className,
            rollNumber = sample.rollNumber,
            senderName = "শিক্ষক",
            senderPhone = sample.senderPhone,
            senderType = "teacher",
            category = "চ্যাট বার্তা",
            message = text.trim(),
            rating = 0,
            status = "replied",
            teacherReply = "",
            createdAtMillis = System.currentTimeMillis(),
            isFromCloud = false
        )
        upsert(context, msg)
        return msg
    }

    fun updateStatusAndReply(context: Context, id: String, status: String, reply: String) {
        val current = loadAll(context).map { item ->
            if (item.id == id) item.copy(status = status, teacherReply = reply) else item
        }
        saveList(context, current)
    }

    fun markThreadRead(context: Context, threadKey: String) {
        val current = loadAll(context).map { item ->
            if (item.threadKey() == threadKey && item.status == "new") {
                item.copy(status = "read")
            } else item
        }
        saveList(context, current)
    }

    fun delete(context: Context, id: String) {
        saveList(context, loadAll(context).filterNot { it.id == id })
    }

    fun deleteThread(context: Context, threadKey: String) {
        saveList(context, loadAll(context).filterNot { it.threadKey() == threadKey })
    }

    fun unreadCount(context: Context): Int =
        loadAll(context).count { it.status == "new" && it.senderType != "teacher" }

    private fun saveList(context: Context, items: List<StudentFeedbackItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            val o = JSONObject().apply {
                put("id", item.id)
                put("ownerUid", item.ownerUid)
                put("studentLocalId", item.studentLocalId)
                put("studentDisplayId", item.studentDisplayId)
                put("studentName", item.studentName)
                put("className", item.className)
                put("rollNumber", item.rollNumber)
                put("senderName", item.senderName)
                put("senderPhone", item.senderPhone)
                put("senderType", item.senderType)
                put("category", item.category)
                put("message", item.message)
                put("rating", item.rating)
                put("status", item.status)
                put("teacherReply", item.teacherReply)
                put("createdAtMillis", item.createdAtMillis)
                put("isFromCloud", item.isFromCloud)
            }
            arr.put(o)
        }
        prefs(context).edit().putString(KEY_ITEMS, arr.toString()).apply()
    }
}

class FeedbackCloudRepository(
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

    /**
     * Submits student/guardian feedback to the owning teacher's Firestore workspace inbox.
     * Always also saves locally so offline / shared-device usage works immediately.
     */
    suspend fun submitFeedback(
        teacherOwnerUid: String?,
        item: StudentFeedbackItem
    ): Result<Boolean> {
        val cleanId = item.id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
            .ifBlank { UUID.randomUUID().toString().replace("-", "") }
        val localItem = item.copy(id = cleanId, ownerUid = teacherOwnerUid.orEmpty())
        FeedbackLocalStore.upsert(context, localItem)

        val uid = auth.currentUser?.uid
        val targetOwner = teacherOwnerUid?.trim().orEmpty()
        if (uid == null || targetOwner.isEmpty()) {
            // Saved locally (student/guardian not signed into cloud or teacher hasn't synced yet)
            return Result.success(false)
        }

        val docPath = "workspaces/$targetOwner/feedback/$cleanId"
        return try {
            val data = hashMapOf<String, Any>(
                "ownerUid" to targetOwner,
                "studentLocalId" to item.studentLocalId,
                "studentDisplayId" to item.studentDisplayId.ifBlank { "CBS-0000" }.take(64),
                "studentName" to item.studentName.take(160),
                "className" to item.className.take(100),
                "rollNumber" to item.rollNumber.take(40),
                "senderName" to item.senderName.take(160),
                "senderPhone" to item.senderPhone.take(40),
                "senderType" to if (item.senderType == "student") "student" else "guardian",
                "category" to item.category.take(80),
                "message" to item.message.trim().take(1500),
                "rating" to item.rating.coerceIn(0, 5),
                "status" to "new",
                "teacherReply" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("workspaces").document(targetOwner)
                .collection("feedback").document(cleanId)
                .set(data)
                .await()
            FeedbackLocalStore.upsert(context, localItem.copy(isFromCloud = true))
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchTeacherInbox(): Result<List<StudentFeedbackItem>> {
        val localItems = FeedbackLocalStore.loadAll(context)
        val uid = auth.currentUser?.uid ?: return Result.success(localItems)
        val path = "workspaces/$uid/feedback"
        return try {
            val snap = db.collection("workspaces").document(uid)
                .collection("feedback")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .await()

            val cloudItems = snap.documents.mapNotNull { docToItem(it) }
            // Merge cloud & local cleanly by ID (cloud wins for items present in both)
            val merged = linkedMapOf<String, StudentFeedbackItem>()
            cloudItems.forEach { item ->
                merged[item.id] = item
                FeedbackLocalStore.upsert(context, item)
            }
            localItems.forEach { local ->
                if (local.id !in merged) merged[local.id] = local
            }
            Result.success(merged.values.sortedByDescending { it.createdAtMillis })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.success(localItems)
        }
    }

    suspend fun updateStatusAndReply(
        feedbackId: String,
        status: String,
        reply: String
    ): Result<Unit> {
        FeedbackLocalStore.updateStatusAndReply(context, feedbackId, status, reply)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val safeStatus = if (status in listOf("new", "read", "replied")) status else "read"
        val docPath = "workspaces/$uid/feedback/$feedbackId"
        return try {
            db.collection("workspaces").document(uid)
                .collection("feedback").document(feedbackId)
                .update(
                    mapOf(
                        "status" to safeStatus,
                        "teacherReply" to reply.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFeedback(feedbackId: String): Result<Unit> {
        FeedbackLocalStore.delete(context, feedbackId)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docPath = "workspaces/$uid/feedback/$feedbackId"
        return try {
            db.collection("workspaces").document(uid)
                .collection("feedback").document(feedbackId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun docToItem(doc: DocumentSnapshot): StudentFeedbackItem? {
        val msg = doc.getString("message").orEmpty().trim()
        if (msg.isEmpty()) return null
        val createdTs = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
        return StudentFeedbackItem(
            id = doc.id,
            ownerUid = doc.getString("ownerUid").orEmpty(),
            studentLocalId = (doc.get("studentLocalId") as? Number)?.toLong() ?: 0L,
            studentDisplayId = doc.getString("studentDisplayId").orEmpty(),
            studentName = doc.getString("studentName").orEmpty(),
            className = doc.getString("className").orEmpty(),
            rollNumber = doc.getString("rollNumber").orEmpty(),
            senderName = doc.getString("senderName").orEmpty(),
            senderPhone = doc.getString("senderPhone").orEmpty(),
            senderType = doc.getString("senderType").orEmpty().ifBlank { "guardian" },
            category = doc.getString("category").orEmpty().ifBlank { "পরামর্শ" },
            message = msg,
            rating = (doc.get("rating") as? Number)?.toInt() ?: 0,
            status = doc.getString("status").orEmpty().ifBlank { "new" },
            teacherReply = doc.getString("teacherReply").orEmpty(),
            createdAtMillis = createdTs,
            isFromCloud = true
        )
    }
}

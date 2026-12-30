package com.example.data.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyCloudErrorBn(error: Throwable?): String {
    val msg = error?.message.orEmpty()
    return when {
        msg.contains("Quota exceeded", ignoreCase = true) ->
            "আজকের ক্লাউড সীমা শেষ হয়েছে। আগামীকাল আবার চেষ্টা করুন।"
        msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
            "অনুমতি নেই। অনুগ্রহ করে সঠিক Google অ্যাকাউন্টে সাইন ইন করুন।"
        msg.contains("UNAVAILABLE", ignoreCase = true) || msg.contains("network", ignoreCase = true) ->
            "ইন্টারনেট সংযোগ পাওয়া যায়নি। সংযোগ যাচাই করে আবার চেষ্টা করুন।"
        msg.isNotBlank() -> msg
        else -> "ক্লাউড সিঙ্কে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
    }
}

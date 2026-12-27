package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

/**
 * Supported Bangladesh SMS gateways that allow direct bKash recharge on their portal.
 * All requests strictly use HTTPS.
 */
enum class SmsGatewayProvider(
    val id: String,
    val labelBn: String,
    val shortName: String,
    val needsSenderId: Boolean,
    val portalUrl: String,
    val sendEndpoint: String,
    val balanceEndpoint: String
) {
    BULKSMSBD(
        id = "bulksmsbd",
        labelBn = "BulkSMSBD (বিকাশ রিচার্জ)",
        shortName = "BulkSMSBD",
        needsSenderId = true,
        portalUrl = "https://bulksmsbd.net",
        sendEndpoint = "https://bulksmsbd.net/api/smsapi",
        balanceEndpoint = "https://bulksmsbd.net/api/getBalanceApi"
    ),
    ALPHA_SMS(
        id = "alpha_sms",
        labelBn = "Alpha SMS / sms.net.bd (বিকাশ রিচার্জ)",
        shortName = "Alpha SMS",
        needsSenderId = false,
        portalUrl = "https://www.sms.net.bd",
        sendEndpoint = "https://api.sms.net.bd/sendsms",
        balanceEndpoint = "https://api.sms.net.bd/user/balance/"
    ),
    GREENWEB(
        id = "greenweb",
        labelBn = "Greenweb SMS BD (বিকাশ রিচার্জ)",
        shortName = "Greenweb",
        needsSenderId = false,
        portalUrl = "https://greenweb.com.bd",
        sendEndpoint = "https://api.greenweb.com.bd/api.php?json",
        balanceEndpoint = "https://api.greenweb.com.bd/g_api.php?balance&json"
    );

    companion object {
        fun fromId(id: String?): SmsGatewayProvider =
            entries.firstOrNull { it.id == id } ?: BULKSMSBD
    }
}

data class SmsGatewayConfig(
    val provider: SmsGatewayProvider = SmsGatewayProvider.BULKSMSBD,
    val apiKey: String = "",
    val senderId: String = "",
    val lastBalanceText: String = "",
    val lastBalanceUpdatedMillis: Long = 0L
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && (!provider.needsSenderId || senderId.isNotBlank())
}

data class SmsSendResult(
    val success: Boolean,
    val recipientCount: Int,
    val messageBn: String
)

data class SmsBalanceResult(
    val success: Boolean,
    val balanceDisplay: String,
    val messageBn: String
)

object SmsGatewayManager {
    private const val PREFS_NAME = "cbs_physics_sms_gateway_prefs"
    private const val KEY_PROVIDER = "provider_id"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_SENDER_ID = "sender_id"
    private const val KEY_LAST_BALANCE = "last_balance"
    private const val KEY_LAST_BALANCE_AT = "last_balance_at"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(context: Context): SmsGatewayConfig {
        val p = prefs(context)
        return SmsGatewayConfig(
            provider = SmsGatewayProvider.fromId(p.getString(KEY_PROVIDER, null)),
            apiKey = p.getString(KEY_API_KEY, "").orEmpty().trim(),
            senderId = p.getString(KEY_SENDER_ID, "").orEmpty().trim(),
            lastBalanceText = p.getString(KEY_LAST_BALANCE, "").orEmpty(),
            lastBalanceUpdatedMillis = p.getLong(KEY_LAST_BALANCE_AT, 0L)
        )
    }

    fun saveConfig(
        context: Context,
        provider: SmsGatewayProvider,
        apiKey: String,
        senderId: String
    ): Result<SmsGatewayConfig> {
        val cleanKey = apiKey.trim()
        val cleanSender = senderId.trim()
        if (cleanKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("অনুগ্রহ করে API Key লিখুন।"))
        }
        if (provider.needsSenderId && cleanSender.isEmpty()) {
            return Result.failure(IllegalArgumentException("BulkSMSBD-এর জন্য Sender ID দেওয়া প্রয়োজন।"))
        }
        val prev = loadConfig(context)
        val sameCredentials = prev.provider == provider && prev.apiKey == cleanKey
        val editor = prefs(context).edit()
            .putString(KEY_PROVIDER, provider.id)
            .putString(KEY_API_KEY, cleanKey)
            .putString(KEY_SENDER_ID, cleanSender)
        if (!sameCredentials) {
            editor.remove(KEY_LAST_BALANCE).remove(KEY_LAST_BALANCE_AT)
        }
        editor.apply()
        return Result.success(loadConfig(context))
    }

    fun clearConfig(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun saveLastBalance(context: Context, balanceDisplay: String) {
        prefs(context).edit()
            .putString(KEY_LAST_BALANCE, balanceDisplay)
            .putLong(KEY_LAST_BALANCE_AT, System.currentTimeMillis())
            .apply()
    }

    fun openProviderPortal(context: Context, provider: SmsGatewayProvider): Boolean {
        val parsed = runCatching { Uri.parse(provider.portalUrl) }.getOrNull() ?: return false
        if (parsed.scheme?.lowercase() != "https") return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Normalizes Bangladeshi mobile numbers into 8801XXXXXXXXX format.
     */
    fun normalizeBdNumbers(rawPhones: List<String>): List<String> {
        return rawPhones.mapNotNull { raw ->
            val digits = normalizeBengaliDigitsToAscii(raw).filter { it.isDigit() }
            when {
                digits.startsWith("8801") && digits.length == 13 -> digits
                digits.startsWith("01") && digits.length == 11 -> "88$digits"
                digits.startsWith("1") && digits.length == 10 -> "880$digits"
                digits.length in 10..15 -> digits
                else -> null
            }
        }.distinct()
    }

    private fun encodeForm(params: Map<String, String>): String =
        params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }

    private fun postFormHttps(urlString: String, params: Map<String, String>): Result<Pair<Int, String>> =
        runCatching {
            val url = URL(urlString)
            require(url.protocol.equals("https", ignoreCase = true)) { "নিরাপদ HTTPS সংযোগ প্রয়োজন" }
            val conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(encodeForm(params))
                    writer.flush()
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                code to body
            } finally {
                conn.disconnect()
            }
        }

    private fun getHttps(urlString: String): Result<Pair<Int, String>> =
        runCatching {
            val url = URL(urlString)
            require(url.protocol.equals("https", ignoreCase = true)) { "নিরাপদ HTTPS সংযোগ প্রয়োজন" }
            val conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                code to body
            } finally {
                conn.disconnect()
            }
        }

    suspend fun fetchBalance(
        context: Context,
        config: SmsGatewayConfig
    ): SmsBalanceResult = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            return@withContext SmsBalanceResult(false, "", "আগে API Key সেট করুন।")
        }

        val responseResult = when (config.provider) {
            SmsGatewayProvider.BULKSMSBD -> postFormHttps(
                config.provider.balanceEndpoint,
                mapOf("api_key" to config.apiKey)
            )
            SmsGatewayProvider.ALPHA_SMS -> getHttps(
                "${config.provider.balanceEndpoint}?api_key=${URLEncoder.encode(config.apiKey, "UTF-8")}"
            )
            SmsGatewayProvider.GREENWEB -> postFormHttps(
                config.provider.balanceEndpoint,
                mapOf("token" to config.apiKey)
            )
        }

        val (httpCode, body) = responseResult.getOrElse {
            return@withContext SmsBalanceResult(
                false,
                "",
                "ইন্টারনেট বা সার্ভারের সাথে সংযোগ করা যায়নি। আবার চেষ্টা করুন।"
            )
        }

        if (httpCode !in 200..299 || body.isBlank()) {
            return@withContext SmsBalanceResult(
                false,
                "",
                "ব্যালেন্স যাচাই করা যায়নি (HTTP $httpCode)।"
            )
        }

        parseBalanceResponse(context, config.provider, body)
    }

    private fun parseBalanceResponse(
        context: Context,
        provider: SmsGatewayProvider,
        body: String
    ): SmsBalanceResult {
        val trimmed = body.trim()
        return runCatching {
            when (provider) {
                SmsGatewayProvider.BULKSMSBD -> {
                    val json = JSONObject(trimmed)
                    val code = json.optInt("response_code", -1)
                    if (json.has("balance") && (code == -1 || code == 202 || code == 200)) {
                        val bal = json.optString("balance").trim()
                        val display = "৳${bal.toBengaliDigits()}"
                        saveLastBalance(context, display)
                        SmsBalanceResult(true, display, "ব্যালেন্স: $display")
                    } else {
                        val err = mapBulkSmsBdError(code, json.optString("error_message"))
                        SmsBalanceResult(false, "", err)
                    }
                }
                SmsGatewayProvider.ALPHA_SMS -> {
                    val json = JSONObject(trimmed)
                    val errorCode = json.optInt("error", -1)
                    if (errorCode == 0) {
                        val bal = json.optJSONObject("data")?.optString("balance").orEmpty().trim()
                        val display = "৳${bal.toBengaliDigits()}"
                        saveLastBalance(context, display)
                        SmsBalanceResult(true, display, "ব্যালেন্স: $display")
                    } else {
                        val msg = json.optString("msg").ifBlank { "ব্যালেন্স পাওয়া যায়নি" }
                        SmsBalanceResult(false, "", msg)
                    }
                }
                SmsGatewayProvider.GREENWEB -> {
                    val displayRaw = if (trimmed.startsWith("{")) {
                        val json = JSONObject(trimmed)
                        json.optString("balance").ifBlank { json.optString("response") }.trim()
                    } else if (trimmed.startsWith("[")) {
                        val arr = JSONArray(trimmed)
                        arr.optJSONObject(0)?.optString("balance").orEmpty().trim()
                    } else {
                        trimmed
                    }
                    val numeric = displayRaw.filter { it.isDigit() || it == '.' || it == '-' }
                    if (numeric.isNotBlank() && numeric.toDoubleOrNull() != null) {
                        val display = "৳${numeric.toBengaliDigits()}"
                        saveLastBalance(context, display)
                        SmsBalanceResult(true, display, "ব্যালেন্স: $display")
                    } else {
                        SmsBalanceResult(
                            false,
                            "",
                            displayRaw.take(120).ifBlank { "টোকেন সঠিক নয় বা ব্যালেন্স পাওয়া যায়নি।" }
                        )
                    }
                }
            }
        }.getOrElse {
            SmsBalanceResult(false, "", "গেটওয়ে রেসপন্স পড়া যায়নি। API Key যাচাই করুন।")
        }
    }

    suspend fun sendSms(
        context: Context,
        config: SmsGatewayConfig,
        rawPhones: List<String>,
        message: String
    ): SmsSendResult = withContext(Dispatchers.IO) {
        val cleanMsg = message.trim()
        if (!config.isConfigured) {
            return@withContext SmsSendResult(false, 0, "আগে SMS গেটওয়ে সেটআপ করুন।")
        }
        if (cleanMsg.isEmpty()) {
            return@withContext SmsSendResult(false, 0, "অনুগ্রহ করে বার্তা লিখুন।")
        }
        val phones = normalizeBdNumbers(rawPhones)
        if (phones.isEmpty()) {
            return@withContext SmsSendResult(false, 0, "সঠিক কোনো মোবাইল নম্বর পাওয়া যায়নি।")
        }

        val joinedNumbers = phones.joinToString(",")
        val params = when (config.provider) {
            SmsGatewayProvider.BULKSMSBD -> buildMap {
                put("api_key", config.apiKey)
                put("type", "text")
                put("number", joinedNumbers)
                put("senderid", config.senderId)
                put("message", cleanMsg)
            }
            SmsGatewayProvider.ALPHA_SMS -> buildMap {
                put("api_key", config.apiKey)
                put("msg", cleanMsg)
                put("to", joinedNumbers)
                if (config.senderId.isNotBlank()) {
                    put("sender_id", config.senderId)
                }
            }
            SmsGatewayProvider.GREENWEB -> mapOf(
                "token" to config.apiKey,
                "to" to joinedNumbers,
                "message" to cleanMsg
            )
        }

        val responseResult = postFormHttps(config.provider.sendEndpoint, params)
        val (httpCode, body) = responseResult.getOrElse {
            return@withContext SmsSendResult(
                false,
                phones.size,
                "ইন্টারনেট বা SMS সার্ভারে সংযোগ করা যায়নি। আবার চেষ্টা করুন।"
            )
        }

        if (httpCode !in 200..299 || body.isBlank()) {
            return@withContext SmsSendResult(
                false,
                phones.size,
                "SMS পাঠানো যায়নি (HTTP $httpCode)।"
            )
        }

        parseSendResponse(config.provider, body, phones.size)
    }

    private fun parseSendResponse(
        provider: SmsGatewayProvider,
        body: String,
        count: Int
    ): SmsSendResult {
        val trimmed = body.trim()
        return runCatching {
            when (provider) {
                SmsGatewayProvider.BULKSMSBD -> {
                    val json = JSONObject(trimmed)
                    val code = json.optInt("response_code", -1)
                    if (code == 202) {
                        SmsSendResult(
                            true,
                            count,
                            "${count.toBengaliDigits()}টি নম্বরে SMS সফলভাবে পাঠানো হয়েছে!"
                        )
                    } else {
                        SmsSendResult(
                            false,
                            count,
                            mapBulkSmsBdError(code, json.optString("error_message"))
                        )
                    }
                }
                SmsGatewayProvider.ALPHA_SMS -> {
                    val json = JSONObject(trimmed)
                    val errorCode = json.optInt("error", -1)
                    if (errorCode == 0) {
                        SmsSendResult(
                            true,
                            count,
                            "${count.toBengaliDigits()}টি নম্বরে SMS সফলভাবে পাঠানো হয়েছে!"
                        )
                    } else {
                        val msg = json.optString("msg").ifBlank { "SMS পাঠানো যায়নি (কোড $errorCode)" }
                        SmsSendResult(false, count, msg)
                    }
                }
                SmsGatewayProvider.GREENWEB -> {
                    if (trimmed.startsWith("[")) {
                        val arr = JSONArray(trimmed)
                        var sentCount = 0
                        var lastError = ""
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val status = obj.optString("status").uppercase()
                            if (status == "SENT" || status == "OK" || status.contains("SUCCESS")) {
                                sentCount++
                            } else {
                                lastError = obj.optString("statusmsg").ifBlank { status }
                            }
                        }
                        if (sentCount > 0) {
                            SmsSendResult(
                                true,
                                sentCount,
                                "${sentCount.toBengaliDigits()}টি নম্বরে SMS সফলভাবে পাঠানো হয়েছে!"
                            )
                        } else {
                            SmsSendResult(
                                false,
                                count,
                                lastError.ifBlank { "Greenweb দিয়ে SMS পাঠানো যায়নি।" }
                            )
                        }
                    } else if (trimmed.contains("Ok", ignoreCase = true)) {
                        SmsSendResult(
                            true,
                            count,
                            "${count.toBengaliDigits()}টি নম্বরে SMS সফলভাবে পাঠানো হয়েছে!"
                        )
                    } else {
                        SmsSendResult(false, count, trimmed.take(140))
                    }
                }
            }
        }.getOrElse {
            SmsSendResult(false, count, "SMS গেটওয়ের উত্তর পড়া যায়নি।")
        }
    }

    private fun mapBulkSmsBdError(code: Int, rawMessage: String): String = when (code) {
        1002 -> "Sender ID সঠিক নয় বা নিষ্ক্রিয়।"
        1003 -> "প্রয়োজনীয় তথ্য অনুপস্থিত।"
        1007 -> "আপনার SMS ব্যালেন্স পর্যাপ্ত নয়। বিকাশে রিচার্জ করুন।"
        1011 -> "API Key সঠিক নয়।"
        1012 -> "Masking SMS বার্তায় ফরম্যাট সমস্যা রয়েছে।"
        1013 -> "Sender ID-এর জন্য গেটওয়ে পাওয়া যায়নি।"
        1032 -> "IP হোয়াইটলিস্ট করা নেই। BulkSMSBD প্যানেলে চেক করুন।"
        else -> rawMessage.takeIf { it.isNotBlank() && it != "null" }
            ?: "SMS গেটওয়ে ত্রুটি (কোড: $code)।"
    }
}

package com.example.util

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.Settings
import com.example.data.local.PathshalaDatabase
import com.example.ui.PathshalaUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

enum class AutoBackupInterval(
    val key: String,
    val labelBn: String,
    val periodMillis: Long
) {
    ON_CHANGE_ONLY("change_only", "প্রতি পরিবর্তনে", 0L),
    EVERY_6_HOURS("6h", "প্রতি ৬ ঘণ্টায়", 6L * 60L * 60L * 1000L),
    DAILY("24h", "প্রতিদিন", 24L * 60L * 60L * 1000L);

    companion object {
        fun fromKey(key: String?): AutoBackupInterval =
            entries.firstOrNull { it.key == key } ?: DAILY
    }
}

data class AutoBackupState(
    val enabled: Boolean = true,
    val interval: AutoBackupInterval = AutoBackupInterval.DAILY,
    val folderTreeUri: String = "",
    val appsScriptUrl: String = "",
    val lastBackupAtMillis: Long = 0L,
    val lastBackupStatus: String = "",
    val lastBackupSuccess: Boolean = false
) {
    val hasFolderTarget: Boolean get() = folderTreeUri.isNotBlank()
    val hasDriveScriptTarget: Boolean get() = appsScriptUrl.isNotBlank()
    val hasAnyAutoTarget: Boolean get() = hasFolderTarget || hasDriveScriptTarget
}

data class AutoBackupRunResult(
    val success: Boolean,
    val messageBn: String,
    val skippedUnchanged: Boolean = false
)

/**
 * Coordinates automatic backups to:
 * 1) A user-selected persistent SAF folder (e.g., Google Drive / local backup folder)
 * 2) A user-owned Google Apps Script Web App URL (direct HTTPS auto-upload to Google Drive)
 *
 * Also pairs with properly configured Android System Auto Backup (backup_rules.xml /
 * data_extraction_rules.xml) for zero-setup Google Drive backup of pathshala_db.
 */
object AutoBackupManager {
    private const val PREFS_NAME = "cbs_physics_auto_backup_prefs"
    private const val KEY_ENABLED = "auto_backup_enabled"
    private const val KEY_INTERVAL = "auto_backup_interval"
    private const val KEY_TREE_URI = "backup_tree_uri"
    private const val KEY_SCRIPT_URL = "apps_script_url"
    private const val KEY_LAST_AT = "last_backup_at"
    private const val KEY_LAST_STATUS = "last_backup_status"
    private const val KEY_LAST_SUCCESS = "last_backup_success"
    private const val KEY_LAST_HASH = "last_backup_hash"

    const val JOB_ID_PERIODIC = 4201
    const val JOB_ID_ONESHOT = 4202

    private const val BACKUP_FILE_NAME = "cbs_physics_auto_backup.json"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val MAX_REDIRECTS = 3

    val APPS_SCRIPT_TEMPLATE: String = """
        function getBackupFile_() {
          var folderName = 'CBS Physics Backups';
          var fileName = 'cbs_physics_auto_backup.json';
          var folders = DriveApp.getFoldersByName(folderName);
          var folder = folders.hasNext() ? folders.next() : DriveApp.createFolder(folderName);
          var files = folder.getFilesByName(fileName);
          return { folder: folder, file: files.hasNext() ? files.next() : null, fileName: fileName };
        }

        function doPost(e) {
          var body = JSON.parse(e.postData.contents || '{}');
          var content = JSON.stringify(body.data || body, null, 2);
          var info = getBackupFile_();
          if (info.file) {
            info.file.setContent(content);
          } else {
            info.folder.createFile(info.fileName, content, MimeType.PLAIN_TEXT);
          }
          return ContentService.createTextOutput(JSON.stringify({ ok: true }))
            .setMimeType(ContentService.MimeType.JSON);
        }

        function doGet(e) {
          var info = getBackupFile_();
          var text = info.file ? info.file.getBlob().getDataAsString() : '{}';
          return ContentService.createTextOutput(text)
            .setMimeType(ContentService.MimeType.JSON);
        }
    """.trimIndent()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(context: Context): AutoBackupState {
        val p = prefs(context)
        return AutoBackupState(
            enabled = p.getBoolean(KEY_ENABLED, true),
            interval = AutoBackupInterval.fromKey(p.getString(KEY_INTERVAL, null)),
            folderTreeUri = p.getString(KEY_TREE_URI, "").orEmpty(),
            appsScriptUrl = p.getString(KEY_SCRIPT_URL, "").orEmpty(),
            lastBackupAtMillis = p.getLong(KEY_LAST_AT, 0L),
            lastBackupStatus = p.getString(KEY_LAST_STATUS, "").orEmpty(),
            lastBackupSuccess = p.getBoolean(KEY_LAST_SUCCESS, false)
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            schedulePeriodicBackup(context)
        } else {
            cancelBackgroundBackups(context)
        }
    }

    fun setInterval(context: Context, interval: AutoBackupInterval) {
        prefs(context).edit().putString(KEY_INTERVAL, interval.key).apply()
        schedulePeriodicBackup(context)
    }

    fun saveFolderTreeUri(context: Context, uri: Uri?) {
        val edit = prefs(context).edit()
        if (uri == null) {
            edit.remove(KEY_TREE_URI)
        } else {
            edit.putString(KEY_TREE_URI, uri.toString())
            edit.putBoolean(KEY_ENABLED, true)
        }
        edit.remove(KEY_LAST_HASH).apply()
        schedulePeriodicBackup(context)
    }

    fun isValidHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) return false
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        val host = parsed.host?.lowercase().orEmpty()
        if (scheme != "https" || !host.contains('.')) return false
        // Reject obvious local loopback addresses
        if (host == "localhost" || host == "127.0.0.1" || host.startsWith("10.") || host.startsWith("192.168.")) {
            return false
        }
        return true
    }

    fun saveAppsScriptUrl(context: Context, rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        val edit = prefs(context).edit()
        if (trimmed.isEmpty()) {
            edit.remove(KEY_SCRIPT_URL).remove(KEY_LAST_HASH).apply()
            schedulePeriodicBackup(context)
            return Result.success("")
        }
        if (!isValidHttpsUrl(trimmed)) {
            return Result.failure(
                IllegalArgumentException("সঠিক https:// Google Apps Script লিংক দিন।")
            )
        }
        edit.putString(KEY_SCRIPT_URL, trimmed)
            .putBoolean(KEY_ENABLED, true)
            .remove(KEY_LAST_HASH)
            .apply()
        schedulePeriodicBackup(context)
        return Result.success(trimmed)
    }

    suspend fun buildBackupJsonFromDatabase(context: Context): String = withContext(Dispatchers.IO) {
        val dao = PathshalaDatabase.getInstance(context.applicationContext).pathshalaDao()
        val snapshot = PathshalaUiState(
            students = dao.observeAllStudents().first(),
            attendance = dao.observeAllAttendance().first(),
            results = dao.observeAllResults().first(),
            payments = dao.observeAllPayments().first(),
            applications = dao.observeAllApplications().first(),
            examSchedules = dao.observeAllExamSchedules().first(),
            classRoutines = dao.observeAllClassRoutines().first(),
            customClasses = CustomClassesStore.load(context.applicationContext),
            isLoaded = true
        )
        ExportGenerator.buildFullBackupJson(snapshot, includeTimestamp = false)
    }

    fun schedulePeriodicBackup(context: Context) {
        val appContext = context.applicationContext
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return
        val state = loadState(appContext)
        if (!state.enabled || !state.hasAnyAutoTarget || state.interval.periodMillis <= 0L) {
            scheduler.cancel(JOB_ID_PERIODIC)
            return
        }
        val component = ComponentName(appContext, AutoBackupJobService::class.java)
        val requiredNetwork = if (state.hasDriveScriptTarget) {
            JobInfo.NETWORK_TYPE_ANY
        } else {
            JobInfo.NETWORK_TYPE_NONE
        }
        val job = JobInfo.Builder(JOB_ID_PERIODIC, component)
            .setPeriodic(state.interval.periodMillis)
            .setRequiredNetworkType(requiredNetwork)
            .setPersisted(true)
            .build()
        runCatching { scheduler.schedule(job) }
    }

    fun enqueueOneShotBackup(context: Context, delayMillis: Long = 2_000L) {
        val appContext = context.applicationContext
        val state = loadState(appContext)
        if (!state.enabled || !state.hasAnyAutoTarget) return
        val scheduler = appContext.getSystemService(JobScheduler::class.java) ?: return
        val component = ComponentName(appContext, AutoBackupJobService::class.java)
        val requiredNetwork = if (state.hasDriveScriptTarget) {
            JobInfo.NETWORK_TYPE_ANY
        } else {
            JobInfo.NETWORK_TYPE_NONE
        }
        val job = JobInfo.Builder(JOB_ID_ONESHOT, component)
            .setMinimumLatency(delayMillis.coerceAtLeast(0L))
            .setOverrideDeadline((delayMillis + 60_000L).coerceAtLeast(60_000L))
            .setRequiredNetworkType(requiredNetwork)
            .setPersisted(true)
            .build()
        runCatching { scheduler.schedule(job) }
    }

    fun cancelBackgroundBackups(context: Context) {
        val scheduler = context.applicationContext.getSystemService(JobScheduler::class.java) ?: return
        scheduler.cancel(JOB_ID_PERIODIC)
        scheduler.cancel(JOB_ID_ONESHOT)
    }

    private fun recordStatus(context: Context, success: Boolean, messageBn: String, hash: String?) {
        val edit = prefs(context).edit()
            .putBoolean(KEY_LAST_SUCCESS, success)
            .putString(KEY_LAST_STATUS, messageBn)
        if (success) {
            edit.putLong(KEY_LAST_AT, System.currentTimeMillis())
            if (!hash.isNullOrBlank()) edit.putString(KEY_LAST_HASH, hash)
        }
        edit.apply()
    }

    fun formatTimestampBn(millis: Long): String {
        if (millis <= 0L) return "এখনও হয়নি"
        val fmt = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US)
        return fmt.format(Date(millis)).toBengaliDigits()
    }

    private fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun openAndroidBackupSettings(context: Context) {
        val intents = listOf(
            Intent("android.settings.BACKUP_SETTINGS"),
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in intents) {
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return
            }
        }
    }

    fun openAppsScriptPortal(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://script.google.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        runCatching { context.startActivity(intent) }
    }

    suspend fun runAutoBackup(
        context: Context,
        jsonContent: String,
        force: Boolean
    ): AutoBackupRunResult = withContext(Dispatchers.IO) {
        val state = loadState(context)
        if (!force && !state.enabled) {
            return@withContext AutoBackupRunResult(false, "অটো ব্যাকআপ বন্ধ আছে", skippedUnchanged = true)
        }
        if (!state.hasAnyAutoTarget) {
            return@withContext AutoBackupRunResult(false, "অটো ব্যাকআপের জন্য ফোল্ডার বা Drive স্ক্রিপ্ট লিংক সেট করুন।")
        }

        val currentHash = sha256Hex(jsonContent)
        val prevHash = prefs(context).getString(KEY_LAST_HASH, null)
        if (!force && prevHash == currentHash) {
            return@withContext AutoBackupRunResult(true, "তথ্য ইতিমধ্যে ব্যাকআপ করা আছে", skippedUnchanged = true)
        }

        val successes = mutableListOf<String>()
        val errors = mutableListOf<String>()

        if (state.hasFolderTarget) {
            val treeUri = runCatching { Uri.parse(state.folderTreeUri) }.getOrNull()
            if (treeUri != null) {
                writeBackupToTree(context, treeUri, jsonContent)
                    .onSuccess { successes.add("ফোল্ডার") }
                    .onFailure { errors.add("ফোল্ডারে লেখা যায়নি") }
            }
        }

        if (state.hasDriveScriptTarget) {
            uploadToAppsScript(state.appsScriptUrl, jsonContent)
                .onSuccess { successes.add("Google Drive") }
                .onFailure { err ->
                    errors.add(err.message ?: "Google Drive-এ পাঠানো যায়নি")
                }
        }

        val allOk = errors.isEmpty() && successes.isNotEmpty()
        val statusMsg = when {
            allOk -> "${successes.joinToString(" ও ")}-এ অটো ব্যাকআপ সফল হয়েছে"
            successes.isNotEmpty() -> "${successes.joinToString()} সফল, তবে ${errors.joinToString()}"
            else -> errors.joinToString(" • ").ifBlank { "অটো ব্যাকআপ ব্যর্থ হয়েছে" }
        }

        recordStatus(
            context = context,
            success = allOk,
            messageBn = statusMsg,
            hash = if (allOk) currentHash else null
        )

        AutoBackupRunResult(success = allOk || successes.isNotEmpty(), messageBn = statusMsg)
    }

    private fun writeBackupToTree(
        context: Context,
        treeUri: Uri,
        jsonContent: String
    ): Result<Unit> = runCatching {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

        var existingDocUri: Uri? = null
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0)
                val name = cursor.getString(1)
                if (name == BACKUP_FILE_NAME) {
                    existingDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    break
                }
            }
        }

        val targetUri = existingDocUri ?: DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            "application/json",
            BACKUP_FILE_NAME
        ) ?: error("ব্যাকআপ ফাইল তৈরি করা যায়নি")

        resolver.openOutputStream(targetUri, "wt")?.use { out ->
            out.write(jsonContent.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("ব্যাকআপ ফাইল খোলা যায়নি")
        Unit
    }

    private fun uploadToAppsScript(rawUrl: String, jsonContent: String): Result<Unit> = runCatching {
        require(isValidHttpsUrl(rawUrl)) { "অবৈধ HTTPS লিংক" }
        val payload = JSONObject().apply {
            put("app", "CBS Physics")
            put("fileName", BACKUP_FILE_NAME)
            put("updatedAt", DateHelper.todayIso())
            put("data", JSONObject(jsonContent))
        }.toString()

        var currentUrl = rawUrl.trim()
        var usePost = true

        for (hop in 0..MAX_REDIRECTS) {
            val url = URL(currentUrl)
            require(url.protocol.equals("https", ignoreCase = true)) { "নিরাপদ HTTPS সংযোগ প্রয়োজন" }
            val conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = if (usePost) "POST" else "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json, text/plain, */*")
                if (usePost) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }
            try {
                if (usePost) {
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(payload)
                        writer.flush()
                    }
                }
                val code = conn.responseCode
                if (code in 301..303 || code == 307 || code == 308) {
                    val loc = conn.getHeaderField("Location").orEmpty()
                    if (!isValidHttpsUrl(loc)) {
                        error("Google Drive লিংকে নিরাপদ রিডাইরেক্ট পাওয়া যায়নি")
                    }
                    currentUrl = loc
                    if (code in 301..303) usePost = false
                    continue
                }
                if (code in 200..299) {
                    return@runCatching Unit
                }
                error("Google Drive সার্ভার ত্রুটি (HTTP $code)")
            } finally {
                conn.disconnect()
            }
        }
        error("অতিরিক্ত রিডাইরেক্ট হয়েছে")
    }

    suspend fun fetchLatestFromAppsScript(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(isValidHttpsUrl(rawUrl)) { "সঠিক https:// Apps Script লিংক দিন।" }
            var currentUrl = rawUrl.trim()
            for (hop in 0..MAX_REDIRECTS) {
                val url = URL(currentUrl)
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
                    if (code in 301..303 || code == 307 || code == 308) {
                        val loc = conn.getHeaderField("Location").orEmpty()
                        if (!isValidHttpsUrl(loc)) error("নিরাপদ HTTPS রিডাইরেক্ট পাওয়া যায়নি")
                        currentUrl = loc
                        continue
                    }
                    if (code in 200..299) {
                        val text = conn.inputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        if (text.isBlank()) error("Google Drive-এ এখনও কোনো ব্যাকআপ পাওয়া যায়নি")
                        return@runCatching text
                    }
                    error("Google Drive থেকে তথ্য আনা যায়নি (HTTP $code)")
                } finally {
                    conn.disconnect()
                }
            }
            error("অতিরিক্ত রিডাইরেক্ট হয়েছে")
        }
    }
}

package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.data.local.StudentEntity
import com.example.util.DateHelper
import com.example.util.GoogleSheetResultParser
import com.example.util.PdfTextTableExtractor
import com.example.util.normalizeBengaliDigitsToAscii
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ResultPhotoScanner"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION = 1600
private const val MAX_JPEG_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ScannedResultEntry(
    val matchedStudentId: Long?,
    val rawStudentName: String,
    val rawRollNumber: String,
    val rawClassName: String,
    val subject: String,
    val obtainedMarks: Double,
    val fullMarks: Double,
    val remarks: String = "",
    val rawPhone: String = "",
    val columnKey: Int = 0
)

data class ScannedResultSheet(
    val examName: String,
    val examDate: String,
    val entries: List<ScannedResultEntry>,
    val summaryNote: String = ""
)

sealed interface ScanPhotoResult {
    data class Success(val sheet: ScannedResultSheet) : ScanPhotoResult
    data class Error(val messageBn: String) : ScanPhotoResult
}

object ResultPhotoScanner {
    private val entrySchema = Schema.obj(
        properties = mapOf(
            "matchedStudentId" to Schema.integer(
                description = "Exact numeric id from the provided student list, or 0 if no clear match"
            ),
            "studentName" to Schema.string(
                description = "Student name as seen in the image (Bengali or English)"
            ),
            "rollNumber" to Schema.string(
                description = "Roll number as seen in the image (digits only if possible)"
            ),
            "className" to Schema.string(
                description = "Class/grade name if shown in the image, else empty string"
            ),
            "subject" to Schema.string(
                description = "Subject name (prefer Bengali, e.g. পদার্থবিজ্ঞান, গণিত, বাংলা, ইংরেজি, রসায়ন)"
            ),
            "obtainedMarks" to Schema.double(
                description = "Marks obtained by the student"
            ),
            "fullMarks" to Schema.double(
                description = "Total/full marks for the exam/subject (use 100 if not shown)"
            ),
            "remarks" to Schema.string(
                description = "Optional short remark if written on the sheet, else empty string"
            )
        ),
        optionalProperties = listOf("className", "remarks")
    )

    private val sheetSchema = Schema.obj(
        properties = mapOf(
            "examName" to Schema.string(
                description = "Exam title/name shown on the sheet, or empty string if absent"
            ),
            "examDate" to Schema.string(
                description = "Exam date in YYYY-MM-DD format if clearly readable, else empty string"
            ),
            "summaryNote" to Schema.string(
                description = "Short Bengali summary of what was read from the photo"
            ),
            "entries" to Schema.array(
                items = entrySchema,
                description = "List of every student result row/mark found in the image"
            )
        ),
        optionalProperties = listOf("examName", "examDate", "summaryNote")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sheetSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val maxSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > MAX_IMAGE_DIMENSION * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@withContext null

            // Apply EXIF rotation so sideways camera photos are upright for OCR
            val rotationDegrees = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val exif = ExifInterface(input)
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)

            val scaledMax = max(bitmap.width, bitmap.height)
            val scale = if (scaledMax > MAX_IMAGE_DIMENSION) {
                MAX_IMAGE_DIMENSION.toFloat() / scaledMax.toFloat()
            } else 1f

            if (rotationDegrees != 0f || scale < 1f) {
                val matrix = Matrix().apply {
                    if (scale < 1f) postScale(scale, scale)
                    if (rotationDegrees != 0f) postRotate(rotationDegrees)
                }
                val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                if (transformed !== bitmap) {
                    bitmap.recycle()
                    bitmap = transformed
                }
            }

            // Ensure JPEG payload stays safely below 20MB limit
            val checkStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, checkStream)
            if (checkStream.size() > MAX_JPEG_BYTES) {
                val shrink = 0.6f
                val smaller = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * shrink).roundToInt().coerceAtLeast(1),
                    (bitmap.height * shrink).roundToInt().coerceAtLeast(1),
                    true
                )
                if (smaller !== bitmap) {
                    bitmap.recycle()
                    bitmap = smaller
                }
            }
            bitmap
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode photo from uri=$uri", e)
            null
        }
    }

    suspend fun scanResultPhoto(
        bitmap: Bitmap,
        students: List<StudentEntity>,
        defaultExamName: String,
        defaultSubject: String,
        defaultFullMarks: Double,
        defaultDateIso: String = DateHelper.todayIso()
    ): ScanPhotoResult {
        return try {
            val rosterText = buildRosterForPrompt(students)
            val promptText = buildString {
                appendLine("You are an accurate academic marksheet / exam result sheet reader for a Bangladeshi coaching center (CBS Physics).")
                appendLine("Carefully read ALL student marks visible in the attached image (printed table, handwritten sheet, notebook page, single student marksheet, or exam paper cover).")
                appendLine("Handle both Bengali digits (০-৯) and English digits (0-9). Always output numeric marks as standard numbers.")
                appendLine("Defaults if not explicitly shown on the image:")
                appendLine("- examName: \"$defaultExamName\"")
                appendLine("- subject: \"$defaultSubject\"")
                appendLine("- fullMarks: $defaultFullMarks")
                appendLine("- examDate: \"$defaultDateIso\"")
                appendLine()
                appendLine("Registered Students List (match each extracted row to the best matching id, or 0 if unsure):")
                if (rosterText.isBlank()) {
                    appendLine("(No registered students yet)")
                } else {
                    appendLine(rosterText)
                }
                appendLine()
                appendLine("Rules:")
                appendLine("1. Extract every legible student result row. Do NOT invent or guess rows that are not visible in the image.")
                appendLine("2. If a single exam paper belongs to one student with multiple subjects/questions breakdown, output each subject row (or total row if only one exam score is shown).")
                appendLine("3. For matchedStudentId, match by roll + class, student name (Bengali or transliterated English), CBS-XXXX id, or phone number from the list above.")
                appendLine("4. If the image contains no exam marks at all, return an empty entries array and explain briefly in Bengali inside summaryNote.")
                appendLine("5. Write summaryNote in short, clear Bengali.")
            }

            val inputContent = content {
                image(bitmap)
                text(promptText)
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return ScanPhotoResult.Error("ছবি থেকে কোনো তথ্য পড়া যায়নি। আরও পরিষ্কার ছবি দিয়ে আবার চেষ্টা করুন।")
            }

            val sheet = parseScannedSheetJson(
                jsonString = jsonString,
                students = students,
                defaultExamName = defaultExamName,
                defaultSubject = defaultSubject,
                defaultFullMarks = defaultFullMarks,
                defaultDateIso = defaultDateIso
            )
            ScanPhotoResult.Success(sheet)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Result photo scan timed out after fallback attempt", e)
            ScanPhotoResult.Error("ছবি বিশ্লেষণে বেশি সময় লাগছে। ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan result photo", e)
            val msg = e.localizedMessage.orEmpty()
            val friendly = when {
                msg.contains("app check", ignoreCase = true) || msg.contains("403") ->
                    "Firebase App Check যাচাই হয়নি (HTTP 403)। ইন্টারনেট সংযোগ পরীক্ষা করুন অথবা Google Sheet/CSV ফাইল সরাসরি আপলোড করুন।"
                msg.contains("quota", ignoreCase = true) || msg.contains("429") ->
                    "এই মুহূর্তে AI কোটা পূর্ণ রয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                else ->
                    "ছবি বিশ্লেষণ করা যায়নি: ${msg.ifBlank { "অজানা ত্রুটি" }}"
            }
            ScanPhotoResult.Error(friendly)
        }
    }

    suspend fun getPdfPageCount(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext 0
            renderer = PdfRenderer(pfd)
            renderer.pageCount
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read PDF page count for uri=$uri", e)
            0
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    suspend fun renderPdfPageBitmap(
        context: Context,
        uri: Uri,
        pageIndex: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var page: PdfRenderer.Page? = null
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext null
            renderer = PdfRenderer(pfd)
            if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
            page = renderer.openPage(pageIndex)

            val rawMax = max(page.width, page.height).coerceAtLeast(1)
            val scale = (MAX_IMAGE_DIMENSION.toFloat() / rawMax.toFloat()).coerceIn(1f, 2.5f)
            val targetW = (page.width * scale).roundToInt().coerceAtMost(MAX_IMAGE_DIMENSION).coerceAtLeast(1)
            val targetH = (page.height * scale).roundToInt().coerceAtMost(MAX_IMAGE_DIMENSION).coerceAtLeast(1)

            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } catch (e: Exception) {
            Log.e(TAG, "Failed to render PDF page=$pageIndex uri=$uri", e)
            null
        } finally {
            runCatching { page?.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    suspend fun scanResultPdf(
        context: Context,
        uri: Uri,
        students: List<StudentEntity>,
        defaultExamName: String,
        defaultSubject: String,
        defaultFullMarks: Double,
        defaultDateIso: String = DateHelper.todayIso(),
        maxPages: Int = 8,
        onProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> }
    ): ScanPhotoResult {
        return try {
            onProgress(1, 1)
            // First try fast offline text extraction for digital/spreadsheet PDFs (e.g., Google Sheets/Excel exports).
            // This reads every page/row accurately with zero App Check / network errors.
            val extractedTsv = PdfTextTableExtractor.extractTableTsv(context, uri)
            if (!extractedTsv.isNullOrBlank()) {
                val parsedRes = GoogleSheetResultParser.parseCsvAndMatch(
                    rawText = extractedTsv,
                    students = students,
                    defaultExamName = defaultExamName,
                    defaultSubject = defaultSubject,
                    defaultFullMarks = defaultFullMarks,
                    defaultDateIso = defaultDateIso
                )
                val parsed = parsedRes.getOrNull()
                if (parsed != null && parsed.rows.isNotEmpty()) {
                    val entries = parsed.rows.map { r ->
                        ScannedResultEntry(
                            matchedStudentId = r.matchedStudentId,
                            rawStudentName = r.rawName,
                            rawRollNumber = r.rawRoll,
                            rawClassName = r.rawClass,
                            subject = r.subject,
                            obtainedMarks = r.obtainedMarks,
                            fullMarks = r.fullMarks,
                            remarks = r.remarks,
                            rawPhone = r.rawPhone,
                            columnKey = r.columnKey
                        )
                    }
                    return ScanPhotoResult.Success(
                        ScannedResultSheet(
                            examName = parsed.detectedExamName.ifBlank { defaultExamName },
                            examDate = parsed.detectedDate.ifBlank { defaultDateIso },
                            entries = entries,
                            summaryNote = "ডিজিটাল PDF টেক্সট থেকে সরাসরি ${entries.size}টি নম্বর পড়া হয়েছে (${parsed.formatLabelBn})"
                        )
                    )
                }
            }

            // Fallback to Firebase AI vision for scanned / handwritten / image-only PDFs.
            val totalPagesInPdf = getPdfPageCount(context, uri)
            if (totalPagesInPdf <= 0) {
                return ScanPhotoResult.Error("PDF ফাইলটি খোলা যায়নি অথবা এতে কোনো পৃষ্ঠা নেই। সঠিক PDF নির্বাচন করুন।")
            }
            val pagesToProcess = totalPagesInPdf.coerceAtMost(maxPages)
            val rosterText = buildRosterForPrompt(students)
            val allEntries = mutableListOf<ScannedResultEntry>()
            val notes = mutableListOf<String>()
            var resolvedExamName = defaultExamName
            var resolvedExamDate = defaultDateIso

            for (pageIndex in 0 until pagesToProcess) {
                currentCoroutineContext().ensureActive()
                onProgress(pageIndex + 1, pagesToProcess)

                val pageBitmap = renderPdfPageBitmap(context, uri, pageIndex)
                if (pageBitmap == null) {
                    Log.w(TAG, "Skipping unreadable PDF page ${pageIndex + 1}")
                    continue
                }

                try {
                    val promptText = buildString {
                        appendLine("You are an accurate academic marksheet / exam result PDF table reader for a Bangladeshi coaching center (CBS Physics).")
                        appendLine("This is page ${pageIndex + 1} of $totalPagesInPdf from an uploaded PDF result sheet.")
                        appendLine("Carefully read EVERY student and EVERY subject mark shown on this page (tables, multi-column subject sheets, individual marksheets, or scanned pages).")
                        appendLine("IMPORTANT: If a table has multiple subjects as columns (e.g. পদার্থবিজ্ঞান, রসায়ন, গণিত, জীববিজ্ঞান, বাংলা, ইংরেজি, ICT), output a SEPARATE entry for EACH student + EACH subject with its obtained marks and full marks!")
                        appendLine("Handle both Bengali digits (০-৯) and English digits (0-9). Always output numeric marks as standard numbers.")
                        appendLine("Defaults if not explicitly shown on this page:")
                        appendLine("- examName: \"$resolvedExamName\"")
                        appendLine("- subject: \"$defaultSubject\"")
                        appendLine("- fullMarks: $defaultFullMarks")
                        appendLine("- examDate: \"$resolvedExamDate\"")
                        appendLine()
                        appendLine("Registered Students List (match each extracted row to the best matching id, or 0 if unsure):")
                        if (rosterText.isBlank()) {
                            appendLine("(No registered students yet)")
                        } else {
                            appendLine(rosterText)
                        }
                        appendLine()
                        appendLine("Rules:")
                        appendLine("1. Extract every legible student + subject mark cell. Skip total/percentage/GPA/merit-position summary columns; only output subject marks (or total only if no subject breakdown exists).")
                        appendLine("2. Do NOT invent or guess rows that are not present on the page.")
                        appendLine("3. Keep exact subject names (prefer Bengali when clear, e.g. পদার্থবিজ্ঞান, গণিত, রসায়ন, বাংলা, ইংরেজি, আইসিটি).")
                        appendLine("4. If a subject header specifies full marks like 'Physics (50)' or 'পূর্ণমান ৫০', use that fullMarks for all entries of that subject.")
                        appendLine("5. For matchedStudentId, match by roll + class, student name (Bengali or English), CBS-XXXX id, or phone number from the list above.")
                        appendLine("6. Write summaryNote in short, clear Bengali.")
                    }

                    val inputContent = content {
                        image(pageBitmap)
                        text(promptText)
                    }

                    val jsonString = runWithFallback { model ->
                        val buffer = StringBuilder()
                        model.generateContentStream(inputContent).collect { chunk ->
                            buffer.append(chunk.text.orEmpty())
                        }
                        buffer.toString()
                    }

                    if (jsonString.isNotBlank()) {
                        val sheet = parseScannedSheetJson(
                            jsonString = jsonString,
                            students = students,
                            defaultExamName = resolvedExamName,
                            defaultSubject = defaultSubject,
                            defaultFullMarks = defaultFullMarks,
                            defaultDateIso = resolvedExamDate
                        )
                        if (pageIndex == 0 && sheet.examName.isNotBlank()) resolvedExamName = sheet.examName
                        if (pageIndex == 0 && sheet.examDate.isNotBlank()) resolvedExamDate = sheet.examDate
                        if (sheet.summaryNote.isNotBlank()) notes.add(sheet.summaryNote)
                        allEntries.addAll(sheet.entries)
                    }
                } finally {
                    if (!pageBitmap.isRecycled) {
                        pageBitmap.recycle()
                    }
                }
            }

            if (allEntries.isEmpty()) {
                val hint = if (totalPagesInPdf > maxPages) {
                    "প্রথম ${maxPages}টি পৃষ্ঠায় কোনো ফলাফলের মার্ক পাওয়া যায়নি।"
                } else {
                    "এই PDF থেকে কোনো ফলাফলের মার্ক পড়া যায়নি। পরিষ্কার ও সঠিক রেজাল্ট PDF নির্বাচন করুন।"
                }
                return ScanPhotoResult.Error(notes.firstOrNull()?.ifBlank { hint } ?: hint)
            }

            val deduped = linkedMapOf<String, ScannedResultEntry>()
            allEntries.forEachIndexed { idx, entry ->
                val studentKey = entry.matchedStudentId?.takeIf { it > 0L }?.toString()
                    ?: "${entry.rawStudentName.trim().lowercase()}|${entry.rawRollNumber.trim()}|$idx"
                val key = "$studentKey::${entry.subject.trim().lowercase()}"
                deduped[key] = entry
            }

            val truncatedNote = if (totalPagesInPdf > maxPages) {
                " (মোট ${totalPagesInPdf}টি পৃষ্ঠার মধ্যে প্রথম ${maxPages}টি পৃষ্ঠা পড়া হয়েছে)"
            } else {
                ""
            }
            val finalSummary = buildString {
                if (notes.isNotEmpty()) {
                    append(notes.first())
                } else {
                    append("${pagesToProcess}টি পৃষ্ঠা থেকে ফলাফল পড়া হয়েছে")
                }
                append(truncatedNote)
            }

            ScanPhotoResult.Success(
                ScannedResultSheet(
                    examName = resolvedExamName.ifBlank { defaultExamName },
                    examDate = resolvedExamDate.ifBlank { defaultDateIso },
                    entries = deduped.values.toList(),
                    summaryNote = finalSummary
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "PDF scan timed out after fallback attempt", e)
            ScanPhotoResult.Error("PDF বিশ্লেষণে বেশি সময় লাগছে। ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan result PDF", e)
            val msg = e.localizedMessage.orEmpty()
            val friendly = when {
                msg.contains("app check", ignoreCase = true) || msg.contains("403") ->
                    "স্ক্যান করা ছবির PDF বিশ্লেষণে App Check যাচাই হয়নি (HTTP 403)। অনুগ্রহ করে ইন্টারনেট পরীক্ষা করুন অথবা একই শিটটি CSV/Excel থেকে সরাসরি Google Sheet অপশনে আপলোড করুন।"
                msg.contains("quota", ignoreCase = true) || msg.contains("429") ->
                    "এই মুহূর্তে AI কোটা পূর্ণ রয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                else ->
                    "PDF বিশ্লেষণ করা যায়নি: ${msg.ifBlank { "অজানা ত্রুটি" }}"
            }
            ScanPhotoResult.Error(friendly)
        }
    }

    private fun buildRosterForPrompt(students: List<StudentEntity>): String {
        return students.take(250).joinToString("\n") { st ->
            val sec = if (st.section.isNotBlank()) " (${st.section})" else ""
            "id=${st.id} | name=${st.fullName} | class=${st.className}$sec | roll=${st.rollNumber} | phone=${st.guardianPhone}"
        }
    }

    private fun parseScannedSheetJson(
        jsonString: String,
        students: List<StudentEntity>,
        defaultExamName: String,
        defaultSubject: String,
        defaultFullMarks: Double,
        defaultDateIso: String
    ): ScannedResultSheet {
        val root = JSONObject(jsonString)
        val studentIds = students.map { it.id }.toSet()

        val rawExam = root.optString("examName").trim()
        val rawDate = root.optString("examDate").trim()
        val summaryNote = root.optString("summaryNote").trim()
        val entriesArray = root.optJSONArray("entries")

        val resolvedDate = if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(rawDate)) rawDate else defaultDateIso
        val entries = mutableListOf<ScannedResultEntry>()

        if (entriesArray != null) {
            for (i in 0 until entriesArray.length()) {
                val obj = entriesArray.optJSONObject(i) ?: continue
                val aiMatchedId = obj.optLong("matchedStudentId", 0L).takeIf { it > 0L && it in studentIds }
                val rawName = obj.optString("studentName").trim()
                val rawRoll = normalizeBengaliDigitsToAscii(obj.optString("rollNumber").trim())
                val rawClass = obj.optString("className").trim()
                val subject = obj.optString("subject").trim().ifBlank { defaultSubject }
                val obtained = obj.optDouble("obtainedMarks", Double.NaN)
                val full = obj.optDouble("fullMarks", defaultFullMarks)
                    .takeIf { it.isFinite() && it > 0.0 } ?: defaultFullMarks
                val remarks = obj.optString("remarks").trim()

                if (!obtained.isFinite() || obtained < 0.0) continue

                val finalMatchedId = aiMatchedId ?: matchStudentLocally(
                    students = students,
                    rawName = rawName,
                    rawRoll = rawRoll,
                    rawClass = rawClass
                )

                val finalFull = if (obtained > full && full == defaultFullMarks) {
                    GoogleSheetResultParser.inferStandardFullMarks(obtained, full)
                } else {
                    full
                }

                entries.add(
                    ScannedResultEntry(
                        matchedStudentId = finalMatchedId,
                        rawStudentName = rawName,
                        rawRollNumber = rawRoll,
                        rawClassName = rawClass,
                        subject = subject,
                        obtainedMarks = obtained,
                        fullMarks = finalFull,
                        remarks = remarks,
                        columnKey = subject.trim().lowercase().hashCode()
                    )
                )
            }
        }

        return ScannedResultSheet(
            examName = rawExam.ifBlank { defaultExamName },
            examDate = resolvedDate,
            entries = entries,
            summaryNote = summaryNote
        )
    }

    private fun matchStudentLocally(
        students: List<StudentEntity>,
        rawName: String,
        rawRoll: String,
        rawClass: String
    ): Long? {
        if (students.isEmpty()) return null
        val cleanRoll = normalizeBengaliDigitsToAscii(rawRoll).replace(Regex("[^0-9]"), "")
        val rollNum = cleanRoll.toLongOrNull()
        val cleanName = rawName.trim().lowercase()

        // 1. Exact class + roll match
        if (rawClass.isNotBlank() && rollNum != null) {
            val match = students.firstOrNull { st ->
                st.className.equals(rawClass, ignoreCase = true) &&
                    normalizeBengaliDigitsToAscii(st.rollNumber).replace(Regex("[^0-9]"), "").toLongOrNull() == rollNum
            }
            if (match != null) return match.id
        }

        // 2. Exact name match
        if (cleanName.isNotBlank()) {
            students.firstOrNull { it.fullName.trim().lowercase() == cleanName }?.let { return it.id }
            // Partial name containment (unique match only)
            val partial = students.filter {
                val fn = it.fullName.trim().lowercase()
                fn.contains(cleanName) || cleanName.contains(fn)
            }
            if (partial.size == 1) return partial.first().id
        }

        // 3. Unique roll match across roster
        if (rollNum != null) {
            val rollMatches = students.filter {
                normalizeBengaliDigitsToAscii(it.rollNumber).replace(Regex("[^0-9]"), "").toLongOrNull() == rollNum
            }
            if (rollMatches.size == 1) return rollMatches.first().id
        }

        return null
    }
}

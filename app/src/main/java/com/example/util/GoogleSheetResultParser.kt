package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.StudentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.nio.charset.Charset
import java.text.Normalizer
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import kotlin.math.ceil

data class SheetImportRow(
    val rowNumber: Int,
    val matchedStudentId: Long?,
    val rawName: String,
    val rawRoll: String,
    val rawClass: String,
    val rawStudentId: String,
    val rawPhone: String,
    val subject: String,
    val obtainedMarks: Double,
    val fullMarks: Double,
    val examName: String,
    val examDate: String,
    val remarks: String,
    val columnKey: Int = 0
)

data class SheetParseResult(
    val rows: List<SheetImportRow>,
    val detectedExamName: String,
    val detectedDate: String,
    val totalDataRows: Int,
    val matchedCount: Int,
    val formatLabelBn: String
)

object GoogleSheetResultParser {
    private val SHEET_ID_REGEX = Regex("/spreadsheets/d/([a-zA-Z0-9_-]{15,})")
    private val GID_REGEX = Regex("[?&#]gid=([0-9]+)")
    private val ZERO_WIDTH_REGEX = Regex("[\\u200B\\u200C\\u200D\\uFEFF]")
    private val STANDARD_FULL_MARKS = listOf(10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 70.0, 75.0, 80.0, 100.0, 150.0, 200.0)
    private val HEADER_FM_PAREN_REGEX = Regex("^(.+?)\\s*[(\\[{]\\s*(?:full\\s*(?:marks?)?\\s*[:=]?\\s*|পূর্ণ\\s*মান\\s*[:=]?\\s*|fm\\s*[:=]?\\s*|out\\s*of\\s*)?([0-9০-৯]+(?:\\.[0-9০-৯]+)?)\\s*(?:marks?|নম্বর)?\\s*[)\\]}]\\s*$", RegexOption.IGNORE_CASE)
    private val HEADER_FM_SEP_REGEX = Regex("^(.+?)\\s*(?:-|–|—|/|\\|)\\s*([0-9০-৯]+(?:\\.[0-9০-৯]+)?)\\s*(?:marks?|নম্বর)?\\s*$", RegexOption.IGNORE_CASE)
    private val HONORIFIC_TOKENS = setOf("md", "mohammad", "muhammad", "mohammed", "mst", "mrs", "mr", "miss", "ms", "মোঃ", "মো", "মোসাঃ", "মোসা", "মুহাম্মদ", "মোহাম্মদ", "শ্রী", "শ্রীমতী")
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_BYTES = 5 * 1024 * 1024

    fun buildCsvExportUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        val parsed = runCatching { URL(trimmed) }.getOrElse {
            return Result.failure(IllegalArgumentException("সঠিক Google Sheet লিংক দিন।"))
        }
        if (!parsed.protocol.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("নিরাপত্তার জন্য শুধুমাত্র https:// লিংক সমর্থিত।"))
        }
        val host = parsed.host.lowercase(Locale.US)
        if (host != "docs.google.com" && host != "sheets.googleapis.com") {
            return Result.failure(IllegalArgumentException("অনুগ্রহ করে Google Sheet (docs.google.com) লিংক দিন।"))
        }
        if (trimmed.contains("output=csv", ignoreCase = true) || trimmed.contains("format=csv", ignoreCase = true)) {
            return Result.success(trimmed)
        }
        val match = SHEET_ID_REGEX.find(trimmed)
            ?: return Result.failure(IllegalArgumentException("লিংক থেকে Google Sheet ID পাওয়া যায়নি।"))
        val sheetId = match.groupValues[1]
        val gid = GID_REGEX.find(trimmed)?.groupValues?.get(1) ?: "0"
        return Result.success("https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv&gid=$gid")
    }

    suspend fun fetchCsvFromGoogleSheetUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val exportUrl = buildCsvExportUrl(rawUrl).getOrElse { return@withContext Result.failure(it) }
        runCatching {
            var currentUrl = exportUrl
            var redirects = 0
            while (redirects < 4) {
                val url = URL(currentUrl)
                require(url.protocol.equals("https", ignoreCase = true)) { "নিরাপদ HTTPS সংযোগ প্রয়োজন।" }
                val conn = (url.openConnection() as HttpsURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "text/csv, text/plain, */*")
                }
                try {
                    val code = conn.responseCode
                    if (code in listOf(301, 302, 303, 307, 308)) {
                        val location = conn.getHeaderField("Location").orEmpty().trim()
                        val nextHost = runCatching { URL(location).host.lowercase(Locale.US) }.getOrDefault("")
                        require(
                            location.startsWith("https://") &&
                                (nextHost == "docs.google.com" || nextHost.endsWith(".googleusercontent.com"))
                        ) { "Sheet ফাইলটি পাবলিক নয় অথবা অ্যাক্সেস অনুমোদিত নয়।" }
                        currentUrl = location
                        redirects++
                        continue
                    }
                    if (code !in 200..299) {
                        throw IllegalStateException("Google Sheet খোলা যায়নি (HTTP $code)। লিংকটি 'Anyone with the link can view' করে আবার চেষ্টা করুন।")
                    }
                    val bytes = conn.inputStream.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(4096)
                        var readTotal = 0
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            readTotal += n
                            if (readTotal > MAX_BYTES) throw IllegalStateException("ফাইলটি অনেক বড় (সর্বোচ্চ ৫ MB)।")
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    }
                    val content = decodeTextWithBomDetection(bytes)
                    val lower = content.trimStart().take(200).lowercase(Locale.US)
                    if (lower.startsWith("<!doctype html") || lower.startsWith("<html")) {
                        throw IllegalStateException("Sheet-টি প্রাইভেট রয়েছে। Google Sheet → Share → 'Anyone with the link (Viewer)' করে আবার চেষ্টা করুন অথবা CSV ডাউনলোড করে আপলোড করুন।")
                    }
                    return@runCatching content
                } finally {
                    conn.disconnect()
                }
            }
            throw IllegalStateException("Google Sheet রিডাইরেক্ট সীমা অতিক্রম করেছে। CSV ফাইল আপলোড করে চেষ্টা করুন।")
        }
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = stream.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_BYTES) throw IllegalStateException("ফাইলটি অনেক বড় (সর্বোচ্চ ৫ MB)।")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: throw IllegalStateException("ফাইলটি পড়া যায়নি।")
            val content = decodeTextWithBomDetection(bytes)
            if (content.isBlank()) throw IllegalStateException("নির্বাচিত ফাইলটি খালি।")
            content
        }
    }

    internal fun decodeTextWithBomDetection(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val charset: Charset
        val offset: Int
        when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() -> {
                charset = Charsets.UTF_8; offset = 3
            }
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> {
                charset = Charsets.UTF_16LE; offset = 2
            }
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> {
                charset = Charsets.UTF_16BE; offset = 2
            }
            looksLikeUtf16Le(bytes) -> {
                charset = Charsets.UTF_16LE; offset = 0
            }
            looksLikeUtf16Be(bytes) -> {
                charset = Charsets.UTF_16BE; offset = 0
            }
            else -> {
                charset = Charsets.UTF_8; offset = 0
            }
        }
        return String(bytes, offset, bytes.size - offset, charset)
            .removePrefix("\uFEFF")
    }

    private fun looksLikeUtf16Le(bytes: ByteArray): Boolean {
        val sample = minOf(bytes.size, 64)
        if (sample < 4) return false
        var oddNulls = 0
        var evenNulls = 0
        for (i in 0 until sample) {
            if (bytes[i] == 0.toByte()) {
                if (i % 2 == 1) oddNulls++ else evenNulls++
            }
        }
        return oddNulls >= sample / 6 && evenNulls == 0
    }

    private fun looksLikeUtf16Be(bytes: ByteArray): Boolean {
        val sample = minOf(bytes.size, 64)
        if (sample < 4) return false
        var oddNulls = 0
        var evenNulls = 0
        for (i in 0 until sample) {
            if (bytes[i] == 0.toByte()) {
                if (i % 2 == 0) evenNulls++ else oddNulls++
            }
        }
        return evenNulls >= sample / 6 && oddNulls == 0
    }

    fun inferStandardFullMarks(maxObtained: Double, currentFull: Double): Double {
        if (!maxObtained.isFinite() || maxObtained <= currentFull) return currentFull
        return STANDARD_FULL_MARKS.firstOrNull { it >= maxObtained } ?: ceil(maxObtained)
    }

    fun parseCsvAndMatch(
        rawText: String,
        students: List<StudentEntity>,
        defaultExamName: String,
        defaultSubject: String,
        defaultFullMarks: Double,
        defaultDateIso: String = DateHelper.todayIso()
    ): Result<SheetParseResult> {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("শিটটি খালি।"))
        }

        val delimiter = detectDelimiter(cleaned)
        val table = parseDelimitedTable(cleaned, delimiter)
            .filter { row -> row.any { it.isNotBlank() } }

        if (table.size < 2) {
            return Result.failure(IllegalArgumentException("কমপক্ষে ১টি হেডার সারি ও ১টি ডেটা সারি প্রয়োজন।"))
        }

        // Find the header row within the first 12 lines (handles title banners / coaching info above header)
        val headerScanLimit = minOf(12, table.size - 1)
        val headerIndex = (0 until headerScanLimit).maxByOrNull { idx ->
            scoreHeaderRow(table[idx])
        } ?: 0
        val headers = table[headerIndex].map { it.trim() }
        val normalizedHeaders = headers.map(::normalizeHeader)

        val nameCol = findCol(normalizedHeaders, NAME_KEYS, excludeKeys = NAME_EXCLUDE_KEYS)
        val rollCol = findCol(normalizedHeaders, ROLL_KEYS)
        val idCol = findCol(normalizedHeaders, ID_KEYS, wordBoundaryKeys = setOf("id"))
        val phoneCol = findCol(normalizedHeaders, PHONE_KEYS)
        val classCol = findCol(normalizedHeaders, CLASS_KEYS)
        val subjectCol = findCol(normalizedHeaders, SUBJECT_KEYS)
        val fullMarksCol = findCol(normalizedHeaders, FULL_MARKS_KEYS)
        val examCol = findCol(normalizedHeaders, EXAM_KEYS)
        val dateCol = findCol(normalizedHeaders, DATE_KEYS)
        val remarkCol = findCol(normalizedHeaders, REMARK_KEYS)
        val marksCol = findCol(
            normalizedHeaders,
            MARKS_KEYS,
            excludeKeys = MARKS_EXCLUDE_KEYS
        )

        if (nameCol < 0 && rollCol < 0 && idCol < 0 && phoneCol < 0) {
            return Result.failure(
                IllegalArgumentException("শিটে শিক্ষার্থীর 'নাম', 'রোল' বা 'আইডি' কলাম পাওয়া যায়নি। হেডার সারিটি যাচাই করুন।")
            )
        }

        val dataRows = table.drop(headerIndex + 1)

        val nonSubjectMetaCols = setOf(
            nameCol, rollCol, idCol, phoneCol, classCol, subjectCol,
            fullMarksCol, examCol, dateCol, remarkCol
        ).filter { it >= 0 }.toSet()

        fun isNumericSubjectCandidate(colIdx: Int, excluded: Set<Int>): Boolean {
            if (colIdx in excluded) return false
            val h = normalizedHeaders[colIdx]
            if (h.isNotBlank() && isIgnoredColumnHeader(h)) return false
            return dataRows.any { r ->
                val cell = r.getOrNull(colIdx)?.trim().orEmpty()
                parseMarkCell(cell, defaultFullMarks) != null
            }
        }

        val otherWideSubjectCols = headers.indices.filter { colIdx ->
            isNumericSubjectCandidate(colIdx, nonSubjectMetaCols + setOf(marksCol))
        }

        // Only treat the sheet as "Tall" (single generic Marks column) when:
        // - there is an explicit Subject column, OR
        // - there are NO other numeric subject/mark columns at all.
        // This ensures sheets with multiple mark columns (e.g., Physics Marks + Chemistry Marks, or Marks + MCQ) import EVERY column!
        val useTallFormat = marksCol >= 0 && (subjectCol >= 0 || otherWideSubjectCols.isEmpty())

        var wideSubjectCols = if (useTallFormat) {
            emptyList()
        } else {
            headers.indices.filter { colIdx ->
                isNumericSubjectCandidate(colIdx, nonSubjectMetaCols)
            }
        }

        // Fallback: if the sheet only has a Total / মোট column and no subject columns, import it instead of failing.
        if (!useTallFormat && wideSubjectCols.isEmpty()) {
            val totalFallbackCols = headers.indices.filter { colIdx ->
                if (colIdx in nonSubjectMetaCols) return@filter false
                val h = normalizedHeaders[colIdx]
                h in TOTAL_FALLBACK_KEYS && dataRows.any { r ->
                    parseMarkCell(r.getOrNull(colIdx)?.trim().orEmpty(), defaultFullMarks) != null
                }
            }
            if (totalFallbackCols.isNotEmpty()) {
                wideSubjectCols = totalFallbackCols
            } else {
                return Result.failure(
                    IllegalArgumentException("শিটে কোনো নম্বরের (Marks / নম্বর) কলাম পাওয়া যায়নি।")
                )
            }
        }

        val extracted = mutableListOf<SheetImportRow>()
        val rowHasExplicitFull = mutableListOf<Boolean>()
        var detectedExam = defaultExamName
        var detectedDate = defaultDateIso

        // Pre-extract subject names and explicit header full marks for wide columns
        val wideColMeta = wideSubjectCols.associateWith { colIdx ->
            val fallbackLabel = headers[colIdx].trim().ifBlank { "কলাম ${(colIdx + 1).toBengaliDigits()}" }
            extractSubjectAndFullMarks(fallbackLabel, fallbackLabel)
        }

        val tallSubjectColumnKeys = mutableMapOf<String, Int>()
        var nextTallColumnKey = 1000

        dataRows.forEachIndexed { offset, row ->
            val excelRowNum = headerIndex + offset + 2
            val rawName = cleanInvisible(row.getOrNull(nameCol)?.trim().orEmpty())
            val rawRoll = normalizeBengaliDigitsToAscii(cleanInvisible(row.getOrNull(rollCol)?.trim().orEmpty()))
            val rawId = cleanInvisible(row.getOrNull(idCol)?.trim().orEmpty())
            val rawPhone = normalizeBengaliDigitsToAscii(cleanInvisible(row.getOrNull(phoneCol)?.trim().orEmpty()))
            val rawClass = cleanInvisible(row.getOrNull(classCol)?.trim().orEmpty())
            val rawExam = cleanInvisible(row.getOrNull(examCol)?.trim().orEmpty()).ifBlank { defaultExamName }
            val rawDate = cleanInvisible(row.getOrNull(dateCol)?.trim().orEmpty())
            val resolvedDate = if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(rawDate)) rawDate else defaultDateIso
            val remarks = cleanInvisible(row.getOrNull(remarkCol)?.trim().orEmpty())

            if (rawName.isBlank() && rawRoll.isBlank() && rawId.isBlank() && rawPhone.isBlank()) {
                return@forEachIndexed
            }
            if (isSummaryDataRow(rawName)) {
                return@forEachIndexed
            }
            if (detectedExam == defaultExamName && rawExam.isNotBlank()) detectedExam = rawExam
            if (detectedDate == defaultDateIso && resolvedDate != defaultDateIso) detectedDate = resolvedDate

            val matchedId = matchStudent(
                students = students,
                rawId = rawId,
                rawName = rawName,
                rawRoll = rawRoll,
                rawClass = rawClass,
                rawPhone = rawPhone
            )

            val explicitFullFromCol = row.getOrNull(fullMarksCol)?.trim()
                ?.let { parseSingleNumber(it) }
                ?.takeIf { it > 0.0 }

            if (useTallFormat) {
                val markCell = row.getOrNull(marksCol)?.trim().orEmpty()
                val baseFull = explicitFullFromCol ?: defaultFullMarks
                val parsed = parseMarkCell(markCell, baseFull) ?: return@forEachIndexed
                val hasRatioFull = markCell.contains('/')
                val rawSubHeader = row.getOrNull(subjectCol)?.trim().orEmpty()
                val (subjectName, subHeaderFm) = if (rawSubHeader.isNotBlank()) {
                    extractSubjectAndFullMarks(rawSubHeader, defaultSubject)
                } else {
                    extractSubjectAndFullMarks(headers[marksCol], defaultSubject)
                }
                val finalFull = when {
                    hasRatioFull -> parsed.second
                    explicitFullFromCol != null -> explicitFullFromCol
                    subHeaderFm != null -> subHeaderFm
                    else -> defaultFullMarks
                }
                val subNormKey = normalizeHeader(subjectName).ifBlank { "default" }
                val colKey = tallSubjectColumnKeys.getOrPut(subNormKey) { nextTallColumnKey++ }
                extracted.add(
                    SheetImportRow(
                        rowNumber = excelRowNum,
                        matchedStudentId = matchedId,
                        rawName = rawName,
                        rawRoll = rawRoll,
                        rawClass = rawClass,
                        rawStudentId = rawId,
                        rawPhone = rawPhone,
                        subject = subjectName,
                        obtainedMarks = parsed.first,
                        fullMarks = finalFull,
                        examName = rawExam,
                        examDate = resolvedDate,
                        remarks = remarks,
                        columnKey = colKey
                    )
                )
                rowHasExplicitFull.add(hasRatioFull || explicitFullFromCol != null || subHeaderFm != null)
            } else {
                wideSubjectCols.forEach { colIdx ->
                    val (subjectName, headerFm) = wideColMeta[colIdx] ?: (headers[colIdx].trim().ifBlank { defaultSubject } to null)
                    val markCell = row.getOrNull(colIdx)?.trim().orEmpty()
                    val baseFull = headerFm ?: explicitFullFromCol ?: defaultFullMarks
                    val parsed = parseMarkCell(markCell, baseFull) ?: return@forEach
                    val hasRatioFull = markCell.contains('/')
                    val hasExplicit = hasRatioFull || headerFm != null || explicitFullFromCol != null
                    extracted.add(
                        SheetImportRow(
                            rowNumber = excelRowNum,
                            matchedStudentId = matchedId,
                            rawName = rawName,
                            rawRoll = rawRoll,
                            rawClass = rawClass,
                            rawStudentId = rawId,
                            rawPhone = rawPhone,
                            subject = subjectName,
                            obtainedMarks = parsed.first,
                            fullMarks = if (hasRatioFull) parsed.second else baseFull,
                            examName = rawExam,
                            examDate = resolvedDate,
                            remarks = remarks,
                            columnKey = colIdx
                        )
                    )
                    rowHasExplicitFull.add(hasExplicit)
                }
            }
        }

        if (extracted.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("শিটে কোনো বৈধ সংখ্যাসূচক নম্বর পাওয়া যায়নি। ফরম্যাটটি পরীক্ষা করুন।")
            )
        }

        // Auto-infer fullMarks per subject when header didn't specify it and real scores exceed defaultFullMarks
        // (avoids silently clamping 82 down to 50 when defaultFullMarks came from a different 50-mark exam schedule!)
        val inferredFullBySubject = mutableMapOf<String, Double>()
        extracted.forEachIndexed { idx, row ->
            if (!rowHasExplicitFull[idx]) {
                val subKey = row.subject.trim().lowercase(Locale.US)
                val current = inferredFullBySubject[subKey] ?: row.fullMarks
                if (row.obtainedMarks > current) {
                    inferredFullBySubject[subKey] = inferStandardFullMarks(row.obtainedMarks, current)
                }
            }
        }
        val finalizedRows = extracted.mapIndexed { idx, row ->
            val subKey = row.subject.trim().lowercase(Locale.US)
            val inferred = inferredFullBySubject[subKey]
            if (!rowHasExplicitFull[idx] && inferred != null && inferred > row.fullMarks) {
                row.copy(fullMarks = inferred)
            } else {
                row
            }
        }

        val formatLabel = if (useTallFormat) {
            "একক নম্বর কলাম"
        } else {
            "বহু-বিষয় কলাম (${wideSubjectCols.size.toBengaliDigits()}টি বিষয়)"
        }

        return Result.success(
            SheetParseResult(
                rows = finalizedRows,
                detectedExamName = detectedExam,
                detectedDate = detectedDate,
                totalDataRows = dataRows.size,
                matchedCount = finalizedRows.count { it.matchedStudentId != null },
                formatLabelBn = formatLabel
            )
        )
    }

    private fun extractSubjectAndFullMarks(rawHeader: String, fallbackSubject: String): Pair<String, Double?> {
        val cleaned = cleanInvisible(rawHeader).trim()
        if (cleaned.isBlank()) return fallbackSubject to null

        HEADER_FM_PAREN_REGEX.matchEntire(cleaned)?.let { m ->
            val name = m.groupValues[1].trim().ifBlank { fallbackSubject }
            val fm = parseSingleNumber(m.groupValues[2])?.takeIf { it in 5.0..1000.0 }
            if (fm != null) return name to fm
        }
        HEADER_FM_SEP_REGEX.matchEntire(cleaned)?.let { m ->
            val name = m.groupValues[1].trim().ifBlank { fallbackSubject }
            val fm = parseSingleNumber(m.groupValues[2])?.takeIf { it in 5.0..1000.0 }
            if (fm != null) return name to fm
        }
        return cleaned to null
    }

    private fun parseMarkCell(raw: String, defaultFull: Double): Pair<Double, Double>? {
        if (raw.isBlank()) return null
        val norm = normalizeBengaliDigitsToAscii(cleanInvisible(raw).trim())
        if (norm.equals("absent", true) || norm.equals("ab", true) || norm == "-" || norm == "--" || norm == "অনুপস্থিত" || norm.equals("n/a", true)) {
            return null
        }
        // Handle "45/50" or "45 / 50" format
        if (norm.contains('/')) {
            val parts = norm.split('/')
            if (parts.size == 2) {
                val ob = parseSingleNumber(parts[0]) ?: return null
                val fm = parseSingleNumber(parts[1]) ?: defaultFull
                if (ob >= 0.0 && fm > 0.0) return ob to fm
            }
        }
        val num = parseSingleNumber(norm) ?: return null
        return if (num >= 0.0 && defaultFull > 0.0) num to defaultFull else null
    }

    private fun parseSingleNumber(raw: String): Double? {
        val cleaned = normalizeBengaliDigitsToAscii(cleanInvisible(raw).trim())
            .replace(",", "")
            .replace("%", "")
            .trim()
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun matchStudent(
        students: List<StudentEntity>,
        rawId: String,
        rawName: String,
        rawRoll: String,
        rawClass: String,
        rawPhone: String
    ): Long? {
        if (students.isEmpty()) return null

        // 1. Explicit CBS-XXXX or Room numeric ID
        if (rawId.isNotBlank()) {
            val parsedId = parseStudentIdInput(rawId)
            if (parsedId != null) {
                students.firstOrNull { it.id == parsedId }?.let { return it.id }
            }
        }

        // 2. Phone number tail match
        val phoneDigits = normalizeBengaliDigitsToAscii(rawPhone).filter { it.isDigit() }
        if (phoneDigits.length >= 7) {
            val tail = phoneDigits.takeLast(10)
            val phoneMatch = students.filter { st ->
                val sp = normalizeBengaliDigitsToAscii(st.guardianPhone).filter { it.isDigit() }
                sp.length >= 7 && (sp.endsWith(tail) || sp.endsWith(phoneDigits))
            }
            if (phoneMatch.size == 1) return phoneMatch.first().id
        }

        // 3. Normalized class + roll match
        val rollNum = normalizeBengaliDigitsToAscii(rawRoll).replace(Regex("[^0-9]"), "").toLongOrNull()
        val normClass = normalizeClassKey(rawClass)
        if (normClass.isNotBlank() && rollNum != null) {
            val exact = students.firstOrNull { st ->
                normalizeClassKey(st.className) == normClass &&
                    normalizeBengaliDigitsToAscii(st.rollNumber).replace(Regex("[^0-9]"), "").toLongOrNull() == rollNum
            }
            if (exact != null) return exact.id
        }

        // 4. Exact / normalized name match (preferring same class or roll when duplicated)
        val normName = normalizeName(rawName)
        if (normName.isNotBlank()) {
            val exactNameMatches = students.filter { normalizeName(it.fullName) == normName }
            if (exactNameMatches.size == 1) return exactNameMatches.first().id
            if (exactNameMatches.size > 1) {
                exactNameMatches.firstOrNull {
                    (rollNum != null && normalizeBengaliDigitsToAscii(it.rollNumber).replace(Regex("[^0-9]"), "").toLongOrNull() == rollNum) ||
                        (normClass.isNotBlank() && normalizeClassKey(it.className) == normClass)
                }?.let { return it.id }
            }

            // Partial / containment unique match
            val contained = students.filter { st ->
                val sn = normalizeName(st.fullName)
                sn.isNotBlank() && (sn.contains(normName) || normName.contains(sn))
            }
            if (contained.size == 1) return contained.first().id

            // Token overlap unique match
            val tokens = normName.split(' ').filter { it.length >= 2 && it !in HONORIFIC_TOKENS }.toSet()
            if (tokens.isNotEmpty()) {
                val scored = students.map { st ->
                    val stTokens = normalizeName(st.fullName).split(' ').filter { it.length >= 2 && it !in HONORIFIC_TOKENS }.toSet()
                    val overlap = tokens.intersect(stTokens).size
                    st to overlap
                }.filter { it.second > 0 }.sortedByDescending { it.second }
                if (scored.size == 1 || (scored.size > 1 && scored[0].second > scored[1].second)) {
                    return scored[0].first.id
                }
            }
        }

        // 5. Unique roll number fallback
        if (rollNum != null) {
            val rollMatches = students.filter {
                normalizeBengaliDigitsToAscii(it.rollNumber).replace(Regex("[^0-9]"), "").toLongOrNull() == rollNum
            }
            if (rollMatches.size == 1) return rollMatches.first().id
        }

        return null
    }

    private fun cleanInvisible(raw: String): String {
        return Normalizer.normalize(raw, Normalizer.Form.NFC)
            .replace(ZERO_WIDTH_REGEX, "")
    }

    fun normalizeName(raw: String): String {
        val cleaned = cleanInvisible(raw).trim().lowercase(Locale.US)
            .replace(".", " ")
            .replace("-", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val tokens = cleaned.split(' ').filter { it.isNotBlank() && it !in HONORIFIC_TOKENS }
        return if (tokens.isNotEmpty()) tokens.joinToString(" ") else cleaned
    }

    fun normalizeClassKey(raw: String): String {
        val s = normalizeBengaliDigitsToAscii(cleanInvisible(raw).trim().lowercase(Locale.US))
        if (s.isBlank()) return ""
        val digits = s.replace(Regex("[^0-9]"), "")
        if (digits.isNotEmpty()) return digits
        return when {
            "xii" in s || "hsc 2" in s || "দ্বাদশ" in s -> "12"
            "xi" in s || "hsc 1" in s || "একাদশ" in s -> "11"
            "ix" in s || "নবম" in s -> "9"
            "viii" in s || "অষ্টম" in s -> "8"
            "vii" in s || "সপ্তম" in s -> "7"
            "vi" in s || "ষষ্ঠ" in s -> "6"
            "x" in s || "দশম" in s || "ssc" in s -> "10"
            else -> s.replace(Regex("\\s+"), " ").trim()
        }
    }

    private fun normalizeHeader(raw: String): String =
        cleanInvisible(raw).trim().lowercase(Locale.US)
            .replace("_", " ")
            .replace("-", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isGenericMarksHeader(normalized: String): Boolean {
        return normalized in setOf(
            "marks", "mark", "obtained", "obtained marks", "score", "result",
            "নম্বর", "প্রাপ্ত", "প্রাপ্ত নম্বর", "মার্ক", "মার্কস", "ফলাফল", "অর্জিত নম্বর"
        )
    }

    private fun isIgnoredColumnHeader(h: String): Boolean {
        if (h in IGNORE_EXACT_KEYS) return true
        return IGNORE_CONTAINS_KEYS.any { k -> h.contains(k) }
    }

    private fun isSummaryDataRow(rawName: String): Boolean {
        val n = normalizeHeader(rawName)
        return n in setOf("total", "grand total", "average", "avg", "summary", "মোট", "সর্বমোট", "গড়", "গড়")
    }

    private fun scoreHeaderRow(cells: List<String>): Int {
        val norm = cells.map(::normalizeHeader)
        var score = 0
        if (findCol(norm, NAME_KEYS, excludeKeys = NAME_EXCLUDE_KEYS) >= 0) score += 4
        if (findCol(norm, ROLL_KEYS) >= 0) score += 3
        if (findCol(norm, ID_KEYS, wordBoundaryKeys = setOf("id")) >= 0) score += 2
        if (findCol(norm, MARKS_KEYS, excludeKeys = MARKS_EXCLUDE_KEYS) >= 0) score += 2
        if (findCol(norm, SUBJECT_KEYS) >= 0) score += 2
        if (findCol(norm, CLASS_KEYS) >= 0) score += 1
        if (findCol(norm, PHONE_KEYS) >= 0) score += 1
        val nonEmpty = norm.count { it.isNotBlank() }
        if (nonEmpty >= 3) score += 1
        return score
    }

    private fun findCol(
        headers: List<String>,
        keys: List<String>,
        excludeKeys: List<String> = emptyList(),
        wordBoundaryKeys: Set<String> = emptySet()
    ): Int {
        fun isExcluded(h: String): Boolean = excludeKeys.any { ex -> h.contains(ex) }

        // Exact match first
        for (k in keys) {
            val idx = headers.indexOfFirst { h -> h == k && !isExcluded(h) }
            if (idx >= 0) return idx
        }
        // Contains / word-boundary match fallback
        for (k in keys) {
            val regex = if (k in wordBoundaryKeys) Regex("\\b${Regex.escape(k)}\\b") else null
            val idx = headers.indexOfFirst { h ->
                if (isExcluded(h)) return@indexOfFirst false
                if (regex != null) regex.containsMatchIn(h) else h.contains(k)
            }
            if (idx >= 0) return idx
        }
        return -1
    }

    private fun detectDelimiter(text: String): Char {
        val sample = text.lineSequence().take(8).joinToString("\n")
        val tabs = sample.count { it == '\t' }
        val commas = sample.count { it == ',' }
        val semis = sample.count { it == ';' }
        return when {
            tabs >= commas && tabs >= semis && tabs > 0 -> '\t'
            semis > commas && semis > 0 -> ';'
            else -> ','
        }
    }

    private fun parseDelimitedTable(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == delimiter -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                }
                ch == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(cell.toString())
                    cell.clear()
                    rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                ch == '\n' -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                    rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow)
        }
        return rows
    }

    private val NAME_KEYS = listOf("student name", "full name", "শিক্ষার্থীর নাম", "ছাত্রের নাম", "ছাত্রীর নাম", "নাম", "name", "student", "শিক্ষার্থী")
    private val NAME_EXCLUDE_KEYS = listOf("guardian", "father", "mother", "parent", "teacher", "school", "college", "exam", "subject", "batch", "class", "অভিভাবক", "পিতা", "মাতা", "শিক্ষক", "বিদ্যালয়", "স্কুল", "কলেজ", "পরীক্ষা", "বিষয়", "বিষয়")
    private val ROLL_KEYS = listOf("roll number", "roll no", "রোল নম্বর", "রোল নং", "roll", "রোল")
    private val ID_KEYS = listOf("student id", "cbs id", "স্টুডেন্ট আইডি", "আইডি", "id")
    private val PHONE_KEYS = listOf("guardian phone", "phone number", "mobile number", "mobile", "phone", "মোবাইল", "ফোন")
    private val CLASS_KEYS = listOf("class name", "class", "batch", "শ্রেণি", "শ্রেণী", "ব্যাচ")
    private val SUBJECT_KEYS = listOf("subject name", "subject", "বিষয়", "বিষয়")
    private val MARKS_KEYS = listOf("obtained marks", "obtained", "প্রাপ্ত নম্বর", "অর্জিত নম্বর", "marks", "mark", "score", "নম্বর", "মার্ক", "প্রাপ্ত")
    private val MARKS_EXCLUDE_KEYS = listOf("full", "max", "out of", "total", "grand", "percentage", "percent", "%", "পূর্ণ", "মোট", "সর্বমোট", "শতাংশ")
    private val FULL_MARKS_KEYS = listOf("full marks", "max marks", "out of", "full mark", "পূর্ণমান", "পূর্ণ মান")
    private val EXAM_KEYS = listOf("exam name", "exam title", "পরীক্ষার নাম", "exam", "পরীক্ষা")
    private val DATE_KEYS = listOf("exam date", "date", "তারিখ")
    private val REMARK_KEYS = listOf("remarks", "remark", "comment", "note", "মন্তব্য")
    private val IGNORE_EXACT_KEYS = setOf(
        "sl", "sl no", "serial", "serial no", "no", "ক্রমিক", "ক্রমিক নং",
        "total", "grand total", "total marks", "obtained total", "sum", "average", "avg",
        "মোট", "মোট নম্বর", "সর্বমোট", "গড়", "গড়",
        "gpa", "grade", "letter grade", "গ্রেড", "জিপিএ",
        "percentage", "percent", "%", "rank", "merit", "merit position", "position", "মেধাক্রম", "স্থান",
        "status", "result status", "pass", "fail", "pass/fail", "অবস্থা", "ফলাফল অবস্থা"
    )
    private val TOTAL_FALLBACK_KEYS = setOf(
        "total", "grand total", "total marks", "obtained total", "মোট", "মোট নম্বর", "সর্বমোট"
    )
    private val IGNORE_CONTAINS_KEYS = listOf(
        "timestamp", "email", "ইমেইল", "gpa", "grade", "গ্রেড", "জিপিএ",
        "percentage", "percent", "%", "rank", "মেধাক্রম", "position",
        "grand total", "total marks", "মোট নম্বর", "সর্বমোট",
        "section", "শাখা", "guardian", "father", "mother", "parent", "অভিভাবক", "পিতা", "মাতা",
        "signature", "স্বাক্ষর", "address", "ঠিকানা", "phone", "mobile", "মোবাইল", "ফোন"
    )
}

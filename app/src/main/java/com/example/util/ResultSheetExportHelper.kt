package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

data class SheetExportColumn(
    val key: String,
    val label: String,
    val fullMarksLabel: String
)

data class SheetExportRow(
    val positionInfo: ExamPositionInfo,
    val student: StudentEntity,
    val cellValues: Map<String, String>,
    val overallGrade: GradeInfo
)

data class SheetExportTable(
    val title: String,
    val subtitle: String,
    val examCount: Int,
    val subjectCount: Int,
    val resultEntryCount: Int,
    val columns: List<SheetExportColumn>,
    val rows: List<SheetExportRow>,
    val avgPercentage: Double,
    val highestPercentage: Double,
    val passRate: Double
)

object ResultSheetExportHelper {
    private const val UTF8_BOM = "\uFEFF"

    // Retain the active print WebView until the next print request so GC cannot cancel layout
    private var activePrintWebView: WebView? = null

    fun buildTable(
        students: List<StudentEntity>,
        results: List<ExamResultEntity>,
        examLabel: String,
        classLabel: String?,
        subjectFilter: String?,
        isCombinedAllExams: Boolean
    ): SheetExportTable {
        val studentMap = students.associateBy { it.id }
        val filteredResults = results.filter { studentMap.containsKey(it.studentId) }
        val distinctExams = filteredResults.map { it.examName }.distinct().sorted()
        val distinctSubjects = filteredResults.map { it.subject }.distinct().sorted()
        val multipleExams = distinctExams.size > 1

        val columnKeyFor: (ExamResultEntity) -> String = { res ->
            if (multipleExams) "${res.examName}||${res.subject}" else res.subject
        }

        val columns = filteredResults
            .groupBy(columnKeyFor)
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, List<ExamResultEntity>>>(
                    { it.value.first().examName },
                    { it.value.first().subject }
                )
            )
            .map { (key, list) ->
                val sample = list.first()
                val fullMarksSet = list.map { it.fullMarks }.distinct()
                val fullLabel = if (fullMarksSet.size == 1) {
                    sample.fullMarks.formatMarksAscii()
                } else {
                    ""
                }
                val colLabel = if (multipleExams) {
                    "${sample.examName} - ${sample.subject}"
                } else {
                    sample.subject
                }
                SheetExportColumn(
                    key = key,
                    label = colLabel,
                    fullMarksLabel = fullLabel
                )
            }

        val positions = GradeCalculator.computeExamPositions(filteredResults)
        val rows = filteredResults
            .groupBy { it.studentId }
            .mapNotNull { (studentId, resList) ->
                val student = studentMap[studentId] ?: return@mapNotNull null
                val pos = positions[studentId] ?: return@mapNotNull null
                val cellValues = resList
                    .groupBy(columnKeyFor)
                    .mapValues { (_, matches) ->
                        if (matches.size == 1) {
                            formatPlainMark(matches.first().obtainedMarks)
                        } else {
                            formatPlainMark(matches.sumOf { it.obtainedMarks })
                        }
                    }
                SheetExportRow(
                    positionInfo = pos,
                    student = student,
                    cellValues = cellValues,
                    overallGrade = GradeCalculator.averageGpa(resList)
                )
            }
            .sortedWith(
                compareBy<SheetExportRow> { it.positionInfo.position }
                    .thenBy { it.student.rollNumber.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.student.fullName }
            )

        val avgPct = if (rows.isNotEmpty()) rows.map { it.positionInfo.percentage }.average() else 0.0
        val highPct = rows.maxOfOrNull { it.positionInfo.percentage } ?: 0.0
        val passRate = if (rows.isNotEmpty()) {
            (rows.count { it.overallGrade.isPass }.toDouble() / rows.size) * 100.0
        } else {
            0.0
        }

        val title = when {
            isCombinedAllExams -> "CBS Physics — সকল পরীক্ষার সম্মিলিত ফলাফল শিট"
            subjectFilter != null -> "CBS Physics — $examLabel ($subjectFilter)"
            else -> "CBS Physics — $examLabel ফলাফল শিট"
        }
        val subtitleParts = buildList {
            if (!classLabel.isNullOrBlank()) add("শ্রেণি: $classLabel") else add("সকল শ্রেণি")
            if (!subjectFilter.isNullOrBlank()) add("বিষয়: $subjectFilter")
            if (isCombinedAllExams) add("মোট পরীক্ষা: ${distinctExams.size.toBengaliDigits()}টি")
            add("তারিখ: ${DateHelper.formatDisplayBn(DateHelper.todayIso())}")
        }

        return SheetExportTable(
            title = title,
            subtitle = subtitleParts.joinToString(" • "),
            examCount = distinctExams.size,
            subjectCount = distinctSubjects.size,
            resultEntryCount = filteredResults.size,
            columns = columns,
            rows = rows,
            avgPercentage = avgPct,
            highestPercentage = highPct,
            passRate = passRate
        )
    }

    fun buildMatrixResultsCsv(table: SheetExportTable): String = buildString {
        append(UTF8_BOM)
        val headers = buildList {
            add("মেধা অবস্থান")
            add("শিক্ষার্থীর নাম")
            add("শ্রেণি")
            add("রোল")
            table.columns.forEach { col ->
                if (col.fullMarksLabel.isNotBlank()) {
                    add("${col.label} (${col.fullMarksLabel})")
                } else {
                    add(col.label)
                }
            }
            add("মোট প্রাপ্ত")
            add("পূর্ণমান")
            add("শতকরা (%)")
            add("গ্রেড")
            add("জিপিএ")
            add("অবস্থা")
        }
        appendLine(headers.joinToString(",") { escapeCsvCell(it) })

        table.rows.forEach { row ->
            val values = buildList {
                add(row.positionInfo.position.toString())
                add(row.student.fullName)
                add(row.student.className)
                add(row.student.rollNumber)
                table.columns.forEach { col ->
                    add(row.cellValues[col.key].orEmpty())
                }
                add(formatPlainMark(row.positionInfo.totalObtained))
                add(formatPlainMark(row.positionInfo.totalFull))
                add(String.format(Locale.US, "%.1f", row.positionInfo.percentage))
                add(row.overallGrade.letter)
                add(String.format(Locale.US, "%.2f", row.overallGrade.gpa))
                add(if (row.overallGrade.isPass) "উত্তীর্ণ" else "অনুত্তীর্ণ")
            }
            appendLine(values.joinToString(",") { escapeCsvCell(it) })
        }
    }

    fun buildPrintableResultsHtml(table: SheetExportTable): String {
        val isLandscape = table.columns.size >= 4
        val pageOrientation = if (isLandscape) "A4 landscape" else "A4 portrait"

        val headerColsHtml = table.columns.joinToString("") { col ->
            val fullLine = if (col.fullMarksLabel.isNotBlank()) {
                "<div class=\"sub\">পূর্ণমান ${escapeHtml(col.fullMarksLabel.toBengaliDigits())}</div>"
            } else {
                ""
            }
            "<th>${escapeHtml(col.label)}$fullLine</th>"
        }

        val bodyRowsHtml = table.rows.joinToString("") { row ->
            val posBadge = escapeHtml(formatPositionBn(row.positionInfo.position))
            val subjectCells = table.columns.joinToString("") { col ->
                val raw = row.cellValues[col.key]
                val display = if (raw.isNullOrBlank()) "—" else escapeHtml(raw.toBengaliDigits())
                "<td class=\"num\">$display</td>"
            }
            val gradeClass = if (row.overallGrade.isPass) "pass" else "fail"
            val statusText = if (row.overallGrade.isPass) "উত্তীর্ণ" else "অনুত্তীর্ণ"
            """
            <tr>
              <td class="pos">$posBadge</td>
              <td class="name">${escapeHtml(row.student.fullName)}</td>
              <td class="center">${escapeHtml(row.student.className)}</td>
              <td class="center">${escapeHtml(row.student.rollNumber.toBengaliDigits())}</td>
              $subjectCells
              <td class="num bold">${escapeHtml(row.positionInfo.totalObtained.formatMarks())}/${escapeHtml(row.positionInfo.totalFull.formatMarks())}</td>
              <td class="num">${escapeHtml(row.positionInfo.percentage.roundToInt().toBengaliDigits())}%</td>
              <td class="center $gradeClass">${escapeHtml(row.overallGrade.letter)} (${escapeHtml(row.overallGrade.gpa.formatDecimalBn(2))})</td>
              <td class="center $gradeClass">$statusText</td>
            </tr>
            """.trimIndent()
        }

        return """
        <!DOCTYPE html>
        <html lang="bn">
        <head>
          <meta charset="UTF-8" />
          <title>${escapeHtml(table.title)}</title>
          <style>
            @page { size: $pageOrientation; margin: 12mm; }
            * { box-sizing: border-box; }
            body {
              font-family: "Noto Sans Bengali", "Roboto", sans-serif;
              color: #111827;
              margin: 0;
              padding: 8px;
              background: #ffffff;
            }
            .header {
              text-align: center;
              border-bottom: 2px solid #0f766e;
              padding-bottom: 10px;
              margin-bottom: 12px;
            }
            .header h1 {
              font-size: 20px;
              margin: 0 0 4px 0;
              color: #0f766e;
            }
            .header .subtitle {
              font-size: 12px;
              color: #4b5563;
            }
            .stats {
              display: table;
              width: 100%;
              border-collapse: separate;
              border-spacing: 8px 0;
              margin-bottom: 12px;
            }
            .stat-box {
              display: table-cell;
              width: 25%;
              text-align: center;
              border: 1px solid #d1d5db;
              border-radius: 8px;
              padding: 6px 8px;
              background: #f9fafb;
            }
            .stat-box .val {
              font-size: 14px;
              font-weight: 700;
              color: #111827;
            }
            .stat-box .lbl {
              font-size: 10px;
              color: #6b7280;
            }
            table.sheet {
              width: 100%;
              border-collapse: collapse;
              font-size: 11px;
            }
            table.sheet thead { display: table-header-group; }
            table.sheet tr { page-break-inside: avoid; }
            table.sheet th {
              background: #0f766e;
              color: #ffffff;
              border: 1px solid #0d625b;
              padding: 6px 5px;
              text-align: center;
              font-weight: 700;
              vertical-align: middle;
            }
            table.sheet th .sub {
              font-size: 9px;
              font-weight: 400;
              opacity: 0.9;
              margin-top: 2px;
            }
            table.sheet td {
              border: 1px solid #cbd5e1;
              padding: 5px 6px;
              vertical-align: middle;
            }
            table.sheet tbody tr:nth-child(even) { background: #f8fafc; }
            td.pos { text-align: center; font-weight: 700; color: #0f766e; white-space: nowrap; }
            td.name { text-align: left; font-weight: 600; min-width: 110px; }
            td.center { text-align: center; white-space: nowrap; }
            td.num { text-align: center; white-space: nowrap; }
            td.bold { font-weight: 700; }
            td.pass { color: #15803d; font-weight: 700; }
            td.fail { color: #b91c1c; font-weight: 700; }
            .footer {
              margin-top: 28px;
              display: table;
              width: 100%;
              font-size: 11px;
              color: #374151;
            }
            .footer-left { display: table-cell; text-align: left; vertical-align: bottom; }
            .footer-right { display: table-cell; text-align: right; vertical-align: bottom; }
            .sig-line {
              display: inline-block;
              border-top: 1px solid #374151;
              padding-top: 4px;
              min-width: 160px;
              text-align: center;
            }
          </style>
        </head>
        <body>
          <div class="header">
            <h1>${escapeHtml(table.title)}</h1>
            <div class="subtitle">${escapeHtml(table.subtitle)}</div>
          </div>
          <div class="stats">
            <div class="stat-box"><div class="val">${escapeHtml(table.rows.size.toBengaliDigits())} জন</div><div class="lbl">মোট শিক্ষার্থী</div></div>
            <div class="stat-box"><div class="val">${escapeHtml(table.avgPercentage.roundToInt().toBengaliDigits())}%</div><div class="lbl">গড় নম্বর</div></div>
            <div class="stat-box"><div class="val">${escapeHtml(table.highestPercentage.roundToInt().toBengaliDigits())}%</div><div class="lbl">সর্বোচ্চ নম্বর</div></div>
            <div class="stat-box"><div class="val">${escapeHtml(table.passRate.roundToInt().toBengaliDigits())}%</div><div class="lbl">পাসের হার</div></div>
          </div>
          <table class="sheet">
            <thead>
              <tr>
                <th>স্থান</th>
                <th>শিক্ষার্থীর নাম</th>
                <th>শ্রেণি</th>
                <th>রোল</th>
                $headerColsHtml
                <th>মোট নম্বর</th>
                <th>শতকরা</th>
                <th>গ্রেড (GPA)</th>
                <th>মন্তব্য</th>
              </tr>
            </thead>
            <tbody>
              $bodyRowsHtml
            </tbody>
          </table>
          <div class="footer">
            <div class="footer-left">তৈরির তারিখ: ${escapeHtml(DateHelper.formatDisplayBn(DateHelper.todayIso()))} • CBS Physics</div>
            <div class="footer-right"><span class="sig-line">শিক্ষকের স্বাক্ষর</span></div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun suggestedCsvFileName(isCombinedAllExams: Boolean): String {
        val date = DateHelper.todayIso()
        return if (isCombinedAllExams) {
            "cbs_physics_all_results_$date.csv"
        } else {
            "cbs_physics_results_sheet_$date.csv"
        }
    }

    suspend fun shareResultsCsvToGoogleSheet(
        context: Context,
        csvContent: String,
        rawFileName: String
    ): Result<Unit> {
        val fileResult = withContext(Dispatchers.IO) {
            runCatching {
                val safeName = rawFileName
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    .let { if (it.endsWith(".csv", ignoreCase = true)) it else "$it.csv" }

                val dir = File(context.cacheDir, "backups").apply { mkdirs() }
                dir.listFiles()?.forEach { old ->
                    if (old.isFile && old.name.startsWith("cbs_physics_") && old.name.endsWith(".csv") && old.name != safeName) {
                        old.delete()
                    }
                }
                val targetFile = File(dir, safeName)
                val canonicalDir = dir.canonicalPath + File.separator
                require(targetFile.canonicalPath.startsWith(canonicalDir)) {
                    "অবৈধ ফাইলের নাম"
                }
                targetFile.writeText(csvContent, Charsets.UTF_8)
                targetFile
            }
        }

        val file = fileResult.getOrElse { return Result.failure(it) }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "CBS Physics ফলাফল Google Sheet (${DateHelper.todayIso()})")
                putExtra(Intent.EXTRA_TEXT, "CBS Physics ফলাফল শিট — Google Sheets বা Excel-এ ওপেন করে প্রিন্ট করুন।")
                clipData = ClipData.newUri(context.contentResolver, "CBS Physics Results Sheet", contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Google Sheet / Drive-এ পাঠান")
            context.startActivity(chooser)
            Unit
        }
    }

    fun printResultsHtml(
        context: Context,
        htmlContent: String,
        jobTitle: String,
        isLandscape: Boolean
    ): Result<Unit> = runCatching {
        val webView = WebView(context).apply {
            settings.javaScriptEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
        }
        activePrintWebView?.destroy()
        activePrintWebView = webView

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean = true

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeView = view ?: return
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return
                val printAdapter = safeView.createPrintDocumentAdapter(jobTitle)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(
                        if (isLandscape) {
                            PrintAttributes.MediaSize.ISO_A4.asLandscape()
                        } else {
                            PrintAttributes.MediaSize.ISO_A4.asPortrait()
                        }
                    )
                    .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                    .build()
                printManager.print(jobTitle, printAdapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
        Unit
    }

    private fun escapeCsvCell(value: String): String {
        // Prevent CSV/spreadsheet formula injection in Google Sheets & Excel
        val neutralized = if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun escapeHtml(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    private fun formatPlainMark(value: Double): String {
        val rounded = value.roundToInt()
        return if (kotlin.math.abs(value - rounded) < 0.001) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    private fun Double.formatMarksAscii(): String = formatPlainMark(this)
}

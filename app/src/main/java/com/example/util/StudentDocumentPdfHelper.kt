package com.example.util

import android.content.Context
import com.example.data.local.ExamResultEntity
import com.example.data.local.StudentEntity
import java.util.Calendar
import kotlin.math.roundToInt

enum class StudentDocumentType(
    val labelBn: String,
    val shortLabelBn: String,
    val isLandscape: Boolean,
    val serialPrefix: String
) {
    MARKSHEET(
        labelBn = "ব্যক্তিগত মার্কশিট",
        shortLabelBn = "মার্কশিট",
        isLandscape = false,
        serialPrefix = "MS"
    ),
    CHARACTER_CERTIFICATE(
        labelBn = "চারিত্রিক সনদপত্র",
        shortLabelBn = "চারিত্রিক",
        isLandscape = true,
        serialPrefix = "CC"
    ),
    ATTESTATION_LETTER(
        labelBn = "প্রত্যয়ন পত্র",
        shortLabelBn = "প্রত্যয়ন",
        isLandscape = false,
        serialPrefix = "TL"
    ),
    CERTIFICATE(
        labelBn = "সার্টিফিকেট / প্রশংসাপত্র",
        shortLabelBn = "সার্টিফিকেট",
        isLandscape = true,
        serialPrefix = "CT"
    )
}

data class CertificateOptions(
    val serialNo: String,
    val issueDateIso: String = DateHelper.todayIso(),
    val sessionYear: String = Calendar.getInstance().get(Calendar.YEAR).toBengaliDigits(),
    val purposeOrReason: String = "",
    val achievementTitle: String = "কৃতিত্ব ও সাফল্যের সনদ",
    val achievementDetail: String = "",
    val customBody: String = "",
    val includeAttendance: Boolean = true,
    val attendancePercent: Int? = null,
    val includeAcademicResult: Boolean = true,
    val academicSummaryLine: String = "",
    val includeAdmissionDate: Boolean = true
)

object StudentDocumentPdfHelper {

    fun defaultCharacterBody(student: StudentEntity, institutionName: String, sessionYear: String): String {
        val isFemale = student.gender.contains("ছাত্রী")
        val studentTerm = if (isFemale) "ছাত্রী" else "ছাত্র"
        val goodWord = "ভদ্র, বিনয়ী ও কর্তব্যপরায়ণ"
        val secPart = if (student.section.isNotBlank()) " (${student.section} শাখা)" else ""
        val guardianPart = if (student.guardianName.isNotBlank()) " পিতা/অভিভাবক: ${student.guardianName}," else ""
        val dobPart = if (student.dateOfBirth.isNotBlank()) {
            " জন্ম তারিখ: ${DateHelper.formatDisplayBn(student.dateOfBirth)}।"
        } else {
            ""
        }
        return "এই মর্মে প্রত্যয়ন করা যাচ্ছে যে, ${student.fullName},$guardianPart ${institutionName}-এর $sessionYear শিক্ষাবর্ষের ${student.className}$secPart, রোল নং ${student.rollNumber.toBengaliDigits()} (স্টুডেন্ট আইডি: ${student.displayStudentId()})-এর একজন নিয়মিত $studentTerm।$dobPart আমার জানামতে সে অত্যন্ত $goodWord এবং তাঁর নৈতিক চরিত্র উত্তম। শিক্ষাঙ্গনে তাঁর আচরণ প্রশংসনীয় এবং তিনি কখনো কোনো রাষ্ট্রবিরোধী বা শৃঙ্খলাভঙ্গকারী কাজে জড়িত ছিলেন না। আমি তাঁর সর্বাঙ্গীণ মঙ্গল ও উজ্জ্বল ভবিষ্যৎ কামনা করি।"
    }

    fun defaultAttestationBody(
        student: StudentEntity,
        institutionName: String,
        sessionYear: String,
        purpose: String,
        includeAdmissionDate: Boolean,
        includeAttendance: Boolean,
        attendancePercent: Int?,
        includeResult: Boolean,
        academicSummaryLine: String
    ): String {
        val isFemale = student.gender.contains("ছাত্রী")
        val studentTerm = if (isFemale) "ছাত্রী" else "ছাত্র"
        val secPart = if (student.section.isNotBlank()) " (${student.section} শাখা)" else ""
        val guardianPart = if (student.guardianName.isNotBlank()) " পিতা/অভিভাবক: ${student.guardianName}," else ""
        val admPart = if (includeAdmissionDate && student.admissionDate.isNotBlank()) {
            " তিনি ${DateHelper.formatDisplayBn(student.admissionDate)} তারিখে অত্র প্রতিষ্ঠানে ভর্তি হয়েছেন।"
        } else {
            ""
        }
        val attPart = if (includeAttendance && attendancePercent != null) {
            " তাঁর শ্রেণি উপস্থিতির হার প্রায় ${attendancePercent.toBengaliDigits()}%।"
        } else {
            ""
        }
        val resPart = if (includeResult && academicSummaryLine.isNotBlank()) {
            " তাঁর সর্বশেষ একাডেমিক ফলাফল: $academicSummaryLine।"
        } else {
            ""
        }
        val purposePart = if (purpose.isNotBlank()) {
            " এই প্রত্যয়ন পত্রটি $purpose প্রয়োজনে প্রদান করা হলো।"
        } else {
            " তাঁর অনুরোধক্রমে এই প্রত্যয়ন পত্রটি প্রদান করা হলো।"
        }
        return "এই মর্মে প্রত্যয়ন করা যাচ্ছে যে, ${student.fullName},$guardianPart বর্তমানে ${institutionName}-এর $sessionYear শিক্ষাবর্ষের ${student.className}$secPart, রোল নং ${student.rollNumber.toBengaliDigits()} (স্টুডেন্ট আইডি: ${student.displayStudentId()})-এর একজন নিয়মিত ও বৈধ $studentTerm।$admPart$attPart$resPart আমার জানামতে তাঁর চরিত্র উত্তম এবং তিনি প্রতিষ্ঠানের সকল নিয়ম-কানুন মেনে চলেন।$purposePart আমি তাঁর সার্বিক সাফল্য ও উজ্জ্বল ভবিষ্যৎ কামনা করি।"
    }

    fun defaultCertificateDetail(
        student: StudentEntity,
        institutionName: String,
        examName: String?,
        positionInfo: ExamPositionInfo?,
        gradeInfo: GradeInfo?
    ): String {
        val secPart = if (student.section.isNotBlank()) " (${student.section})" else ""
        return when {
            !examName.isNullOrBlank() && positionInfo != null && gradeInfo != null && gradeInfo.isPass ->
                "${student.className}$secPart, রোল ${student.rollNumber.toBengaliDigits()} হিসেবে \"$examName\" পরীক্ষায় ${formatPositionBn(positionInfo.position)} স্থান এবং জিপিএ ${gradeInfo.gpa.formatDecimalBn(2)} (${gradeInfo.letter}) অর্জন করে অসাধারণ কৃতিত্বের স্বাক্ষর রাখার জন্য ${institutionName}-এর পক্ষ থেকে এই সনদপত্র প্রদান করা হলো।"
            !examName.isNullOrBlank() && gradeInfo != null ->
                "${student.className}$secPart, রোল ${student.rollNumber.toBengaliDigits()} হিসেবে \"$examName\" পরীক্ষায় জিপিএ ${gradeInfo.gpa.formatDecimalBn(2)} (${gradeInfo.letter}) অর্জন করায় ${institutionName}-এর পক্ষ থেকে এই প্রশংসাপত্র প্রদান করা হলো।"
            else ->
                "${student.className}$secPart, রোল ${student.rollNumber.toBengaliDigits()} হিসেবে ${institutionName}-এ নিয়মিত অধ্যয়ন, শৃঙ্খলাবোধ ও প্রশংসনীয় অগ্রগতির স্বীকৃতিস্বরূপ এই সনদপত্র প্রদান করা হলো।"
        }
    }

    fun buildIndividualMarksheetHtml(
        student: StudentEntity,
        examTitle: String,
        results: List<ExamResultEntity>,
        positionInfo: ExamPositionInfo?,
        config: DocumentInstitutionConfig,
        serialNo: String,
        issueDateIso: String = DateHelper.todayIso(),
        isCombinedAllExams: Boolean = false,
        attendancePercent: Int? = null
    ): String {
        val totalObtained = results.sumOf { it.obtainedMarks }
        val totalFull = results.sumOf { it.fullMarks }
        val overallPct = GradeCalculator.percentage(totalObtained, totalFull)
        val overallGrade = GradeCalculator.averageGpa(results)
        val secPart = if (student.section.isNotBlank()) " (${student.section})" else ""
        val statusClass = if (overallGrade.isPass) "pass" else "fail"
        val statusText = if (overallGrade.isPass) "উত্তীর্ণ" else "অনুত্তীর্ণ"

        val orderedResults = if (isCombinedAllExams) {
            results.sortedWith(compareBy<ExamResultEntity>({ it.examName }, { it.subject }))
        } else {
            results.sortedBy { it.subject }
        }

        val rowsHtml = orderedResults.mapIndexed { idx, res ->
            val g = GradeCalculator.evaluate(res.obtainedMarks, res.fullMarks)
            val pct = GradeCalculator.percentage(res.obtainedMarks, res.fullMarks)
            val subLabel = if (isCombinedAllExams) {
                "${escapeHtml(res.subject)} <span class=\"exam-tag\">(${escapeHtml(res.examName)})</span>"
            } else {
                escapeHtml(res.subject)
            }
            val rowStatusClass = if (g.isPass) "pass" else "fail"
            val rowStatusText = if (g.isPass) "উত্তীর্ণ" else "অনুত্তীর্ণ"
            """
            <tr>
              <td class="center">${escapeHtml((idx + 1).toBengaliDigits())}</td>
              <td class="subject">$subLabel</td>
              <td class="center">${escapeHtml(res.fullMarks.formatMarks())}</td>
              <td class="center bold">${escapeHtml(res.obtainedMarks.formatMarks())}</td>
              <td class="center">${escapeHtml(pct.roundToInt().toBengaliDigits())}%</td>
              <td class="center $rowStatusClass">${escapeHtml(g.letter)}</td>
              <td class="center">${escapeHtml(g.gpa.formatDecimalBn(2))}</td>
              <td class="center $rowStatusClass">$rowStatusText</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val instSub = config.institutionSubtitle.takeIf { it.isNotBlank() }?.let {
            "<div class=\"inst-sub\">${escapeHtml(it)}</div>"
        }.orEmpty()
        val instMeta = listOfNotNull(
            config.institutionAddress.takeIf { it.isNotBlank() },
            config.institutionPhone.takeIf { it.isNotBlank() }?.let { "মোবাইল: $it" }
        ).joinToString(" • ").let {
            if (it.isNotBlank()) "<div class=\"inst-meta\">${escapeHtml(it)}</div>" else ""
        }

        val posValue = positionInfo?.let {
            "${formatPositionBn(it.position)} (${it.totalStudents.toBengaliDigits()} জনে)"
        } ?: "—"

        val attendanceCell = if (attendancePercent != null) {
            "<div class=\"info-item\"><span>উপস্থিতির হার:</span> <strong>${escapeHtml(attendancePercent.toBengaliDigits())}%</strong></div>"
        } else {
            ""
        }
        val dobCell = if (student.dateOfBirth.isNotBlank()) {
            "<div class=\"info-item\"><span>জন্ম তারিখ:</span> <strong>${escapeHtml(DateHelper.formatDisplayBn(student.dateOfBirth))}</strong></div>"
        } else {
            ""
        }
        val dobRowHtml = if (dobCell.isNotBlank() || attendanceCell.isNotBlank()) {
            "<div class=\"info-row\">$dobCell$attendanceCell</div>"
        } else {
            ""
        }
        val guardianLine = student.guardianName.takeIf { it.isNotBlank() }?.let {
            "<div class=\"info-item\"><span>পিতা/অভিভাবক:</span> <strong>${escapeHtml(it)}</strong></div>"
        }.orEmpty()
        val sigNameHtml = config.signatoryName.takeIf { it.isNotBlank() }?.let {
            "<div class=\"sig-name\">${escapeHtml(it)}</div>"
        }.orEmpty()

        return """
        <!DOCTYPE html>
        <html lang="bn">
        <head>
          <meta charset="UTF-8" />
          <title>${escapeHtml(student.fullName)} — মার্কশিট</title>
          <style>
            @page { size: A4 portrait; margin: 12mm; }
            * { box-sizing: border-box; }
            body {
              font-family: "Noto Sans Bengali", "Roboto", sans-serif;
              color: #0f172a;
              margin: 0;
              padding: 0;
              background: #ffffff;
            }
            .page-frame {
              border: 2px solid #0f766e;
              border-radius: 10px;
              padding: 20px 22px;
              min-height: 268mm;
              position: relative;
              background: #ffffff;
            }
            .inner-border {
              border: 1px solid #99f6e4;
              border-radius: 6px;
              padding: 18px 20px;
              min-height: 256mm;
              display: flex;
              flex-direction: column;
              justify-content: space-between;
            }
            .doc-header {
              text-align: center;
              border-bottom: 2px double #0f766e;
              padding-bottom: 12px;
              margin-bottom: 14px;
            }
            .crest {
              width: 48px;
              height: 48px;
              margin: 0 auto 6px auto;
              border-radius: 50%;
              background: linear-gradient(135deg, #0f766e, #0284c7);
              color: #ffffff;
              line-height: 48px;
              font-weight: 800;
              font-size: 14px;
              letter-spacing: 0.5px;
            }
            .inst-name {
              font-size: 24px;
              font-weight: 800;
              color: #0f766e;
              margin: 0;
            }
            .inst-sub { font-size: 12.5px; color: #334155; margin-top: 2px; font-weight: 600; }
            .inst-meta { font-size: 11px; color: #64748b; margin-top: 3px; }
            .doc-badge {
              display: inline-block;
              margin-top: 10px;
              padding: 4px 20px;
              background: #0f766e;
              color: #ffffff;
              border-radius: 999px;
              font-size: 13px;
              font-weight: 700;
              letter-spacing: 0.3px;
            }
            .meta-bar {
              display: table;
              width: 100%;
              font-size: 11px;
              color: #475569;
              margin-bottom: 12px;
            }
            .meta-left { display: table-cell; text-align: left; }
            .meta-right { display: table-cell; text-align: right; }
            .student-card {
              background: #f0fdfa;
              border: 1px solid #99f6e4;
              border-radius: 8px;
              padding: 12px 14px;
              margin-bottom: 14px;
            }
            .info-grid {
              display: table;
              width: 100%;
              border-collapse: separate;
              border-spacing: 0 5px;
            }
            .info-row { display: table-row; }
            .info-item {
              display: table-cell;
              width: 50%;
              font-size: 12px;
              padding-right: 10px;
              vertical-align: top;
            }
            .info-item span { color: #475569; }
            .info-item strong { color: #0f172a; }
            .exam-banner {
              text-align: center;
              font-size: 13.5px;
              font-weight: 700;
              color: #1e3a8a;
              background: #eff6ff;
              border: 1px solid #bfdbfe;
              border-radius: 6px;
              padding: 7px 10px;
              margin-bottom: 12px;
            }
            table.marks {
              width: 100%;
              border-collapse: collapse;
              font-size: 12px;
              margin-bottom: 14px;
            }
            table.marks th {
              background: #0f766e;
              color: #ffffff;
              border: 1px solid #0d625b;
              padding: 8px 6px;
              text-align: center;
              font-weight: 700;
            }
            table.marks td {
              border: 1px solid #cbd5e1;
              padding: 7px 7px;
              vertical-align: middle;
            }
            table.marks tbody tr:nth-child(even) { background: #f8fafc; }
            td.subject { text-align: left; font-weight: 600; }
            td.center { text-align: center; white-space: nowrap; }
            td.bold { font-weight: 700; color: #0f172a; }
            .exam-tag { font-size: 10px; color: #64748b; font-weight: 400; }
            td.pass, .pass { color: #15803d; font-weight: 700; }
            td.fail, .fail { color: #b91c1c; font-weight: 700; }
            table.marks tfoot td {
              background: #f1f5f9;
              font-weight: 800;
              border-top: 2px solid #0f766e;
            }
            .summary-grid {
              display: table;
              width: 100%;
              border-collapse: separate;
              border-spacing: 8px 0;
              margin: 12px -8px 14px -8px;
            }
            .sum-box {
              display: table-cell;
              width: 25%;
              border: 1px solid #cbd5e1;
              border-radius: 8px;
              padding: 9px 6px;
              text-align: center;
              background: #f8fafc;
            }
            .sum-val { font-size: 15px; font-weight: 800; color: #0f172a; }
            .sum-lbl { font-size: 10px; color: #64748b; margin-top: 2px; }
            .grade-scale {
              border: 1px solid #e2e8f0;
              border-radius: 6px;
              padding: 7px 10px;
              font-size: 9.8px;
              color: #475569;
              text-align: center;
              background: #fafafa;
              margin-bottom: 14px;
            }
            .sig-section {
              display: table;
              width: 100%;
              margin-top: 34px;
              padding-top: 10px;
            }
            .sig-col {
              display: table-cell;
              width: 33.33%;
              text-align: center;
              vertical-align: bottom;
              font-size: 11px;
              color: #334155;
            }
            .sig-line {
              display: inline-block;
              border-top: 1px solid #334155;
              padding-top: 5px;
              min-width: 135px;
              font-weight: 600;
            }
            .sig-name { font-size: 11px; font-weight: 700; color: #0f172a; margin-bottom: 2px; }
            .seal-box {
              display: inline-block;
              border: 1px dashed #94a3b8;
              border-radius: 50%;
              width: 68px;
              height: 68px;
              line-height: 68px;
              font-size: 9.5px;
              color: #94a3b8;
            }
            .doc-footer {
              text-align: center;
              font-size: 9.5px;
              color: #94a3b8;
              border-top: 1px solid #e2e8f0;
              padding-top: 8px;
              margin-top: 12px;
            }
          </style>
        </head>
        <body>
          <div class="page-frame">
            <div class="inner-border">
              <div>
                <div class="doc-header">
                  <div class="crest">CBS</div>
                  <h1 class="inst-name">${escapeHtml(config.institutionName)}</h1>
                  $instSub
                  $instMeta
                  <div class="doc-badge">একাডেমিক নম্বরপত্র / মার্কশিট</div>
                </div>

                <div class="meta-bar">
                  <div class="meta-left">স্মারক নং: <strong>${escapeHtml(serialNo)}</strong></div>
                  <div class="meta-right">প্রকাশের তারিখ: <strong>${escapeHtml(DateHelper.formatDisplayBn(issueDateIso))}</strong></div>
                </div>

                <div class="student-card">
                  <div class="info-grid">
                    <div class="info-row">
                      <div class="info-item"><span>শিক্ষার্থীর নাম:</span> <strong>${escapeHtml(student.fullName)}</strong></div>
                      <div class="info-item"><span>স্টুডেন্ট আইডি:</span> <strong>${escapeHtml(student.displayStudentId())}</strong></div>
                    </div>
                    <div class="info-row">
                      <div class="info-item"><span>শ্রেণি:</span> <strong>${escapeHtml(student.className + secPart)}</strong></div>
                      <div class="info-item"><span>রোল নম্বর:</span> <strong>${escapeHtml(student.rollNumber.toBengaliDigits())}</strong></div>
                    </div>
                    <div class="info-row">
                      $guardianLine
                      <div class="info-item"><span>মোবাইল নম্বর:</span> <strong>${escapeHtml(student.guardianPhone.toBengaliDigits().ifBlank { "—" })}</strong></div>
                    </div>
                    $dobRowHtml
                  </div>
                </div>

                <div class="exam-banner">পরীক্ষা: ${escapeHtml(examTitle)}</div>

                <table class="marks">
                  <thead>
                    <tr>
                      <th style="width: 7%;">ক্র.</th>
                      <th style="width: 33%;">বিষয়ের নাম</th>
                      <th style="width: 11%;">পূর্ণমান</th>
                      <th style="width: 12%;">প্রাপ্ত নম্বর</th>
                      <th style="width: 10%;">শতকরা</th>
                      <th style="width: 9%;">গ্রেড</th>
                      <th style="width: 8%;">জিপিএ</th>
                      <th style="width: 10%;">মন্তব্য</th>
                    </tr>
                  </thead>
                  <tbody>
                    $rowsHtml
                  </tbody>
                  <tfoot>
                    <tr>
                      <td colspan="2" style="text-align: right; padding-right: 10px;">সর্বমোট নম্বর</td>
                      <td class="center">${escapeHtml(totalFull.formatMarks())}</td>
                      <td class="center">${escapeHtml(totalObtained.formatMarks())}</td>
                      <td class="center">${escapeHtml(overallPct.roundToInt().toBengaliDigits())}%</td>
                      <td class="center $statusClass">${escapeHtml(overallGrade.letter)}</td>
                      <td class="center">${escapeHtml(overallGrade.gpa.formatDecimalBn(2))}</td>
                      <td class="center $statusClass">$statusText</td>
                    </tr>
                  </tfoot>
                </table>

                <div class="summary-grid">
                  <div class="sum-box">
                    <div class="sum-val">${escapeHtml(totalObtained.formatMarks())} / ${escapeHtml(totalFull.formatMarks())}</div>
                    <div class="sum-lbl">মোট প্রাপ্ত নম্বর</div>
                  </div>
                  <div class="sum-box">
                    <div class="sum-val ${statusClass}">${escapeHtml(overallGrade.gpa.formatDecimalBn(2))} (${escapeHtml(overallGrade.letter)})</div>
                    <div class="sum-lbl">জিপিএ ও লেটার গ্রেড</div>
                  </div>
                  <div class="sum-box">
                    <div class="sum-val">${escapeHtml(posValue)}</div>
                    <div class="sum-lbl">মেধা অবস্থান</div>
                  </div>
                  <div class="sum-box">
                    <div class="sum-val ${statusClass}">$statusText</div>
                    <div class="sum-lbl">চূড়ান্ত ফলাফল</div>
                  </div>
                </div>

                <div class="grade-scale">
                  <strong>গ্রেডিং পদ্ধতি (NCTB ৫.০০ স্কেল):</strong>
                  ৮০–১০০%: A+ (৫.০০) • ৭০–৭৯%: A (৪.০০) • ৬০–৬৯%: A- (৩.৫০) • ৫০–৫৯%: B (৩.০০) • ৪০–৪৯%: C (২.০০) • ৩৩–৩৯%: D (১.০০) • ০–৩২%: F (০.০০)
                </div>
              </div>

              <div>
                <div class="sig-section">
                  <div class="sig-col">
                    <div class="sig-line">অভিভাবকের স্বাক্ষর</div>
                  </div>
                  <div class="sig-col">
                    <div class="seal-box">প্রতিষ্ঠানের সিল</div>
                  </div>
                  <div class="sig-col">
                    $sigNameHtml
                    <div class="sig-line">${escapeHtml(config.signatoryTitle)}</div>
                  </div>
                </div>
                <div class="doc-footer">
                  ${escapeHtml(config.institutionName)} • ডিজিটাল মার্কশিট • তৈরির তারিখ: ${escapeHtml(DateHelper.formatDisplayBn(DateHelper.todayIso()))}
                </div>
              </div>
            </div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun buildCharacterCertificateHtml(
        student: StudentEntity,
        config: DocumentInstitutionConfig,
        options: CertificateOptions
    ): String {
        val bodyText = options.customBody.ifBlank {
            defaultCharacterBody(student, config.institutionName, options.sessionYear)
        }
        return buildLandscapeOrnateCertificateHtml(
            pageTitle = "${student.fullName} — চারিত্রিক সনদপত্র",
            badgeTitle = "চারিত্রিক সনদপত্র",
            badgeSubtitle = "CHARACTER CERTIFICATE",
            student = student,
            config = config,
            serialNo = options.serialNo,
            issueDateIso = options.issueDateIso,
            accentPrimary = "#0f5c4d",
            accentGold = "#b45309",
            accentTint = "#f0fdfa",
            bodyParagraph = bodyText,
            highlightRibbon = null,
            extraDetailRows = buildList {
                add("শিক্ষাবর্ষ" to options.sessionYear)
                add("শ্রেণি ও রোল" to "${student.className}${if (student.section.isNotBlank()) " (${student.section})" else ""} • রোল ${student.rollNumber.toBengaliDigits()}")
                if (student.guardianName.isNotBlank()) add("পিতা / অভিভাবক" to student.guardianName)
                if (student.address.isNotBlank()) add("ঠিকানা" to student.address)
            }
        )
    }

    fun buildAchievementCertificateHtml(
        student: StudentEntity,
        config: DocumentInstitutionConfig,
        options: CertificateOptions
    ): String {
        val bodyText = options.customBody.ifBlank { options.achievementDetail }
        return buildLandscapeOrnateCertificateHtml(
            pageTitle = "${student.fullName} — সার্টিফিকেট",
            badgeTitle = options.achievementTitle.ifBlank { "সার্টিফিকেট ও প্রশংসাপত্র" },
            badgeSubtitle = "CERTIFICATE OF ACHIEVEMENT",
            student = student,
            config = config,
            serialNo = options.serialNo,
            issueDateIso = options.issueDateIso,
            accentPrimary = "#1e3a8a",
            accentGold = "#c2410c",
            accentTint = "#eff6ff",
            bodyParagraph = bodyText,
            highlightRibbon = student.fullName,
            extraDetailRows = buildList {
                add("স্টুডেন্ট আইডি" to student.displayStudentId())
                add("শ্রেণি ও রোল" to "${student.className}${if (student.section.isNotBlank()) " (${student.section})" else ""} • রোল ${student.rollNumber.toBengaliDigits()}")
                if (options.academicSummaryLine.isNotBlank()) {
                    add("অর্জন / ফলাফল" to options.academicSummaryLine)
                }
            }
        )
    }

    private fun buildLandscapeOrnateCertificateHtml(
        pageTitle: String,
        badgeTitle: String,
        badgeSubtitle: String,
        student: StudentEntity,
        config: DocumentInstitutionConfig,
        serialNo: String,
        issueDateIso: String,
        accentPrimary: String,
        accentGold: String,
        accentTint: String,
        bodyParagraph: String,
        highlightRibbon: String?,
        extraDetailRows: List<Pair<String, String>>
    ): String {
        val instSub = config.institutionSubtitle.takeIf { it.isNotBlank() }?.let {
            "<div class=\"inst-sub\">${escapeHtml(it)}</div>"
        }.orEmpty()
        val instMeta = listOfNotNull(
            config.institutionAddress.takeIf { it.isNotBlank() },
            config.institutionPhone.takeIf { it.isNotBlank() }?.let { "যোগাযোগ: $it" }
        ).joinToString(" • ").let {
            if (it.isNotBlank()) "<div class=\"inst-meta\">${escapeHtml(it)}</div>" else ""
        }
        val sigNameHtml = config.signatoryName.takeIf { it.isNotBlank() }?.let {
            "<div class=\"sig-name\">${escapeHtml(it)}</div>"
        }.orEmpty()

        val highlightHtml = if (!highlightRibbon.isNullOrBlank()) {
            """
            <div class="awarded-to-label">সাদরে প্রদান করা হলো</div>
            <div class="recipient-name">${escapeHtml(highlightRibbon)}</div>
            """.trimIndent()
        } else {
            ""
        }

        val detailChipsHtml = extraDetailRows.joinToString("") { (k, v) ->
            "<div class=\"detail-chip\"><span>${escapeHtml(k)}:</span> <strong>${escapeHtml(v)}</strong></div>"
        }

        return """
        <!DOCTYPE html>
        <html lang="bn">
        <head>
          <meta charset="UTF-8" />
          <title>${escapeHtml(pageTitle)}</title>
          <style>
            @page { size: A4 landscape; margin: 10mm; }
            * { box-sizing: border-box; }
            body {
              font-family: "Noto Sans Bengali", "Roboto", sans-serif;
              color: #0f172a;
              margin: 0;
              padding: 0;
              background: #ffffff;
            }
            .outer-frame {
              border: 5px solid $accentPrimary;
              padding: 6px;
              min-height: 186mm;
              background: #ffffff;
              position: relative;
            }
            .gold-frame {
              border: 2.5px solid $accentGold;
              padding: 18px 34px 16px 34px;
              min-height: 179mm;
              background: radial-gradient(circle at center, #ffffff 58%, $accentTint 100%);
              display: flex;
              flex-direction: column;
              justify-content: space-between;
              position: relative;
            }
            .corner {
              position: absolute;
              width: 30px;
              height: 30px;
              border: 3px solid $accentGold;
            }
            .c-tl { top: 8px; left: 8px; border-right: none; border-bottom: none; }
            .c-tr { top: 8px; right: 8px; border-left: none; border-bottom: none; }
            .c-bl { bottom: 8px; left: 8px; border-right: none; border-top: none; }
            .c-br { bottom: 8px; right: 8px; border-left: none; border-top: none; }
            .watermark {
              position: absolute;
              top: 50%;
              left: 50%;
              transform: translate(-50%, -50%) rotate(-18deg);
              font-size: 96px;
              font-weight: 900;
              color: $accentPrimary;
              opacity: 0.04;
              letter-spacing: 12px;
              pointer-events: none;
              white-space: nowrap;
            }
            .top-meta {
              display: table;
              width: 100%;
              font-size: 11.5px;
              color: #475569;
              margin-bottom: 4px;
            }
            .top-meta-left { display: table-cell; text-align: left; }
            .top-meta-right { display: table-cell; text-align: right; }
            .header { text-align: center; }
            .crest {
              width: 56px;
              height: 56px;
              margin: 0 auto 6px auto;
              border-radius: 50%;
              border: 2.5px solid $accentGold;
              background: $accentPrimary;
              color: #ffffff;
              line-height: 51px;
              font-weight: 800;
              font-size: 16px;
              letter-spacing: 1px;
            }
            .inst-name {
              font-size: 28px;
              font-weight: 800;
              color: $accentPrimary;
              margin: 0;
              line-height: 1.2;
            }
            .inst-sub { font-size: 13px; color: #334155; font-weight: 600; margin-top: 2px; }
            .inst-meta { font-size: 11.5px; color: #64748b; margin-top: 2px; }
            .title-wrap { text-align: center; margin: 14px 0 8px 0; }
            .title-badge {
              display: inline-block;
              padding: 7px 34px;
              background: linear-gradient(90deg, $accentPrimary, $accentGold);
              color: #ffffff;
              border-radius: 999px;
              font-size: 21px;
              font-weight: 800;
              letter-spacing: 0.6px;
            }
            .title-en {
              font-size: 10.5px;
              letter-spacing: 3px;
              color: $accentGold;
              font-weight: 700;
              margin-top: 5px;
            }
            .awarded-to-label {
              text-align: center;
              font-size: 13px;
              color: #475569;
              margin-top: 6px;
            }
            .recipient-name {
              text-align: center;
              font-size: 27px;
              font-weight: 800;
              color: $accentPrimary;
              border-bottom: 2px solid $accentGold;
              display: inline-block;
              padding: 2px 30px 4px 30px;
              margin-top: 2px;
            }
            .center-wrap { text-align: center; }
            .body-text {
              font-size: 15.5px;
              line-height: 1.95;
              color: #1e293b;
              text-align: justify;
              max-width: 92%;
              margin: 12px auto 10px auto;
              text-indent: 28px;
            }
            .detail-strip {
              text-align: center;
              margin: 6px auto 4px auto;
            }
            .detail-chip {
              display: inline-block;
              border: 1px solid #cbd5e1;
              background: rgba(255,255,255,0.88);
              border-radius: 999px;
              padding: 4px 14px;
              margin: 3px 5px;
              font-size: 11.5px;
              color: #334155;
            }
            .detail-chip span { color: #64748b; }
            .detail-chip strong { color: #0f172a; }
            .sig-row {
              display: table;
              width: 100%;
              margin-top: 26px;
              padding: 0 18px;
            }
            .sig-cell {
              display: table-cell;
              width: 33.33%;
              text-align: center;
              vertical-align: bottom;
            }
            .sig-line {
              display: inline-block;
              border-top: 1.5px solid #334155;
              min-width: 185px;
              padding-top: 5px;
              font-size: 12.5px;
              font-weight: 700;
              color: #1e293b;
            }
            .sig-name {
              font-size: 13px;
              font-weight: 800;
              color: $accentPrimary;
              margin-bottom: 3px;
            }
            .seal {
              display: inline-block;
              width: 78px;
              height: 78px;
              border-radius: 50%;
              border: 2px dashed $accentGold;
              line-height: 74px;
              font-size: 10.5px;
              font-weight: 700;
              color: $accentGold;
              opacity: 0.85;
            }
            .date-text { font-size: 12px; color: #334155; font-weight: 600; margin-bottom: 4px; }
          </style>
        </head>
        <body>
          <div class="outer-frame">
            <div class="gold-frame">
              <div class="corner c-tl"></div>
              <div class="corner c-tr"></div>
              <div class="corner c-bl"></div>
              <div class="corner c-br"></div>
              <div class="watermark">${escapeHtml(config.institutionName)}</div>

              <div>
                <div class="top-meta">
                  <div class="top-meta-left">স্মারক নং: <strong>${escapeHtml(serialNo)}</strong></div>
                  <div class="top-meta-right">তারিখ: <strong>${escapeHtml(DateHelper.formatDisplayBn(issueDateIso))}</strong></div>
                </div>
                <div class="header">
                  <div class="crest">CBS</div>
                  <h1 class="inst-name">${escapeHtml(config.institutionName)}</h1>
                  $instSub
                  $instMeta
                </div>
                <div class="title-wrap">
                  <div class="title-badge">${escapeHtml(badgeTitle)}</div>
                  <div class="title-en">${escapeHtml(badgeSubtitle)}</div>
                </div>
                <div class="center-wrap">$highlightHtml</div>
                <p class="body-text">${escapeHtml(bodyParagraph)}</p>
                <div class="detail-strip">$detailChipsHtml</div>
              </div>

              <div class="sig-row">
                <div class="sig-cell">
                  <div class="date-text">${escapeHtml(DateHelper.formatDisplayBn(issueDateIso))}</div>
                  <div class="sig-line">প্রদানের তারিখ ও যাচাই</div>
                </div>
                <div class="sig-cell">
                  <div class="seal">অফিসিয়াল সিল</div>
                </div>
                <div class="sig-cell">
                  $sigNameHtml
                  <div class="sig-line">${escapeHtml(config.signatoryTitle)}</div>
                </div>
              </div>
            </div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun buildAttestationLetterHtml(
        student: StudentEntity,
        config: DocumentInstitutionConfig,
        options: CertificateOptions
    ): String {
        val bodyText = options.customBody.ifBlank {
            defaultAttestationBody(
                student = student,
                institutionName = config.institutionName,
                sessionYear = options.sessionYear,
                purpose = options.purposeOrReason,
                includeAdmissionDate = options.includeAdmissionDate,
                includeAttendance = options.includeAttendance,
                attendancePercent = options.attendancePercent,
                includeResult = options.includeAcademicResult,
                academicSummaryLine = options.academicSummaryLine
            )
        }

        val instSub = config.institutionSubtitle.takeIf { it.isNotBlank() }?.let {
            "<div class=\"inst-sub\">${escapeHtml(it)}</div>"
        }.orEmpty()
        val instMeta = listOfNotNull(
            config.institutionAddress.takeIf { it.isNotBlank() },
            config.institutionPhone.takeIf { it.isNotBlank() }?.let { "মোবাইল: $it" }
        ).joinToString(" • ").let {
            if (it.isNotBlank()) "<div class=\"inst-meta\">${escapeHtml(it)}</div>" else ""
        }
        val sigNameHtml = config.signatoryName.takeIf { it.isNotBlank() }?.let {
            "<div class=\"sig-name\">${escapeHtml(it)}</div>"
        }.orEmpty()

        val secPart = if (student.section.isNotBlank()) " (${student.section})" else ""
        val rowsHtml = buildList {
            add("শিক্ষার্থীর নাম" to student.fullName)
            add("স্টুডেন্ট আইডি" to student.displayStudentId())
            add("শ্রেণি ও রোল" to "${student.className}$secPart • রোল ${student.rollNumber.toBengaliDigits()}")
            add("শিক্ষাবর্ষ" to options.sessionYear)
            if (student.guardianName.isNotBlank()) add("পিতা / অভিভাবক" to student.guardianName)
            if (student.guardianPhone.isNotBlank()) add("মোবাইল নম্বর" to student.guardianPhone.toBengaliDigits())
            if (student.dateOfBirth.isNotBlank()) add("জন্ম তারিখ" to DateHelper.formatDisplayBn(student.dateOfBirth))
            if (student.bloodGroup.isNotBlank()) add("রক্তের গ্রুপ" to student.bloodGroup)
            if (options.includeAdmissionDate && student.admissionDate.isNotBlank()) {
                add("ভর্তির তারিখ" to DateHelper.formatDisplayBn(student.admissionDate))
            }
            if (student.address.isNotBlank()) add("ঠিকানা" to student.address)
            if (options.includeAttendance && options.attendancePercent != null) {
                add("উপস্থিতির হার" to "${options.attendancePercent.toBengaliDigits()}%")
            }
            if (options.includeAcademicResult && options.academicSummaryLine.isNotBlank()) {
                add("সর্বশেষ ফলাফল" to options.academicSummaryLine)
            }
        }.joinToString("") { (k, v) ->
            "<tr><td class=\"lbl\">${escapeHtml(k)}</td><td class=\"sep\">:</td><td class=\"val\">${escapeHtml(v)}</td></tr>"
        }

        val purposeRow = options.purposeOrReason.takeIf { it.isNotBlank() }?.let {
            "<div class=\"subject-line\"><strong>বিষয়:</strong> ${escapeHtml(it)}-এর জন্য প্রত্যয়ন পত্র প্রদান প্রসঙ্গে।</div>"
        }.orEmpty()

        return """
        <!DOCTYPE html>
        <html lang="bn">
        <head>
          <meta charset="UTF-8" />
          <title>${escapeHtml(student.fullName)} — প্রত্যয়ন পত্র</title>
          <style>
            @page { size: A4 portrait; margin: 14mm; }
            * { box-sizing: border-box; }
            body {
              font-family: "Noto Sans Bengali", "Roboto", sans-serif;
              color: #0f172a;
              margin: 0;
              padding: 0;
              background: #ffffff;
            }
            .sheet {
              border: 1.5px solid #cbd5e1;
              border-top: 6px solid #0f766e;
              border-radius: 6px;
              padding: 26px 30px;
              min-height: 265mm;
              display: flex;
              flex-direction: column;
              justify-content: space-between;
            }
            .header {
              text-align: center;
              border-bottom: 2px solid #0f766e;
              padding-bottom: 14px;
              margin-bottom: 16px;
            }
            .inst-name {
              font-size: 26px;
              font-weight: 800;
              color: #0f766e;
              margin: 0;
            }
            .inst-sub { font-size: 13px; color: #334155; font-weight: 600; margin-top: 3px; }
            .inst-meta { font-size: 11.5px; color: #64748b; margin-top: 3px; }
            .ref-row {
              display: table;
              width: 100%;
              font-size: 12px;
              color: #334155;
              margin-bottom: 20px;
            }
            .ref-left { display: table-cell; text-align: left; }
            .ref-right { display: table-cell; text-align: right; }
            .doc-title-wrap { text-align: center; margin: 10px 0 22px 0; }
            .doc-title {
              display: inline-block;
              font-size: 22px;
              font-weight: 800;
              color: #0f172a;
              border-bottom: 2.5px solid #0f766e;
              padding: 2px 24px 4px 24px;
            }
            .doc-en {
              font-size: 10.5px;
              letter-spacing: 2.2px;
              color: #0f766e;
              font-weight: 700;
              margin-top: 4px;
            }
            .subject-line {
              font-size: 13.5px;
              background: #f0fdfa;
              border-left: 4px solid #0f766e;
              padding: 8px 12px;
              margin-bottom: 18px;
              color: #1e293b;
            }
            .salutation {
              font-size: 14px;
              font-weight: 700;
              color: #0f172a;
              margin-bottom: 12px;
            }
            .body-text {
              font-size: 14.5px;
              line-height: 2.0;
              text-align: justify;
              color: #1e293b;
              margin: 0 0 20px 0;
              text-indent: 30px;
            }
            .info-box {
              border: 1px solid #cbd5e1;
              border-radius: 8px;
              padding: 12px 16px;
              background: #f8fafc;
              margin-top: 10px;
            }
            .info-box-title {
              font-size: 12.5px;
              font-weight: 700;
              color: #0f766e;
              margin-bottom: 8px;
              border-bottom: 1px solid #e2e8f0;
              padding-bottom: 5px;
            }
            table.details { width: 100%; border-collapse: collapse; font-size: 12.5px; }
            table.details td { padding: 4px 2px; vertical-align: top; }
            td.lbl { width: 32%; color: #475569; font-weight: 600; }
            td.sep { width: 4%; color: #64748b; }
            td.val { width: 64%; color: #0f172a; font-weight: 600; }
            .sig-section {
              display: table;
              width: 100%;
              margin-top: 52px;
            }
            .sig-left { display: table-cell; width: 45%; vertical-align: bottom; text-align: left; }
            .sig-right { display: table-cell; width: 55%; vertical-align: bottom; text-align: right; }
            .seal-circle {
              display: inline-block;
              width: 78px;
              height: 78px;
              border-radius: 50%;
              border: 1.5px dashed #94a3b8;
              line-height: 76px;
              text-align: center;
              font-size: 10px;
              color: #94a3b8;
            }
            .sig-block {
              display: inline-block;
              text-align: center;
              min-width: 195px;
            }
            .sig-name { font-size: 13px; font-weight: 800; color: #0f172a; margin-bottom: 2px; }
            .sig-line {
              border-top: 1.5px solid #334155;
              padding-top: 5px;
              font-size: 12.5px;
              font-weight: 700;
              color: #334155;
            }
            .sig-inst { font-size: 11px; color: #64748b; margin-top: 2px; }
            .footer-note {
              border-top: 1px solid #e2e8f0;
              margin-top: 18px;
              padding-top: 8px;
              text-align: center;
              font-size: 10px;
              color: #94a3b8;
            }
          </style>
        </head>
        <body>
          <div class="sheet">
            <div>
              <div class="header">
                <h1 class="inst-name">${escapeHtml(config.institutionName)}</h1>
                $instSub
                $instMeta
              </div>
              <div class="ref-row">
                <div class="ref-left">স্মারক নং: <strong>${escapeHtml(options.serialNo)}</strong></div>
                <div class="ref-right">তারিখ: <strong>${escapeHtml(DateHelper.formatDisplayBn(options.issueDateIso))}</strong></div>
              </div>
              <div class="doc-title-wrap">
                <div class="doc-title">প্রত্যয়ন পত্র</div>
                <div class="doc-en">TO WHOM IT MAY CONCERN</div>
              </div>
              $purposeRow
              <div class="salutation">সংশ্লিষ্ট সকল কর্তৃপক্ষের অবগতির জন্য,</div>
              <p class="body-text">${escapeHtml(bodyText)}</p>
              <div class="info-box">
                <div class="info-box-title">শিক্ষার্থীর সংক্ষিপ্ত বিবরণ</div>
                <table class="details">
                  $rowsHtml
                </table>
              </div>
            </div>

            <div>
              <div class="sig-section">
                <div class="sig-left">
                  <div class="seal-circle">অফিসিয়াল সিল</div>
                </div>
                <div class="sig-right">
                  <div class="sig-block">
                    $sigNameHtml
                    <div class="sig-line">${escapeHtml(config.signatoryTitle)}</div>
                    <div class="sig-inst">${escapeHtml(config.institutionName)}</div>
                  </div>
                </div>
              </div>
              <div class="footer-note">
                এই প্রত্যয়ন পত্রটি ${escapeHtml(config.institutionName)} অ্যাপের মাধ্যমে প্রস্তুত করা হয়েছে • ${escapeHtml(DateHelper.formatDisplayBn(options.issueDateIso))}
              </div>
            </div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun buildDocumentShareText(
        type: StudentDocumentType,
        student: StudentEntity,
        config: DocumentInstitutionConfig,
        options: CertificateOptions,
        examTitle: String = "",
        results: List<ExamResultEntity> = emptyList(),
        positionInfo: ExamPositionInfo? = null
    ): String {
        return when (type) {
            StudentDocumentType.MARKSHEET -> shareMarksheetText(student, examTitle, results, positionInfo)
            StudentDocumentType.CHARACTER_CERTIFICATE -> buildString {
                appendLine("${config.institutionName} — চারিত্রিক সনদপত্র")
                appendLine("স্মারক নং: ${options.serialNo} | তারিখ: ${DateHelper.formatDisplayBn(options.issueDateIso)}")
                appendLine("━━━━━━━━━━━━━━━━━━")
                appendLine(
                    options.customBody.ifBlank {
                        defaultCharacterBody(student, config.institutionName, options.sessionYear)
                    }
                )
                appendLine("━━━━━━━━━━━━━━━━━━")
                if (config.signatoryName.isNotBlank()) appendLine(config.signatoryName)
                appendLine("${config.signatoryTitle}, ${config.institutionName}")
            }
            StudentDocumentType.ATTESTATION_LETTER -> buildString {
                appendLine("${config.institutionName} — প্রত্যয়ন পত্র")
                appendLine("স্মারক নং: ${options.serialNo} | তারিখ: ${DateHelper.formatDisplayBn(options.issueDateIso)}")
                appendLine("━━━━━━━━━━━━━━━━━━")
                if (options.purposeOrReason.isNotBlank()) {
                    appendLine("বিষয়: ${options.purposeOrReason}-এর জন্য প্রত্যয়ন পত্র।")
                    appendLine()
                }
                appendLine(
                    options.customBody.ifBlank {
                        defaultAttestationBody(
                            student = student,
                            institutionName = config.institutionName,
                            sessionYear = options.sessionYear,
                            purpose = options.purposeOrReason,
                            includeAdmissionDate = options.includeAdmissionDate,
                            includeAttendance = options.includeAttendance,
                            attendancePercent = options.attendancePercent,
                            includeResult = options.includeAcademicResult,
                            academicSummaryLine = options.academicSummaryLine
                        )
                    }
                )
                appendLine("━━━━━━━━━━━━━━━━━━")
                if (config.signatoryName.isNotBlank()) appendLine(config.signatoryName)
                appendLine("${config.signatoryTitle}, ${config.institutionName}")
            }
            StudentDocumentType.CERTIFICATE -> buildString {
                appendLine("${config.institutionName} — ${options.achievementTitle}")
                appendLine("স্মারক নং: ${options.serialNo} | তারিখ: ${DateHelper.formatDisplayBn(options.issueDateIso)}")
                appendLine("━━━━━━━━━━━━━━━━━━")
                appendLine("প্রাপক: ${student.fullName} (${student.className}, রোল ${student.rollNumber.toBengaliDigits()})")
                appendLine()
                appendLine(options.customBody.ifBlank { options.achievementDetail })
                appendLine("━━━━━━━━━━━━━━━━━━")
                if (config.signatoryName.isNotBlank()) appendLine(config.signatoryName)
                appendLine("${config.signatoryTitle}, ${config.institutionName}")
            }
        }
    }

    fun printStudentDocument(
        context: Context,
        html: String,
        jobTitle: String,
        isLandscape: Boolean
    ): Result<Unit> {
        return ResultSheetExportHelper.printResultsHtml(
            context = context,
            htmlContent = html,
            jobTitle = jobTitle,
            isLandscape = isLandscape
        )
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
}

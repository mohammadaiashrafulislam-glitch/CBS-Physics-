package com.example.util

import android.content.Context
import com.example.data.local.AdmissionApplicationEntity
import com.example.data.local.AdmissionStatus
import java.util.Calendar
import java.util.Locale

object AdmissionHelper {
    private const val PREFS_NAME = "cbs_physics_admission_prefs"
    private const val KEY_FORM_URL = "custom_online_form_url"

    fun generateApplicationCode(): String {
        val cal = Calendar.getInstance()
        val yy = cal.get(Calendar.YEAR) % 100
        val mm = cal.get(Calendar.MONTH) + 1
        val tail = (System.currentTimeMillis() % 10000).toString().padStart(4, '0')
        return String.format(Locale.US, "ADM-%02d%02d-%s", yy, mm, tail)
    }

    fun getCustomFormUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_FORM_URL, "").orEmpty()
    }

    fun saveCustomFormUrl(context: Context, url: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_FORM_URL, url.trim()).apply()
    }

    fun shareBlankAdmissionTemplate(customUrl: String): String = buildString {
        appendLine("CBS Physics — অনলাইন ভর্তি আবেদন")
        appendLine("━━━━━━━━━━━━━━━━━━")
        if (customUrl.isNotBlank()) {
            appendLine("অনলাইন ফর্ম লিংক: $customUrl")
            appendLine()
            appendLine("অথবা নিচের তথ্যগুলো পূরণ করে রিপ্লাই দিন:")
        } else {
            appendLine("ভর্তি হতে নিচের তথ্যগুলো পূরণ করে WhatsApp/SMS-এ পাঠিয়ে দিন:")
        }
        appendLine("নাম: ")
        appendLine("শ্রেণি: ")
        appendLine("শাখা: ")
        appendLine("লিঙ্গ: ছাত্র/ছাত্রী")
        appendLine("অভিভাবকের নাম: ")
        appendLine("মোবাইল: ")
        appendLine("ঠিকানা: ")
        appendLine("জন্ম তারিখ: ")
        appendLine("রক্তের গ্রুপ: ")
        appendLine("পূর্ববর্তী স্কুল: ")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("যোগাযোগ (কল): ${AcademicConstants.TEACHER_PHONE_DISPLAY}")
        appendLine("WhatsApp: ${AcademicConstants.TEACHER_WHATSAPP_URL}")
    }

    fun buildApplicationSlipText(app: AdmissionApplicationEntity): String = buildString {
        appendLine("CBS Physics — ভর্তি আবেদন কপি")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("আবেদন আইডি: ${app.applicationCode}")
        appendLine("নাম: ${app.fullName}")
        appendLine("শ্রেণি: ${app.className}")
        if (app.section.isNotBlank()) appendLine("শাখা: ${app.section}")
        appendLine("লিঙ্গ: ${app.gender}")
        appendLine("অভিভাবকের নাম: ${app.guardianName}")
        appendLine("মোবাইল: ${app.guardianPhone}")
        if (app.address.isNotBlank()) appendLine("ঠিকানা: ${app.address}")
        if (app.dateOfBirth.isNotBlank()) appendLine("জন্ম তারিখ: ${app.dateOfBirth}")
        if (app.bloodGroup.isNotBlank()) appendLine("রক্তের গ্রুপ: ${app.bloodGroup}")
        if (app.previousSchool.isNotBlank()) appendLine("পূর্ববর্তী স্কুল: ${app.previousSchool}")
        if (app.notes.isNotBlank()) appendLine("মন্তব্য: ${app.notes}")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("এই কপিটি শিক্ষকের সাথে শেয়ার করে আপনার ভর্তি নিশ্চিত করুন।")
        appendLine("যোগাযোগ (কল): ${AcademicConstants.TEACHER_PHONE_DISPLAY}")
        appendLine("WhatsApp: ${AcademicConstants.TEACHER_WHATSAPP_URL}")
    }

    fun buildAdmissionApprovedSms(
        fullName: String,
        className: String,
        rollNumber: String,
        monthlyFee: Double
    ): String {
        return "অভিনন্দন! $fullName, CBS Physics-এর $className শ্রেণিতে আপনার ভর্তি অনুমোদিত হয়েছে। রোল নম্বর: ${rollNumber.toBengaliDigits()}, মাসিক বেতন: ${monthlyFee.formatTaka()}। - CBS Physics"
    }

    /**
     * Parses a filled admission message copied from WhatsApp / SMS into an AdmissionApplicationEntity.
     */
    fun parseIncomingApplication(
        rawText: String,
        allClasses: List<String> = AcademicConstants.classes
    ): AdmissionApplicationEntity? {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val fields = mutableMapOf<String, String>()
        for (line in lines) {
            val sepIdx = line.indexOfAny(charArrayOf(':', '：'))
            if (sepIdx <= 0) continue
            val key = line.substring(0, sepIdx).trim().lowercase()
            val value = line.substring(sepIdx + 1).trim()
            if (value.isNotEmpty()) {
                fields[key] = value
            }
        }

        fun pick(vararg keys: String): String {
            for (k in keys) {
                val match = fields.entries.firstOrNull { it.key.contains(k.lowercase()) }
                if (match != null && match.value.isNotBlank()) return match.value
            }
            return ""
        }

        val name = pick("শিক্ষার্থীর নাম", "নাম", "name")
        val phone = pick("মোবাইল", "ফোন", "phone", "mobile")
        if (name.isBlank() || phone.isBlank()) return null

        val rawClass = pick("শ্রেণি", "class").ifBlank { "৬ষ্ঠ শ্রেণি" }
        val matchedClass = allClasses.firstOrNull {
            it.equals(rawClass, ignoreCase = true) || rawClass.contains(it.removeSuffix(" শ্রেণি"))
        } ?: rawClass

        return AdmissionApplicationEntity(
            applicationCode = pick("আবেদন আইডি", "id", "code").ifBlank { generateApplicationCode() },
            fullName = name,
            className = matchedClass,
            section = pick("শাখা", "section"),
            gender = pick("লিঙ্গ", "gender").ifBlank { "ছাত্র" },
            guardianName = pick("অভিভাবকের নাম", "অভিভাবক", "guardian").ifBlank { name },
            guardianPhone = phone,
            address = pick("ঠিকানা", "address"),
            dateOfBirth = pick("জন্ম তারিখ", "dob", "birth"),
            bloodGroup = pick("রক্তের গ্রুপ", "blood"),
            previousSchool = pick("পূর্ববর্তী স্কুল", "স্কুল", "school"),
            notes = pick("মন্তব্য", "নোট", "note"),
            status = AdmissionStatus.PENDING.key
        )
    }
}

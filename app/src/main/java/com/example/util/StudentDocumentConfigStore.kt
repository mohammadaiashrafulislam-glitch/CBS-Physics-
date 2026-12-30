package com.example.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

data class DocumentInstitutionConfig(
    val institutionName: String = "CBS Physics",
    val institutionSubtitle: String = "পদার্থবিজ্ঞান ও একাডেমিক কোচিং সেন্টার",
    val institutionAddress: String = "",
    val institutionPhone: String = AcademicConstants.TEACHER_PHONE_DISPLAY,
    val signatoryName: String = "",
    val signatoryTitle: String = "পরিচালক / প্রধান শিক্ষক",
    val nextSerialNumber: Int = 1
)

object StudentDocumentConfigStore {
    private const val PREFS_NAME = "cbs_physics_doc_settings"
    private const val KEY_INST_NAME = "institution_name"
    private const val KEY_INST_SUBTITLE = "institution_subtitle"
    private const val KEY_INST_ADDRESS = "institution_address"
    private const val KEY_INST_PHONE = "institution_phone"
    private const val KEY_SIG_NAME = "signatory_name"
    private const val KEY_SIG_TITLE = "signatory_title"
    private const val KEY_SERIAL = "next_serial_number"

    private val _config = MutableStateFlow(DocumentInstitutionConfig())
    val config: StateFlow<DocumentInstitutionConfig> = _config.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): DocumentInstitutionConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loadedConfig = DocumentInstitutionConfig(
            institutionName = prefs.getString(KEY_INST_NAME, "CBS Physics").orEmpty()
                .ifBlank { "CBS Physics" },
            institutionSubtitle = prefs.getString(KEY_INST_SUBTITLE, "পদার্থবিজ্ঞান ও একাডেমিক কোচিং সেন্টার").orEmpty(),
            institutionAddress = prefs.getString(KEY_INST_ADDRESS, "").orEmpty(),
            institutionPhone = prefs.getString(KEY_INST_PHONE, AcademicConstants.TEACHER_PHONE_DISPLAY).orEmpty(),
            signatoryName = prefs.getString(KEY_SIG_NAME, "").orEmpty(),
            signatoryTitle = prefs.getString(KEY_SIG_TITLE, "পরিচালক / প্রধান শিক্ষক").orEmpty()
                .ifBlank { "পরিচালক / প্রধান শিক্ষক" },
            nextSerialNumber = prefs.getInt(KEY_SERIAL, 1).coerceAtLeast(1)
        )
        _config.value = loadedConfig
        loaded = true
        return loadedConfig
    }

    fun getConfig(context: Context): DocumentInstitutionConfig {
        return if (loaded) _config.value else load(context)
    }

    fun save(context: Context, updated: DocumentInstitutionConfig) {
        val normalized = updated.copy(
            institutionName = updated.institutionName.trim().ifBlank { "CBS Physics" },
            institutionSubtitle = updated.institutionSubtitle.trim(),
            institutionAddress = updated.institutionAddress.trim(),
            institutionPhone = updated.institutionPhone.trim(),
            signatoryName = updated.signatoryName.trim(),
            signatoryTitle = updated.signatoryTitle.trim().ifBlank { "পরিচালক / প্রধান শিক্ষক" },
            nextSerialNumber = updated.nextSerialNumber.coerceAtLeast(1)
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_INST_NAME, normalized.institutionName)
            .putString(KEY_INST_SUBTITLE, normalized.institutionSubtitle)
            .putString(KEY_INST_ADDRESS, normalized.institutionAddress)
            .putString(KEY_INST_PHONE, normalized.institutionPhone)
            .putString(KEY_SIG_NAME, normalized.signatoryName)
            .putString(KEY_SIG_TITLE, normalized.signatoryTitle)
            .putInt(KEY_SERIAL, normalized.nextSerialNumber)
            .apply()
        _config.value = normalized
        loaded = true
    }

    fun formatSerialNumber(serial: Int, prefix: String = "CBS"): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val padded = serial.coerceAtLeast(1).toString().padStart(4, '0')
        return "$prefix/${year.toBengaliDigits()}/${padded.toBengaliDigits()}"
    }

    fun consumeNextSerial(context: Context): Int {
        val current = getConfig(context)
        val used = current.nextSerialNumber
        save(context, current.copy(nextSerialNumber = used + 1))
        return used
    }
}

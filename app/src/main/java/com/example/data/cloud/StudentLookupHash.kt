package com.example.data.cloud

import com.example.data.local.StudentEntity
import com.example.util.normalizeBengaliDigitsToAscii
import com.example.util.parseStudentIdInput
import java.security.MessageDigest
import java.util.Locale

object StudentLookupHash {
    private const val SALT_PREFIX = "cbs-physics-v2"

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            digest.forEach { b ->
                val v = b.toInt() and 0xFF
                append("0123456789abcdef"[v ushr 4])
                append("0123456789abcdef"[v and 0x0F])
            }
        }
    }

    private fun normDigits(raw: String): String =
        normalizeBengaliDigitsToAscii(raw).filter { it.isDigit() }

    private fun normRoll(raw: String): String {
        val clean = normalizeBengaliDigitsToAscii(raw.trim())
            .replace(Regex("[\\s\\-]"), "")
            .lowercase(Locale.US)
        val num = clean.toLongOrNull()
        return if (num != null) num.toString() else clean
    }

    fun hashPair(phoneToken: String, rollToken: String): String =
        sha256Hex("$SALT_PREFIX:$phoneToken:$rollToken")

    /**
     * Generates deterministic, non-reversible lookup keys for a single student
     * strictly bound to BOTH their mobile number AND roll number.
     */
    fun hashesForStudent(student: StudentEntity): List<String> {
        val phoneDigits = normDigits(student.guardianPhone)
        val rollNorm = normRoll(student.rollNumber)
        if (phoneDigits.length < 7 || rollNorm.isEmpty()) return emptyList()

        val phoneToken = if (phoneDigits.length >= 10) {
            "phone:${phoneDigits.takeLast(10)}"
        } else {
            "phone:$phoneDigits"
        }
        return listOf(hashPair(phoneToken, "roll:$rollNorm"))
    }

    /**
     * Computes exact lookup hash strictly requiring BOTH mobile number AND roll number.
     */
    fun candidateHashesForLogin(mobileRaw: String, rollRaw: String): List<String> {
        val phoneDigits = normDigits(mobileRaw)
        val rollNorm = normRoll(rollRaw)
        if (phoneDigits.length < 7 || rollNorm.isEmpty()) return emptyList()

        val phoneToken = if (phoneDigits.length >= 10) {
            "phone:${phoneDigits.takeLast(10)}"
        } else {
            "phone:$phoneDigits"
        }
        return listOf(hashPair(phoneToken, "roll:$rollNorm"))
    }

    fun contentDigest(text: String): String = sha256Hex(text)
}

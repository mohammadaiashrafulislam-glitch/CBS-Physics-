package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Manages the device-local CBS Physics app lock account (email + separate app password)
 * and the user's validated Google Drive backup folder link.
 *
 * Security notes:
 * - Never stores plaintext passwords or real Google account credentials.
 * - Uses PBKDF2WithHmacSHA256 with a random 16-byte salt and constant-time comparison.
 * - Strictly validates Google Drive URLs to http/https schemes before opening.
 */
object AppAuthManager {
    private const val PREFS_NAME = "cbs_physics_auth_prefs"
    private const val KEY_EMAIL = "user_email"
    private const val KEY_SALT = "password_salt"
    private const val KEY_HASH = "password_hash"
    private const val KEY_DRIVE_URL = "drive_folder_url"
    private const val KEY_TEACHER_SESSION_ACTIVE = "teacher_session_active"

    /** Only this authorized teacher email can set up or sign in to the Teacher panel. */
    const val AUTHORIZED_TEACHER_EMAIL = "aiashrafulislama@gmail.com"

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_LENGTH_BYTES = 16
    private const val KEY_LENGTH_BITS = 256
    const val MIN_PASSWORD_LENGTH = 6

    private val emailRegex = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAuthorizedTeacherEmail(rawEmail: String): Boolean =
        rawEmail.trim().equals(AUTHORIZED_TEACHER_EMAIL, ignoreCase = true)

    fun isTeacherSessionActive(context: Context): Boolean =
        hasAccount(context) &&
            isAuthorizedTeacherEmail(getEmail(context)) &&
            prefs(context).getBoolean(KEY_TEACHER_SESSION_ACTIVE, false)

    fun setTeacherSessionActive(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_TEACHER_SESSION_ACTIVE, active).commit()
    }

    fun logoutTeacher(context: Context) {
        setTeacherSessionActive(context, false)
    }

    fun hasAccount(context: Context): Boolean {
        val p = prefs(context)
        return !p.getString(KEY_EMAIL, null).isNullOrBlank() &&
            !p.getString(KEY_SALT, null).isNullOrBlank() &&
            !p.getString(KEY_HASH, null).isNullOrBlank()
    }

    fun getEmail(context: Context): String =
        prefs(context).getString(KEY_EMAIL, "").orEmpty()

    fun isValidEmail(rawEmail: String): Boolean {
        val email = rawEmail.trim()
        return email.length in 5..254 && emailRegex.matches(email)
    }

    private fun deriveHash(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun generateSalt(): ByteArray =
        ByteArray(SALT_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }

    fun createAccount(context: Context, rawEmail: String, rawPassword: String): Result<Unit> {
        val email = rawEmail.trim().lowercase()
        if (!isValidEmail(email)) {
            return Result.failure(IllegalArgumentException("সঠিক জিমেইল / ইমেইল আইডি দিন"))
        }
        if (!isAuthorizedTeacherEmail(email)) {
            return Result.failure(
                IllegalArgumentException("শুধুমাত্র অনুমোদিত শিক্ষক অ্যাকাউন্ট দিয়েই শিক্ষক প্যানেল খোলা যাবে।")
            )
        }
        if (rawPassword.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে"))
        }
        return runCatching {
            val salt = generateSalt()
            val hash = deriveHash(rawPassword.toCharArray(), salt)
            prefs(context).edit()
                .putString(KEY_EMAIL, email)
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .putBoolean(KEY_TEACHER_SESSION_ACTIVE, true)
                .commit()
            Unit
        }
    }

    fun verifyLogin(context: Context, rawEmail: String, rawPassword: String): Boolean {
        val normalizedEmail = rawEmail.trim().lowercase()
        if (!isAuthorizedTeacherEmail(normalizedEmail)) return false

        val p = prefs(context)
        val savedEmail = p.getString(KEY_EMAIL, null)?.trim()?.lowercase() ?: return false
        val saltB64 = p.getString(KEY_SALT, null) ?: return false
        val hashB64 = p.getString(KEY_HASH, null) ?: return false

        val emailMatches = savedEmail == normalizedEmail
        if (rawPassword.isEmpty()) return false

        return runCatching {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(hashB64, Base64.NO_WRAP)
            val actualHash = deriveHash(rawPassword.toCharArray(), salt)
            val passwordMatches = MessageDigest.isEqual(expectedHash, actualHash)
            val valid = emailMatches && passwordMatches
            if (valid) {
                p.edit().putBoolean(KEY_TEACHER_SESSION_ACTIVE, true).commit()
            }
            valid
        }.getOrDefault(false)
    }

    fun changePassword(
        context: Context,
        currentPassword: String,
        newPassword: String
    ): Result<Unit> {
        val savedEmail = getEmail(context)
        if (!hasAccount(context) || !verifyLogin(context, savedEmail, currentPassword)) {
            return Result.failure(IllegalArgumentException("বর্তমান পাসওয়ার্ড সঠিক নয়"))
        }
        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("নতুন পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে"))
        }
        return runCatching {
            val newSalt = generateSalt()
            val newHash = deriveHash(newPassword.toCharArray(), newSalt)
            prefs(context).edit()
                .putString(KEY_SALT, Base64.encodeToString(newSalt, Base64.NO_WRAP))
                .putString(KEY_HASH, Base64.encodeToString(newHash, Base64.NO_WRAP))
                .commit()
            Unit
        }
    }

    fun getDriveFolderUrl(context: Context): String =
        prefs(context).getString(KEY_DRIVE_URL, "").orEmpty()

    fun isValidHttpUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) return false
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        val host = parsed.host.orEmpty()
        return (scheme == "http" || scheme == "https") && host.contains('.')
    }

    fun saveDriveFolderUrl(context: Context, rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            prefs(context).edit().remove(KEY_DRIVE_URL).apply()
            return Result.success("")
        }
        if (!isValidHttpUrl(trimmed)) {
            return Result.failure(
                IllegalArgumentException("সঠিক Google Drive লিংক দিন (https:// দিয়ে শুরু হতে হবে)")
            )
        }
        prefs(context).edit().putString(KEY_DRIVE_URL, trimmed).apply()
        return Result.success(trimmed)
    }

    fun openDriveUrl(context: Context, rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!isValidHttpUrl(trimmed)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

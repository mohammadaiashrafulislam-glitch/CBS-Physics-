package com.example.util

import android.content.Context
import android.net.Uri

enum class AppLinkDestination(
    val host: String,
    val url: String,
    val titleBn: String,
    val subtitleBn: String,
    val teacherOnly: Boolean = false
) {
    RESULTS(
        host = "results",
        url = "cbsphysics://results",
        titleBn = "ফলাফল দেখার লিংক",
        subtitleBn = "সরাসরি পরীক্ষার ফলাফল ও বিষয়ভিত্তিক মার্কশিট পাতা খুলবে।",
        teacherOnly = false
    ),
    MERIT(
        host = "merit",
        url = "cbsphysics://merit",
        titleBn = "মেধা তালিকা দেখার লিংক",
        subtitleBn = "সরাসরি সকল পরীক্ষার সম্মিলিত মেধা তালিকা ও র‍্যাঙ্কিং খুলবে।",
        teacherOnly = false
    ),
    DATA_ENTRY(
        host = "entry",
        url = "cbsphysics://entry",
        titleBn = "ডাটা এন্ট্রি লিংক (শুধু শিক্ষক)",
        subtitleBn = "মার্ক এড, Google Sheet আপলোড ও বাল্ক এন্ট্রি পাতা খুলবে। অনুমোদিত শিক্ষক লগইন আবশ্যক।",
        teacherOnly = true
    ),
    ADMISSION(
        host = "admission",
        url = "cbsphysics://admission",
        titleBn = "অনলাইন ভর্তি আবেদনের লিংক",
        subtitleBn = "নতুন শিক্ষার্থীরা সরাসরি অ্যাপ থেকেই সকল তথ্য দিয়ে অনলাইনে ভর্তি হতে পারবে।",
        teacherOnly = false
    );
}

object AppDeepLinks {
    const val SCHEME = "cbsphysics"

    /**
     * Strictly parses only known cbsphysics:// deep-link hosts.
     * Returns null for unknown schemes, hosts, or malformed URIs.
     */
    fun parse(uri: Uri?): AppLinkDestination? {
        if (uri == null) return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != SCHEME) return null
        val host = uri.host?.lowercase() ?: return null
        return AppLinkDestination.entries.firstOrNull { it.host == host }
    }

    fun buildShareText(destination: AppLinkDestination): String = buildString {
        appendLine("CBS Physics — ${destination.titleBn}")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine(destination.subtitleBn)
        appendLine()
        appendLine("লিংক: ${destination.url}")
        if (destination.teacherOnly) {
            appendLine("নিরাপত্তা নোট: এই লিংকটি শুধুমাত্র অনুমোদিত শিক্ষকের জন্য সংরক্ষিত।")
        } else {
            appendLine("শিক্ষার্থীরা লগইনের সময় নিবন্ধিত মোবাইল নম্বর ও রোল নম্বর দিয়ে প্রবেশ করুন।")
        }
    }

    fun buildPublicLinksShareText(): String = buildString {
        appendLine("CBS Physics — ফলাফল ও মেধা তালিকার লিংক")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("১) ফলাফল দেখার লিংক:")
        appendLine(AppLinkDestination.RESULTS.url)
        appendLine()
        appendLine("২) মেধা তালিকা দেখার লিংক:")
        appendLine(AppLinkDestination.MERIT.url)
        appendLine()
        appendLine("৩) অনলাইন ভর্তি আবেদনের লিংক:")
        appendLine(AppLinkDestination.ADMISSION.url)
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("লগইনের জন্য নিবন্ধিত মোবাইল নম্বর ও রোল নম্বর ব্যবহার করুন।")
    }
}

/**
 * Stores the user's published Chrome browser / WWW link for CBS Physics Web App
 * (e.g. GitHub Pages URL or a custom www. domain).
 */
object WebAppLinkStore {
    private const val PREFS_NAME = "cbs_physics_web_link_prefs"
    private const val KEY_WEB_APP_URL = "web_app_url"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getUrl(context: Context): String =
        prefs(context).getString(KEY_WEB_APP_URL, "").orEmpty()

    /**
     * Normalizes bare domain entries such as "www.example.com" to "https://www.example.com"
     * before validating strictly as http:// or https://.
     */
    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.contains("://")) trimmed else "https://$trimmed"
    }

    fun saveUrl(context: Context, rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            prefs(context).edit().remove(KEY_WEB_APP_URL).apply()
            return Result.success("")
        }
        val normalized = normalizeUrl(trimmed)
        if (!AppAuthManager.isValidHttpUrl(normalized)) {
            return Result.failure(
                IllegalArgumentException("সঠিক www বা https:// ওয়েব লিংক দিন")
            )
        }
        prefs(context).edit().putString(KEY_WEB_APP_URL, normalized).apply()
        return Result.success(normalized)
    }

    fun buildShareText(url: String): String = buildString {
        appendLine("CBS Physics — Chrome ওয়েব অ্যাপ (WWW লিংক)")
        appendLine("━━━━━━━━━━━━━━━━━━")
        appendLine("কোনো APK ইনস্টল ছাড়াই মোবাইল বা কম্পিউটারের Chrome ব্রাউজারে ব্যবহার করুন:")
        appendLine(url)
        appendLine()
        appendLine("• শিক্ষক ও শিক্ষার্থী উভয়ই লগইন করতে পারবেন")
        appendLine("• অনলাইন ভর্তি ফর্ম, ফলাফল, মার্কশিট ও সনদপত্র প্রিন্ট")
        appendLine("• Chrome মেনু থেকে 'Install app' করে হোম স্ক্রিনে রাখুন")
    }
}

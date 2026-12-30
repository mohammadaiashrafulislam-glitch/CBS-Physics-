package com.example.util

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import kotlin.math.abs

private const val TAG = "PdfTextTableExtractor"
private const val MAX_PDF_BYTES = 18 * 1024 * 1024

/**
 * Pure-Kotlin on-device extractor for digital PDFs (e.g., exported from Google Sheets,
 * Excel, LibreOffice, or Word). Decompresses FlateDecode streams, decodes ToUnicode CMaps
 * (including Bengali & English Identity-H CID fonts), reconstructs table rows/columns using
 * text matrix coordinates, and returns clean TSV text for [GoogleSheetResultParser].
 *
 * Returns null for image-only / scanned PDFs so the caller can fall back to Gemini AI vision.
 */
object PdfTextTableExtractor {

    private data class TextRun(
        val x: Float,
        val y: Float,
        val text: String,
        val page: Int
    )

    suspend fun extractTableTsv(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_PDF_BYTES) return@withContext null
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: return@withContext null

            if (bytes.size < 32) return@withContext null
            extractTableTsvFromBytes(bytes)
        }.onFailure { err ->
            Log.w(TAG, "Local PDF text extraction failed", err)
        }.getOrNull()
    }

    internal fun extractTableTsvFromBytes(bytes: ByteArray): String? {
        val rawLatin = String(bytes, Charsets.ISO_8859_1)
        val streams = extractDecompressedStreams(bytes, rawLatin)
        if (streams.isEmpty()) return null

        // Build global ToUnicode lookup from any CMap streams found in the PDF
        val toUnicodeMap = mutableMapOf<Int, String>()
        var has2ByteCmap = false
        for (streamText in streams) {
            if (streamText.contains("beginbfchar") || streamText.contains("beginbfrange")) {
                if (parseToUnicodeCmap(streamText, toUnicodeMap)) {
                    has2ByteCmap = true
                }
            }
        }

        // Also map PDF object-level fonts to their own CMap if available
        val contentStreams = streams.filter { s ->
            (s.contains("BT") && s.contains("ET")) &&
                (s.contains("Tj") || s.contains("TJ") || s.contains("'")) &&
                !s.contains("beginbfchar") &&
                !s.contains("beginbfrange")
        }
        if (contentStreams.isEmpty()) return null

        val runs = mutableListOf<TextRun>()
        contentStreams.forEachIndexed { pageIdx, content ->
            parseContentStreamRuns(
                content = content,
                pageIndex = pageIdx,
                toUnicode = toUnicodeMap,
                preferTwoByte = has2ByteCmap,
                outRuns = runs
            )
        }

        val cleaned = runs.filter { it.text.isNotBlank() }
        if (cleaned.size < 4) return null

        val lines = groupRunsIntoTsvLines(cleaned)
        if (lines.size < 2) return null
        return lines.joinToString("\n")
    }

    private fun extractDecompressedStreams(bytes: ByteArray, rawLatin: String): List<String> {
        val results = mutableListOf<String>()
        var searchFrom = 0
        while (searchFrom < rawLatin.length) {
            val streamMarker = rawLatin.indexOf("stream", searchFrom)
            if (streamMarker < 0) break

            // Check that "stream" is preceded by a dictionary end ">>" nearby (avoid matching text)
            val dictEnd = rawLatin.lastIndexOf(">>", streamMarker)
            val dictStart = if (dictEnd >= 0) rawLatin.lastIndexOf("<<", dictEnd) else -1
            val dictSlice = if (dictStart in 0 until dictEnd && streamMarker - dictEnd < 32) {
                rawLatin.substring(dictStart, dictEnd + 2)
            } else {
                ""
            }

            val dataStart = when {
                streamMarker + 7 < rawLatin.length && rawLatin[streamMarker + 6] == '\r' && rawLatin[streamMarker + 7] == '\n' ->
                    streamMarker + 8
                streamMarker + 6 < rawLatin.length && rawLatin[streamMarker + 6] == '\n' ->
                    streamMarker + 7
                streamMarker + 6 < rawLatin.length && rawLatin[streamMarker + 6] == '\r' ->
                    streamMarker + 7
                else -> {
                    searchFrom = streamMarker + 6
                    continue
                }
            }

            val endMarker = rawLatin.indexOf("endstream", dataStart)
            if (endMarker < 0) break

            var dataEnd = endMarker
            while (dataEnd > dataStart && (bytes[dataEnd - 1] == '\n'.code.toByte() || bytes[dataEnd - 1] == '\r'.code.toByte())) {
                dataEnd--
            }

            if (dataEnd > dataStart) {
                val slice = bytes.copyOfRange(dataStart, dataEnd)
                val isFlate = dictSlice.contains("/FlateDecode") || dictSlice.contains("/Fl")
                if (isFlate) {
                    val inflated = inflateBytes(slice)
                    if (inflated != null && inflated.isNotEmpty()) {
                        results.add(String(inflated, Charsets.ISO_8859_1))
                    }
                } else {
                    // Uncompressed stream (only include if looks like text/content/CMap)
                    val text = String(slice, Charsets.ISO_8859_1)
                    if (text.contains("BT") || text.contains("beginbfchar") || text.contains("beginbfrange")) {
                        results.add(text)
                    }
                }
            }

            searchFrom = endMarker + 9
        }
        return results
    }

    private fun inflateBytes(input: ByteArray): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            try {
                inflater.setInput(input)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var guard = 0
                while (!inflater.finished() && guard < 2000) {
                    val count = inflater.inflate(buf)
                    if (count == 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                    } else {
                        out.write(buf, 0, count)
                    }
                    guard++
                    if (out.size() > 10 * 1024 * 1024) break
                }
                out.toByteArray()
            } finally {
                inflater.end()
            }
        }.getOrNull()
    }

    private fun parseToUnicodeCmap(cmapText: String, target: MutableMap<Int, String>): Boolean {
        var foundTwoByte = false

        val bfCharRegex = Regex("beginbfchar(.*?)endbfchar", setOf(RegexOption.DOT_MATCHES_ALL))
        val pairRegex = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>")
        bfCharRegex.findAll(cmapText).forEach { block ->
            pairRegex.findAll(block.groupValues[1]).forEach { m ->
                val srcHex = m.groupValues[1]
                val dstHex = m.groupValues[2]
                if (srcHex.length >= 4) foundTwoByte = true
                val code = srcHex.toIntOrNull(16) ?: return@forEach
                val decoded = decodeUtf16BeHex(dstHex)
                if (decoded.isNotEmpty()) target[code] = decoded
            }
        }

        val bfRangeRegex = Regex("beginbfrange(.*?)endbfrange", setOf(RegexOption.DOT_MATCHES_ALL))
        val rangeSimpleRegex = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>")
        val rangeArrayRegex = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*\\[(.*?)]", setOf(RegexOption.DOT_MATCHES_ALL))
        val hexTokenRegex = Regex("<([0-9A-Fa-f]+)>")

        bfRangeRegex.findAll(cmapText).forEach { block ->
            val body = block.groupValues[1]
            rangeSimpleRegex.findAll(body).forEach { m ->
                val startHex = m.groupValues[1]
                val start = startHex.toIntOrNull(16) ?: return@forEach
                val end = m.groupValues[2].toIntOrNull(16) ?: return@forEach
                val dstStart = m.groupValues[3].toIntOrNull(16) ?: return@forEach
                if (startHex.length >= 4) foundTwoByte = true
                val count = (end - start).coerceAtMost(512)
                for (i in 0..count) {
                    val code = dstStart + i
                    if (code in 0..0xFFFF) {
                        target[start + i] = code.toChar().toString()
                    }
                }
            }
            rangeArrayRegex.findAll(body).forEach { m ->
                val startHex = m.groupValues[1]
                val start = startHex.toIntOrNull(16) ?: return@forEach
                if (startHex.length >= 4) foundTwoByte = true
                val items = hexTokenRegex.findAll(m.groupValues[3]).map { it.groupValues[1] }.toList()
                items.forEachIndexed { idx, dstHex ->
                    val decoded = decodeUtf16BeHex(dstHex)
                    if (decoded.isNotEmpty()) target[start + idx] = decoded
                }
            }
        }
        return foundTwoByte
    }

    private fun decodeUtf16BeHex(hex: String): String {
        val clean = if (hex.length % 2 == 1) "0$hex" else hex
        if (clean.isEmpty()) return ""
        val bytes = ByteArray(clean.length / 2)
        for (i in bytes.indices) {
            bytes[i] = clean.substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
        }
        return if (bytes.size >= 2 && bytes.size % 2 == 0) {
            String(bytes, Charsets.UTF_16BE)
        } else {
            String(bytes, Charsets.ISO_8859_1)
        }
    }

    private fun decodeHexString(
        hexRaw: String,
        toUnicode: Map<Int, String>,
        preferTwoByte: Boolean
    ): String {
        val hex = hexRaw.filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        if (hex.isEmpty()) return ""
        val padded = if (hex.length % 2 == 1) "${hex}0" else hex
        val byteLen = padded.length / 2

        if (toUnicode.isNotEmpty() && ((preferTwoByte && byteLen % 2 == 0) || byteLen >= 2)) {
            if (byteLen % 2 == 0) {
                val sb = StringBuilder()
                var matchedCount = 0
                val totalPairs = byteLen / 2
                for (i in 0 until totalPairs) {
                    val code = padded.substring(i * 4, i * 4 + 4).toIntOrNull(16) ?: continue
                    val mapped = toUnicode[code]
                    if (mapped != null) {
                        sb.append(mapped)
                        matchedCount++
                    } else if (code in 0x20..0x7E) {
                        sb.append(code.toChar())
                    }
                }
                if (matchedCount > 0) return sb.toString()
            }
            val sb1 = StringBuilder()
            var matched1 = 0
            for (i in 0 until byteLen) {
                val code = padded.substring(i * 2, i * 2 + 2).toIntOrNull(16) ?: continue
                val mapped = toUnicode[code]
                if (mapped != null) {
                    sb1.append(mapped)
                    matched1++
                } else if (code in 0x20..0x7E) {
                    sb1.append(code.toChar())
                }
            }
            if (matched1 > 0) return sb1.toString()
        }

        // Plain ASCII / UTF-16BE fallback
        if (byteLen >= 2 && byteLen % 2 == 0 && (padded.startsWith("FEFF", true) || padded.startsWith("00"))) {
            return decodeUtf16BeHex(padded.removePrefix("FEFF").removePrefix("feff"))
        }
        val bytes = ByteArray(byteLen) { i ->
            padded.substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
        }
        return String(bytes, Charsets.ISO_8859_1)
    }

    private fun decodeLiteralString(
        raw: String,
        toUnicode: Map<Int, String>
    ): String {
        val sb = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                val next = raw[i + 1]
                when (next) {
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'b' -> { i += 2 }
                    'f' -> { i += 2 }
                    '(', ')', '\\' -> { sb.append(next); i += 2 }
                    in '0'..'7' -> {
                        var octEnd = i + 2
                        while (octEnd < raw.length && octEnd < i + 4 && raw[octEnd] in '0'..'7') octEnd++
                        val code = raw.substring(i + 1, octEnd).toIntOrNull(8) ?: 0
                        val mapped = toUnicode[code]
                        sb.append(mapped ?: code.toChar())
                        i = octEnd
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                val mapped = toUnicode[ch.code]
                sb.append(mapped ?: ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun parseContentStreamRuns(
        content: String,
        pageIndex: Int,
        toUnicode: Map<Int, String>,
        preferTwoByte: Boolean,
        outRuns: MutableList<TextRun>
    ) {
        var inText = false
        var x = 0f
        var y = 0f
        var lineX = 0f
        var leading = 14f
        var i = 0
        val len = content.length
        val numBuf = mutableListOf<Float>()
        val pendingText = StringBuilder()

        fun flushPending() {
            val txt = pendingText.toString().trim()
            if (txt.isNotEmpty()) {
                outRuns.add(TextRun(x = x, y = y, text = txt, page = pageIndex))
            }
            pendingText.clear()
        }

        while (i < len) {
            val ch = content[i]
            when {
                ch.isWhitespace() -> i++
                ch == '%' -> {
                    while (i < len && content[i] != '\n' && content[i] != '\r') i++
                }
                ch == '(' && inText -> {
                    var depth = 1
                    val litStart = i + 1
                    var j = litStart
                    while (j < len && depth > 0) {
                        val c = content[j]
                        if (c == '\\') { j += 2; continue }
                        if (c == '(') depth++
                        else if (c == ')') depth--
                        j++
                    }
                    val lit = if (j > litStart) content.substring(litStart, (j - 1).coerceAtLeast(litStart)) else ""
                    pendingText.append(decodeLiteralString(lit, toUnicode))
                    i = j
                }
                ch == '<' && inText -> {
                    if (i + 1 < len && content[i + 1] == '<') {
                        i += 2
                        continue
                    }
                    val end = content.indexOf('>', i + 1)
                    if (end < 0) break
                    val hex = content.substring(i + 1, end)
                    pendingText.append(decodeHexString(hex, toUnicode, preferTwoByte))
                    i = end + 1
                }
                ch == '[' && inText -> {
                    // TJ array containing strings and kerning numbers
                    val arrBuf = StringBuilder()
                    var j = i + 1
                    while (j < len && content[j] != ']') {
                        val c = content[j]
                        when {
                            c == '(' -> {
                                var depth = 1
                                val sStart = j + 1
                                var k = sStart
                                while (k < len && depth > 0) {
                                    val sc = content[k]
                                    if (sc == '\\') { k += 2; continue }
                                    if (sc == '(') depth++
                                    else if (sc == ')') depth--
                                    k++
                                }
                                val lit = if (k > sStart) content.substring(sStart, (k - 1).coerceAtLeast(sStart)) else ""
                                arrBuf.append(decodeLiteralString(lit, toUnicode))
                                j = k
                            }
                            c == '<' -> {
                                val end = content.indexOf('>', j + 1)
                                if (end < 0) break
                                arrBuf.append(decodeHexString(content.substring(j + 1, end), toUnicode, preferTwoByte))
                                j = end + 1
                            }
                            c == '-' || c.isDigit() || c == '.' -> {
                                val nStart = j
                                j++
                                while (j < len && (content[j].isDigit() || content[j] == '.')) j++
                                val kern = content.substring(nStart, j).toFloatOrNull() ?: 0f
                                if (kern < -180f && arrBuf.isNotEmpty() && !arrBuf.last().isWhitespace()) {
                                    arrBuf.append(' ')
                                }
                            }
                            else -> j++
                        }
                    }
                    pendingText.append(arrBuf.toString())
                    i = if (j < len) j + 1 else len
                }
                ch == '-' || ch == '+' || ch == '.' || ch.isDigit() -> {
                    val start = i
                    i++
                    while (i < len && (content[i].isDigit() || content[i] == '.')) i++
                    content.substring(start, i).toFloatOrNull()?.let { numBuf.add(it) }
                }
                ch.isLetter() || ch == '\'' || ch == '"' -> {
                    val start = i
                    i++
                    while (i < len && (content[i].isLetterOrDigit() || content[i] == '*')) i++
                    val op = content.substring(start, i)
                    when (op) {
                        "BT" -> {
                            inText = true
                            x = 0f; y = 0f; lineX = 0f
                            numBuf.clear(); pendingText.clear()
                        }
                        "ET" -> {
                            flushPending()
                            inText = false
                            numBuf.clear()
                        }
                        "Tm" -> {
                            flushPending()
                            if (numBuf.size >= 6) {
                                x = numBuf[numBuf.size - 2]
                                y = numBuf[numBuf.size - 1]
                                lineX = x
                            }
                            numBuf.clear()
                        }
                        "Td" -> {
                            flushPending()
                            if (numBuf.size >= 2) {
                                lineX += numBuf[numBuf.size - 2]
                                y += numBuf[numBuf.size - 1]
                                x = lineX
                            }
                            numBuf.clear()
                        }
                        "TD" -> {
                            flushPending()
                            if (numBuf.size >= 2) {
                                val tx = numBuf[numBuf.size - 2]
                                val ty = numBuf[numBuf.size - 1]
                                leading = -ty
                                lineX += tx
                                y += ty
                                x = lineX
                            }
                            numBuf.clear()
                        }
                        "TL" -> {
                            if (numBuf.isNotEmpty()) leading = numBuf.last()
                            numBuf.clear()
                        }
                        "T*" -> {
                            flushPending()
                            y -= leading
                            x = lineX
                            numBuf.clear()
                        }
                        "Tj", "TJ" -> {
                            flushPending()
                            numBuf.clear()
                        }
                        "'", "\"" -> {
                            y -= leading
                            x = lineX
                            flushPending()
                            numBuf.clear()
                        }
                        else -> {
                            numBuf.clear()
                        }
                    }
                }
                else -> i++
            }
        }
        flushPending()
    }

    private fun groupRunsIntoTsvLines(runs: List<TextRun>): List<String> {
        val byPage = runs.groupBy { it.page }.toSortedMap()
        val output = mutableListOf<String>()

        for ((_, pageRuns) in byPage) {
            val sortedY = pageRuns.sortedByDescending { it.y }
            val rows = mutableListOf<MutableList<TextRun>>()
            for (run in sortedY) {
                val matchRow = rows.firstOrNull { r -> abs(r.first().y - run.y) <= 4.5f }
                if (matchRow != null) {
                    matchRow.add(run)
                } else {
                    rows.add(mutableListOf(run))
                }
            }
            for (row in rows) {
                val sortedX = row.sortedBy { it.x }
                // Merge fragments that sit right next to each other inside the same cell
                val cells = mutableListOf<String>()
                var prevX = Float.NEGATIVE_INFINITY
                val curCell = StringBuilder()
                for (r in sortedX) {
                    val gap = if (prevX.isFinite()) r.x - prevX else 0f
                    if (curCell.isNotEmpty() && gap > 18f) {
                        cells.add(curCell.toString().trim())
                        curCell.clear()
                    } else if (curCell.isNotEmpty() && gap > 3f && !curCell.last().isWhitespace() && !r.text.first().isWhitespace()) {
                        curCell.append(' ')
                    }
                    curCell.append(r.text)
                    prevX = r.x + (r.text.length * 4.2f)
                }
                if (curCell.isNotEmpty()) {
                    cells.add(curCell.toString().trim())
                }
                val nonEmptyCells = cells.filter { it.isNotBlank() }
                if (nonEmptyCells.isNotEmpty()) {
                    output.add(nonEmptyCells.joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') })
                }
            }
        }
        return output
    }
}

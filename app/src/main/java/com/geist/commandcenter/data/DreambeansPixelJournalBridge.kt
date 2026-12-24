package com.geist.commandcenter.data

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipInputStream

// ============================================================================
// WAVE 9 (v3.4.0) — GOOGLE DREAMBEANS & PIXEL JOURNAL TWO-WAY BRIDGE
// - Dreambeans by Google Labs: com.google.android.apps.labs.lotus (labs.google/dreambeans)
// - Google Pixel Journal:      com.google.android.apps.pixel.aurelius
// Pure-Kotlin parser, formatter, and JSON shelf codec (zero org.json dependency so
// 100% of parsing, ZIP extraction, and JSON round-trips execute in host-JVM JUnit!)
// ============================================================================

data class DreambeansIdeaItem(
    val id: String,
    val dateIso: String,
    val title: String,
    val body: String,
    val source: String = "Dreambeans", // Dreambeans | Pixel Journal | Shared
    val categoryTag: String = "Anchor", // Anchor | Family | Scouting | Idea
    val promotedToAnchor: Boolean = false,
    val promotedToFamily: Boolean = false,
)

data class IncomingShareDraft(
    val sourceLabel: String, // "Dreambeans" | "Pixel Journal" | "Android Share"
    val title: String,
    val body: String,
    val rawUrl: String = "",
)

data class ParsedPixelJournalEntry(
    val dateIso: String,
    val mode: String, // "morning" | "evening"
    val title: String,
    val prompt1: String,
    val prompt2: String,
    val prompt3: String,
    val prompt4: String,
    val prompt5: String,
)

object DreambeansPixelJournalBridge {

    const val DREAMBEANS_PACKAGE = "com.google.android.apps.labs.lotus"
    const val DREAMBEANS_WEB_URL = "https://labs.google/dreambeans"
    const val DREAMBEANS_PLAY_URL = "https://play.google.com/store/apps/details?id=com.google.android.apps.labs.lotus"

    const val PIXEL_JOURNAL_PACKAGE = "com.google.android.apps.pixel.aurelius"
    const val PIXEL_JOURNAL_PLAY_URL = "https://play.google.com/store/apps/details?id=com.google.android.apps.pixel.aurelius"

    const val SETTINGS_KEY_SHELF_JSON = "dreambeansShelfJson"

    private val friendlyFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
    private val isoRegex = Regex("""\b(20\d{2})-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])\b""")
    private val compactIsoRegex = Regex("""\b(20\d{2})(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\b""")
    private val monthNameRegex = Regex(
        """\b(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\s+(\d{1,2}),?\s+(20\d{2})\b""",
        RegexOption.IGNORE_CASE,
    )
    private val urlRegex = Regex("""https?://\S+""")

    // ------------------------------------------------------------------------
    // 1. Outbound Formatter: Geist Anchor Journal -> Pixel Journal / Dreambeans
    // ------------------------------------------------------------------------

    fun formatAnchorForPixelJournal(
        dateIso: String,
        mode: String,
        p1: String,
        p2: String,
        p3: String,
        p4: String,
        p5: String,
    ): Pair<String, String> {
        val parsedDate = runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.now())
        val friendlyDate = parsedDate.format(friendlyFmt)
        val isMorning = mode.equals("morning", ignoreCase = true)
        val headerTitle = if (isMorning) {
            "☀ Morning Anchor — $friendlyDate"
        } else {
            "☾ Evening Reflection — $friendlyDate"
        }
        val prompts = if (isMorning) JournalPrompts.morning else JournalPrompts.evening
        val answers = listOf(p1, p2, p3, p4, p5).map { it.trim() }

        val body = buildString {
            appendLine(headerTitle)
            appendLine()
            var wroteAny = false
            prompts.forEachIndexed { index, question ->
                val ans = answers.getOrElse(index) { "" }
                if (ans.isNotBlank()) {
                    wroteAny = true
                    appendLine("${index + 1}. $question")
                    appendLine(ans)
                    appendLine()
                }
            }
            if (!wroteAny) {
                appendLine("(Blank ${if (isMorning) "Morning Anchor" else "Evening Reflection"} template)")
                prompts.forEachIndexed { index, question ->
                    appendLine("${index + 1}. $question")
                }
            }
            append("— Logged in Geist Command Center ($dateIso)")
        }.trim()

        return headerTitle to body
    }

    // ------------------------------------------------------------------------
    // 2. Incoming Android Share Sheet Classifier (Dreambeans / Pixel Journal)
    // ------------------------------------------------------------------------

    fun classifyIncomingShare(
        subject: String?,
        rawText: String?,
        htmlText: String? = null,
        referrerPackageOrHost: String? = null,
    ): IncomingShareDraft? {
        val textCandidate = when {
            !rawText.isNullOrBlank() -> rawText.trim()
            !htmlText.isNullOrBlank() -> stripHtmlToCleanText(htmlText)
            else -> ""
        }
        val cleanSubject = subject?.trim().orEmpty()
        if (textCandidate.isBlank() && cleanSubject.isBlank()) return null

        val ref = referrerPackageOrHost.orEmpty().lowercase(Locale.US)
        val combinedLower = "$cleanSubject\n$textCandidate\n$ref".lowercase(Locale.US)

        val sourceLabel = when {
            ref.contains("lotus") ||
                combinedLower.contains("dreambeans") ||
                combinedLower.contains("labs.google/dreambeans") -> "Dreambeans"
            ref.contains("aurelius") ||
                combinedLower.contains("pixel journal") ||
                combinedLower.contains("google journal") -> "Pixel Journal"
            else -> "Shared Note"
        }

        val extractedUrl = urlRegex.find(textCandidate)?.value.orEmpty()
        val lines = textCandidate.lines().map { it.trim() }.filter { it.isNotBlank() }

        val derivedTitle = when {
            cleanSubject.isNotBlank() -> cleanSubject.take(90)
            lines.isNotEmpty() -> lines.first().removePrefix("#").trim().take(80)
            else -> "$sourceLabel Idea"
        }

        val derivedBody = if (cleanSubject.isBlank() && lines.size > 1 && lines.first() == derivedTitle) {
            lines.drop(1).joinToString("\n").trim().ifBlank { textCandidate }
        } else {
            textCandidate.ifBlank { cleanSubject }
        }

        return IncomingShareDraft(
            sourceLabel = sourceLabel,
            title = derivedTitle,
            body = derivedBody,
            rawUrl = extractedUrl,
        )
    }

    // ------------------------------------------------------------------------
    // 3. Pixel Journal `journals.zip` & HTML/Text Archive Importer
    // ------------------------------------------------------------------------

    fun parsePixelJournalZipStream(
        inputStream: InputStream,
        fallbackDateIso: String = LocalDate.now().toString(),
    ): List<ParsedPixelJournalEntry> {
        val rawFiles = LinkedHashMap<String, String>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                val lower = name.lowercase(Locale.US)
                if (!entry.isDirectory &&
                    (lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".txt") || lower.endsWith(".md"))
                ) {
                    val content = zis.readBytes().toString(Charsets.UTF_8)
                    if (content.isNotBlank()) {
                        rawFiles[name] = content
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return parseNamedEntryFiles(rawFiles, fallbackDateIso)
    }

    fun parsePixelJournalZipBytes(
        zipBytes: ByteArray,
        fallbackDateIso: String = LocalDate.now().toString(),
    ): List<ParsedPixelJournalEntry> =
        parsePixelJournalZipStream(ByteArrayInputStream(zipBytes), fallbackDateIso)

    fun parseNamedEntryFiles(
        files: Map<String, String>,
        fallbackDateIso: String = LocalDate.now().toString(),
    ): List<ParsedPixelJournalEntry> {
        if (files.isEmpty()) return emptyList()

        // Pixel Journal exports an `index.html` table-of-contents plus individual entry `.html` files.
        // Skip `index.html` whenever individual entry files exist so we don't import the TOC as an entry!
        val nonIndexFiles = files.filterKeys { key ->
            val base = key.substringAfterLast('/').lowercase(Locale.US)
            base != "index.html" && base != "index.htm"
        }
        val targetFiles = if (nonIndexFiles.isNotEmpty()) nonIndexFiles else files

        val results = ArrayList<ParsedPixelJournalEntry>()
        val usedDateModes = HashSet<String>()

        targetFiles.entries
            .sortedBy { it.key }
            .forEach { (fileName, rawContent) ->
                val parsed = parseSingleHtmlOrTextEntry(fileName, rawContent, fallbackDateIso) ?: return@forEach
                val slotKey = "${parsed.dateIso}_${parsed.mode}"
                val finalEntry = if (slotKey !in usedDateModes) {
                    usedDateModes.add(slotKey)
                    parsed
                } else {
                    val altMode = if (parsed.mode == "morning") "evening" else "morning"
                    val altKey = "${parsed.dateIso}_$altMode"
                    if (altKey !in usedDateModes) {
                        usedDateModes.add(altKey)
                        parsed.copy(mode = altMode)
                    } else {
                        parsed
                    }
                }
                results.add(finalEntry)
            }

        return results
    }

    fun parseSingleHtmlOrTextEntry(
        fileName: String,
        rawContent: String,
        fallbackDateIso: String = LocalDate.now().toString(),
    ): ParsedPixelJournalEntry? {
        if (rawContent.isBlank()) return null

        val isHtml = rawContent.contains("<html", ignoreCase = true) ||
            rawContent.contains("<body", ignoreCase = true) ||
            rawContent.contains("<p", ignoreCase = true) ||
            rawContent.contains("<div", ignoreCase = true) ||
            rawContent.contains("<article", ignoreCase = true)

        // Extract <title> or <h1>/<h2> before stripping tags
        val htmlHeading = Regex("""<(?:h1|h2|title)[^>]*>(.*?)</(?:h1|h2|title)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(rawContent)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { stripHtmlToCleanText(it).lines().firstOrNull().orEmpty().trim() }
            .orEmpty()

        // Extract <time datetime="..."> and inner text if present in Pixel Journal HTML export
        val timeTagMatch = Regex("""<time[^>]*>(.*?)</time>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(rawContent)
        val timeInnerText = timeTagMatch?.groupValues?.getOrNull(1)?.let { stripHtmlToCleanText(it) }.orEmpty()
        val datetimeAttr = Regex("""datetime=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(rawContent)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()

        val bodySource = if (isHtml) {
            rawContent.replace(Regex("""<time[^>]*>.*?</time>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        } else {
            rawContent
        }
        val cleanText = if (isHtml) stripHtmlToCleanText(bodySource) else bodySource.trim()
        if (cleanText.isBlank()) return null

        val dateIso = extractIsoDate("$fileName $datetimeAttr $timeInnerText $htmlHeading ${cleanText.take(280)}")
            ?: fallbackDateIso

        val detectedMode = detectMorningOrEvening("$fileName $datetimeAttr $timeInnerText $htmlHeading ${cleanText.take(240)}")

        // Case A: Entry was originally cross-posted from Geist Anchor Journal (numbered 1..5 prompts)
        val roundTripPrompts = tryParseGeistNumberedPrompts(cleanText)
        if (roundTripPrompts != null) {
            return ParsedPixelJournalEntry(
                dateIso = dateIso,
                mode = detectedMode,
                title = htmlHeading.ifBlank { "Anchor Reflection ($dateIso)" },
                prompt1 = roundTripPrompts[0],
                prompt2 = roundTripPrompts[1],
                prompt3 = roundTripPrompts[2],
                prompt4 = roundTripPrompts[3],
                prompt5 = roundTripPrompts[4],
            )
        }

        // Case B: Native Pixel Journal entry -> map cleanly into Anchor reflection slots
        val paragraphs = cleanText
            .split(Regex("""\n\s*\n"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filterNot { it.equals(htmlHeading, ignoreCase = true) }

        val effectiveParagraphs = if (paragraphs.isNotEmpty()) paragraphs else listOf(cleanText)
        val titlePrefix = if (htmlHeading.isNotBlank() && !effectiveParagraphs.first().startsWith(htmlHeading)) {
            "[Pixel Journal · $htmlHeading] "
        } else {
            "[Pixel Journal] "
        }

        val p1 = "$titlePrefix${effectiveParagraphs.getOrElse(0) { "" }}".trim()
        val p2 = effectiveParagraphs.getOrElse(1) { "" }
        val p3 = effectiveParagraphs.getOrElse(2) { "" }
        val p4 = effectiveParagraphs.getOrElse(3) { "" }
        val p5 = if (effectiveParagraphs.size > 4) {
            effectiveParagraphs.drop(4).joinToString("\n\n")
        } else {
            ""
        }

        return ParsedPixelJournalEntry(
            dateIso = dateIso,
            mode = detectedMode,
            title = htmlHeading.ifBlank { "Pixel Journal ($dateIso)" },
            prompt1 = p1,
            prompt2 = p2,
            prompt3 = p3,
            prompt4 = p4,
            prompt5 = p5,
        )
    }

    /**
     * Merges a parsed Pixel Journal entry with an existing Geist JournalEntryEntity on the same
     * (dateIso, mode) so importing `journals.zip` NEVER overwrites or erases existing reflections!
     */
    fun mergeImportedIntoExisting(
        existing: JournalEntryEntity?,
        imported: ParsedPixelJournalEntry,
        newId: String,
        nowMs: Long = System.currentTimeMillis(),
    ): JournalEntryEntity {
        if (existing == null) {
            return JournalEntryEntity(
                id = newId,
                entryDateIso = imported.dateIso,
                mode = imported.mode,
                prompt1 = imported.prompt1,
                prompt2 = imported.prompt2,
                prompt3 = imported.prompt3,
                prompt4 = imported.prompt4,
                prompt5 = imported.prompt5,
                updatedAt = nowMs,
            )
        }

        fun mergeSlot(cur: String, inc: String): String {
            if (inc.isBlank()) return cur
            if (cur.isBlank()) return inc
            if (cur.contains(inc)) return cur
            return "$cur\n\n$inc"
        }

        return existing.copy(
            prompt1 = mergeSlot(existing.prompt1, imported.prompt1),
            prompt2 = mergeSlot(existing.prompt2, imported.prompt2),
            prompt3 = mergeSlot(existing.prompt3, imported.prompt3),
            prompt4 = mergeSlot(existing.prompt4, imported.prompt4),
            prompt5 = mergeSlot(existing.prompt5, imported.prompt5),
            updatedAt = nowMs,
        )
    }

    fun stripHtmlToCleanText(html: String): String {
        val withoutScripts = html
            .replace(Regex("""<(script|style|head)[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</(?:p|div|li|h[1-6]|article|section|blockquote|tr)>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE), "• ")
            .replace(Regex("""<[^>]+>"""), "")

        val decoded = withoutScripts
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#x27;", "'")

        return decoded
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    fun extractIsoDate(text: String): String? {
        isoRegex.find(text)?.value?.let { candidate ->
            if (runCatching { LocalDate.parse(candidate) }.isSuccess) return candidate
        }
        compactIsoRegex.find(text)?.let { m ->
            val candidate = "${m.groupValues[1]}-${m.groupValues[2]}-${m.groupValues[3]}"
            if (runCatching { LocalDate.parse(candidate) }.isSuccess) return candidate
        }
        monthNameRegex.find(text)?.let { m ->
            val monthNum = monthNameToNumber(m.groupValues[1])
            val dayNum = m.groupValues[2].toIntOrNull()
            val yearNum = m.groupValues[3].toIntOrNull()
            if (monthNum != null && dayNum != null && yearNum != null) {
                val candidate = String.format(Locale.US, "%04d-%02d-%02d", yearNum, monthNum, dayNum)
                if (runCatching { LocalDate.parse(candidate) }.isSuccess) return candidate
            }
        }
        return null
    }

    private fun monthNameToNumber(raw: String): Int? = when (raw.take(3).lowercase(Locale.US)) {
        "jan" -> 1
        "feb" -> 2
        "mar" -> 3
        "apr" -> 4
        "may" -> 5
        "jun" -> 6
        "jul" -> 7
        "aug" -> 8
        "sep" -> 9
        "oct" -> 10
        "nov" -> 11
        "dec" -> 12
        else -> null
    }

    private fun detectMorningOrEvening(headerBlob: String): String {
        val lower = headerBlob.lowercase(Locale.US)
        if (lower.contains("evening reflection") || lower.contains("☾") || lower.contains("tonight")) {
            return "evening"
        }
        if (lower.contains("morning anchor") || lower.contains("☀")) {
            return "morning"
        }
        // Check 24h timestamp e.g. T19:30 or 20:15
        Regex("""(?:T|\b)([01]?\d|2[0-3]):([0-5]\d)""").find(headerBlob)?.let { m ->
            val hr = m.groupValues[1].toIntOrNull() ?: 9
            if (hr >= 16) return "evening"
        }
        // Check 12h timestamp e.g. 8:30 PM
        Regex("""\b(\d{1,2}):([0-5]\d)\s*PM\b""", RegexOption.IGNORE_CASE).find(headerBlob)?.let { m ->
            val hr12 = m.groupValues[1].toIntOrNull() ?: 12
            val hr24 = if (hr12 == 12) 12 else hr12 + 12
            if (hr24 >= 16) return "evening"
        }
        return "morning"
    }

    private fun tryParseGeistNumberedPrompts(cleanText: String): List<String>? {
        val allPrompts = JournalPrompts.morning + JournalPrompts.evening
        val hasKnownPrompt = allPrompts.any { cleanText.contains(it, ignoreCase = true) }
        if (!hasKnownPrompt) return null

        val cleanedBody = cleanText
            .lines()
            .filterNot { it.startsWith("— Logged in Geist Command Center") }
            .joinToString("\n")

        val out = MutableList(5) { "" }
        val pattern = Regex("""(?m)^([1-5])\.\s+([^\n]+)\n(.*?)(?=^[1-5]\.\s+|\z)""", setOf(RegexOption.DOT_MATCHES_ALL))
        val matches = pattern.findAll(cleanedBody).toList()
        if (matches.isEmpty()) return null
        for (m in matches) {
            val idx = (m.groupValues[1].toIntOrNull() ?: continue) - 1
            if (idx in 0..4) {
                out[idx] = m.groupValues[3].trim()
            }
        }
        return if (out.any { it.isNotBlank() }) out else null
    }

    // ------------------------------------------------------------------------
    // 4. Pure-Kotlin JSON Array Codec for Dreambeans Shelf (Android + Web + JUnit)
    // ------------------------------------------------------------------------

    fun encodeShelfJson(items: List<DreambeansIdeaItem>): String {
        if (items.isEmpty()) return "[]"
        return buildString {
            append('[')
            items.forEachIndexed { idx, item ->
                if (idx > 0) append(',')
                append('{')
                append("\"id\":\"").append(jsonEsc(item.id)).append("\",")
                append("\"dateIso\":\"").append(jsonEsc(item.dateIso)).append("\",")
                append("\"title\":\"").append(jsonEsc(item.title)).append("\",")
                append("\"body\":\"").append(jsonEsc(item.body)).append("\",")
                append("\"source\":\"").append(jsonEsc(item.source)).append("\",")
                append("\"categoryTag\":\"").append(jsonEsc(item.categoryTag)).append("\",")
                append("\"promotedToAnchor\":").append(item.promotedToAnchor).append(',')
                append("\"promotedToFamily\":").append(item.promotedToFamily)
                append('}')
            }
            append(']')
        }
    }

    fun parseShelfJson(rawJson: String?): List<DreambeansIdeaItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[")) return emptyList()

        val objects = splitTopLevelJsonObjects(trimmed)
        return objects.mapIndexedNotNull { idx, objStr ->
            val title = extractJsonString(objStr, "title")
            val body = extractJsonString(objStr, "body")
            if (title.isBlank() && body.isBlank()) {
                null
            } else {
                DreambeansIdeaItem(
                    id = extractJsonString(objStr, "id").ifBlank { "db-$idx" },
                    dateIso = extractJsonString(objStr, "dateIso").ifBlank { LocalDate.now().toString() },
                    title = title.ifBlank { "Dreambeans Idea" },
                    body = body,
                    source = extractJsonString(objStr, "source").ifBlank { "Dreambeans" },
                    categoryTag = extractJsonString(objStr, "categoryTag").ifBlank { "Anchor" },
                    promotedToAnchor = extractJsonBoolean(objStr, "promotedToAnchor"),
                    promotedToFamily = extractJsonBoolean(objStr, "promotedToFamily"),
                )
            }
        }
    }

    private fun jsonEsc(s: String): String = buildString(s.length + 8) {
        for (ch in s) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun splitTopLevelJsonObjects(arrayJson: String): List<String> {
        val out = ArrayList<String>()
        var depth = 0
        var inStr = false
        var esc = false
        var objStart = -1
        for (i in arrayJson.indices) {
            val c = arrayJson[i]
            if (inStr) {
                if (esc) {
                    esc = false
                } else if (c == '\\') {
                    esc = true
                } else if (c == '"') {
                    inStr = false
                }
            } else {
                when (c) {
                    '"' -> inStr = true
                    '{' -> {
                        if (depth == 0) objStart = i
                        depth++
                    }
                    '}' -> {
                        depth--
                        if (depth == 0 && objStart >= 0) {
                            out.add(arrayJson.substring(objStart, i + 1))
                            objStart = -1
                        }
                    }
                }
            }
        }
        return out
    }

    private fun extractJsonString(objJson: String, key: String): String {
        val needle = "\"$key\""
        var idx = objJson.indexOf(needle)
        if (idx < 0) return ""
        idx += needle.length
        while (idx < objJson.length && objJson[idx] != ':') idx++
        idx++
        while (idx < objJson.length && objJson[idx].isWhitespace()) idx++
        if (idx >= objJson.length || objJson[idx] != '"') return ""
        idx++
        val sb = StringBuilder()
        var esc = false
        while (idx < objJson.length) {
            val c = objJson[idx]
            if (esc) {
                when (c) {
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    else -> sb.append(c)
                }
                esc = false
            } else if (c == '\\') {
                esc = true
            } else if (c == '"') {
                break
            } else {
                sb.append(c)
            }
            idx++
        }
        return sb.toString()
    }

    private fun extractJsonBoolean(objJson: String, key: String): Boolean {
        val m = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(true|false)").find(objJson)
        return m?.groupValues?.getOrNull(1) == "true"
    }
}

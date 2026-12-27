package com.xpulse.wear.data.parser

object HtmlTextCleaner {
    private val breakTags = Regex("<\\s*(br|/p|/div|/li)\\s*/?\\s*>", RegexOption.IGNORE_CASE)
    private val mediaTags = Regex("<\\s*(img|video|source)\\b", RegexOption.IGNORE_CASE)
    private val mediaUrlHint = Regex("https?://(pbs|video)\\.twimg\\.com/", RegexOption.IGNORE_CASE)
    private val allTags = Regex("<[^>]+>")
    private val multiSpaces = Regex("[ \\t\\x0B\\f\\r]+")
    private val multiNewlines = Regex("\\n{3,}")
    private val numericEntity = Regex("&#(x?[0-9a-fA-F]+);")

    private val namedEntities = arrayOf(
        "&amp;" to "&",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&apos;" to "'",
        "&#39;" to "'",
        "&nbsp;" to " ",
        "&mdash;" to "—",
        "&ndash;" to "–",
        "&hellip;" to "…"
    )

    fun containsMediaHint(rawHtml: String): Boolean {
        if (rawHtml.isEmpty()) return false
        val mayHaveTag = rawHtml.indexOf('<') >= 0
        val mayHaveMediaUrl = rawHtml.contains("twimg.com", ignoreCase = true)
        if (!mayHaveTag && !mayHaveMediaUrl) return false
        return (mayHaveTag && mediaTags.containsMatchIn(rawHtml)) ||
            (mayHaveMediaUrl && mediaUrlHint.containsMatchIn(rawHtml))
    }

    fun clean(raw: String): String {
        if (raw.isBlank()) return ""
        val hasTag = raw.indexOf('<') >= 0
        val hasEntity = raw.indexOf('&') >= 0
        if (!hasTag && !hasEntity) {
            return normalizeWhitespace(raw)
        }
        val withoutTags = if (hasTag) {
            allTags.replace(breakTags.replace(raw, "\n"), " ")
        } else {
            raw
        }
        val decoded = if (hasEntity) decodeEntities(withoutTags) else withoutTags
        return normalizeWhitespace(decoded)
    }

    fun decodeEntities(input: String): String {
        if (input.indexOf('&') < 0) return input
        var result = input
        for ((entity, replacement) in namedEntities) {
            if (result.contains(entity, ignoreCase = true)) {
                result = result.replace(entity, replacement, ignoreCase = true)
            }
        }
        if (result.contains("&#")) {
            result = numericEntity.replace(result) { match ->
                val token = match.groupValues[1]
                val codePoint = runCatching {
                    if (token.startsWith("x", ignoreCase = true)) {
                        token.substring(1).toInt(16)
                    } else {
                        token.toInt(10)
                    }
                }.getOrNull()
                if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                    String(Character.toChars(codePoint))
                } else {
                    match.value
                }
            }
        }
        return result
    }

    private fun normalizeWhitespace(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        // Fast path for already-clean single-line strings
        if (trimmed.indexOf('\n') < 0 && trimmed.indexOf('\r') < 0 &&
            trimmed.indexOf('\t') < 0 && !trimmed.contains("  ")
        ) {
            return trimmed
        }
        val normalizedLines = trimmed.lineSequence().map { line ->
            multiSpaces.replace(line, " ").trim()
        }
        val joined = normalizedLines.joinToString("\n").trim()
        return if (joined.contains("\n\n\n")) {
            multiNewlines.replace(joined, "\n\n")
        } else {
            joined
        }
    }
}

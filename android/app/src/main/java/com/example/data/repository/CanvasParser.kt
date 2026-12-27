package com.example.data.repository

import java.security.MessageDigest

data class ParsedCanvas(
    val title: String,
    val type: String, // "HTML" or "SVG"
    val code: String
)

object CanvasParser {
    private val fencedBlockRegex = Regex(
        pattern = "```(html|svg|xml|htm)?\\s*\\n([\\s\\S]*?)```",
        option = RegexOption.IGNORE_CASE
    )
    private val canvasHeaderRegex = Regex(
        pattern = "<!--\\s*canvas\\s*:\\s*([^|\\-]+?)(?:\\s*\\|\\s*(html|svg))?\\s*-->",
        option = RegexOption.IGNORE_CASE
    )
    private val titleTagRegex = Regex(
        pattern = "<title[^>]*>([^<]+)</title>",
        option = RegexOption.IGNORE_CASE
    )
    private val svgBlockRegex = Regex(
        pattern = "<svg[\\s\\S]*?</svg>",
        option = RegexOption.IGNORE_CASE
    )

    fun extractFromText(raw: String): List<ParsedCanvas> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        val found = mutableListOf<ParsedCanvas>()
        val matches = fencedBlockRegex.findAll(trimmed).toList()

        if (matches.isNotEmpty()) {
            matches.forEachIndexed { idx, match ->
                val lang = match.groupValues[1].lowercase()
                val body = match.groupValues[2].trim()
                val detectedType = detectType(lang, body) ?: return@forEachIndexed
                found.add(
                    ParsedCanvas(
                        title = inferTitle(body, detectedType, idx + 1),
                        type = detectedType,
                        code = body
                    )
                )
            }
            if (found.isNotEmpty()) return found
        }

        val lower = trimmed.lowercase()
        if (lower.contains("<!doctype html") || lower.contains("<html") || lower.contains("<body") || lower.contains("<script")) {
            return listOf(
                ParsedCanvas(
                    title = inferTitle(trimmed, "HTML", 1),
                    type = "HTML",
                    code = trimmed
                )
            )
        }

        val svgMatches = svgBlockRegex.findAll(trimmed).toList()
        if (svgMatches.isNotEmpty()) {
            return svgMatches.mapIndexed { idx, m ->
                val svg = m.value.trim()
                ParsedCanvas(
                    title = inferTitle(svg, "SVG", idx + 1),
                    type = "SVG",
                    code = svg
                )
            }
        }

        // Fallback: treat pasted content as HTML card if it contains HTML tags
        if (trimmed.contains("<") && trimmed.contains(">")) {
            return listOf(
                ParsedCanvas(
                    title = inferTitle(trimmed, "HTML", 1),
                    type = "HTML",
                    code = trimmed
                )
            )
        }

        return emptyList()
    }

    fun detectType(langHint: String, body: String): String? {
        val lowerBody = body.lowercase()
        val hint = langHint.lowercase()
        if (hint == "svg") return "SVG"
        if (hint == "html" || hint == "htm") return "HTML"
        if (lowerBody.startsWith("<svg") || (lowerBody.contains("<svg") && lowerBody.contains("</svg>") && !lowerBody.contains("<html"))) {
            return "SVG"
        }
        if (lowerBody.contains("<!doctype html") || lowerBody.contains("<html") || lowerBody.contains("<div") || lowerBody.contains("<canvas")) {
            return "HTML"
        }
        return null
    }

    fun inferTitle(code: String, type: String, index: Int): String {
        canvasHeaderRegex.find(code)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it.take(48)
        }
        titleTagRegex.find(code)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it.take(48)
        }
        return if (type == "SVG") "SVG Canvas #$index" else "Interactive Canvas #$index"
    }

    fun fingerprint(type: String, code: String): String {
        val normalized = "${type.uppercase()}::${code.trim().replace(Regex("\\s+"), " ")}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun conversationKeyFromUrl(url: String): String {
        val cleaned = url.substringBefore("?").substringBefore("#").trimEnd('/')
        return cleaned.ifEmpty { "https://gemini.google.com/app" }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)} KB"
        else -> "${"%.2f".format(bytes / (1024.0 * 1024.0))} MB"
    }
}

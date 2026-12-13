package com.example.service.shiori

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization

/**
 * Security sanitizer and print-readiness normalizer for AI-generated and user-edited Shiori HTML/CSS/SVG.
 *
 * Enforces strict defense-in-depth before rendering in WebView, printing,
 * or previewing in the LAN Web companion iframe:
 *  - Extracts raw HTML from LLM markdown code fences when present
 *  - Removes active/dangerous tags (<script>, <iframe>, <object>, <embed>, <applet>, <base>, <link>, <form>, <foreignObject>)
 *  - Strips inline JS event handlers (on*=) and unsafe URI schemes (javascript:, vbscript:, remote http(s)://)
 *  - Strips CSS @import, expression(), and remote url(http...)
 *  - Injects a strict Content-Security-Policy meta tag allowing only inline styles and data: images
 *  - Guarantees valid HTML5 structure and baseline @page / @media print rules
 */
object ShioriHtmlSanitizer {

    const val STRICT_CSP_META =
        """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src data:;">"""

    private val fencedHtmlRegex = Regex(
        "```(?:html|HTML|htm)?\\s*([\\s\\S]*?)\\s*```",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val pairedDangerousTags = listOf(
        "script", "iframe", "object", "embed", "applet", "noscript",
        "foreignobject", "form", "textarea", "button", "select", "audio", "video"
    ).map { tag ->
        Regex("<$tag\\b[^>]*>[\\s\\S]*?</$tag\\s*>", setOf(RegexOption.IGNORE_CASE))
    }

    private val standaloneDangerousTags = listOf(
        "script", "iframe", "object", "embed", "applet", "base", "link",
        "foreignobject", "form", "input", "frame", "frameset"
    ).map { tag ->
        Regex("<$tag\\b[^>]*/?>", setOf(RegexOption.IGNORE_CASE))
    }

    private val metaRefreshRegex = Regex(
        "<meta\\b[^>]*http-equiv\\s*=\\s*[\"']?\\s*refresh\\b[^>]*>",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val existingCspMetaRegex = Regex(
        "<meta\\b[^>]*http-equiv\\s*=\\s*[\"']?\\s*content-security-policy\\b[^>]*>",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val inlineEventDoubleQuoted = Regex("\\s+on[a-z0-9_-]+\\s*=\\s*\"[^\"]*\"", RegexOption.IGNORE_CASE)
    private val inlineEventSingleQuoted = Regex("\\s+on[a-z0-9_-]+\\s*=\\s*'[^']*'", RegexOption.IGNORE_CASE)
    private val inlineEventUnquoted = Regex("\\s+on[a-z0-9_-]+\\s*=\\s*[^\\s>]+", RegexOption.IGNORE_CASE)

    private val obfuscatedEntityWhitespaceRegex = Regex("&#0*(?:9|10|13|x0*[9ad]);?", RegexOption.IGNORE_CASE)
    private val unsafeHrefSrcRegex = Regex(
        "\\b(href|xlink:href|src|action|formaction|poster|data|data-url|data-href|data-src)\\s*=\\s*([\"'])\\s*(?:javascript:|vbscript:|file:|https?:|//|data:(?!image/(?:png|jpeg|jpg|webp|gif|svg\\+xml);base64,))[^\"']*\\2",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val unsafeUnquotedHrefSrcRegex = Regex(
        "\\b(href|xlink:href|src|action|data|data-url|data-href|data-src)\\s*=\\s*(?:javascript:|vbscript:|file:|https?:|//|data:(?!image/(?:png|jpeg|jpg|webp|gif|svg\\+xml);base64,))[^\\s>]+",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val anyAttrDangerousUriRegex = Regex(
        "(\\b[a-z0-9_:-]+\\s*=\\s*([\"']))[^\"']*(?:javascript:|vbscript:|data:(?:text/html|application/))[^\"']*\\2",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val cssImportRegex = Regex("@import\\b[^;\\n]*;?", RegexOption.IGNORE_CASE)
    private val cssExpressionRegex = Regex("expression\\s*\\([^)]*\\)", RegexOption.IGNORE_CASE)
    private val cssRemoteUrlRegex = Regex(
        "url\\s*\\(\\s*[\"']?\\s*(?:https?:|//|javascript:|file:)[^)]*\\)",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val xmlProcessingInstructionRegex = Regex("<\\?[^?]*\\?>")

    private val baselinePrintStyle = """
        <style data-shiori-print-guard="1">
          @page { size: A4 portrait; margin: 11mm; }
          @media print {
            html, body { -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
            .no-print { display: none !important; }
          }
        </style>
    """.trimIndent()

    data class CodeStats(
        val lineCount: Int,
        val charCount: Int,
        val svgCount: Int,
        val hasPrintRules: Boolean,
        val byteSize: Int = charCount
    ) {
        val hasPrintMediaCss: Boolean get() = hasPrintRules
    }

    fun extractHtmlFromModelOutput(rawOutput: String): String {
        val trimmed = rawOutput.trim()
        if (trimmed.isEmpty()) return ""
        val match = fencedHtmlRegex.find(trimmed)
        if (match != null) {
            return match.groupValues[1].trim()
        }
        val doctypeIdx = trimmed.indexOf("<!DOCTYPE", ignoreCase = true)
        if (doctypeIdx >= 0) {
            return trimmed.substring(doctypeIdx).trim()
        }
        val htmlIdx = trimmed.indexOf("<html", ignoreCase = true)
        if (htmlIdx >= 0) {
            return trimmed.substring(htmlIdx).trim()
        }
        return trimmed
    }

    fun sanitize(
        rawInput: String,
        fallbackTitle: String = "",
        language: AppLanguage = AppLanguage.JA
    ): String {
        val strings = AppLocalization.stringsFor(language)
        val resolvedTitle = fallbackTitle.ifBlank { strings.appTitle }
        val langTag = AppLanguage.resolveEffective(language).bcp47Tag.ifBlank { "en" }
        var html = extractHtmlFromModelOutput(rawInput)
        if (html.isBlank()) {
            return wrapBareFragment("<p>${strings.services.shioriEmptyErr}</p>", resolvedTitle, langTag)
        }

        html = xmlProcessingInstructionRegex.replace(html, "")
        for (pass in 0 until 6) {
            val prev = html
            for (regex in pairedDangerousTags) {
                html = regex.replace(html, "")
            }
            for (regex in standaloneDangerousTags) {
                html = regex.replace(html, "")
            }
            html = metaRefreshRegex.replace(html, "")
            html = existingCspMetaRegex.replace(html, "")

            html = obfuscatedEntityWhitespaceRegex.replace(html, "")
            html = inlineEventDoubleQuoted.replace(html, "")
            html = inlineEventSingleQuoted.replace(html, "")
            html = inlineEventUnquoted.replace(html, "")
            html = unsafeHrefSrcRegex.replace(html, "$1=\"#\"")
            html = unsafeUnquotedHrefSrcRegex.replace(html, "$1=\"#\"")
            html = anyAttrDangerousUriRegex.replace(html, "$1#$2")

            html = cssImportRegex.replace(html, "")
            html = cssExpressionRegex.replace(html, "none")
            html = cssRemoteUrlRegex.replace(html, "none")
            if (html == prev) break
        }

        html = stripRawUnicodeEmojis(html)

        val hasHtmlRoot = html.contains("<html", ignoreCase = true)
        if (!hasHtmlRoot) {
            html = wrapBareFragment(html, resolvedTitle, langTag)
        }

        val hasPrintMedia = html.contains("@media print", ignoreCase = true)
        val headInject = buildString {
            append("\n  <meta charset=\"UTF-8\">\n  ")
            append(STRICT_CSP_META)
            if (!hasPrintMedia) {
                append("\n  ").append(baselinePrintStyle)
            }
            append("\n")
        }

        val headRegex = Regex("<head\\b[^>]*>", RegexOption.IGNORE_CASE)
        val headMatch = headRegex.find(html)
        html = if (headMatch != null) {
            html.replaceRange(headMatch.range, headMatch.value + headInject)
        } else {
            val htmlTagRegex = Regex("<html\\b[^>]*>", RegexOption.IGNORE_CASE)
            val htmlMatch = htmlTagRegex.find(html)
            if (htmlMatch != null) {
                html.replaceRange(htmlMatch.range, "${htmlMatch.value}\n<head>$headInject</head>")
            } else {
                wrapBareFragment(html, resolvedTitle, langTag)
            }
        }

        return html
    }

    fun inspectStats(html: String): CodeStats = analyze(html)

    fun analyze(html: String): CodeStats {
        val svgRegex = Regex("<svg\\b", RegexOption.IGNORE_CASE)
        return CodeStats(
            lineCount = html.lines().size,
            charCount = html.length,
            svgCount = svgRegex.findAll(html).count(),
            hasPrintRules = html.contains("@media print", ignoreCase = true) ||
                html.contains("@page", ignoreCase = true),
            byteSize = html.encodeToByteArray().size
        )
    }

    fun stripRawUnicodeEmojis(input: String): String {
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val hi = input[i]
            val (cp, step) = if (hi.isHighSurrogate() && i + 1 < input.length && input[i + 1].isLowSurrogate()) {
                val lo = input[i + 1]
                val codePoint = 0x10000 + ((hi.code - 0xD800) shl 10) + (lo.code - 0xDC00)
                codePoint to 2
            } else {
                hi.code to 1
            }
            val isEmoji = (cp in 0x1F300..0x1FAFF) ||
                (cp in 0x2600..0x27BF) ||
                cp == 0x2B50 ||
                cp == 0x23F3 ||
                cp == 0xFE0F ||
                cp == 0x200D
            if (!isEmoji) {
                sb.append(input, i, i + step)
            }
            i += step
        }
        return sb.toString()
    }

    private fun wrapBareFragment(bodyFragment: String, title: String, langTag: String = "ja"): String {
        val safeTitle = title
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return """
            <!DOCTYPE html>
            <html lang="$langTag">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>$safeTitle</title>
              <style>
                * { box-sizing: border-box; }
                body {
                  margin: 0;
                  padding: 24px;
                  font-family: system-ui, -apple-system, "Segoe UI", Roboto, "Noto Sans JP", "Noto Sans SC", "Noto Sans TC", "Noto Sans KR", sans-serif;
                  color: #0f172a;
                  background: #ffffff;
                  line-height: 1.65;
                }
              </style>
            </head>
            <body>
            $bodyFragment
            </body>
            </html>
        """.trimIndent()
    }
}

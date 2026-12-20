package com.example.util

import androidx.compose.runtime.Immutable

@Immutable
data class MarkdownSpan(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isCode: Boolean = false
)

@Immutable
sealed interface ChatMarkdownBlock {
    @Immutable
    data class Heading(val level: Int, val spans: List<MarkdownSpan>) : ChatMarkdownBlock

    @Immutable
    data class Bullet(val spans: List<MarkdownSpan>) : ChatMarkdownBlock

    @Immutable
    data class Numbered(val numberLabel: String, val spans: List<MarkdownSpan>) : ChatMarkdownBlock

    @Immutable
    data class CompactTable(val headers: List<String>, val rows: List<List<String>>) : ChatMarkdownBlock

    @Immutable
    data class Paragraph(val spans: List<MarkdownSpan>) : ChatMarkdownBlock
}

/**
 * Deterministic, allocation-light Markdown parser for Med Z assistant responses.
 * Handles headings, bullet lists, numbered steps, compact Markdown tables, bold, italic, and inline code
 * cleanly without WebViews or reflow jitter during streaming.
 */
object MarkdownChatFormatter {

    private val numberedRegex = Regex("^(\\d+[.)])\\s+(.+)$")
    private val headingRegex = Regex("^(#{1,3})\\s+(.+)$")
    private val tableDividerRegex = Regex("^\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)+\\|?$")

    fun parseBlocks(raw: String): List<ChatMarkdownBlock> {
        val normalized = raw.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        val lines = normalized.split("\n")
        val blocks = mutableListOf<ChatMarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Compact Markdown table detection
            if (trimmed.contains("|") && i + 1 < lines.size && tableDividerRegex.matches(lines[i + 1].trim())) {
                val headers = splitTableCells(trimmed)
                i += 2 // skip header and divider
                val dataRows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val rowLine = lines[i].trim()
                    if (!rowLine.contains("|") || rowLine.isEmpty()) break
                    dataRows.add(splitTableCells(rowLine))
                    i++
                }
                if (headers.isNotEmpty()) {
                    blocks.add(ChatMarkdownBlock.CompactTable(headers, dataRows))
                    continue
                }
            }

            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length
                val content = headingMatch.groupValues[2].trim()
                blocks.add(ChatMarkdownBlock.Heading(level, parseInlineSpans(content)))
                i++
                continue
            }

            if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")) {
                val content = trimmed.drop(2).trim()
                blocks.add(ChatMarkdownBlock.Bullet(parseInlineSpans(content)))
                i++
                continue
            }

            val numMatch = numberedRegex.matchEntire(trimmed)
            if (numMatch != null) {
                val label = numMatch.groupValues[1]
                val content = numMatch.groupValues[2].trim()
                blocks.add(ChatMarkdownBlock.Numbered(label, parseInlineSpans(content)))
                i++
                continue
            }

            // Merge consecutive plain lines into one paragraph
            val paragraphBuf = StringBuilder(trimmed)
            i++
            while (i < lines.size) {
                val next = lines[i].trim()
                if (next.isEmpty() ||
                    headingRegex.matches(next) ||
                    next.startsWith("- ") ||
                    next.startsWith("* ") ||
                    next.startsWith("• ") ||
                    numberedRegex.matches(next) ||
                    (next.contains("|") && i + 1 < lines.size && tableDividerRegex.matches(lines[i + 1].trim()))
                ) {
                    break
                }
                paragraphBuf.append(' ').append(next)
                i++
            }
            blocks.add(ChatMarkdownBlock.Paragraph(parseInlineSpans(paragraphBuf.toString())))
        }

        return blocks
    }

    fun parseInlineSpans(text: String): List<MarkdownSpan> {
        if (text.isEmpty()) return emptyList()
        val spans = mutableListOf<MarkdownSpan>()
        val plain = StringBuilder()
        var idx = 0

        fun flushPlain() {
            if (plain.isNotEmpty()) {
                spans.add(MarkdownSpan(plain.toString()))
                plain.clear()
            }
        }

        while (idx < text.length) {
            when {
                text.startsWith("**", idx) -> {
                    val end = text.indexOf("**", idx + 2)
                    if (end > idx + 2) {
                        flushPlain()
                        spans.add(MarkdownSpan(text.substring(idx + 2, end), isBold = true))
                        idx = end + 2
                    } else {
                        plain.append("**")
                        idx += 2
                    }
                }
                text[idx] == '`' -> {
                    val end = text.indexOf('`', idx + 1)
                    if (end > idx + 1) {
                        flushPlain()
                        spans.add(MarkdownSpan(text.substring(idx + 1, end), isCode = true))
                        idx = end + 1
                    } else {
                        plain.append('`')
                        idx++
                    }
                }
                text[idx] == '*' && !text.startsWith("**", idx) -> {
                    val end = text.indexOf('*', idx + 1)
                    if (end > idx + 1) {
                        flushPlain()
                        spans.add(MarkdownSpan(text.substring(idx + 1, end), isItalic = true))
                        idx = end + 1
                    } else {
                        plain.append('*')
                        idx++
                    }
                }
                else -> {
                    plain.append(text[idx])
                    idx++
                }
            }
        }
        flushPlain()
        return spans
    }

    private fun splitTableCells(line: String): List<String> =
        line.trim()
            .removePrefix("|")
            .removeSuffix("|")
            .split("|")
            .map { it.trim().replace("**", "") }
}

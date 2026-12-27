package com.example.util

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HighlightWashDark
import com.example.ui.theme.HighlightWashLight
import com.example.ui.theme.LoraFontFamily

enum class FormatAction(val label: String, val shortSymbol: String) {
    HEADING("Heading", "H"),
    BOLD("Bold", "B"),
    ITALIC("Italic", "I"),
    UNDERLINE("Underline", "U"),
    HIGHLIGHT("Highlight", "HL"),
    BULLET("Bullet list", "•"),
    CHECKLIST("Checklist", "☑"),
    QUOTE("Quote", "❝")
}

/** Applies lightweight Markdown formatting tokens cleanly around the current cursor/selection. */
fun applyMarkdownFormat(value: TextFieldValue, action: FormatAction): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(0, text.length)
    return when (action) {
        FormatAction.BOLD -> wrapSelection(text, start, end, "**", "**", "bold text")
        FormatAction.ITALIC -> wrapSelection(text, start, end, "*", "*", "italic text")
        FormatAction.UNDERLINE -> wrapSelection(text, start, end, "__", "__", "underlined")
        FormatAction.HIGHLIGHT -> wrapSelection(text, start, end, "==", "==", "highlight")
        FormatAction.HEADING -> prefixCurrentLine(text, start, "# ")
        FormatAction.BULLET -> prefixCurrentLine(text, start, "- ")
        FormatAction.CHECKLIST -> prefixCurrentLine(text, start, "- [ ] ")
        FormatAction.QUOTE -> prefixCurrentLine(text, start, "> ")
    }
}

private fun wrapSelection(
    text: String,
    start: Int,
    end: Int,
    prefix: String,
    suffix: String,
    placeholder: String
): TextFieldValue {
    val selected = text.substring(start, end)
    val insertBody = selected.ifEmpty { placeholder }
    val replacement = "$prefix$insertBody$suffix"
    val newText = text.replaceRange(start, end, replacement)
    val newSelStart = start + prefix.length
    val newSelEnd = newSelStart + insertBody.length
    return TextFieldValue(
        text = newText,
        selection = if (selected.isEmpty()) TextRange(newSelStart, newSelEnd) else TextRange(newSelEnd + suffix.length)
    )
}

private fun prefixCurrentLine(text: String, cursor: Int, prefix: String): TextFieldValue {
    val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let {
        if (cursor == 0 || it == -1) 0 else it + 1
    }
    val existing = text.substring(lineStart)
    val newText = if (existing.startsWith(prefix)) {
        text.removeRange(lineStart, lineStart + prefix.length)
    } else {
        text.substring(0, lineStart) + prefix + existing
    }
    val delta = if (existing.startsWith(prefix)) -prefix.length else prefix.length
    val newCursor = (cursor + delta).coerceIn(0, newText.length)
    return TextFieldValue(text = newText, selection = TextRange(newCursor))
}

/** Strips Markdown markers for concise card previews while keeping readable prose. */
fun plainExcerpt(markdown: String, maxLength: Int = 140): String {
    val cleaned = markdown
        .lines()
        .map { line ->
            line.trim()
                .removePrefix("### ")
                .removePrefix("## ")
                .removePrefix("# ")
                .removePrefix("- [x] ")
                .removePrefix("- [X] ")
                .removePrefix("- [ ] ")
                .removePrefix("- ")
                .removePrefix("* ")
                .removePrefix("> ")
                .trim()
        }
        .filter { it.isNotEmpty() }
        .joinToString(" ")
        .replace("**", "")
        .replace("__", "")
        .replace("==", "")
        .replace("*", "")
        .replace(Regex("\\s+"), " ")
        .trim()
    return if (cleaned.length <= maxLength) cleaned else cleaned.take(maxLength - 1).trimEnd() + "…"
}

/** Toggle a checklist item by its line index inside the raw Markdown text. */
fun toggleChecklistLine(markdown: String, lineIndex: Int): String {
    val lines = markdown.lines().toMutableList()
    if (lineIndex !in lines.indices) return markdown
    val raw = lines[lineIndex]
    val trimmed = raw.trimStart()
    val indent = raw.substring(0, raw.length - trimmed.length)
    lines[lineIndex] = when {
        trimmed.startsWith("- [ ] ") -> indent + "- [x] " + trimmed.removePrefix("- [ ] ")
        trimmed.startsWith("- [x] ", ignoreCase = true) -> indent + "- [ ] " + trimmed.substring(6)
        else -> raw
    }
    return lines.joinToString("\n")
}

/** Inline parser for **bold**, *italic*, __underline__, and ==highlight== spans. */
fun parseInlineMarkdown(
    input: String,
    highlightBg: Color,
    onColor: Color
): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < input.length) {
            when {
                input.startsWith("**", i) -> {
                    val end = input.indexOf("**", i + 2)
                    if (end != -1) {
                        val inner = input.substring(i + 2, end)
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = onColor))
                        append(inner)
                        pop()
                        i = end + 2
                    } else {
                        append(input[i]); i++
                    }
                }
                input.startsWith("__", i) -> {
                    val end = input.indexOf("__", i + 2)
                    if (end != -1) {
                        val inner = input.substring(i + 2, end)
                        pushStyle(SpanStyle(textDecoration = TextDecoration.Underline, color = onColor))
                        append(inner)
                        pop()
                        i = end + 2
                    } else {
                        append(input[i]); i++
                    }
                }
                input.startsWith("==", i) -> {
                    val end = input.indexOf("==", i + 2)
                    if (end != -1) {
                        val inner = input.substring(i + 2, end)
                        pushStyle(SpanStyle(background = highlightBg, fontWeight = FontWeight.Medium, color = onColor))
                        append(inner)
                        pop()
                        i = end + 2
                    } else {
                        append(input[i]); i++
                    }
                }
                input[i] == '*' -> {
                    val end = input.indexOf('*', i + 1)
                    if (end != -1) {
                        val inner = input.substring(i + 1, end)
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = onColor))
                        append(inner)
                        pop()
                        i = end + 1
                    } else {
                        append(input[i]); i++
                    }
                }
                else -> {
                    append(input[i])
                    i++
                }
            }
        }
    }
}

/** Renders full Markdown document blocks with Lora headings, quotes, warm highlights, and interactive checklists. */
@Composable
fun MarkdownDocumentView(
    markdown: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onToggleChecklist: ((Int) -> Unit)? = null
) {
    val highlightBg = if (isDark) HighlightWashDark else HighlightWashLight
    val textColor = MaterialTheme.colorScheme.onSurface
    val accentColor = MaterialTheme.colorScheme.primary
    val quoteBg = MaterialTheme.colorScheme.surfaceContainerLow
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val lines = markdown.lines()
        if (lines.all { it.isBlank() }) {
            Text(
                text = "Nothing written yet.",
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }
        lines.forEachIndexed { idx, rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> Spacer(modifier = Modifier.size(4.dp))
                trimmed.startsWith("# ") -> Text(
                    text = parseInlineMarkdown(trimmed.removePrefix("# "), highlightBg, textColor),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp
                    ),
                    color = textColor,
                    modifier = Modifier.padding(top = 6.dp)
                )
                trimmed.startsWith("## ") -> Text(
                    text = parseInlineMarkdown(trimmed.removePrefix("## "), highlightBg, textColor),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = textColor,
                    modifier = Modifier.padding(top = 4.dp)
                )
                trimmed.startsWith("> ") -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                            .background(quoteBg)
                            .drawBehind {
                                drawLine(
                                    color = accentColor,
                                    start = Offset(0f, 0f),
                                    end = Offset(0f, size.height),
                                    strokeWidth = 3.5.dp.toPx()
                                )
                            }
                            .padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Text(
                            text = parseInlineMarkdown(trimmed.removePrefix("> "), highlightBg, textColor),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = LoraFontFamily,
                                fontStyle = FontStyle.Italic
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                trimmed.startsWith("- [ ] ") || trimmed.startsWith("- [x] ", ignoreCase = true) -> {
                    val checked = trimmed.startsWith("- [x] ", ignoreCase = true)
                    val label = trimmed.substring(6)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = onToggleChecklist != null) {
                                onToggleChecklist?.invoke(idx)
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (checked) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            contentDescription = if (checked) "Completed checklist item" else "Incomplete checklist item",
                            tint = if (checked) secondaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = parseInlineMarkdown(label, highlightBg, textColor),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else textColor
                        )
                    }
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = accentColor,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(trimmed.substring(2), highlightBg, textColor),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor
                        )
                    }
                }
                else -> Text(
                    text = parseInlineMarkdown(rawLine, highlightBg, textColor),
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor
                )
            }
        }
    }
}

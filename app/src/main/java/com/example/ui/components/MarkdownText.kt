package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppIsDark
import com.example.ui.theme.LocalClaudeFonts
import com.example.ui.theme.OpenHandsBorderDark
import com.example.ui.theme.OpenHandsSurfaceVariantDark
import com.example.ui.theme.OpenHandsTerminalBg

// ---------------------------------------------------------------------------
// Markdown parsing
// ---------------------------------------------------------------------------

/** One block of a parsed markdown document. */
internal sealed interface MdBlock {
    data class Paragraph(val lines: List<String>) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class Ordered(val number: String, val text: String) : MdBlock
    data class Quote(val lines: List<String>) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
    data object Rule : MdBlock
}

private val orderedListPattern = Regex("""^\d{1,3}\.\s""")

/**
 * Splits markdown into renderable blocks: fenced code, headings, bullet and
 * ordered lists, block quotes, rules, and paragraphs. Deliberately forgiving —
 * malformed markup falls through to plain paragraph text.
 */
internal fun parseMarkdown(text: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = mutableListOf<String>()
    val quote = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MdBlock.Paragraph(paragraph.toList())
            paragraph.clear()
        }
    }

    fun flushQuote() {
        if (quote.isNotEmpty()) {
            blocks += MdBlock.Quote(quote.toList())
            quote.clear()
        }
    }

    val lines = text.lines()
    var i = 0
    while (i < lines.size) {
        val line = lines[i].trimEnd()
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                flushParagraph()
                flushQuote()
                val language = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines += lines[i]
                    i++
                }
                blocks += MdBlock.Code(language, codeLines.joinToString("\n"))
            }
            trimmed.isEmpty() -> {
                flushParagraph()
                flushQuote()
            }
            trimmed.startsWith("#") -> {
                flushParagraph()
                flushQuote()
                val level = trimmed.takeWhile { it == '#' }.length
                blocks += MdBlock.Heading(level.coerceIn(1, 4), trimmed.dropWhile { it == '#' }.trim())
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushParagraph()
                flushQuote()
                blocks += MdBlock.Bullet(trimmed.substring(2).trim())
            }
            trimmed == "-" || trimmed == "*" -> {
                flushParagraph()
                flushQuote()
            }
            orderedListPattern.containsMatchIn(trimmed) -> {
                flushParagraph()
                flushQuote()
                val number = trimmed.substringBefore(".").trim()
                val content = trimmed.substringAfter(".").trim()
                blocks += MdBlock.Ordered(number, content)
            }
            trimmed.startsWith(">") -> {
                flushParagraph()
                quote += trimmed.removePrefix(">").trim()
            }
            trimmed == "---" || trimmed == "***" -> {
                flushParagraph()
                flushQuote()
                blocks += MdBlock.Rule
            }
            else -> {
                flushQuote()
                paragraph += line
            }
        }
        i++
    }
    flushParagraph()
    flushQuote()
    return blocks
}

private val inlineMarkdown =
    Regex("""\*\*([^\n*]+)\*\*|`([^`\n]+)`|\*([^*\n]+)\*|\[([^\]\n]+)\]\(([^)\s]+)\)""")

/**
 * Renders inline markdown — **bold**, `code`, *italic* and [links](url) — into
 * an [AnnotatedString] for a single [Text].
 */
internal fun markdownInline(
    source: String,
    mono: FontFamily,
    codeBackground: Color,
    codeColor: Color,
    linkColor: Color,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in inlineMarkdown.findAll(source)) {
        if (match.range.first > cursor) append(source.substring(cursor, match.range.first))
        val groups = match.groupValues
        when {
            groups[1].isNotEmpty() ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(groups[1]) }
            groups[2].isNotEmpty() ->
                withStyle(
                    SpanStyle(
                        fontFamily = mono,
                        fontSize = 13.sp,
                        background = codeBackground,
                        color = codeColor,
                    )
                ) { append(groups[2]) }
            groups[3].isNotEmpty() ->
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(groups[3]) }
            groups[4].isNotEmpty() ->
                withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                    append(groups[4])
                }
            else -> append(match.value)
        }
        cursor = match.range.last + 1
    }
    if (cursor < source.length) append(source.substring(cursor))
}

// ---------------------------------------------------------------------------
// Markdown rendering
// ---------------------------------------------------------------------------

/**
 * Renders a markdown-bearing assistant message the way the Claude apps do:
 * serif headings, hairline rules, quoted blocks, bullet lists and terminal
 * dark code blocks with a language header and copy button.
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 21.sp,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val blocks = remember(text) { parseMarkdown(text) }
    val fonts = LocalClaudeFonts.current
    val baseStyle = TextStyle(
        fontFamily = fonts.sans,
        fontSize = fontSize,
        lineHeight = lineHeight,
        color = color,
    )
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            val blockTop = if (index == 0) 0.dp else 6.dp
            when (block) {
                is MdBlock.Paragraph ->
                    Text(
                        text = markdownInline(
                            block.lines.joinToString("\n"),
                            fonts.mono,
                            codeBackground,
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.primary,
                        ),
                        style = baseStyle,
                        modifier = Modifier.padding(top = blockTop),
                    )
                is MdBlock.Heading ->
                    Text(
                        text = markdownInline(
                            block.text,
                            fonts.mono,
                            codeBackground,
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.primary,
                        ),
                        style = baseStyle.copy(
                            fontFamily = fonts.serif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = when (block.level) {
                                1 -> 19.sp
                                2 -> 17.sp
                                3 -> 15.sp
                                else -> 14.sp
                            },
                            lineHeight = when (block.level) {
                                1 -> 24.sp
                                else -> 21.sp
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        modifier = Modifier.padding(top = if (index == 0) blockTop else 10.dp),
                    )
                is MdBlock.Bullet ->
                    Row(modifier = Modifier.padding(top = blockTop)) {
                        Text(
                            text = "\u2022",
                            style = baseStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = markdownInline(
                                block.text,
                                fonts.mono,
                                codeBackground,
                                MaterialTheme.colorScheme.onSurface,
                                MaterialTheme.colorScheme.primary,
                            ),
                            style = baseStyle,
                            modifier = Modifier.weight(1f),
                        )
                    }
                is MdBlock.Ordered ->
                    Row(modifier = Modifier.padding(top = blockTop)) {
                        Text(
                            text = "${block.number}.",
                            style = baseStyle,
                            color = MaterialTheme.colorScheme.primary,
                            fontFamily = fonts.mono,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = markdownInline(
                                block.text,
                                fonts.mono,
                                codeBackground,
                                MaterialTheme.colorScheme.onSurface,
                                MaterialTheme.colorScheme.primary,
                            ),
                            style = baseStyle,
                            modifier = Modifier.weight(1f),
                        )
                    }
                is MdBlock.Quote ->
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(top = blockTop)
                                .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outline)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = markdownInline(
                                block.lines.joinToString("\n"),
                                fonts.mono,
                                codeBackground,
                                MaterialTheme.colorScheme.onSurface,
                                MaterialTheme.colorScheme.primary,
                            ),
                            style = baseStyle.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(vertical = 2.dp),
                        )
                    }
                is MdBlock.Code ->
                    SyntaxCodeBlock(
                        code = block.code,
                        language = block.language,
                        modifier = Modifier.padding(top = if (index == 0) blockTop else 8.dp),
                    )
                MdBlock.Rule ->
                    HorizontalHairline(
                        modifier = Modifier.padding(
                            top = if (index == 0) blockTop else 10.dp,
                            bottom = 2.dp,
                        )
                    )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Code block with syntax highlighting
// ---------------------------------------------------------------------------

private val CodeComment = Color(0xFF87867F)
private val CodeString = Color(0xFF56D364)
private val CodeKeyword = Color(0xFFD97757)
private val CodeNumber = Color(0xFFD4A017)
private val CodeBase = Color(0xFFE8E6DC)
private val CodeMuted = Color(0xFFB4B1A6)

private val syntaxPattern =
    Regex(
        """(//[^\n]*|#[^\n]*)|("[^"\n]*"|'[^'\n]*'|`[^`\n]*`)|\b(fun|val|var|return|if|else|for|while|in|is|as|import|package|class|object|interface|enum|data|sealed|override|private|public|protected|internal|static|final|const|let|function|def|async|await|yield|new|this|self|null|nil|None|true|false|True|False|undefined|try|catch|finally|throw|throws|extends|implements|super|struct|impl|fn|pub|use|mod|match|switch|case|break|continue|do|then|elif|end|and|or|not|lambda|export|default|from|type)\b|\b(\d+(?:\.\d+)?)\b"""
    )

/**
 * Lightweight generic highlighter: comments, strings, a cross-language keyword
 * set and numbers. Not a parser — just enough colour to make shell and Kotlin
 * output read like a terminal, the way Claude Code blocks do.
 */
internal fun highlightCode(code: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in syntaxPattern.findAll(code)) {
        if (match.range.first > cursor) append(code.substring(cursor, match.range.first))
        val style = when {
            match.groups[1] != null -> SpanStyle(color = CodeComment, fontStyle = FontStyle.Italic)
            match.groups[2] != null -> SpanStyle(color = CodeString)
            match.groups[3] != null -> SpanStyle(color = CodeKeyword, fontWeight = FontWeight.Medium)
            else -> SpanStyle(color = CodeNumber)
        }
        withStyle(style) { append(match.value) }
        cursor = match.range.last + 1
    }
    if (cursor < code.length) append(code.substring(cursor))
}

/**
 * Terminal-dark code block: language label and copy button in a header bar,
 * horizontally scrollable, lightly syntax-highlighted body.
 */
@Composable
fun SyntaxCodeBlock(
    code: String,
    language: String,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val fonts = LocalClaudeFonts.current

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(OpenHandsTerminalBg)
                .border(1.dp, OpenHandsBorderDark, RoundedCornerShape(10.dp))
                .testTag("syntax_code_block")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
                Modifier.fillMaxWidth()
                    .background(OpenHandsSurfaceVariantDark)
                    .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
        ) {
            Text(
                text = language.ifBlank { "code" },
                color = CodeMuted,
                fontSize = 11.sp,
                fontFamily = fonts.mono,
                letterSpacing = 0.5.sp,
            )
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy code",
                    tint = CodeMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        SelectionContainer {
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
            ) {
                Text(
                    text = remember(code) { highlightCode(code) },
                    fontFamily = fonts.mono,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = CodeBase
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Diff view
// ---------------------------------------------------------------------------

/**
 * Claude Code-style file edit view: a filename header, then removed lines on a
 * red tint and added lines on a green tint.
 */
@Composable
fun DiffBlock(
    oldLines: List<String>,
    newLines: List<String>,
    path: String?,
    modifier: Modifier = Modifier,
) {
    val dark = LocalAppIsDark.current
    val removedBg = if (dark) Color(0xFF33211F) else Color(0xFFFBEDEA)
    val removedFg = if (dark) Color(0xFFE06C60) else Color(0xFFB23B3B)
    val addedBg = if (dark) Color(0xFF1D2B22) else Color(0xFFECF4EE)
    val addedFg = if (dark) Color(0xFF5DB872) else Color(0xFF2F7D4F)
    val fonts = LocalClaudeFonts.current

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                .testTag("diff_block")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = path ?: "file",
                fontSize = 11.sp,
                fontFamily = fonts.mono,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "\u2212${oldLines.size} +${newLines.size}",
                fontSize = 10.sp,
                fontFamily = fonts.mono,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (oldLines.isEmpty() && newLines.isEmpty()) {
            Text(
                text = "No changes",
                fontSize = 12.sp,
                fontFamily = fonts.mono,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        }
        oldLines.forEach { line -> DiffLine("\u2212", line, removedBg, removedFg) }
        newLines.forEach { line -> DiffLine("+", line, addedBg, addedFg) }
    }
}

@Composable
private fun DiffLine(marker: String, line: String, bg: Color, fg: Color) {
    val fonts = LocalClaudeFonts.current
    Row(
        modifier =
            Modifier.fillMaxWidth().background(bg).padding(horizontal = 10.dp, vertical = 1.dp)
    ) {
        Text(
            text = marker,
            fontSize = 12.sp,
            fontFamily = fonts.mono,
            color = fg,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = line,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontFamily = fonts.mono,
            color = fg.copy(alpha = 0.9f)
        )
    }
}

// ---------------------------------------------------------------------------
// Streaming affordances
// ---------------------------------------------------------------------------

/** The blinking caret Claude apps show while a response streams in. */
@Composable
fun BlinkingCursor(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val transition = rememberInfiniteTransition(label = "blink")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 530, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "alpha",
    )
    Box(
        modifier
            .width(7.dp)
            .height(16.dp)
            .clip(RoundedCornerShape(1.5.dp))
            .background(color.copy(alpha = alpha))
    )
}

/**
 * Pulsing terracotta dot + italic serif label: the "agent is working" marker
 * that ends a Claude Code turn while the transcript is live.
 */
@Composable
fun WorkingIndicator(
    label: String = "Working",
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "alpha",
    )
    val fonts = LocalClaudeFonts.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(vertical = 6.dp)
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = "$label\u2026",
            fontSize = 13.sp,
            fontFamily = fonts.serif,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(4.dp))
        BlinkingCursor()
    }
}

// ---------------------------------------------------------------------------
// Transcript helpers
// ---------------------------------------------------------------------------

/** 12s / 1m 04s / 2h 05m — the compact durations Claude Code shows on tool rows. */
fun formatDuration(millis: Long): String {
    val seconds = millis / 1000
    return when {
        seconds <= 0 -> "<1s"
        seconds < 60 -> "${seconds}s"
        seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }
}

private val exitCodePattern = Regex("""exit code: (-?\d+)""")

/** Extracts the exit code the repository embeds in observation details. */
fun parseExitCode(detail: String?): Int? =
    detail?.let { exitCodePattern.find(it)?.groupValues?.get(1)?.toIntOrNull() }

/**
 * Drops the trailing "exit code: N" line from a detail body; the code now lives
 * in the tool row meta so showing it twice would be noise.
 */
fun stripExitLine(detail: String?): String? {
    if (detail == null) return null
    val stripped =
        detail.lineSequence().filter { !it.trim().startsWith("exit code:") }.joinToString("\n")
    return stripped.trim().ifBlank { null }
}

/**
 * Parses the "- old / + new" detail the repository records for file edits into
 * the two line lists [DiffBlock] renders. Multi-line str_replace payloads keep
 * their continuation lines attached to the side they belong to.
 */
fun parseEditDetail(detail: String?): Pair<List<String>, List<String>> {
    if (detail.isNullOrBlank()) return emptyList<String>() to emptyList<String>()
    val oldLines = mutableListOf<String>()
    val newLines = mutableListOf<String>()
    var target: MutableList<String>? = null
    detail.lineSequence().forEach { raw ->
        val line = raw.trimEnd()
        when {
            line.startsWith("+ ") -> {
                target = newLines
                newLines.add(line.drop(2))
            }
            line.startsWith("- ") -> {
                target = oldLines
                oldLines.add(line.drop(2))
            }
            line == "+" -> target = newLines
            line == "-" -> target = oldLines
            else -> target?.add(line)
        }
    }
    return oldLines to newLines
}

/** Pulls the file path out of an "Editing /path/to/file" edit summary. */
fun editPath(summary: String?): String? {
    val first = summary?.lineSequence()?.firstOrNull() ?: return null
    if (!first.startsWith("Editing ")) return null
    val path = first.removePrefix("Editing ").trim()
    return path.takeIf { it.isNotEmpty() }
}

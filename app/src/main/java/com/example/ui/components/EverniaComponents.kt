package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.app.EverniaStrings
import com.example.data.EverniaCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEverniaThemeExtras
import com.example.ui.theme.everniaBounceClick
import com.example.ui.theme.everniaCardBorder
import com.example.ui.theme.rememberRgbGradientBrush

fun avatarInitialForName(displayName: String): String? {
    val first = displayName.trim().firstOrNull() ?: return null
    return first.uppercaseChar().toString()
}

fun departmentIcon(key: String): ImageVector = when (key) {
    "sparkles" -> Icons.Filled.AutoAwesome
    "calculate" -> Icons.Filled.Calculate
    "school" -> Icons.Filled.School
    "wallet" -> Icons.Filled.Wallet
    "palette" -> Icons.Filled.Palette
    "checklist" -> Icons.Filled.Checklist
    "folder" -> Icons.Filled.Folder
    "translate" -> Icons.Filled.Translate
    "home" -> Icons.Filled.Home
    "explore" -> Icons.Filled.Explore
    "menu_book" -> Icons.Filled.MenuBook
    "favorite" -> Icons.Filled.Favorite
    "flight" -> Icons.Filled.Flight
    "newspaper" -> Icons.Filled.Newspaper
    "work" -> Icons.Filled.Work
    "store" -> Icons.Filled.Store
    "sports_esports" -> Icons.Filled.SportsEsports
    "cloud" -> Icons.Filled.Cloud
    "shopping_bag" -> Icons.Filled.ShoppingBag
    "forum" -> Icons.Filled.Forum
    "alarm" -> Icons.Filled.Alarm
    "music_note" -> Icons.Filled.MusicNote
    else -> Icons.Filled.AutoAwesome
}

fun coverResForKey(key: String): Int = when (key.lowercase()) {
    "nepal" -> R.drawable.img_cover_nepal
    "world" -> R.drawable.img_cover_world
    else -> R.drawable.img_cover_science
}

@Composable
fun EverniaLogoMark(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_evernia_logo) else null
    AsyncImage(
        model = R.drawable.img_evernia_logo,
        contentDescription = "EVERNIA WORLD Logo",
        placeholder = preview,
        error = preview,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(CircleShape),
    )
}

@Composable
fun KumalChatLogoMark(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_kumal_chat_logo) else null
    AsyncImage(
        model = R.drawable.img_kumal_chat_logo,
        contentDescription = "Kumal Chat Logo",
        placeholder = preview,
        error = preview,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(CircleShape),
    )
}

@Composable
fun EverniaAvatar(
    photoUrl: String?,
    displayName: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val initial = avatarInitialForName(displayName)
    if (!photoUrl.isNullOrBlank()) {
        AsyncImage(
            model = photoUrl,
            contentDescription = if (displayName.isNotBlank()) "$displayName avatar" else "Profile photo",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
        )
    } else {
        val extras = LocalEverniaThemeExtras.current
        val bgBrush = if (extras.isRgbTheme) {
            rememberRgbGradientBrush(widthPx = 220f)
        } else {
            Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))
        }
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(bgBrush),
            contentAlignment = Alignment.Center,
        ) {
            if (initial != null) {
                Text(
                    text = initial,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.44f).sp,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "Default profile avatar",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(size * 0.56f),
                )
            }
        }
    }
}

@Composable
fun FormattedMessageText(
    text: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val segments = androidx.compose.runtime.remember(text) { text.split("```") }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        segments.forEachIndexed { index, part ->
            if (index % 2 == 1) {
                val lines = part.lines()
                val firstLine = lines.firstOrNull()?.trim().orEmpty()
                val hasLangTag = firstLine.matches(Regex("^[a-zA-Z0-9_+\\-#]{1,20}$"))
                val langKey = if (hasLangTag) firstLine.lowercase(java.util.Locale.US) else "code"
                val langLabel = if (hasLangTag) firstLine.uppercase(java.util.Locale.US) else "CODE"
                val codeBody = (if (hasLangTag) lines.drop(1).joinToString("\n") else part).trim('\n', '\r')
                if (langKey == "diagram" && codeBody.isNotBlank()) {
                    VisualDiagramCard(body = codeBody)
                } else {
                    var copied by androidx.compose.runtime.remember(codeBody) {
                        androidx.compose.runtime.mutableStateOf(false)
                    }

                // Reset "Copied" badge after 2 seconds
                androidx.compose.runtime.LaunchedEffect(copied) {
                    if (copied) {
                        kotlinx.coroutines.delay(2000L)
                        copied = false
                    }
                }

                // ChatGPT-style dark terminal code block with language bar + Copy Code button
                Surface(
                    color = Color(0xFF0F172A),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Header bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1E293B))
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = langLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = Color(0xFF94A3B8),
                            )
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    cm.setPrimaryClip(android.content.ClipData.newPlainText(langLabel, codeBody))
                                    copied = true
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_code_block_button"),
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                    contentDescription = if (copied) "Code copied" else "Copy code",
                                    tint = if (copied) Color(0xFF34D399) else Color(0xFFE2E8F0),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (copied) "Copied!" else "Copy code",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (copied) Color(0xFF34D399) else Color(0xFFE2E8F0),
                                )
                            }
                        }
                        // Horizontally scrollable monospace code body
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = codeBody.ifBlank { " " },
                                    color = Color(0xFFE2E8F0),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        lineHeight = 20.sp,
                                    ),
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                }
            } else {
                val cleanBlock = part.trim()
                if (cleanBlock.isNotEmpty()) {
                    RichMarkdownProse(text = cleanBlock, textColor = textColor)
                }
            }
        }
    }
}

private sealed interface ProseBlock {
    data class TextLine(val text: String) : ProseBlock
    data class DisplayMath(val latex: String) : ProseBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : ProseBlock
    data object Divider : ProseBlock
    data object Blank : ProseBlock
}

private fun isTableRowLine(line: String): Boolean {
    val t = line.trim()
    return t.contains('|') && t.removePrefix("|").removeSuffix("|").contains('|')
}

private fun isTableSeparatorLine(line: String): Boolean {
    val t = line.trim().removePrefix("|").removeSuffix("|")
    val parts = t.split('|').map { it.trim() }
    return parts.size >= 2 && parts.all { cell ->
        cell.isNotEmpty() && cell.matches(Regex("^:?-{2,}:?$"))
    }
}

private fun parseTableCells(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

private fun splitProseAndDisplayMath(input: String): List<ProseBlock> {
    val result = mutableListOf<ProseBlock>()
    val mathRegex = Regex("""\$\$([\s\S]*?)\$\$|\\\[([\s\S]*?)\\\]""")
    var cursor = 0

    fun pushPlainText(chunk: String) {
        val rawLines = chunk.lines()
        var i = 0
        while (i < rawLines.size) {
            val rawLine = rawLines[i]
            val trimmed = rawLine.trim()
            if (isTableRowLine(trimmed) && i + 1 < rawLines.size && isTableSeparatorLine(rawLines[i + 1])) {
                val headers = parseTableCells(trimmed)
                val dataRows = mutableListOf<List<String>>()
                i += 2
                while (i < rawLines.size && isTableRowLine(rawLines[i])) {
                    val cells = parseTableCells(rawLines[i])
                    if (cells.any { it.isNotEmpty() }) {
                        val normalized = MutableList(headers.size) { idx -> cells.getOrElse(idx) { "" } }
                        dataRows.add(normalized)
                    }
                    i++
                }
                result.add(ProseBlock.Table(headers, dataRows))
                continue
            }
            when {
                trimmed.isEmpty() -> result.add(ProseBlock.Blank)
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> result.add(ProseBlock.Divider)
                isStandaloneEquationLine(trimmed) -> result.add(ProseBlock.DisplayMath(trimmed))
                else -> result.add(ProseBlock.TextLine(rawLine.trimEnd()))
            }
            i++
        }
    }

    mathRegex.findAll(input).forEach { match ->
        if (match.range.first > cursor) {
            pushPlainText(input.substring(cursor, match.range.first))
        }
        val latex = (match.groupValues[1].ifEmpty { match.groupValues[2] }).trim()
        if (latex.isNotEmpty()) {
            result.add(ProseBlock.DisplayMath(latex))
        }
        cursor = match.range.last + 1
    }
    if (cursor < input.length) {
        pushPlainText(input.substring(cursor))
    }
    return result
}

private sealed interface InlineMathPart {
    data class Prose(val text: String) : InlineMathPart
    data class Math(val latex: String) : InlineMathPart
}

private val INLINE_MATH_REGEX = Regex("""(?<!\$)\$(?!\$)([^$\n]+?)(?<!\$)\$(?!\$)|\\\((.+?)\\\)""")

// Matches bare LaTeX fragments when Gemini omits $...$ delimiters (e.g., inside summaries or notes)
private val BARE_LATEX_FRAGMENT_REGEX = Regex(
    """(?:\\(?:d|t|c)?frac\{[^{}]*(?:\{[^{}]*\}[^{}]*)*\}\{[^{}]*(?:\{[^{}]*\}[^{}]*)*\}|\\sqrt(?:\[[^\]]+\])?\{[^{}]*(?:\{[^{}]*\}[^{}]*)*\}|\\(?:vec|hat|bar|overline)\{[^{}]*\}|[A-Za-z0-9\)]+[\^_]\{[^{}]+\}|[A-Za-z0-9]\^[0-9a-zA-Z]|[A-Za-z0-9]_[0-9a-zA-Z]|√\([^)]+\)|√[A-Za-z0-9]+)"""
)

private fun hasInlineMath(line: String): Boolean =
    INLINE_MATH_REGEX.containsMatchIn(line) ||
        BARE_LATEX_FRAGMENT_REGEX.containsMatchIn(line) ||
        containsRawLatexSyntax(line)

private fun splitBareMathFromProse(text: String, out: MutableList<InlineMathPart>) {
    var cursor = 0
    BARE_LATEX_FRAGMENT_REGEX.findAll(text).forEach { m ->
        if (m.range.first > cursor) {
            out.add(InlineMathPart.Prose(sanitizeStrayLatexInProse(text.substring(cursor, m.range.first))))
        }
        out.add(InlineMathPart.Math(m.value.trim()))
        cursor = m.range.last + 1
    }
    if (cursor < text.length) {
        out.add(InlineMathPart.Prose(sanitizeStrayLatexInProse(text.substring(cursor))))
    }
}

private fun splitInlineMath(line: String): List<InlineMathPart> {
    val parts = mutableListOf<InlineMathPart>()
    var cursor = 0
    INLINE_MATH_REGEX.findAll(line).forEach { m ->
        if (m.range.first > cursor) {
            splitBareMathFromProse(line.substring(cursor, m.range.first), parts)
        }
        val latex = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
        if (latex.isNotEmpty()) {
            parts.add(InlineMathPart.Math(latex))
        }
        cursor = m.range.last + 1
    }
    if (cursor < line.length) {
        splitBareMathFromProse(line.substring(cursor), parts)
    }
    return parts
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProseTextWithInlineMath(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    textColor: Color,
    primaryColor: Color,
    modifier: Modifier = Modifier,
) {
    val clean = text.replace("$$", "")
    if (!hasInlineMath(clean)) {
        val safeProse = sanitizeStrayLatexInProse(clean)
        Text(
            text = parseInlineMarkdown(safeProse, textColor, primaryColor),
            style = style,
            color = textColor,
            modifier = modifier,
        )
        return
    }
    val parts = remember(clean) { splitInlineMath(clean) }
    val mathSize = (style.fontSize.value.takeIf { !it.isNaN() && it > 0f } ?: 15f).sp
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        parts.forEach { part ->
            when (part) {
                is InlineMathPart.Prose -> {
                    if (part.text.isNotEmpty()) {
                        Box(
                            modifier = Modifier.align(Alignment.CenterVertically),
                        ) {
                            Text(
                                text = parseInlineMarkdown(part.text, textColor, primaryColor),
                                style = style,
                                color = textColor,
                            )
                        }
                    }
                }
                is InlineMathPart.Math -> {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                    ) {
                        MathInlineView(
                            expression = part.latex,
                            color = primaryColor,
                            fontSize = mathSize * 1.04f,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualDiagramCard(body: String) {
    val lines = remember(body) { body.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    val title = remember(lines) {
        lines.firstOrNull { it.startsWith("title:", ignoreCase = true) }?.substringAfter(":")?.trim()
    }
    val flowRaw = remember(lines) {
        lines.firstOrNull { it.startsWith("flow:", ignoreCase = true) }?.substringAfter(":")?.trim()
    }
    val leftRaw = remember(lines) {
        lines.firstOrNull { it.startsWith("left:", ignoreCase = true) }?.substringAfter(":")?.trim()
    }
    val rightRaw = remember(lines) {
        lines.firstOrNull { it.startsWith("right:", ignoreCase = true) }?.substringAfter(":")?.trim()
    }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        border = everniaCardBorder(1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("ai_visual_diagram_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = title?.ifBlank { "Visual Diagram" } ?: "Visual Diagram",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = primary,
                )
            }

            if (leftRaw != null && rightRaw != null) {
                val leftParts = leftRaw.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                val rightParts = rightRaw.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DiagramCompareBox(
                        parts = leftParts,
                        accent = primary,
                        modifier = Modifier.weight(1f),
                    )
                    DiagramCompareBox(
                        parts = rightParts,
                        accent = secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else if (flowRaw != null) {
                val nodes = flowRaw.split(Regex("\\s*(?:->|→|=>)\\s*")).map { it.trim() }.filter { it.isNotEmpty() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    nodes.forEachIndexed { idx, label ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (idx == 0 || idx == nodes.lastIndex) primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.2.dp,
                                if (idx == 0 || idx == nodes.lastIndex) primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        if (idx < nodes.lastIndex) {
                            Text(
                                text = "→",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = primary,
                            )
                        }
                    }
                }
            } else {
                // Clean fallback for any custom diagram lines
                lines.filterNot { it.startsWith("title:", ignoreCase = true) }.forEach { l ->
                    Text(
                        text = l,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagramCompareBox(
    parts: List<String>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.10f),
        border = androidx.compose.foundation.BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            parts.forEachIndexed { idx, p ->
                Text(
                    text = p,
                    style = when (idx) {
                        0 -> MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.bodySmall
                    },
                    color = if (idx == 0) accent else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun MarkdownTableCard(
    headers: List<String>,
    rows: List<List<String>>,
    textColor: Color,
    primaryColor: Color,
) {
    val borderCol = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    val colWidth = when {
        headers.size <= 2 -> 165.dp
        headers.size == 3 -> 148.dp
        else -> 132.dp
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, borderCol),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("ai_markdown_table"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            // Header Row
            Row(
                modifier = Modifier.background(primaryColor.copy(alpha = 0.14f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                headers.forEachIndexed { colIdx, head ->
                    Box(
                        modifier = Modifier
                            .width(colWidth)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        ProseTextWithInlineMath(
                            text = head,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            textColor = textColor,
                            primaryColor = primaryColor,
                        )
                    }
                    if (colIdx < headers.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(borderCol),
                        )
                    }
                }
            }
            HorizontalDivider(color = borderCol)
            // Data Rows
            rows.forEachIndexed { rowIdx, row ->
                val rowBg = if (rowIdx % 2 == 1) {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                } else {
                    Color.Transparent
                }
                Row(
                    modifier = Modifier.background(rowBg),
                    verticalAlignment = Alignment.Top,
                ) {
                    row.forEachIndexed { colIdx, cell ->
                        Box(
                            modifier = Modifier
                                .width(colWidth)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            ProseTextWithInlineMath(
                                text = cell,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (colIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    lineHeight = 18.sp,
                                ),
                                textColor = textColor,
                                primaryColor = primaryColor,
                            )
                        }
                        if (colIdx < row.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(borderCol.copy(alpha = 0.55f)),
                            )
                        }
                    }
                }
                if (rowIdx < rows.lastIndex) {
                    HorizontalDivider(color = borderCol.copy(alpha = 0.6f))
                }
            }
        }
    }
}

private val NUMBERED_ITEM_REGEX = Regex("""^(\d+[.)]|[०-९]+[.)])\s+(.+)$""")

@Composable
private fun RichMarkdownProse(text: String, textColor: Color) {
    val blocks = remember(text) { splitProseAndDisplayMath(text) }
    val primaryColor = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                ProseBlock.Blank -> Spacer(Modifier.height(2.dp))
                ProseBlock.Divider -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
                is ProseBlock.DisplayMath -> {
                    MathDisplayCard(
                        expression = block.latex,
                        accentColor = primaryColor,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                        textSize = 17.5.sp,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
                is ProseBlock.Table -> {
                    MarkdownTableCard(
                        headers = block.headers,
                        rows = block.rows,
                        textColor = textColor,
                        primaryColor = primaryColor,
                    )
                }
                is ProseBlock.TextLine -> {
                    val line = block.text
                    val trimmedStart = line.trimStart()
                    val numMatch = NUMBERED_ITEM_REGEX.matchEntire(trimmedStart)
                    when {
                        trimmedStart.startsWith("### ") -> ProseTextWithInlineMath(
                            text = trimmedStart.removePrefix("### "),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            textColor = textColor,
                            primaryColor = primaryColor,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        trimmedStart.startsWith("## ") -> ProseTextWithInlineMath(
                            text = trimmedStart.removePrefix("## "),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            textColor = textColor,
                            primaryColor = primaryColor,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        trimmedStart.startsWith("# ") -> ProseTextWithInlineMath(
                            text = trimmedStart.removePrefix("# "),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            textColor = textColor,
                            primaryColor = primaryColor,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        trimmedStart.startsWith("- ") || trimmedStart.startsWith("* ") -> Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(start = 4.dp),
                        ) {
                            Text(
                                "•",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryColor,
                            )
                            ProseTextWithInlineMath(
                                text = trimmedStart.drop(2),
                                style = MaterialTheme.typography.bodyMedium,
                                textColor = textColor,
                                primaryColor = primaryColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        numMatch != null -> Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(start = 2.dp),
                        ) {
                            Text(
                                text = numMatch.groupValues[1],
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryColor,
                            )
                            ProseTextWithInlineMath(
                                text = numMatch.groupValues[2],
                                style = MaterialTheme.typography.bodyMedium,
                                textColor = textColor,
                                primaryColor = primaryColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        else -> ProseTextWithInlineMath(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            textColor = textColor,
                            primaryColor = primaryColor,
                        )
                    }
                }
            }
        }
    }
}

private fun parseInlineMarkdown(
    input: String,
    baseColor: Color,
    accentColor: Color,
): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("***", i) -> {
                val end = input.indexOf("***", i + 3)
                if (end != -1) {
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            fontWeight = FontWeight.Bold,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = baseColor,
                        )
                    )
                    append(input.substring(i + 3, end))
                    pop()
                    i = end + 3
                } else {
                    append("***")
                    i += 3
                }
            }
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end != -1) {
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = baseColor))
                    append(input.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            input[i] == '*' && i + 1 < input.length && !input[i + 1].isWhitespace() -> {
                val end = input.indexOf('*', i + 1)
                if (end != -1 && end > i + 1 && !input[end - 1].isWhitespace()) {
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = baseColor.copy(alpha = 0.94f),
                        )
                    )
                    append(input.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('*')
                    i++
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end != -1) {
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            color = accentColor,
                            background = accentColor.copy(alpha = 0.12f),
                        )
                    )
                    append(input.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('`')
                    i++
                }
            }
            else -> {
                append(input[i])
                i++
            }
        }
    }
}

@Composable
fun OtherProjectsSection(strings: EverniaStrings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val extras = LocalEverniaThemeExtras.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = strings.otherProjects,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        EverniaCatalog.otherProjects.forEach { project ->
            val bannerBrush = if (extras.isRgbTheme) {
                rememberRgbGradientBrush(widthPx = 640f)
            } else {
                when (project.tag) {
                    "HERITAGE" -> Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFF1E3A8A)))
                    "YOUTUBE" -> Brush.linearGradient(listOf(Color(0xFFDC2626), Color(0xFF7F1D1D)))
                    else -> Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF7C3AED)))
                }
            }
            val bannerIcon = when (project.tag) {
                "HERITAGE" -> Icons.Filled.AccountBalance
                "YOUTUBE" -> Icons.Filled.PlayArrow
                else -> Icons.Filled.Code
            }
            val ctaLabel = if (project.tag == "YOUTUBE") "Open Channel" else strings.visitWebsite

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .everniaBounceClick(pressedScale = 0.96f) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(project.url)))
                    },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .background(bannerBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = bannerIcon,
                                contentDescription = project.title,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                            Text(
                                text = project.tag,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White.copy(alpha = 0.92f),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = project.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.heightIn(min = 38.dp),
                        )
                        Button(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(project.url)))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("project_btn_${project.tag.lowercase()}"),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(ctaLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EverniaFooter(
    strings: EverniaStrings,
    modifier: Modifier = Modifier,
    showProjectLinks: Boolean = true,
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EverniaLogoMark(size = 26.dp)
            Text(
                text = strings.brandName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = strings.brandMeaning,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = strings.poweredBy,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (showProjectLinks) {
            Text(
                text = strings.designedBy,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .everniaBounceClick(pressedScale = 0.93f) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://samirkumal.netlify.app")))
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Portfolio",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .everniaBounceClick(pressedScale = 0.92f) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://samirkumal.netlify.app")))
                        }
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                )
                Text(
                    text = "Kumal Heritage",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .everniaBounceClick(pressedScale = 0.92f) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://kumalheritage.netlify.app")))
                        }
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                )
                Text(
                    text = "ELEXOR FF",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .everniaBounceClick(pressedScale = 0.92f) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/@elexor_ff?si=BwzbH6DzTaKVO9DH")))
                        }
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                )
            }
        }
        Text(
            text = "About • Privacy Policy • Terms • Help Center",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )
    }
}

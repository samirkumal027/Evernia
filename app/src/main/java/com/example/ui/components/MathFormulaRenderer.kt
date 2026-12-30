package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
// AST for Textbook / Notebook Math Expressions
// =====================================================================

sealed interface MathNode {
    data class Text(val value: String, val italic: Boolean = false, val bold: Boolean = false) : MathNode
    data class Seq(val children: List<MathNode>) : MathNode
    data class Frac(val num: MathNode, val den: MathNode) : MathNode
    data class Sup(val base: MathNode, val exp: MathNode) : MathNode
    data class Sub(val base: MathNode, val sub: MathNode) : MathNode
    data class SubSup(val base: MathNode, val sub: MathNode, val sup: MathNode) : MathNode
    data class Sqrt(val body: MathNode, val index: MathNode? = null) : MathNode
    data class Group(val open: String, val body: MathNode, val close: String) : MathNode
    data class OverArrow(val body: MathNode) : MathNode
    data class OverHat(val body: MathNode) : MathNode
    data class OverBar(val body: MathNode) : MathNode
    data class Matrix(val rows: List<List<MathNode>>, val open: String = "[", val close: String = "]") : MathNode
    data object Space : MathNode
}

// =====================================================================
// Unicode Script & Plain-Formula -> LaTeX Normalizer
// =====================================================================

private val SUPERSCRIPT_MAP = mapOf(
    '⁰' to '0', '¹' to '1', '²' to '2', '³' to '3', '⁴' to '4',
    '⁵' to '5', '⁶' to '6', '⁷' to '7', '⁸' to '8', '⁹' to '9',
    '⁺' to '+', '⁻' to '-', '⁼' to '=', '⁽' to '(', '⁾' to ')',
    'ⁿ' to 'n', 'ⁱ' to 'i', 'ᵀ' to 'T', 'ᵏ' to 'k', 'ˣ' to 'x',
    'ʸ' to 'y', 'ᵃ' to 'a', 'ᵇ' to 'b', 'ᶜ' to 'c', 'ᵐ' to 'm',
)

private val SUBSCRIPT_MAP = mapOf(
    '₀' to '0', '₁' to '1', '₂' to '2', '₃' to '3', '₄' to '4',
    '₅' to '5', '₆' to '6', '₇' to '7', '₈' to '8', '₉' to '9',
    '₊' to '+', '₋' to '-', '₌' to '=', '₍' to '(', '₎' to ')',
    'ₙ' to 'n', 'ᵢ' to 'i', 'ₜ' to 't', 'ₓ' to 'x', 'ᵧ' to 'y',
    'ᵦ' to 'b', 'ₖ' to 'k', 'ₘ' to 'm', 'ₐ' to 'a', 'ₑ' to 'e',
)

private val UNICODE_FRAC_MAP = mapOf(
    '½' to "\\frac{1}{2}",
    '⅓' to "\\frac{1}{3}",
    '⅔' to "\\frac{2}{3}",
    '¼' to "\\frac{1}{4}",
    '¾' to "\\frac{3}{4}",
    '⅕' to "\\frac{1}{5}",
    '⅖' to "\\frac{2}{5}",
    '⅗' to "\\frac{3}{5}",
    '⅘' to "\\frac{4}{5}",
    '⅙' to "\\frac{1}{6}",
    '⅚' to "\\frac{5}{6}",
    '⅛' to "\\frac{1}{8}",
)

private val LATEX_SYMBOLS = mapOf(
    "cdot" to "·",
    "times" to "×",
    "div" to "÷",
    "pm" to "±",
    "mp" to "∓",
    "le" to "≤",
    "leq" to "≤",
    "ge" to "≥",
    "geq" to "≥",
    "ne" to "≠",
    "neq" to "≠",
    "approx" to "≈",
    "equiv" to "≡",
    "propto" to "∝",
    "sim" to "~",
    "pi" to "π",
    "theta" to "θ",
    "alpha" to "α",
    "beta" to "β",
    "gamma" to "γ",
    "delta" to "δ",
    "Delta" to "Δ",
    "lambda" to "λ",
    "mu" to "μ",
    "rho" to "ρ",
    "sigma" to "σ",
    "Sigma" to "Σ",
    "sum" to "∑",
    "prod" to "∏",
    "int" to "∫",
    "omega" to "ω",
    "Omega" to "Ω",
    "phi" to "φ",
    "infty" to "∞",
    "to" to "→",
    "rightarrow" to "→",
    "leftarrow" to "←",
    "Rightarrow" to "⇒",
    "implies" to "⇒",
    "Leftrightarrow" to "⟺",
    "iff" to "⟺",
    "angle" to "∠",
    "triangle" to "△",
    "perp" to "⊥",
    "parallel" to "∥",
    "circ" to "°",
    "degree" to "°",
    "cup" to "∪",
    "cap" to "∩",
    "emptyset" to "∅",
    "varnothing" to "∅",
    "in" to "∈",
    "notin" to "∉",
    "subset" to "⊂",
    "subseteq" to "⊆",
    "forall" to "∀",
    "exists" to "∃",
    "therefore" to "∴",
    "because" to "∵",
    "ldots" to "…",
    "cdots" to "⋯",
    "dots" to "…",
    "prime" to "′",
    "partial" to "∂",
    "nabla" to "∇",
    "percent" to "%",
    "%" to "%",
    "$" to "$",
    "{" to "{",
    "}" to "}",
    "|" to "|",
    "_" to "_",
    "&" to " ",
    "quad" to "   ",
    "qquad" to "     ",
    "," to " ",
    ";" to " ",
    ":" to " ",
    "!" to "",
    " " to " ",
    "\\" to "\n",
)

private val UPRIGHT_FUNCTIONS = setOf(
    "sin", "cos", "tan", "cot", "sec", "csc", "cosec",
    "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
    "log", "ln", "lg", "lim", "max", "min", "exp", "det",
    "mod", "arc",
)

/**
 * Converts Unicode superscripts/subscripts, combining vector arrows/hats,
 * vulgar fractions, `√(...)`, `[[a,b],[c,d]]` matrices, and inline `a / b`
 * divisions into clean LaTeX so both plain syllabus formulas and AI LaTeX
 * share one gorgeous textbook renderer.
 */
fun normalizeToLatex(raw: String): String {
    if (raw.isBlank()) return ""
    val s0 = buildString {
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            // Combining vector arrow: e.g. a⃗
            if (i + 1 < raw.length && raw[i + 1] == '\u20D7') {
                append("\\vec{").append(ch).append('}')
                i += 2
                continue
            }
            // Combining circumflex hat: e.g. â
            if (i + 1 < raw.length && raw[i + 1] == '\u0302') {
                append("\\hat{").append(ch).append('}')
                i += 2
                continue
            }
            // Unicode vulgar fractions: ½ -> \frac{1}{2}
            val uFrac = UNICODE_FRAC_MAP[ch]
            if (uFrac != null) {
                append(uFrac)
                i++
                continue
            }
            // Unicode superscript run: e.g. ²ᵀ or ⁿ⁻¹
            val sup = SUPERSCRIPT_MAP[ch]
            if (sup != null) {
                val buf = StringBuilder()
                while (i < raw.length && SUPERSCRIPT_MAP.containsKey(raw[i])) {
                    buf.append(SUPERSCRIPT_MAP[raw[i]]!!)
                    i++
                }
                append("^{").append(buf).append('}')
                continue
            }
            // Unicode subscript run: e.g. ₙ₋₁ or ₁₀
            val sub = SUBSCRIPT_MAP[ch]
            if (sub != null) {
                val buf = StringBuilder()
                while (i < raw.length && SUBSCRIPT_MAP.containsKey(raw[i])) {
                    buf.append(SUBSCRIPT_MAP[raw[i]]!!)
                    i++
                }
                append("_{").append(buf).append('}')
                continue
            }
            append(ch)
            i++
        }
    }

    // Upgrade 2x2 matrices like [[a, b], [c, d]]
    val sMatrix = Regex("\\[\\[([^\\[\\]]+)\\]\\s*,\\s*\\[([^\\[\\]]+)\\]\\]").replace(s0) { m ->
        val r1 = m.groupValues[1].trim()
        val r2 = m.groupValues[2].trim()
        "\\matrix{$r1;$r2}"
    }

    // Upgrade `^{idx}√(body)` or `√(body)` or `√3`
    var out = convertPlainRoots(sMatrix)

    // Replace `^\circ` or `°` cleanly
    out = out.replace("^{\\circ}", "°").replace("^\\circ", "°")

    // Convert plain `/` fractions only if string doesn't already look like heavy LaTeX \frac
    // (Still safe to run on mixed strings outside `\frac` braces!)
    if (!out.contains("\\frac") && !out.contains("\\dfrac") && !out.contains("\\tfrac")) {
        out = convertPlainSlashesToFractions(out)
    }

    return out
}

private fun convertPlainRoots(input: String): String {
    val sb = StringBuilder()
    var i = 0
    while (i < input.length) {
        // Check for optional index written as `^{...}√` right before `√`
        if (input[i] == '√') {
            var idx: String? = null
            if (sb.endsWith("}") && sb.lastIndexOf("^{") >= 0) {
                val start = sb.lastIndexOf("^{")
                val candidate = sb.substring(start + 2, sb.length - 1)
                if (candidate.length <= 6 && !candidate.contains(' ')) {
                    idx = candidate
                    sb.delete(start, sb.length)
                }
            }
            i++ // skip '√'
            if (i < input.length && input[i] == '(') {
                val end = findMatchingClose(input, i, '(', ')')
                if (end != -1) {
                    val inner = convertPlainRoots(input.substring(i + 1, end))
                    if (idx != null) {
                        sb.append("\\sqrt[").append(idx).append("]{").append(inner).append('}')
                    } else {
                        sb.append("\\sqrt{").append(inner).append('}')
                    }
                    i = end + 1
                    continue
                }
            }
            // Single token radicand like √2, √3, √x
            val startTok = i
            while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '.')) i++
            val tok = input.substring(startTok, i)
            if (tok.isNotEmpty()) {
                if (idx != null) {
                    sb.append("\\sqrt[").append(idx).append("]{").append(tok).append('}')
                } else {
                    sb.append("\\sqrt{").append(tok).append('}')
                }
            } else {
                sb.append('√')
            }
            continue
        }
        sb.append(input[i])
        i++
    }
    return sb.toString()
}

private fun findMatchingClose(s: String, openIdx: Int, open: Char, close: Char): Int {
    var depth = 0
    for (i in openIdx until s.length) {
        when (s[i]) {
            open -> depth++
            close -> {
                depth--
                if (depth == 0) return i
            }
        }
    }
    return -1
}

private fun convertPlainSlashesToFractions(input: String): String {
    // Do not convert date/word ratios like "m/s", "A/B" inside words with "or", "in/out", "V1 / V2"
    var s = input
    // Skip pure English prose tokens like "in/out", "km/hr", "m/s"
    if (s.contains("m/s") || s.contains("in/out") || s.contains("V1 / V2")) {
        return s
    }

    var guard = 0
    while (guard++ < 12) {
        val slashIdx = findTopLevelConvertibleSlash(s) ?: break
        val (numStart, numEnd, numText) = extractNumerator(s, slashIdx) ?: break
        val (denStart, denEnd, denText) = extractDenominator(s, slashIdx) ?: break
        // Avoid converting units like "100 /" or empty parts
        if (numText.isBlank() || denText.isBlank()) break
        val cleanNum = unwrapOuterParens(numText.trim())
        val cleanDen = unwrapOuterParens(denText.trim())
        val replacement = "\\frac{$cleanNum}{$cleanDen}"
        s = s.substring(0, numStart) + replacement + s.substring(denEnd)
    }
    return s
}

private fun findTopLevelConvertibleSlash(s: String): Int? {
    var braceDepth = 0
    for (i in s.indices) {
        when (s[i]) {
            '{' -> braceDepth++
            '}' -> braceDepth = (braceDepth - 1).coerceAtLeast(0)
            '/' -> {
                if (braceDepth == 0) {
                    // Skip URLs or escaped slashes
                    if (i > 0 && (s[i - 1] == '\\' || s[i - 1] == ':' || s[i - 1] == '/')) continue
                    if (i + 1 < s.length && s[i + 1] == '/') continue
                    // Skip if inside "m/s"
                    val prev = if (i > 0) s[i - 1] else ' '
                    val next = if (i + 1 < s.length) s[i + 1] else ' '
                    if (prev == 'm' && next == 's') continue
                    return i
                }
            }
        }
    }
    return null
}

private data class Span(val start: Int, val end: Int, val text: String)

private fun extractNumerator(s: String, slashIdx: Int): Span? {
    var end = slashIdx
    while (end > 0 && s[end - 1] == ' ') end--
    if (end == 0) return null

    val last = s[end - 1]
    // Case 1: (...) immediately before /
    if (last == ')') {
        var depth = 0
        var i = end - 1
        while (i >= 0) {
            when (s[i]) {
                ')' -> depth++
                '(' -> {
                    depth--
                    if (depth == 0) return Span(i, end, s.substring(i, end))
                }
            }
            i--
        }
        return null
    }
    // Case 2: |...| immediately before /
    if (last == '|') {
        val start = s.lastIndexOf('|', end - 2)
        if (start >= 0) return Span(start, end, s.substring(start, end))
    }
    // Case 3: } (e.g. \vec{a}, x_{1}, \sqrt{...})
    if (last == '}') {
        var depth = 0
        var i = end - 1
        while (i >= 0) {
            when (s[i]) {
                '}' -> depth++
                '{' -> {
                    depth--
                    if (depth == 0) {
                        var start = i
                        if (start > 0 && (s[start - 1] == '_' || s[start - 1] == '^')) {
                            start--
                            while (start > 0 && (s[start - 1].isLetterOrDigit() || s[start - 1] == '.' || s[start - 1] == '\\')) {
                                start--
                            }
                            if (start > 0 && s[start - 1] == '}') {
                                // e.g., \vec{a}_{1}
                                val prevOpen = s.lastIndexOf('{', start - 2)
                                if (prevOpen >= 0) {
                                    start = prevOpen
                                    while (start > 0 && (s[start - 1].isLetter() || s[start - 1] == '\\')) start--
                                }
                            }
                        } else {
                            while (start > 0 && (s[start - 1].isLetter() || s[start - 1] == '\\')) start--
                        }
                        return Span(start, end, s.substring(start, end))
                    }
                }
            }
            i--
        }
        return null
    }
    // Case 4: simple identifier/number token (allows trailing dots like C.P.)
    var start = end
    while (start > 0 && (s[start - 1].isLetterOrDigit() || s[start - 1] in setOf('.', '_', 'π', 'θ', 'α', 'β', 'λ', 'ρ', 'Δ', '∞', '′', '%', 'ᵀ', 'ⁿ', '₁', '₂', '₃'))) {
        start--
    }
    if (start == end) return null
    return Span(start, end, s.substring(start, end))
}

private fun extractDenominator(s: String, slashIdx: Int): Span? {
    var start = slashIdx + 1
    while (start < s.length && s[start] == ' ') start++
    if (start >= s.length) return null

    val first = s[start]
    // Case 1: (...) immediately after /
    if (first == '(') {
        val end = findMatchingClose(s, start, '(', ')')
        if (end != -1) return Span(start, end + 1, s.substring(start, end + 1))
        return null
    }
    // Case 2: |...| immediately after /
    if (first == '|') {
        val end = s.indexOf('|', start + 1)
        if (end != -1) return Span(start, end + 1, s.substring(start, end + 1))
    }
    // Case 3: \sqrt{...} or \vec{...} or \hat{...}
    if (first == '\\') {
        var i = start + 1
        while (i < s.length && s[i].isLetter()) i++
        // optional [index]
        if (i < s.length && s[i] == '[') {
            val closeBracket = s.indexOf(']', i + 1)
            if (closeBracket != -1) i = closeBracket + 1
        }
        if (i < s.length && s[i] == '{') {
            val closeBrace = findMatchingClose(s, i, '{', '}')
            if (closeBrace != -1) {
                var end = closeBrace + 1
                // trailing _{...} or ^{...}
                while (end < s.length && (s[end] == '_' || s[end] == '^') && end + 1 < s.length && s[end + 1] == '{') {
                    val c2 = findMatchingClose(s, end + 1, '{', '}')
                    if (c2 != -1) end = c2 + 1 else break
                }
                return Span(start, end, s.substring(start, end))
            }
        }
    }
    // Case 4: simple identifier/number token (plus optional _{...} / ^{...})
    var end = start
    while (end < s.length && (s[end].isLetterOrDigit() || s[end] in setOf('.', '_', 'π', 'θ', 'α', 'β', 'λ', 'ρ', 'Δ', '∞', '′', '%'))) {
        end++
    }
    while (end < s.length && (s[end] == '_' || s[end] == '^')) {
        if (end + 1 < s.length && s[end + 1] == '{') {
            val closeBrace = findMatchingClose(s, end + 1, '{', '}')
            if (closeBrace != -1) end = closeBrace + 1 else break
        } else if (end + 1 < s.length) {
            end += 2
        } else break
    }
    if (end == start) return null
    return Span(start, end, s.substring(start, end))
}

private fun unwrapOuterParens(t: String): String {
    if (t.length >= 2 && t.first() == '(' && t.last() == ')') {
        if (findMatchingClose(t, 0, '(', ')') == t.lastIndex) {
            return t.substring(1, t.lastIndex).trim()
        }
    }
    return t
}

// =====================================================================
// Recursive-Descent LaTeX Parser -> MathNode AST
// =====================================================================

fun parseMathExpression(input: String): MathNode {
    val latex = normalizeToLatex(input.trim())
    val parser = LatexParser(latex)
    return parser.parseSequence(stopChars = emptySet())
}

private class LatexParser(private val src: String) {
    private var pos = 0

    private fun peek(): Char? = if (pos < src.length) src[pos] else null

    private fun consume(): Char = src[pos++]

    private fun skipSpaces() {
        while (pos < src.length && src[pos] == ' ') pos++
    }

    fun parseSequence(stopChars: Set<Char>, stopOnRight: Boolean = false): MathNode {
        val nodes = mutableListOf<MathNode>()
        while (pos < src.length) {
            val c = src[pos]
            if (c in stopChars) break
            if (stopOnRight && src.startsWith("\\right", pos)) {
                val after = pos + 6
                if (after >= src.length || !src[after].isLetter()) break
            }
            if (c == ' ') {
                pos++
                if (nodes.isNotEmpty() && nodes.last() !is MathNode.Space) {
                    nodes.add(MathNode.Space)
                }
                continue
            }
            val atom = parseAtomWithScripts() ?: break
            nodes.add(atom)
        }
        // Trim trailing Space
        while (nodes.isNotEmpty() && nodes.last() is MathNode.Space) {
            nodes.removeAt(nodes.lastIndex)
        }
        return when (nodes.size) {
            0 -> MathNode.Text("")
            1 -> nodes[0]
            else -> MathNode.Seq(nodes)
        }
    }

    private fun parseAtomWithScripts(): MathNode? {
        var base = parseBaseAtom() ?: return null
        var sub: MathNode? = null
        var sup: MathNode? = null

        while (pos < src.length) {
            // Skip spaces before ^ or _ only if immediately followed by script
            val save = pos
            skipSpaces()
            val c = peek()
            if (c == '_' && sub == null) {
                pos++
                sub = parseScriptArg()
            } else if (c == '^' && sup == null) {
                pos++
                sup = parseScriptArg()
            } else {
                pos = save
                break
            }
        }

        base = when {
            sub != null && sup != null -> MathNode.SubSup(base, sub, sup)
            sub != null -> MathNode.Sub(base, sub)
            sup != null -> MathNode.Sup(base, sup)
            else -> base
        }
        return base
    }

    private fun parseScriptArg(): MathNode {
        skipSpaces()
        return if (peek() == '{') {
            parseBracedGroup()
        } else if (peek() == '\\') {
            parseCommand() ?: MathNode.Text("")
        } else if (pos < src.length) {
            val ch = consume()
            MathNode.Text(ch.toString(), italic = ch.isLetter())
        } else {
            MathNode.Text("")
        }
    }

    private fun parseBracedGroup(): MathNode {
        if (peek() != '{') return parseScriptArg()
        pos++ // '{'
        val inner = parseSequence(stopChars = setOf('}'))
        if (peek() == '}') pos++
        return inner
    }

    private fun parseBaseAtom(): MathNode? {
        val c = peek() ?: return null
        return when (c) {
            '{' -> parseBracedGroup()
            '\\' -> parseCommand()
            '(' -> {
                pos++
                val body = parseSequence(stopChars = setOf(')'))
                if (peek() == ')') pos++
                MathNode.Group("(", body, ")")
            }
            '[' -> {
                pos++
                val body = parseSequence(stopChars = setOf(']'))
                if (peek() == ']') pos++
                MathNode.Group("[", body, "]")
            }
            '-' -> {
                pos++
                MathNode.Text("−")
            }
            '*' -> {
                pos++
                MathNode.Text("×")
            }
            else -> {
                if (c.isDigit()) {
                    val start = pos
                    while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
                    MathNode.Text(src.substring(start, pos), italic = false)
                } else if (c.isLetter()) {
                    val start = pos
                    while (pos < src.length && src[pos].isLetter()) pos++
                    val word = src.substring(start, pos)
                    when {
                        word in UPRIGHT_FUNCTIONS -> MathNode.Text(word, italic = false)
                        word.length == 1 -> MathNode.Text(word, italic = true)
                        else -> {
                            // e.g., "CI", "CA", "ab", "sinθ" — split single math letters carefully
                            if (word == "CI" || word == "CA" || word == "SI" || word == "AM" || word == "GM" || word == "TSA" || word == "CSA" || word == "LSA" || word == "KE" || word == "PE" || word == "pH" || word == "OK" || word == "VAT") {
                                MathNode.Text(word, italic = false)
                            } else {
                                MathNode.Text(word, italic = word.length <= 3 && word.all { it.isLowerCase() })
                            }
                        }
                    }
                } else {
                    pos++
                    MathNode.Text(c.toString(), italic = false)
                }
            }
        }
    }

    private fun parseDelimiter(): String {
        skipSpaces()
        if (pos >= src.length) return ""
        return if (src[pos] == '\\') {
            pos++
            val sb = StringBuilder()
            while (pos < src.length && src[pos].isLetter()) sb.append(src[pos++])
            val cmd = sb.toString()
            when (cmd) {
                "{" -> "{"
                "}" -> "}"
                "lbrace" -> "{"
                "rbrace" -> "}"
                "lvert", "rvert" -> "|"
                "lVert", "rVert" -> "‖"
                else -> if (cmd.isEmpty() && pos < src.length) src[pos++].toString() else ""
            }
        } else {
            val ch = consume()
            if (ch == '.') "" else ch.toString()
        }
    }

    private fun parseCommand(): MathNode? {
        if (peek() != '\\') return null
        pos++ // '\'
        if (pos >= src.length) return null

        // Single non-letter command like \{, \}, \, , \; , \% , \$ , \\
        if (!src[pos].isLetter()) {
            val ch = consume().toString()
            val mapped = LATEX_SYMBOLS[ch] ?: ch
            return MathNode.Text(mapped)
        }

        val cmdStart = pos
        while (pos < src.length && src[pos].isLetter()) pos++
        val cmd = src.substring(cmdStart, pos)

        return when (cmd) {
            "frac", "dfrac", "tfrac", "cfrac" -> {
                val num = parseBracedGroup()
                val den = parseBracedGroup()
                MathNode.Frac(num, den)
            }
            "sqrt" -> {
                skipSpaces()
                val index = if (peek() == '[') {
                    pos++
                    val idxNode = parseSequence(stopChars = setOf(']'))
                    if (peek() == ']') pos++
                    idxNode
                } else null
                val body = parseBracedGroup()
                MathNode.Sqrt(body, index)
            }
            "left" -> {
                val open = parseDelimiter()
                val body = parseSequence(stopChars = emptySet(), stopOnRight = true)
                val close = if (src.startsWith("\\right", pos)) {
                    pos += 6
                    parseDelimiter()
                } else ""
                MathNode.Group(open, body, close)
            }
            "right" -> {
                parseDelimiter()
                null
            }
            "vec", "overrightarrow" -> {
                val body = parseBracedGroup()
                MathNode.OverArrow(body)
            }
            "hat", "widehat" -> {
                val body = parseBracedGroup()
                MathNode.OverHat(body)
            }
            "bar", "overline" -> {
                val body = parseBracedGroup()
                MathNode.OverBar(body)
            }
            "text", "textrm", "mathrm", "operatorname" -> {
                skipSpaces()
                val rawText = readRawBracedString()
                MathNode.Text(rawText, italic = false)
            }
            "mathbf", "textbf" -> {
                val inner = parseBracedGroup()
                if (inner is MathNode.Text) inner.copy(bold = true, italic = false) else inner
            }
            "mathit", "textit" -> {
                val inner = parseBracedGroup()
                if (inner is MathNode.Text) inner.copy(italic = true) else inner
            }
            "matrix" -> {
                val raw = readRawBracedString()
                val rows = raw.split(';').map { rowStr ->
                    rowStr.split(',').map { cell -> parseMathExpression(cell.trim()) }
                }
                MathNode.Matrix(rows)
            }
            "begin" -> {
                val env = readRawBracedString()
                val endTag = "\\end{$env}"
                val endIdx = src.indexOf(endTag, pos)
                val body = if (endIdx != -1) {
                    val b = src.substring(pos, endIdx)
                    pos = endIdx + endTag.length
                    b
                } else {
                    val b = src.substring(pos)
                    pos = src.length
                    b
                }
                if (env.contains("matrix")) {
                    val (open, close) = when (env) {
                        "pmatrix" -> "(" to ")"
                        "vmatrix" -> "|" to "|"
                        "Bmatrix" -> "{" to "}"
                        else -> "[" to "]"
                    }
                    val rows = body.split("\\\\").map { it.trim() }.filter { it.isNotEmpty() }.map { r ->
                        r.split('&').map { c -> parseMathExpression(c.trim()) }
                    }
                    MathNode.Matrix(rows, open, close)
                } else {
                    parseMathExpression(body)
                }
            }
            in UPRIGHT_FUNCTIONS -> MathNode.Text(cmd, italic = false)
            in LATEX_SYMBOLS -> MathNode.Text(LATEX_SYMBOLS[cmd]!!, italic = cmd in setOf("alpha", "beta", "gamma", "delta", "theta", "lambda", "mu", "rho", "sigma", "omega", "phi"))
            else -> {
                // Unknown LaTeX command -> drop backslash silently (never leak computer syntax!)
                MathNode.Text(if (cmd == "end") "" else "", italic = false)
            }
        }
    }

    private fun readRawBracedString(): String {
        skipSpaces()
        if (peek() != '{') return ""
        pos++ // '{'
        val start = pos
        var depth = 1
        while (pos < src.length && depth > 0) {
            when (src[pos]) {
                '{' -> depth++
                '}' -> depth--
            }
            if (depth > 0) pos++
        }
        val text = src.substring(start, pos)
        if (peek() == '}') pos++
        return text
    }
}

private fun MathNode.hasTallContent(): Boolean = when (this) {
    is MathNode.Frac, is MathNode.Sqrt, is MathNode.Matrix -> true
    is MathNode.Seq -> children.any { it.hasTallContent() }
    is MathNode.Group -> body.hasTallContent()
    is MathNode.Sup -> base.hasTallContent() || exp.hasTallContent()
    is MathNode.Sub -> base.hasTallContent() || sub.hasTallContent()
    is MathNode.SubSup -> base.hasTallContent() || sub.hasTallContent() || sup.hasTallContent()
    else -> false
}

// =====================================================================
// Smart Detection & Clean Plain-Text Converter (Zero Raw Computer Signs)
// =====================================================================

private val RAW_LATEX_CMD_REGEX = Regex(
    """\\(?:frac|dfrac|tfrac|cfrac|sqrt|left|right|vec|hat|bar|overline|text|textrm|mathrm|mathbf|mathit|operatorname|begin|end|cdot|times|div|pm|mp|le|leq|ge|geq|ne|neq|approx|equiv|propto|pi|theta|alpha|beta|gamma|delta|Delta|lambda|mu|rho|sigma|Sigma|sum|prod|int|omega|Omega|phi|infty|to|rightarrow|leftarrow|Rightarrow|implies|Leftrightarrow|iff|angle|triangle|perp|parallel|circ|degree|cup|cap|emptyset|varnothing|in|notin|subset|subseteq|forall|exists|therefore|because|ldots|cdots|dots|prime|partial|nabla|quad|qquad|sin|cos|tan|cot|sec|csc|log|ln)\b"""
)

private val SUP_SUB_BRACED_REGEX = Regex("""[A-Za-z0-9\)\]]\s*[\^_]\{[^}]+\}""")

private val UNICODE_MATH_EQ_REGEX = Regex("""[=≈≠≤≥]|√|÷|π""")

private val SUPER_REV_MAP = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
    '+' to '⁺', '-' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
    'n' to 'ⁿ', 'i' to 'ⁱ', 'T' to 'ᵀ', 'k' to 'ᵏ', 'x' to 'ˣ',
    'y' to 'ʸ', 'a' to 'ᵃ', 'b' to 'ᵇ', 'c' to 'ᶜ', 'm' to 'ᵐ',
)

private val SUB_REV_MAP = mapOf(
    '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
    '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
    '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
    'n' to 'ₙ', 'i' to 'ᵢ', 't' to 'ₜ', 'x' to 'ₓ', 'y' to 'ᵧ',
    'k' to 'ₖ', 'm' to 'ₘ', 'a' to 'ₐ', 'e' to 'ₑ',
)

/**
 * True if a line contains bare LaTeX commands or braced exponents/subscripts
 * even when the AI forgot to wrap the formula in `$...$` or `$$...$$`.
 */
fun containsRawLatexSyntax(text: String): Boolean =
    RAW_LATEX_CMD_REGEX.containsMatchIn(text) ||
        SUP_SUB_BRACED_REGEX.containsMatchIn(text) ||
        text.contains("\\(") || text.contains("\\)") ||
        text.contains("\\[") || text.contains("\\]") ||
        text.contains("$$")

/**
 * True when an entire line looks like a standalone handwritten/textbook equation
 * (no long English/Nepali paragraph prose), ideal for rendering inside `MathDisplayCard`.
 */
fun isStandaloneEquationLine(rawLine: String): Boolean {
    val line = rawLine.trim()
    if (line.length < 3 || line.length > 180) return false
    // Skip bullets, headings, and numbered prose headers with trailing ':'
    if (line.startsWith("#") || line.startsWith("- ") || line.startsWith("* ") || line.endsWith(":")) return false
    val hasLatex = containsRawLatexSyntax(line)
    val wordCount = Regex("[A-Za-z]{4,}|[\\u0900-\\u097F]{2,}").findAll(line).count()
    // Strong LaTeX line with minimal prose words -> render as full display card
    if (hasLatex && wordCount <= 3) return true
    // Plain math equation line with '=', '√', '÷', 'π', or '^' and very few words
    val hasStrongMath = UNICODE_MATH_EQ_REGEX.containsMatchIn(line) || line.contains('^')
    val hasOperator = line.contains('+') || line.contains('-') || line.contains('−') ||
        line.contains('×') || line.contains('÷') || line.contains('/') ||
        line.contains('√') || line.contains('π') || line.contains('^')
    if (hasStrongMath && hasOperator && wordCount <= 2 && !line.contains(". ")) return true
    return false
}

/**
 * Strips stray computer-syntax math characters (`$`, `\`, `{`, `}`, `\left`, `\right`)
 * from plain prose and upgrades common LaTeX tokens into clean Unicode notebook symbols.
 */
fun sanitizeStrayLatexInProse(raw: String): String {
    if (raw.isEmpty()) return raw
    if (!raw.contains('\\') && !raw.contains('$') && !raw.contains('{') && !raw.contains('}') && !raw.contains('^')) {
        return raw
    }
    return latexToCleanNotebookText(raw)
}

/**
 * Converts LaTeX math into neat, human-readable notebook text (zero `$`, `\`, `\frac`,
 * `\left`, `\right`, or stray `{}` / `[]`) — used for Quiz options, Copy Reply, TTS
 * Read Aloud, and prose fallback safety.
 */
fun latexToCleanNotebookText(raw: String): String {
    if (raw.isBlank()) return raw
    var s = raw
        .replace("\\[", "")
        .replace("\\]", "")
        .replace("\\(", "")
        .replace("\\)", "")
        .replace("$$", "")
        .replace("$", "")
        .replace("\\left.", "")
        .replace("\\right.", "")
        .replace("\\left", "")
        .replace("\\right", "")
        .replace("\\,", " ")
        .replace("\\;", " ")
        .replace("\\!", "")
        .replace("\\quad", "  ")
        .replace("\\qquad", "   ")
        .replace("\\circ", "°")
        .replace("^{\\circ}", "°")
        .replace("^\\circ", "°")

    // Unwrap \text{...}, \mathrm{...}, \mathbf{...}, \mathit{...}
    val textWrapRegex = Regex("""\\(?:text|textrm|mathrm|mathbf|textbf|mathit|textit|operatorname)\{([^{}]*)\}""")
    repeat(3) { s = textWrapRegex.replace(s) { it.groupValues[1] } }

    // Convert \frac{a}{b} (repeated for nested fractions)
    val fracRegex = Regex("""\\(?:frac|dfrac|tfrac|cfrac)\{([^{}]*)\}\{([^{}]*)\}""")
    repeat(4) {
        s = fracRegex.replace(s) { m ->
            val n = m.groupValues[1].trim()
            val d = m.groupValues[2].trim()
            val nOut = if (n.any { it in "+- " } && n.length > 2) "($n)" else n
            val dOut = if (d.any { it in "+- " } && d.length > 2) "($d)" else d
            "$nOut ÷ $dOut"
        }
    }

    // Convert \sqrt[n]{x} and \sqrt{x}
    s = Regex("""\\sqrt\[([^\]]+)\]\{([^{}]*)\}""").replace(s) { m ->
        val idx = m.groupValues[1].trim().map { SUPER_REV_MAP[it] ?: it }.joinToString("")
        "${idx}√(${m.groupValues[2].trim()})"
    }
    repeat(3) {
        s = Regex("""\\sqrt\{([^{}]*)\}""").replace(s) { m ->
            val body = m.groupValues[1].trim()
            if (body.length <= 2) "√$body" else "√($body)"
        }
    }

    // Convert \vec{a}, \hat{a}, \bar{a}
    s = Regex("""\\(?:vec|overrightarrow)\{([^{}]*)\}""").replace(s) { "${it.groupValues[1]}⃗" }
    s = Regex("""\\(?:hat|widehat)\{([^{}]*)\}""").replace(s) { "${it.groupValues[1]}̂" }
    s = Regex("""\\(?:bar|overline)\{([^{}]*)\}""").replace(s) { "${it.groupValues[1]}̄" }

    // Map known symbol commands
    LATEX_SYMBOLS.forEach { (cmd, sym) ->
        if (cmd.length > 1 || !cmd[0].isLetter()) {
            if (cmd.all { it.isLetter() }) {
                s = Regex("\\\\${Regex.escape(cmd)}\\b").replace(s, sym)
            } else if (cmd != "\\") {
                s = s.replace("\\$cmd", sym)
            }
        }
    }

    // Superscripts ^{...} / ^x -> Unicode superscripts where possible
    s = Regex("""\^\{([^{}]+)\}""").replace(s) { m ->
        val inner = m.groupValues[1].trim()
        val mapped = inner.map { SUPER_REV_MAP[it] }
        if (mapped.all { it != null }) mapped.joinToString("") else "^$inner"
    }
    s = Regex("""\^([0-9a-zA-Z])""").replace(s) { m ->
        SUPER_REV_MAP[m.groupValues[1][0]]?.toString() ?: m.value
    }

    // Subscripts _{...} / _x -> Unicode subscripts where possible
    s = Regex("""_\{([^{}]+)\}""").replace(s) { m ->
        val inner = m.groupValues[1].trim()
        val mapped = inner.map { SUB_REV_MAP[it] }
        if (mapped.all { it != null }) mapped.joinToString("") else inner
    }
    s = Regex("""_([0-9a-zA-Z])""").replace(s) { m ->
        SUB_REV_MAP[m.groupValues[1][0]]?.toString() ?: m.groupValues[1]
    }

    // Strip any leftover unknown backslash commands and stray braces
    s = Regex("""\\([a-zA-Z]+)""").replace(s) { it.groupValues[1] }
    s = s.replace("\\", "").replace("{", "").replace("}", "")
    return s.replace(Regex(" {2,}"), " ").trim()
}

// =====================================================================
// Native Jetpack Compose Math Textbook Composables
// (Zero SelectionContainer -> Copy-Paste Free in Education Vault!)
// =====================================================================

@Composable
fun MathDisplayCard(
    expression: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    textSize: TextUnit = 18.sp,
) {
    val node = remember(expression) { parseMathExpression(expression) }
    val marginColor = accentColor.copy(alpha = 0.45f)
    val ruleColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Subtle notebook-copy feel: thin left margin line + faint horizontal guide rule
                    val marginX = 12.dp.toPx()
                    drawLine(
                        color = marginColor,
                        start = Offset(marginX, 8.dp.toPx()),
                        end = Offset(marginX, size.height - 8.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ruleColor,
                        start = Offset(marginX + 6.dp.toPx(), size.height - 6.dp.toPx()),
                        end = Offset(size.width - 12.dp.toPx(), size.height - 6.dp.toPx()),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                }
                .horizontalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            MathNodeView(
                node = node,
                color = accentColor,
                fontSize = textSize,
            )
        }
    }
}

@Composable
fun MathInlineView(
    expression: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 15.5.sp,
    modifier: Modifier = Modifier,
) {
    val node = remember(expression) { parseMathExpression(expression) }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        MathNodeView(node = node, color = color, fontSize = fontSize)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MathFormulaListView(
    expression: String,
    color: Color = MaterialTheme.colorScheme.primary,
    fontSize: TextUnit = 18.sp,
    modifier: Modifier = Modifier,
) {
    // Split multiple formulas separated by " | " (not single |A| determinant bars!)
    val parts = remember(expression) {
        expression.split(Regex("\\s+\\|\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
    }
    if (parts.size <= 1) {
        MathNodeView(
            node = remember(expression) { parseMathExpression(expression) },
            color = color,
            fontSize = fontSize,
            modifier = modifier,
        )
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            parts.forEach { part ->
                val arrowParts = part.split("→")
                if (arrowParts.size == 2 && part.length < 24 && expression.contains("°→")) {
                    // Angle table entry e.g. 30° → 1/2
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = arrowParts[0].trim() + " →",
                            color = color.copy(alpha = 0.85f),
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = fontSize * 0.92f,
                        )
                        MathNodeView(
                            node = remember(arrowParts[1]) { parseMathExpression(arrowParts[1].trim()) },
                            color = color,
                            fontSize = fontSize,
                        )
                    }
                } else {
                    FlowRow(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MathNodeView(
                            node = remember(part) { parseMathExpression(part) },
                            color = color,
                            fontSize = fontSize * 0.94f,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MathNodeView(
    node: MathNode,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val scriptSize = (fontSize.value * 0.72f).coerceAtLeast(10f).sp
    val fracChildSize = (fontSize.value * 0.88f).coerceAtLeast(11.5f).sp
    val strokeDp: Dp = if (fontSize.value >= 16f) 1.5.dp else 1.2.dp

    when (node) {
        is MathNode.Text -> {
            if (node.value.isNotEmpty()) {
                Text(
                    text = node.value,
                    color = color,
                    fontSize = fontSize,
                    fontFamily = FontFamily.Serif,
                    fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Medium,
                    lineHeight = fontSize * 1.18f,
                    softWrap = false,
                    modifier = modifier,
                )
            }
        }

        is MathNode.Space -> {
            Spacer(modifier.width((fontSize.value * 0.26f).dp))
        }

        is MathNode.Seq -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier,
            ) {
                node.children.forEach { child ->
                    MathNodeView(node = child, color = color, fontSize = fontSize)
                }
            }
        }

        is MathNode.Frac -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = modifier
                    .width(IntrinsicSize.Max)
                    .padding(horizontal = 3.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                ) {
                    MathNodeView(node = node.num, color = color, fontSize = fracChildSize)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(strokeDp)
                        .background(color),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                ) {
                    MathNodeView(node = node.den, color = color, fontSize = fracChildSize)
                }
            }
        }

        is MathNode.Sup -> {
            val liftDp = if (node.base.hasTallContent()) (-fontSize.value * 0.62f).dp else (-fontSize.value * 0.36f).dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier,
            ) {
                MathNodeView(node = node.base, color = color, fontSize = fontSize)
                Box(modifier = Modifier.offset(y = liftDp).padding(start = 1.dp)) {
                    MathNodeView(node = node.exp, color = color, fontSize = scriptSize)
                }
            }
        }

        is MathNode.Sub -> {
            val dropDp = (fontSize.value * 0.24f).dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier,
            ) {
                MathNodeView(node = node.base, color = color, fontSize = fontSize)
                Box(modifier = Modifier.offset(y = dropDp).padding(start = 0.5.dp)) {
                    MathNodeView(node = node.sub, color = color, fontSize = scriptSize)
                }
            }
        }

        is MathNode.SubSup -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier,
            ) {
                MathNodeView(node = node.base, color = color, fontSize = fontSize)
                Column(
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.padding(start = 1.dp),
                ) {
                    MathNodeView(node = node.sup, color = color, fontSize = scriptSize)
                    MathNodeView(node = node.sub, color = color, fontSize = scriptSize)
                }
            }
        }

        is MathNode.Sqrt -> {
            val radWidth = (fontSize.value * 0.62f).dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier.height(IntrinsicSize.Min),
            ) {
                if (node.index != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Top)
                            .offset(x = 3.dp, y = (-1).dp),
                    ) {
                        MathNodeView(
                            node = node.index,
                            color = color,
                            fontSize = (fontSize.value * 0.56f).coerceAtLeast(8.5f).sp,
                        )
                    }
                }
                Canvas(
                    modifier = Modifier
                        .width(radWidth)
                        .fillMaxHeight(),
                ) {
                    val sw = strokeDp.toPx()
                    val path = Path().apply {
                        moveTo(0f, size.height * 0.60f)
                        lineTo(size.width * 0.28f, size.height * 0.54f)
                        lineTo(size.width * 0.56f, size.height * 0.90f)
                        lineTo(size.width, sw * 0.7f)
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                Box(
                    modifier = Modifier
                        .drawBehind {
                            val sw = strokeDp.toPx()
                            drawLine(
                                color = color,
                                start = Offset(0f, sw * 0.7f),
                                end = Offset(size.width, sw * 0.7f),
                                strokeWidth = sw,
                                cap = StrokeCap.Round,
                            )
                        }
                        .padding(start = 2.dp, end = 3.dp, top = 4.dp, bottom = 1.dp),
                ) {
                    MathNodeView(node = node.body, color = color, fontSize = fontSize)
                }
            }
        }

        is MathNode.Group -> {
            if (!node.body.hasTallContent()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = modifier,
                ) {
                    if (node.open.isNotEmpty()) MathNodeView(MathNode.Text(node.open), color, fontSize)
                    MathNodeView(node.body, color, fontSize)
                    if (node.close.isNotEmpty()) MathNodeView(MathNode.Text(node.close), color, fontSize)
                }
            } else {
                val bWidth = (fontSize.value * 0.42f).dp
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = modifier.height(IntrinsicSize.Min),
                ) {
                    if (node.open.isNotEmpty()) {
                        StretchBracket(symbol = node.open, color = color, strokeDp = strokeDp, width = bWidth)
                    }
                    Box(modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)) {
                        MathNodeView(node.body, color, fontSize)
                    }
                    if (node.close.isNotEmpty()) {
                        StretchBracket(symbol = node.close, color = color, strokeDp = strokeDp, width = bWidth)
                    }
                }
            }
        }

        is MathNode.OverArrow -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
                Canvas(modifier = Modifier.width((fontSize.value * 0.75f).dp).height(5.dp)) {
                    val sw = (strokeDp * 0.8f).toPx()
                    val y = size.height * 0.6f
                    drawLine(color, Offset(0f, y), Offset(size.width, y), sw, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.65f, y - 3.dp.toPx()), Offset(size.width, y), sw, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.65f, y + 3.dp.toPx()), Offset(size.width, y), sw, StrokeCap.Round)
                }
                MathNodeView(node.body, color, fontSize)
            }
        }

        is MathNode.OverHat -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
                Canvas(modifier = Modifier.width((fontSize.value * 0.62f).dp).height(5.dp)) {
                    val sw = (strokeDp * 0.85f).toPx()
                    drawLine(color, Offset(0f, size.height), Offset(size.width / 2f, 0f), sw, StrokeCap.Round)
                    drawLine(color, Offset(size.width / 2f, 0f), Offset(size.width, size.height), sw, StrokeCap.Round)
                }
                MathNodeView(node.body, color, fontSize)
            }
        }

        is MathNode.OverBar -> {
            Box(
                modifier = modifier
                    .drawBehind {
                        val sw = strokeDp.toPx()
                        drawLine(color, Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), sw, StrokeCap.Round)
                    }
                    .padding(top = 3.dp),
            ) {
                MathNodeView(node.body, color, fontSize)
            }
        }

        is MathNode.Matrix -> {
            val bWidth = (fontSize.value * 0.42f).dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier.height(IntrinsicSize.Min),
            ) {
                StretchBracket(symbol = node.open, color = color, strokeDp = strokeDp, width = bWidth)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    node.rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            row.forEach { cell ->
                                MathNodeView(cell, color, fontSize * 0.92f)
                            }
                        }
                    }
                }
                StretchBracket(symbol = node.close, color = color, strokeDp = strokeDp, width = bWidth)
            }
        }
    }
}

@Composable
private fun StretchBracket(
    symbol: String,
    color: Color,
    strokeDp: Dp,
    width: Dp,
) {
    Canvas(modifier = Modifier.width(width).fillMaxHeight()) {
        val sw = strokeDp.toPx()
        val w = size.width
        val h = size.height
        val pad = sw
        when (symbol) {
            "(" -> {
                val p = Path().apply {
                    moveTo(w - pad, pad)
                    quadraticTo(pad * 0.5f, h / 2f, w - pad, h - pad)
                }
                drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round))
            }
            ")" -> {
                val p = Path().apply {
                    moveTo(pad, pad)
                    quadraticTo(w - pad * 0.5f, h / 2f, pad, h - pad)
                }
                drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round))
            }
            "[" -> {
                val p = Path().apply {
                    moveTo(w - pad, pad)
                    lineTo(pad, pad)
                    lineTo(pad, h - pad)
                    lineTo(w - pad, h - pad)
                }
                drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "]" -> {
                val p = Path().apply {
                    moveTo(pad, pad)
                    lineTo(w - pad, pad)
                    lineTo(w - pad, h - pad)
                    lineTo(pad, h - pad)
                }
                drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "{" -> {
                val p = Path().apply {
                    moveTo(w - pad, pad)
                    cubicTo(w * 0.35f, pad, w * 0.65f, h * 0.42f, pad, h * 0.5f)
                    cubicTo(w * 0.65f, h * 0.58f, w * 0.35f, h - pad, w - pad, h - pad)
                }
                drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "}" -> {
                val p = Path().apply {
                    moveTo(pad, pad)
                    cubicTo(w * 0.65f, pad, w * 0.35f, h * 0.42f, w - pad, h * 0.5f)
                    cubicTo(w * 0.35f, h * 0.58f, w * 0.65f, h - pad, pad, h - pad)
                }
                drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "|" -> {
                drawLine(color, Offset(w / 2f, pad), Offset(w / 2f, h - pad), sw, StrokeCap.Round)
            }
        }
    }
}

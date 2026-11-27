package com.shaniuchat.android.feature.chat.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.shaniuchat.android.design.theme.ChatColors

/**
 * 代码语法高亮。
 *
 * 自研的轻量分词器，不引第三方高亮库：Compose 的 `AnnotatedString` 不接受 HTML，
 * 而把 Prism 塞进 WebView 渲染又要在长列表里维护多个 WebView 实例，代价远高于收益。
 *
 * 覆盖 LLM 常见的输出语言：json / bash / python / kotlin / java / js / ts / sql / xml / yaml。
 * 未识别的语言按纯文本显示（与 chat-demo 的 `plaintext` 兜底一致）。
 */
object SyntaxHighlighter {

    /** 一条着色规则：[regex] 命中即整段着色。color 放最后，便于用尾随 lambda 书写 */
    private class Rule(
        val regex: Regex,
        val color: (ChatColors) -> Color,
    )

    private val STRING_DOUBLE = Regex("\"(\\\\.|[^\"\\\\])*\"")
    private val STRING_SINGLE = Regex("'(\\\\.|[^'\\\\])*'")
    private val STRING_TEMPLATE = Regex("`(\\\\.|[^`\\\\])*`")
    private val NUMBER = Regex("\\b\\d+(\\.\\d+)?([eE][+-]?\\d+)?\\b")
    private val LINE_COMMENT_HASH = Regex("#[^\\n]*")
    private val LINE_COMMENT_SLASH = Regex("//[^\\n]*")
    private val BLOCK_COMMENT = Regex("/\\*[\\s\\S]*?\\*/")
    private val BASH_VARIABLE = Regex("\\$\\{?[A-Za-z_][A-Za-z0-9_]*\\}?")
    private val XML_TAG = Regex("</?[A-Za-z][\\w:-]*")

    private fun kw(words: List<String>) = Regex("\\b(${words.joinToString("|")})\\b")
    private fun kwSpaced(words: List<String>) = Regex("(?<![\\w@])(?:${words.joinToString("|")})(?![\\w])")

    private fun rulesFor(language: String): List<Rule>? {
        val lang = language.lowercase()
        return when {
            lang == "json" -> listOf(
                Rule(STRING_DOUBLE) { it.codeString },
                Rule(kw(listOf("true", "false", "null"))) { it.codeKeyword },
                Rule(NUMBER) { it.codeNumber },
            )

            lang in setOf("bash", "sh", "shell", "zsh") -> listOf(
                Rule(LINE_COMMENT_HASH) { it.codeComment },
                Rule(STRING_DOUBLE) { it.codeString },
                Rule(STRING_SINGLE) { it.codeString },
                Rule(BASH_VARIABLE) { it.codeFunction },
                Rule(kwSpaced(listOf("if", "then", "else", "elif", "fi", "for", "while", "do", "done",
                    "case", "esac", "function", "return", "export", "local", "readonly", "source",
                    "echo", "cd", "sudo", "apt", "apt-get", "yum", "dnf", "systemctl", "chmod",
                    "chown", "mkdir", "rm", "cp", "mv", "cat", "grep", "sed", "awk", "tar",
                    "curl", "wget", "git", "docker", "kubectl", "python", "pip", "npm", "node"))) { it.codeKeyword },
                Rule(NUMBER) { it.codeNumber },
            )

            lang in setOf("python", "py") -> listOf(
                Rule(Regex("(?s)\"\"\".*?\"\"\"|'''.*?'''")) { it.codeString },
                Rule(LINE_COMMENT_HASH) { it.codeComment },
                Rule(STRING_DOUBLE) { it.codeString },
                Rule(STRING_SINGLE) { it.codeString },
                Rule(kw(listOf("def", "class", "return", "if", "elif", "else", "for", "while",
                    "break", "continue", "import", "from", "as", "try", "except", "finally",
                    "with", "lambda", "pass", "raise", "yield", "assert", "del", "global",
                    "nonlocal", "async", "await", "not", "and", "or", "in", "is"))) { it.codeKeyword },
                Rule(kw(listOf("True", "False", "None", "self"))) { it.codeKeyword },
                Rule(Regex("(?<=\\bdef\\s)[A-Za-z_][A-Za-z0-9_]*")) { it.codeFunction },
                Rule(NUMBER) { it.codeNumber },
            )

            lang in setOf("kotlin", "kt", "java", "javascript", "js", "typescript", "ts", "go", "rust", "c", "cpp") -> listOf(
                Rule(BLOCK_COMMENT) { it.codeComment },
                Rule(LINE_COMMENT_SLASH) { it.codeComment },
                Rule(STRING_DOUBLE) { it.codeString },
                Rule(STRING_SINGLE) { it.codeString },
                Rule(kw(listOf("fun", "val", "var", "class", "object", "interface", "return", "if",
                    "else", "when", "for", "while", "do", "break", "continue", "import", "package",
                    "private", "public", "protected", "internal", "override", "suspend", "data",
                    "sealed", "abstract", "open", "override", "const", "companion", "enum",
                    "typealias", "extension", "lateinit", "vararg", "in", "is", "as", "this",
                    "super", "null", "true", "false", "function", "let", "var", "new", "delete",
                    "typeof", "instanceof", "public", "static", "void", "int", "long", "double",
                    "float", "char", "boolean", "struct", "impl", "fn", "mut", "pub", "match",
                    "use", "mod", "crate", "self", "unsafe", "trait", "where"))) { it.codeKeyword },
                Rule(Regex("(?<=\\bfun\\s)[A-Za-z_][A-Za-z0-9_]*")) { it.codeFunction },
                Rule(NUMBER) { it.codeNumber },
            )

            lang == "sql" -> listOf(
                Rule(Regex("--[^\\n]*")) { it.codeComment },
                Rule(Regex("/\\*[\\s\\S]*?\\*/")) { it.codeComment },
                Rule(STRING_SINGLE) { it.codeString },
                Rule(kw(listOf("select", "from", "where", "insert", "into", "values", "update",
                    "set", "delete", "create", "table", "drop", "alter", "add", "index",
                    "join", "left", "right", "inner", "outer", "on", "group", "by", "order",
                    "having", "limit", "offset", "union", "all", "distinct", "as", "and",
                    "or", "not", "null", "primary", "key", "foreign", "references", "default",
                    "cascade", "constraint", "unique", "check"))) { it.codeKeyword },
                Rule(NUMBER) { it.codeNumber },
            )

            lang in setOf("xml", "html", "svg") -> listOf(
                Rule(Regex("<!--[\\s\\S]*?-->")) { it.codeComment },
                Rule(Regex("\"[^\"]*\"|'[^']*'")) { it.codeString },
                Rule(XML_TAG) { it.codeKeyword },
            )

            lang in setOf("yaml", "yml", "toml", "ini", "conf") -> listOf(
                Rule(LINE_COMMENT_HASH) { it.codeComment },
                Rule(Regex("^\\s*[A-Za-z_][\\w.-]*(?=\\s*[:=])", RegexOption.MULTILINE)) { it.codeFunction },
                Rule(STRING_DOUBLE) { it.codeString },
                Rule(STRING_SINGLE) { it.codeString },
                Rule(kw(listOf("true", "false", "null", "yes", "no"))) { it.codeKeyword },
                Rule(NUMBER) { it.codeNumber },
            )

            else -> null
        }
    }

    /** 高亮代码。未识别的语言原样返回。 */
    fun highlight(code: String, language: String, colors: ChatColors): AnnotatedString {
        val rules = rulesFor(language) ?: return AnnotatedString(code)
        if (code.isEmpty()) return AnnotatedString(code)

        val builder = AnnotatedString.Builder()
        var index = 0
        var plainStart = 0

        while (index < code.length) {
            var bestMatch: MatchResult? = null
            var bestRule: Rule? = null
            for (rule in rules) {
                val match = rule.regex.find(code, index) ?: continue
                if (bestMatch == null || match.range.first < bestMatch.range.first) {
                    bestMatch = match
                    bestRule = rule
                }
            }
            if (bestMatch == null) {
                index++
                continue
            }
            val rule = bestRule ?: break
            if (bestMatch.range.first > plainStart) {
                builder.append(code.substring(plainStart, bestMatch.range.first))
            }
            builder.pushStyle(SpanStyle(color = rule.color(colors)))
            builder.append(bestMatch.value)
            builder.pop()
            index = bestMatch.range.last + 1
            plainStart = index
        }
        if (plainStart < code.length) {
            builder.append(code.substring(plainStart))
        }
        return builder.toAnnotatedString()
    }
}

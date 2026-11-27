package com.shaniuchat.android.domain.markdown

/**
 * Markdown 解析器（CommonMark + GFM 子集，专为流式增量输出设计）。
 *
 * 流式容错：
 * - 代码围栏未闭合时，剩余全部内容仍按代码块渲染，不会退化成段落而闪烁
 * - 表格分隔行尚未到达时按普通段落渲染，到达后整体转为表格
 *
 * 行内规则与 chat-demo 的 `MarkdownAstRenderer` 对齐：**每个换行都产出视觉换行**，
 * 因为 LLM 常用硬换行排版，软换行合并会破坏其意图。
 */
object MarkdownParser {

    fun parse(source: String): List<MdBlock> {
        if (source.isEmpty()) return emptyList()
        val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
        return Reader(normalized.split('\n')).blocks()
    }

    // ── 正则 ──

    private val FENCE = Regex("^\\s{0,3}(`{3,}|~{3,})[ \\t]*(.*)$")
    private val HEADING = Regex("^\\s{0,3}(#{1,6})[ \\t]+(.*)$")
    private val HR = Regex("^\\s{0,3}((\\*[ \\t]*){3,}|(-[ \\t]*){3,}|(_[ \\t]*){3,})$")
    private val BULLET = Regex("^(\\s*)([-*+])[ \\t]+(.*)$")
    private val ORDERED = Regex("^(\\s*)(\\d{1,9})[.)][ \\t]+(.*)$")
    private val QUOTE = Regex("^\\s{0,3}>[ \\t]?(.*)$")
    private val TASK = Regex("^\\[( |x|X)\\][ \\t]+(.*)$")
    private val TABLE_SEP = Regex("^\\s{0,3}\\|?[ \\t]*:?-{1,}:?[ \\t]*(\\|[ \\t]*:?-{1,}:?[ \\t]*)*\\|?\\s*$")
    private val CITATION = Regex("^\\[citation:(\\d+)]")
    private val CITATION_MARK = Regex("^\\[\\[cite:(\\d+)]]")
    private val MATH_FENCE = Regex("^\\s{0,3}\\$\\$[ \\t]*(.*)$")
    private val BR_TAG = Regex("^<br\\s*/?>", RegexOption.IGNORE_CASE)

    private class Reader(private val lines: List<String>) {
        private var i = 0

        fun blocks(): List<MdBlock> {
            val out = mutableListOf<MdBlock>()
            while (i < lines.size) {
                val line = lines[i]
                when {
                    line.isBlank() -> i++

                    // 代码围栏优先于一切：内部内容不再做任何解析
                    FENCE.matches(line) -> out += codeFence()

                    MATH_FENCE.matches(line) -> out += mathBlock()

                    HR.matches(line) -> {
                        out += MdBlock.Rule
                        i++
                    }

                    HEADING.matches(line) -> out += heading()

                    QUOTE.matches(line) -> out += quote()

                    isTableStart() -> out += table()

                    ORDERED.matches(line) || BULLET.matches(line) -> out += list()

                    else -> out += paragraph()
                }
            }
            return out
        }

        private fun codeFence(): MdBlock.CodeBlock {
            val m = FENCE.matchEntire(lines[i])!!
            val fence = m.groupValues[1]
            val marker = fence[0]
            val len = fence.length
            // 语言标识取第一个词，`cpp title="x"` 这类附加信息丢弃
            val info = m.groupValues[2].trim().substringBefore(' ').substringBefore('\t')
            i++

            val body = mutableListOf<String>()
            while (i < lines.size) {
                val raw = lines[i]
                val trimmed = raw.trim()
                val isClosing = trimmed.length >= len &&
                    trimmed.all { it == marker } &&
                    trimmed.length == trimmed.trimStart().length
                if (isClosing) {
                    i++
                    break
                }
                body += raw
                i++
            }
            return MdBlock.CodeBlock(info = info, code = body.joinToString("\n"))
        }

        private fun mathBlock(): MdBlock.Math {
            val first = MATH_FENCE.matchEntire(lines[i])!!.groupValues[1].trim()
            // 单行 $$...$$ 形式
            if (first.endsWith("$$") && first.length > 2) {
                i++
                return MdBlock.Math(first.removeSuffix("$$").trim())
            }
            i++
            val body = mutableListOf<String>()
            if (first.isNotEmpty()) body += first
            while (i < lines.size) {
                val trimmed = lines[i].trim()
                if (trimmed.endsWith("$$")) {
                    val head = trimmed.removeSuffix("$$").trim()
                    if (head.isNotEmpty()) body += head
                    i++
                    break
                }
                body += lines[i]
                i++
            }
            return MdBlock.Math(body.joinToString("\n").trim())
        }

        private fun heading(): MdBlock.Heading {
            val m = HEADING.matchEntire(lines[i])!!
            val level = m.groupValues[1].length
            val text = m.groupValues[2].trimEnd().trimEnd('#').trimEnd()
            i++
            return MdBlock.Heading(level, parseInline(text))
        }

        private fun quote(): List<MdBlock> {
            val inner = mutableListOf<String>()
            while (i < lines.size) {
                val m = QUOTE.matchEntire(lines[i])
                if (m != null) {
                    inner += m.groupValues[1]
                    i++
                } else if (lines[i].isBlank()) {
                    // 空行终止引用；若下一行仍是引用则继续（引用内分段）
                    if (i + 1 < lines.size && QUOTE.matches(lines[i + 1])) {
                        inner += ""
                        i++
                    } else break
                } else break
            }
            return listOf(MdBlock.Quote(Reader(inner).blocks()))
        }

        private fun isTableStart(): Boolean {
            if (i + 1 >= lines.size) return false
            val head = lines[i]
            if (!head.contains('|')) return false
            val sep = lines[i + 1]
            if (!TABLE_SEP.matches(sep) || !sep.contains('-')) return false
            return splitRow(head).size >= 1 && splitRow(sep).size == splitRow(head).size
        }

        private fun splitRow(line: String): List<String> {
            var s = line.trim()
            if (s.startsWith("|")) s = s.substring(1)
            if (s.endsWith("|")) s = s.dropLast(1)
            return s.split('|').map { it.trim() }
        }

        private fun table(): MdBlock.Table {
            val header = splitRow(lines[i]).map { parseInline(it) }
            val aligns = splitRow(lines[i + 1]).map { cell ->
                val l = cell.startsWith(":")
                val r = cell.endsWith(":")
                when {
                    l && r -> MdAlign.Center
                    r -> MdAlign.End
                    else -> MdAlign.Start
                }
            }
            i += 2
            val rows = mutableListOf<List<List<MdInline>>>()
            while (i < lines.size) {
                val line = lines[i]
                if (line.isBlank() || !line.contains('|')) break
                val cells = splitRow(line).map { parseInline(it) }
                // 补齐到表头列数，避免渲染时行宽不一致
                rows += List(header.size) { idx -> cells.getOrElse(idx) { emptyList() } }
                i++
            }
            return MdBlock.Table(header = header, aligns = aligns, rows = rows)
        }

        private fun list(): MdBlock {
            val first = lines[i]
            val ordered = ORDERED.matches(first) && !BULLET.matches(first)
            val baseIndent = indentOf(first)
            val startNumber = if (ordered) ORDERED.matchEntire(first)!!.groupValues[2].toInt() else 1
            val items = mutableListOf<MdListItem>()

            while (i < lines.size) {
                val m = if (ordered) ORDERED.matchEntire(lines[i]) else BULLET.matchEntire(lines[i])
                if (m == null) break
                val indent = m.groupValues[1].length
                if (indent != baseIndent) break

                val rest = m.groupValues[3]
                // 内容相对缩进：缩进 + 标记宽 + 空格
                val markerWidth = if (ordered) m.groupValues[2].length + 2 else 2
                val contentIndent = indent + markerWidth

                // GFM 任务项
                val taskMatch = TASK.matchEntire(rest)
                val task = taskMatch?.let { it.groupValues[1] != " " }
                val firstLine = taskMatch?.groupValues?.get(2) ?: rest

                val content = mutableListOf(firstLine)
                i++

                // 收集该项的后续行
                while (i < lines.size) {
                    val raw = lines[i]
                    if (raw.isBlank()) {
                        // 空行后若仍是本列表的项，结束当前项；若缩进更深则属于本项
                        val next = nextNonBlank(i)
                        if (next == -1) {
                            i = lines.size
                            break
                        }
                        val nextIndent = indentOf(lines[next])
                        if (nextIndent > baseIndent) {
                            content += ""
                            i++
                            continue
                        }
                        break
                    }
                    if (indentOf(raw) > baseIndent) {
                        content += dropIndent(raw, contentIndent)
                        i++
                    } else break
                }

                items += MdListItem(blocks = Reader(content).blocks(), task = task)
                // 跳过项之间的空行
                while (i < lines.size && lines[i].isBlank()) i++
            }

            return if (ordered) {
                MdBlock.OrderedList(start = startNumber, items = items)
            } else {
                MdBlock.BulletList(items = items)
            }
        }

        private fun paragraph(): MdBlock.Paragraph {
            val buf = mutableListOf<String>()
            while (i < lines.size) {
                val line = lines[i]
                if (line.isBlank()) break
                if (buf.isNotEmpty() && startsBlock(line)) break
                buf += line.trim()
                i++
            }
            if (buf.isEmpty()) {
                // 兜底：不认识的单行内容按原文输出，避免死循环
                buf += lines[i].trim()
                i++
            }
            return MdBlock.Paragraph(parseInline(buf.joinToString("\n")))
        }

        /** 该行是否会开启一个新块（用于结束段落） */
        private fun startsBlock(line: String): Boolean =
            FENCE.matches(line) || HEADING.matches(line) || HR.matches(line) ||
                QUOTE.matches(line) || MATH_FENCE.matches(line) ||
                ORDERED.matches(line) || BULLET.matches(line) || isTableStart()

        private fun nextNonBlank(from: Int): Int {
            var j = from
            while (j < lines.size) {
                if (lines[j].isNotBlank()) return j
                j++
            }
            return -1
        }
    }

    private fun indentOf(line: String): Int {
        var n = 0
        while (n < line.length && (line[n] == ' ' || line[n] == '\t')) {
            n += if (line[n] == '\t') 4 else 1
        }
        return n
    }

    private fun dropIndent(line: String, count: Int): String {
        var removed = 0
        var idx = 0
        while (idx < line.length && removed < count && (line[idx] == ' ' || line[idx] == '\t')) {
            removed += if (line[idx] == '\t') 4 else 1
            idx++
        }
        return line.substring(idx)
    }

    // ── 行内解析 ──

    fun parseInline(text: String): List<MdInline> {
        if (text.isEmpty()) return emptyList()
        val out = mutableListOf<MdInline>()
        val buf = StringBuilder()

        fun flush() {
            if (buf.isNotEmpty()) {
                out += MdInline.Text(buf.toString())
                buf.setLength(0)
            }
        }

        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '\\' && i + 1 < text.length && text[i + 1] in "\\`*_{}[]()#+-.!|~" -> {
                    buf.append(text[i + 1])
                    i += 2
                }

                c == '`' -> {
                    val len = runLength(text, i, '`')
                    val close = findRun(text, i + len, '`', len)
                    if (close == -1) {
                        buf.append(c)
                        i++
                    } else {
                        flush()
                        out += MdInline.Code(text.substring(i + len, close).trim())
                        i = close + len
                    }
                }

                c == '*' && i + 1 < text.length && text[i + 1] == '*' -> {
                    val close = text.indexOf("**", i + 2)
                    if (close == -1) {
                        buf.append(c); i++
                    } else {
                        flush()
                        out += MdInline.Strong(parseInline(text.substring(i + 2, close)))
                        i = close + 2
                    }
                }

                c == '~' && i + 1 < text.length && text[i + 1] == '~' -> {
                    val close = text.indexOf("~~", i + 2)
                    if (close == -1) {
                        buf.append(c); i++
                    } else {
                        flush()
                        out += MdInline.Deleted(parseInline(text.substring(i + 2, close)))
                        i = close + 2
                    }
                }

                c == '*' -> {
                    val close = text.indexOf('*', i + 1)
                    // 前后紧贴非空白才视为强调，避免误伤 `2*3*4`
                    val ok = close > i + 1 && i + 1 < text.length && !text[i + 1].isWhitespace()
                    if (!ok) {
                        buf.append(c); i++
                    } else {
                        flush()
                        out += MdInline.Emph(parseInline(text.substring(i + 1, close)))
                        i = close + 1
                    }
                }

                // 图片降级为链接（与 chat-demo 的 ImageAsLink 一致）
                c == '!' && i + 1 < text.length && text[i + 1] == '[' -> {
                    val link = parseLink(text, i)
                    if (link != null) {
                        flush()
                        out += link.node
                        i = link.next
                    } else {
                        buf.append(c)
                        i++
                    }
                }

                c == '[' -> {
                    // 客户端插入的角标标记优先，其次是正文自带的 [citation:N]
                    val mark = CITATION_MARK.find(text.substring(i))
                    val citation = mark ?: CITATION.find(text.substring(i))
                    val linkStart = parseLink(text, i)
                    when {
                        citation != null -> {
                            flush()
                            out += MdInline.Citation(citation.groupValues[1].toInt())
                            i += citation.value.length
                        }
                        linkStart != null -> {
                            flush()
                            out += linkStart.node
                            i = linkStart.next
                        }
                        else -> {
                            buf.append(c); i++
                        }
                    }
                }

                c == '<' -> {
                    val br = BR_TAG.find(text.substring(i))
                    if (br != null) {
                        flush()
                        out += MdInline.Break
                        i += br.value.length
                    } else {
                        buf.append(c); i++
                    }
                }

                c == '\n' -> {
                    flush()
                    out += MdInline.Break
                    i++
                }

                else -> {
                    buf.append(c)
                    i++
                }
            }
        }
        flush()
        return out
    }

    /** 解析结果：行内节点 + 下一个扫描位置 */
    private class LinkResult(val node: MdInline, val next: Int)

    /** 解析 `[label](href)` 与 `![alt](src)`；失败返回 null */
    private fun parseLink(text: String, start: Int): LinkResult? {
        val image = start + 1 < text.length && text[start] == '!' && text[start + 1] == '['
        val open = if (image) start + 1 else start
        if (open >= text.length || text[open] != '[') return null
        val closeBracket = text.indexOf(']', open + 1)
        if (closeBracket == -1) return null
        if (closeBracket + 1 >= text.length || text[closeBracket + 1] != '(') return null
        val closeParen = text.indexOf(')', closeBracket + 2)
        if (closeParen == -1) return null

        val label = text.substring(open + 1, closeBracket)
        val href = text.substring(closeBracket + 2, closeParen).trim().substringBefore(' ')
        if (href.isEmpty()) return null
        val node: MdInline = if (image) {
            // 图片暂以链接形式呈现，点击可在浏览器打开
            MdInline.Link(href, listOf(MdInline.Text(if (label.isBlank()) href else label)))
        } else {
            MdInline.Link(href, parseInline(label))
        }
        return LinkResult(node, closeParen + 1)
    }

    private fun runLength(text: String, from: Int, ch: Char): Int {
        var n = 0
        while (from + n < text.length && text[from + n] == ch) n++
        return n
    }

    /** 查找长度恰为 [len] 的反引号串，返回起始下标 */
    private fun findRun(text: String, from: Int, ch: Char, len: Int): Int {
        var i = from
        while (i < text.length) {
            if (text[i] == ch) {
                val n = runLength(text, i, ch)
                if (n == len) return i
                i += n
            } else i++
        }
        return -1
    }
}

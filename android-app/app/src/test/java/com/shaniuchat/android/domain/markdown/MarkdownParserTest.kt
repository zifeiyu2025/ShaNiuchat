package com.shaniuchat.android.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun `标题与段落`() {
        val blocks = MarkdownParser.parse("# 一级\n\n正文第一段\n第二行")
        assertEquals(2, blocks.size)
        val h = blocks[0] as MdBlock.Heading
        assertEquals(1, h.level)
        assertEquals("一级", (h.inlines.single() as MdInline.Text).text)

        // 段内换行保留为视觉换行（与 chat-demo 的 TextContent 一致）
        val p = blocks[1] as MdBlock.Paragraph
        assertTrue(p.inlines.any { it is MdInline.Break })
    }

    @Test
    fun `代码围栏保留内容并带语言`() {
        val md = "```bash\nSFC /SCANNOW\nDISM /Online\n```"
        val block = MarkdownParser.parse(md).single() as MdBlock.CodeBlock
        assertEquals("bash", block.info)
        assertEquals("SFC /SCANNOW\nDISM /Online", block.code)
    }

    @Test
    fun `未闭合的代码围栏按代码块渲染`() {
        // 流式输出时围栏还没闭合，仍应视为代码块而非段落
        val md = "```kotlin\nfun main() {"
        val block = MarkdownParser.parse(md).single() as MdBlock.CodeBlock
        assertEquals("kotlin", block.info)
        assertEquals("fun main() {", block.code)
    }

    @Test
    fun `代码块内的井号不被当作标题`() {
        val md = "```c\n#include <stdio.h>\n#define X 1\n```"
        val block = MarkdownParser.parse(md).single() as MdBlock.CodeBlock
        assertTrue(block.code.contains("#include"))
        assertTrue(block.code.contains("#define"))
    }

    @Test
    fun `无序列表与嵌套`() {
        val md = """
            - 第一项
            - 第二项
              - 子项 A
              - 子项 B
        """.trimIndent()
        val list = MarkdownParser.parse(md).single() as MdBlock.BulletList
        assertEquals(2, list.items.size)
        val nested = list.items[1].blocks.filterIsInstance<MdBlock.BulletList>().single()
        assertEquals(2, nested.items.size)
    }

    @Test
    fun `有序列表保留起始号`() {
        val md = "3. 三\n4. 四"
        val list = MarkdownParser.parse(md).single() as MdBlock.OrderedList
        assertEquals(3, list.start)
        assertEquals(2, list.items.size)
    }

    @Test
    fun `任务列表识别勾选状态`() {
        val md = "- [x] 已完成\n- [ ] 未完成"
        val list = MarkdownParser.parse(md).single() as MdBlock.BulletList
        assertEquals(true, list.items[0].task)
        assertEquals(false, list.items[1].task)
    }

    @Test
    fun `表格解析含对齐`() {
        val md = """
            | 模型 | 上下文 |
            |:---|---:|
            | flash | 1M |
            | pro | 384K |
        """.trimIndent()
        val t = MarkdownParser.parse(md).single() as MdBlock.Table
        assertEquals(2, t.header.size)
        assertEquals(MdAlign.Start, t.aligns[0])
        assertEquals(MdAlign.End, t.aligns[1])
        assertEquals(2, t.rows.size)
        assertEquals("flash", (t.rows[0][0].single() as MdInline.Text).text)
    }

    @Test
    fun `行内格式`() {
        val inlines = MarkdownParser.parseInline("**粗** 和 *斜* 和 `code` 和 [链接](https://a.b)")
        assertTrue(inlines.any { it is MdInline.Strong })
        assertTrue(inlines.any { it is MdInline.Emph })
        assertTrue(inlines.any { it is MdInline.Code })
        val link = inlines.filterIsInstance<MdInline.Link>().single()
        assertEquals("https://a.b", link.href)
    }

    @Test
    fun `引用角标`() {
        val inlines = MarkdownParser.parseInline("结论[citation:3]可信")
        val citation = inlines.filterIsInstance<MdInline.Citation>().single()
        assertEquals(3, citation.index)
    }

    @Test
    fun `引用块递归解析`() {
        val md = "> 引用第一行\n> 引用第二行"
        val quote = MarkdownParser.parse(md).single() as MdBlock.Quote
        assertTrue(quote.blocks.single() is MdBlock.Paragraph)
    }

    @Test
    fun `分割线与列表互不误判`() {
        assertEquals(MdBlock.Rule, MarkdownParser.parse("---").single())
        assertTrue(MarkdownParser.parse("- 项目").single() is MdBlock.BulletList)
    }

    @Test
    fun `公式块`() {
        val md = "$$\nE = mc^2\n$$"
        val math = MarkdownParser.parse(md).single() as MdBlock.Math
        assertEquals("E = mc^2", math.latex)
    }

    @Test
    fun `增量输入不崩溃`() {
        // 逐个字符喂入完整文档，任意前缀都必须能解析
        val full = "# 标题\n\n- 项目一\n- 项目二\n\n```py\nprint(1)\n```\n\n| a | b |\n|---|---|\n| 1 | 2 |"
        for (end in 1..full.length) {
            MarkdownParser.parse(full.substring(0, end))
        }
    }
}

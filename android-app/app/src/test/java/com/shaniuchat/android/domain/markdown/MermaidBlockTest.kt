package com.shaniuchat.android.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mermaid 代码块识别。
 *
 * 渲染本身在 WebView 里完成（无法做 JVM 单测），
 * 但「哪些代码块是 mermaid」是纯解析逻辑，必须有测试兜住：
 * 判定错了会导致普通代码块被误渲染成图。
 */
class MermaidBlockTest {

    private fun mermaidBlocks(source: String): List<MdBlock.CodeBlock> =
        MarkdownParser.parse(source).filterIsInstance<MdBlock.CodeBlock>()
            .filter { it.info.equals("mermaid", ignoreCase = true) }

    @Test
    fun `识别 mermaid 代码块`() {
        val blocks = mermaidBlocks(
            """
            下面是流程图：

            ```mermaid
            graph TD
              A[开始] --> B[结束]
            ```
            """.trimIndent(),
        )
        assertEquals(1, blocks.size)
        assertTrue(blocks[0].code.contains("graph TD"))
    }

    @Test
    fun `语言标识大小写不敏感`() {
        val blocks = mermaidBlocks(
            """
            ```MerMaid
            graph LR
              A --> B
            ```
            """.trimIndent(),
        )
        assertEquals(1, blocks.size)
    }

    @Test
    fun `普通代码块不算 mermaid`() {
        val blocks = MarkdownParser.parse(
            """
            ```kotlin
            val x = 1
            ```
            """.trimIndent(),
        ).filterIsInstance<MdBlock.CodeBlock>()

        assertEquals(1, blocks.size)
        assertEquals("kotlin", blocks[0].info)
    }

    @Test
    fun `语言标识带额外参数时仍能识别`() {
        // 解析器只取第一个词作为语言标识，与官方 chat-demo 行为一致
        val blocks = mermaidBlocks(
            """
            ```mermaid title="流程"
            graph TD
              A --> B
            ```
            """.trimIndent(),
        )
        assertEquals(1, blocks.size)
    }

    @Test
    fun `流式中未闭合的围栏仍按代码块处理`() {
        // 围栏未闭合时不能丢内容，否则流式期间图会闪退
        val blocks = mermaidBlocks(
            """
            ```mermaid
            graph TD
              A[开始] -->
            """.trimIndent(),
        )
        assertEquals(1, blocks.size)
        assertTrue(blocks[0].code.contains("A[开始]"))
    }

    @Test
    fun `多个 mermaid 块彼此独立`() {
        val blocks = mermaidBlocks(
            """
            ```mermaid
            graph TD
              A --> B
            ```

            中间是文字

            ```mermaid
            graph LR
              C --> D
            ```
            """.trimIndent(),
        )
        assertEquals(2, blocks.size)
        assertTrue(blocks[0].code.contains("A --> B"))
        assertTrue(blocks[1].code.contains("C --> D"))
    }
}

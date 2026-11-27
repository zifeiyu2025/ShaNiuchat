package com.shaniuchat.android.domain.stream

import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 续写资格判定。
 *
 * 判定错了有两种后果：
 * - 误判为可续写：请求体里会带上服务端无法回传的块，被服务端拒绝
 * - 误判为不可续写：用户看不到「继续生成」，回复被截断后接不上
 */
class ReplyContinueTest {

    private fun reply(
        status: ReplyStatus = ReplyStatus.DONE,
        stopReason: String? = null,
        prefix: Boolean = true,
        blocks: List<ReplyBlock> = listOf(ReplyBlock.Text("正文")),
    ) = AssistantMessage(
        id = "a1",
        parentId = "u1",
        createdAt = 0L,
        model = "deepseek-flash",
        status = status,
        stopReason = stopReason,
        prefix = prefix,
        blocks = blocks,
    )

    @Test
    fun `达到输出上限的回复可续写`() {
        assertTrue(
            ReplyAccumulator.canContinue(reply(stopReason = "max_tokens")),
        )
    }

    @Test
    fun `被用户停止的回复可续写`() {
        assertTrue(ReplyAccumulator.canContinue(reply(status = ReplyStatus.STOPPED)))
    }

    @Test
    fun `正常说完的回复不可续写`() {
        // 说完了就没有续写的必要，只有被截断或被停止时才需要接续
        assertFalse(ReplyAccumulator.canContinue(reply(stopReason = "end_turn")))
    }

    @Test
    fun `出错的回复不可续写`() {
        assertFalse(ReplyAccumulator.canContinue(reply(status = ReplyStatus.ERROR)))
    }

    @Test
    fun `流式中的回复不可续写`() {
        assertFalse(ReplyAccumulator.canContinue(reply(status = ReplyStatus.STREAMING)))
    }

    @Test
    fun `出现客户端工具调用后不可续写`() {
        assertFalse(ReplyAccumulator.canContinue(reply(prefix = false)))
    }

    @Test
    fun `被拒绝的回复不可续写`() {
        assertFalse(ReplyAccumulator.canContinue(reply(stopReason = "refusal")))
    }

    @Test
    fun `以工具调用结束的回复不可续写`() {
        assertFalse(ReplyAccumulator.canContinue(reply(stopReason = "tool_use")))
    }

    @Test
    fun `含服务端工具调用的轮次不可续写`() {
        val reply = reply(
            blocks = listOf(
                ReplyBlock.Text("正文"),
                ReplyBlock.ServerToolUse(id = "t1", kind = "search", name = "web_search"),
            ),
        )
        assertFalse(ReplyAccumulator.canContinue(reply))
    }

    @Test
    fun `含搜索结果的轮次不可续写`() {
        val reply = reply(
            blocks = listOf(
                ReplyBlock.Text("正文"),
                ReplyBlock.WebSearchResult(toolUseId = "t1", kind = "search"),
            ),
        )
        assertFalse(ReplyAccumulator.canContinue(reply))
    }

    @Test
    fun `含网页抓取结果的轮次不可续写`() {
        val reply = reply(
            blocks = listOf(
                ReplyBlock.Text("正文"),
                ReplyBlock.WebFetchResult(toolUseId = "t1", kind = "read_link", url = "https://x"),
            ),
        )
        assertFalse(ReplyAccumulator.canContinue(reply))
    }

    @Test
    fun `服务端模板提示不可作为续写前缀`() {
        val reply = reply(
            blocks = listOf(
                ReplyBlock.Text("正文"),
                ReplyBlock.Text("模板", isTemplate = true),
            ),
        )
        assertFalse(ReplyAccumulator.canContinue(reply))
    }

    @Test
    fun `思考块不影响续写资格`() {
        val reply = reply(
            stopReason = "max_tokens",
            blocks = listOf(
                ReplyBlock.Thinking(thinking = "想了一下", startedAt = 0L),
                ReplyBlock.Text("正文"),
            ),
        )
        assertTrue(ReplyAccumulator.canContinue(reply))
    }
}

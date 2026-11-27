package com.shaniuchat.android.domain.request

import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyStatus
import com.shaniuchat.android.domain.model.UserMessage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 续写时的请求体构造。
 *
 * 续写靠「请求末尾多出一条 assistant 消息」实现：服务端把它当作前缀继续生成。
 * 这条 assistant 的内容必须与本轮正文一致，否则续写会重复或截断正文。
 */
class RequestBuilderPrefixTest {

    private fun question(text: String = "问题") = UserMessage(
        id = "u1",
        parentId = null,
        createdAt = 0L,
        content = text,
    )

    private fun reply(text: String, prefix: Boolean = true) = AssistantMessage(
        id = "a1",
        parentId = "u1",
        createdAt = 0L,
        model = "deepseek-flash",
        status = ReplyStatus.DONE,
        prefix = prefix,
        blocks = listOf(ReplyBlock.Text(text)),
    )

    private fun roles(messages: List<JsonObject>): List<String> =
        messages.map { (it["role"] as JsonPrimitive).content }

    private fun lastAssistantText(message: JsonObject): String {
        val content = message["content"] as JsonArray
        val block = content.first() as JsonObject
        return (block["text"] as JsonPrimitive).content
    }

    @Test
    fun `不带续写时请求末尾是提问`() {
        val messages = RequestBuilder.buildMessages(
            history = emptyList(),
            question = question(),
        )
        assertEquals(listOf("user"), roles(messages))
    }

    @Test
    fun `续写时请求末尾追加本轮回复`() {
        val messages = RequestBuilder.buildMessages(
            history = emptyList(),
            question = question(),
            prefix = reply("已经说过的内容"),
        )
        assertEquals(listOf("user", "assistant"), roles(messages))
        assertEquals("已经说过的内容", lastAssistantText(messages.last()))
    }

    @Test
    fun `续写前缀为空时只重发原问题`() {
        // 服务端会拒绝空 prefill，所以没有有效正文时退化成重发问题
        val messages = RequestBuilder.buildMessages(
            history = emptyList(),
            question = question(),
            prefix = reply("   "),
        )
        assertEquals(listOf("user"), roles(messages))
    }

    @Test
    fun `不可续写的回复不会作为前缀`() {
        val messages = RequestBuilder.buildMessages(
            history = emptyList(),
            question = question(),
            prefix = reply("内容", prefix = false),
        )
        assertEquals(listOf("user"), roles(messages))
    }

    @Test
    fun `续写时思考块只在开启思考时回传`() {
        val withThinking = AssistantMessage(
            id = "a1",
            parentId = "u1",
            createdAt = 0L,
            model = "deepseek-flash",
            status = ReplyStatus.DONE,
            thinking = true,
            blocks = listOf(
                ReplyBlock.Thinking(thinking = "想一想", signature = "sig", startedAt = 0L),
                ReplyBlock.Text("正文"),
            ),
        )
        val messages = RequestBuilder.buildMessages(
            history = emptyList(),
            question = question(),
            prefix = withThinking,
            thinking = true,
        )
        val content = messages.last()["content"] as JsonArray
        assertTrue(content.any { (it as JsonObject)["type"] == JsonPrimitive("thinking") })
    }
}

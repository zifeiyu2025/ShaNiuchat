package com.shaniuchat.android.data.local

import com.shaniuchat.android.domain.model.Message
import kotlinx.serialization.json.Json

/**
 * 消息与 JSON 的互转。
 *
 * 用 `role` 作为多态判别字段，因此 payload 里会带 `"role":"user" | "assistant"`，
 * 与 MessageEntity 的 role 列同源。
 */
object MessageCodec {

    private val json = Json {
        classDiscriminator = "role"
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(message: Message): String = json.encodeToString(Message.serializer(), message)

    fun decode(payload: String): Message? =
        runCatching { json.decodeFromString(Message.serializer(), payload) }.getOrNull()
}

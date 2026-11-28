package com.shaniuchat.android.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ReplyStatus {
    STREAMING,
    DONE,
    STOPPED,
    ERROR,
}

/**
 * 请求上下文里对附件的引用。
 *
 * `localPath` 是原件在应用私有目录里的**相对路径**（相对 `filesDir`，如
 * `attachments/xxx.png`），归档导出时据此读出图片本体；`size` 是字节数。
 */
@Serializable
data class FileAttachmentRef(
    val id: String,
    val name: String,
    val serverId: String? = null,
    val isImage: Boolean = false,
    val localPath: String? = null,
    val size: Long = 0,
)

@Serializable
data class ReplyError(
    /** http / stream / network / interrupted / protocol / upload */
    val kind: String,
    val message: String = "",
)

/**
 * 会话消息。
 *
 * 用 parentId 构成树，配合 Session.rootMessageId 与各节点的 selectedChildId 表达分支。
 */
@Serializable
sealed interface Message {
    val id: String
    val parentId: String?
    val createdAt: Long
}

@Serializable
@SerialName("user")
data class UserMessage(
    override val id: String,
    override val parentId: String?,
    override val createdAt: Long,
    val content: String,
    val files: List<FileAttachmentRef> = emptyList(),
) : Message

@Serializable
@SerialName("assistant")
data class AssistantMessage(
    override val id: String,
    override val parentId: String?,
    override val createdAt: Long,
    val model: String,
    /** 本轮是否开启深度思考 */
    val thinking: Boolean = false,
    /** 本轮是否开启智能搜索 */
    val search: Boolean = false,
    val status: ReplyStatus = ReplyStatus.STREAMING,
    val blocks: List<ReplyBlock> = emptyList(),
    val stopReason: String? = null,
    val usage: Usage? = null,
    /** false 表示本轮不可作为续写前缀（如出现客户端工具调用） */
    val prefix: Boolean = true,
    val latestReminder: String? = null,
    val error: ReplyError? = null,
) : Message

package com.shaniuchat.android.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 附件。
 *
 * 原件复制到应用私有目录，`localPath` 记录相对路径；`serverId` 是 Files API 返回的
 * file_id，失效时清空并按退避重传。删除会话时按 id 统计剩余引用，为 0 才删本地文件。
 */
@Entity(
    tableName = "attachments",
    indices = [Index("messageId"), Index("serverId")],
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    /** 所属消息；null 表示仍在草稿区 */
    val messageId: String? = null,
    val localPath: String? = null,
    val serverId: String? = null,
    val name: String,
    val size: Long,
    val isImage: Boolean,
    val mimeType: String,
    val createdAt: Long,
)

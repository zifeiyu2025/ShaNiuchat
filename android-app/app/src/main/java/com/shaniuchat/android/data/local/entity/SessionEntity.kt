package com.shaniuchat.android.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 会话。
 *
 * 消息树不单独建选择表：`rootMessageId` 指向根消息，每个消息节点自己记
 * `selectedChildId`，沿链走即是当前可见路径——与 chat-demo 的 branches.ts 语义一致。
 */
@Entity(
    tableName = "sessions",
    indices = [Index("updatedAt")],
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** 根消息 id；null 表示空会话 */
    val rootMessageId: String? = null,
    val pinned: Boolean = false,
)

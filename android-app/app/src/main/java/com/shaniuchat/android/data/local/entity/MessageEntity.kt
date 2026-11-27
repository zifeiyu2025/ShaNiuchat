package com.shaniuchat.android.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 消息节点。
 *
 * `payload` 存 JSON：user 消息只有文本与附件引用；assistant 消息含内容块、
 * 思考、引用、停止原因、用量、错误等。块数少、整体重写的代价低于按块拆表，
 * 且能与归档 schema v3 直接互转。
 */
@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["sessionId", "sortIndex"]),
        Index(value = ["sessionId", "parentId"]),
    ],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    /** 父消息 id；null 表示该会话的根 */
    val parentId: String?,
    /** 当前激活的子节点；切换消息版本即改这里 */
    val selectedChildId: String?,
    /** user / assistant */
    val role: String,
    val createdAt: Long,
    /** 同会话内创建顺序，用于稳定排序 */
    val sortIndex: Int,
    val payload: String,
)

package com.shaniuchat.android.domain.model

import com.shaniuchat.android.data.local.entity.SessionEntity

/** 会话（领域模型，与 Room 实体解耦） */
data class Session(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
)

fun SessionEntity.toModel(): Session = Session(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pinned = pinned,
)

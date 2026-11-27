package com.shaniuchat.android.data.repo

import com.shaniuchat.android.data.local.ChatDatabase
import com.shaniuchat.android.data.local.MessageCodec
import com.shaniuchat.android.data.local.entity.MessageEntity
import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.model.UserMessage

/**
 * 消息读写。
 *
 * 可见路径从会话的 rootMessageId 起，沿每个节点的 selectedChildId 行走——
 * 与 chat-demo 的 branches.ts 语义一致，重新生成产生的兄弟节点不会混入当前路径。
 */
class MessageRepository(private val db: ChatDatabase) {

    private val messageDao = db.messageDao()
    private val sessionDao = db.sessionDao()

    /** 读取当前激活路径上的消息（按 sortIndex 升序） */
    suspend fun visiblePath(sessionId: String): List<Message> {
        val session = sessionDao.findById(sessionId) ?: return emptyList()
        val all = messageDao.listBySession(sessionId).associateBy { it.id }

        val result = mutableListOf<Message>()
        var currentId = session.rootMessageId
        var guard = 0
        while (currentId != null && guard++ < 10_000) {
            val entity = all[currentId] ?: break
            MessageCodec.decode(entity.payload)?.let(result::add)
            currentId = entity.selectedChildId
        }
        return result
    }

    /**
     * 追加一条消息并接到父节点之后；parentId 为 null 时成为会话根。
     * @return 落库后的 sortIndex
     */
    suspend fun append(sessionId: String, message: Message): Int {
        val sortIndex = messageDao.nextSortIndex(sessionId)
        val entity = MessageEntity(
            id = message.id,
            sessionId = sessionId,
            parentId = message.parentId,
            selectedChildId = null,
            role = if (message is UserMessage) "user" else "assistant",
            createdAt = message.createdAt,
            sortIndex = sortIndex,
            payload = MessageCodec.encode(message),
        )
        messageDao.appendChild(entity)
        if (message.parentId == null) {
            sessionDao.setRootMessage(sessionId, message.id, System.currentTimeMillis())
        }
        return sortIndex
    }

    /** 更新消息内容（流式增量落库） */
    suspend fun update(sessionId: String, message: Message) {
        val existing = messageDao.findById(message.id) ?: return
        messageDao.upsert(
            existing.copy(payload = MessageCodec.encode(message)),
        )
        sessionDao.touch(sessionId, System.currentTimeMillis())
    }

    /** 把某个父节点的激活子节点切到指定消息（切换版本 / 重新生成后指向新节点） */
    /** 某个父节点下的所有子节点 id（分支版本），按创建时间排序 */
    suspend fun siblings(parentId: String): List<String> =
        messageDao.listByParent(parentId).map { it.id }

    suspend fun selectChild(parentId: String, childId: String) {
        messageDao.setSelectedChild(parentId, childId)
    }

    /** 读取一条助手回复，用于重新生成时复制其思考/搜索开关 */
    suspend fun findAssistant(messageId: String): AssistantMessage? {
        val entity = messageDao.findById(messageId) ?: return null
        return MessageCodec.decode(entity.payload) as? AssistantMessage
    }
}

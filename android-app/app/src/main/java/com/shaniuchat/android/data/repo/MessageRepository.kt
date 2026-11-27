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

    /**
     * 把某个父节点的激活子节点切到指定消息（切换版本 / 重新生成后指向新节点）
     *
     * 父节点为 null 表示根层兄弟（编辑根提问产生的分支），
     * 此时切换的是会话的 rootMessageId。
     */
    /** 某个父节点下的所有子节点 id（分支版本），按创建时间排序 */
    suspend fun siblings(sessionId: String, parentId: String?): List<String> =
        if (parentId == null) {
            messageDao.listRoots(sessionId).map { it.id }
        } else {
            messageDao.listByParent(parentId).map { it.id }
        }

    suspend fun selectChild(sessionId: String, parentId: String?, childId: String) {
        if (parentId == null) {
            sessionDao.setRootMessage(sessionId, childId, System.currentTimeMillis())
        } else {
            messageDao.setSelectedChild(parentId, childId)
        }
    }

    /** 读取一条助手回复，用于重新生成时复制其思考/搜索开关 */
    suspend fun findAssistant(messageId: String): AssistantMessage? {
        val entity = messageDao.findById(messageId) ?: return null
        return MessageCodec.decode(entity.payload) as? AssistantMessage
    }

    /**
     * 以 messageId 为根的整棵子树 id（不含自身）。
     *
     * 子树 = 所有以它为祖先的消息，包含未被选中的兄弟分支：
     * 「修改提问」丢弃后续对话时，要把这一整棵都清掉，否则隐藏分支会残留脏数据。
     */
    suspend fun subtreeIds(sessionId: String, messageId: String): List<String> {
        val all = messageDao.listBySession(sessionId)
        val childrenByParent = all.groupBy { it.parentId }
        val result = mutableListOf<String>()
        val stack = ArrayDeque<String>()
        stack.addAll(childrenByParent[messageId].orEmpty().map { it.id })
        while (stack.isNotEmpty()) {
            val id = stack.removeLast()
            if (id in result) continue
            result += id
            stack.addAll(childrenByParent[id].orEmpty().map { it.id })
        }
        return result
    }

    /**
     * 就地改写一条用户提问的正文，并丢弃它之后的所有分支。
     *
     * 对应官方的「修改」：原消息保留（正文被替换），其后的回答与后续对话全部清除，
     * 之后以新正文重新发一轮。若要保留原分支，用 [append] 建兄弟节点即可。
     *
     * @return 被丢弃的消息 id
     */
    suspend fun replaceUserContent(
        sessionId: String,
        messageId: String,
        content: String,
    ): List<String> {
        val entity = messageDao.findById(messageId) ?: return emptyList()
        val message = MessageCodec.decode(entity.payload) as? UserMessage ?: return emptyList()
        messageDao.updatePayload(messageId, MessageCodec.encode(message.copy(content = content)))

        val descendants = subtreeIds(sessionId, messageId)
        if (descendants.isNotEmpty()) {
            messageDao.deleteByIds(descendants)
            messageDao.setSelectedChild(messageId, null)
        }
        return descendants
    }

    /** 丢弃一批消息（连同它们在父节点上的引用） */
    suspend fun removeMessages(sessionId: String, ids: List<String>) {
        if (ids.isEmpty()) return
        messageDao.deleteByIds(ids)
    }
}

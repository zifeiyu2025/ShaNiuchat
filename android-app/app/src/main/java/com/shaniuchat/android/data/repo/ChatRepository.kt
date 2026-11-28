package com.shaniuchat.android.data.repo

import androidx.room.withTransaction
import com.shaniuchat.android.data.local.ChatDatabase
import com.shaniuchat.android.data.local.entity.SessionEntity
import com.shaniuchat.android.domain.model.Session
import com.shaniuchat.android.domain.model.toModel
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(private val db: ChatDatabase) {

    private val sessionDao = db.sessionDao()
    private val messageDao = db.messageDao()

    fun observeSessions(): Flow<List<Session>> =
        sessionDao.observeAll().map { rows -> rows.map { it.toModel() } }

    suspend fun findSession(id: String): Session? = sessionDao.findById(id)?.toModel()

    /**
     * 新建会话。
     *
     * 标题留空由 UI 显示「新对话」——官方在首条消息后才生成标题，
     * 提前写死一个占位标题会让后续重命名逻辑难以判断「是否已自动命名」。
     */
    suspend fun createSession(now: Long = System.currentTimeMillis()): Session {
        val entity = SessionEntity(
            id = UUID.randomUUID().toString(),
            title = "",
            createdAt = now,
            updatedAt = now,
            rootMessageId = null,
            pinned = false,
        )
        sessionDao.upsert(entity)
        return entity.toModel()
    }

    suspend fun rename(id: String, title: String, now: Long = System.currentTimeMillis()) {
        sessionDao.rename(id, title.trim(), now)
    }

    suspend fun setPinned(id: String, pinned: Boolean) {
        sessionDao.setPinned(id, pinned)
    }

    suspend fun touch(id: String, now: Long = System.currentTimeMillis()) {
        sessionDao.touch(id, now)
    }

    /** 删除会话及其全部消息节点；附件原件清理在 P5 引入附件表后接入 */
    suspend fun delete(id: String) {
        db.withTransaction {
            messageDao.deleteBySession(id)
            sessionDao.delete(id)
        }
    }

    suspend fun deleteAll() {
        db.withTransaction {
            messageDao.deleteAll()
            sessionDao.deleteAll()
        }
    }

    /**
     * 清理空会话。
     *
     * 官方只有发过消息的对话才出现在侧栏；旧版本曾在新对话按钮上预建会话，
     * 启动时清掉这些没有任何消息的残留记录。
     */
    suspend fun deleteEmptySessions() {
        sessionDao.deleteEmpty()
    }
}

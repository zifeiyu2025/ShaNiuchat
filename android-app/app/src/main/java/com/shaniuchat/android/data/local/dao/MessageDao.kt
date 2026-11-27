package com.shaniuchat.android.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.shaniuchat.android.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY sortIndex ASC")
    fun observeBySession(sessionId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY sortIndex ASC")
    suspend fun listBySession(sessionId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun findById(id: String): MessageEntity?

    /** 同一父节点下的所有子节点，即一个分支的全部版本 */
    @Query("SELECT * FROM messages WHERE parentId = :parentId ORDER BY createdAt ASC")
    suspend fun listByParent(parentId: String): List<MessageEntity>

    /** 根层消息：parentId 为 null 的那些，编辑根提问会产生兄弟 */
    @Query("SELECT * FROM messages WHERE sessionId = :sessionId AND parentId IS NULL ORDER BY createdAt ASC")
    suspend fun listRoots(sessionId: String): List<MessageEntity>

    @Query("SELECT COALESCE(MAX(sortIndex), -1) + 1 FROM messages WHERE sessionId = :sessionId")
    suspend fun nextSortIndex(sessionId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Query("UPDATE messages SET selectedChildId = :childId WHERE id = :parentId")
    suspend fun setSelectedChild(parentId: String, childId: String?)

    @Query("UPDATE messages SET payload = :payload WHERE id = :id")
    suspend fun updatePayload(id: String, payload: String)

    @Query("DELETE FROM messages WHERE sessionId = :sessionId")
    suspend fun deleteBySession(sessionId: String)

    /** 删除指定的一批消息（编辑提问时用来丢弃旧的后续对话） */
    @Query("DELETE FROM messages WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()

    /** 追加一条分支并把它接为父节点的选中子节点 */
    @Transaction
    suspend fun appendChild(message: MessageEntity) {
        upsert(message)
        if (message.parentId != null) {
            setSelectedChild(message.parentId, message.id)
        }
    }
}

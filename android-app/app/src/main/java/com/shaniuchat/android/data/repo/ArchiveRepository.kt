package com.shaniuchat.android.data.repo

import androidx.room.withTransaction
import com.shaniuchat.android.data.archive.ArchiveIo
import com.shaniuchat.android.data.local.ChatDatabase
import com.shaniuchat.android.data.local.MessageCodec
import com.shaniuchat.android.data.local.entity.MessageEntity
import com.shaniuchat.android.data.local.entity.SessionEntity
import com.shaniuchat.android.domain.archive.ArchiveFormat
import com.shaniuchat.android.domain.archive.ArchiveIndexEntry
import com.shaniuchat.android.domain.archive.ArchiveMapper
import com.shaniuchat.android.domain.archive.ArchiveSession
import com.shaniuchat.android.domain.archive.toEpochMillis
import com.shaniuchat.android.domain.archive.toIso8601
import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.model.UserMessage
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * 会话归档的导出与导入。
 *
 * 导出产物是 `deepseek_data-*.zip`，结构与官方 `export_format_version = 3` 一致，
 * 因此导出的文件既能被本应用导入，也能被 chat-demo / 官方读取。
 */
class ArchiveRepository(
    private val db: ChatDatabase,
    /** 应用私有目录，图片原件读写用 */
    private val filesDir: File,
) {

    private val sessionDao = db.sessionDao()
    private val messageDao = db.messageDao()

    /** 附件原件目录（相对 filesDir） */
    private val attachmentDir = File(filesDir, "attachments")

    /**
     * 导出全部会话。
     *
     * @return 导出的会话数
     */
    suspend fun export(output: OutputStream): Int = db.withTransaction {
        val entities = sessionDao.listAll()
        val sessions = mutableListOf<ArchiveSession>()
        val index = mutableListOf<ArchiveIndexEntry>()
        // ZIP 条目名 → 图片字节
        val images = LinkedHashMap<String, ByteArray>()

        entities.forEach { entity ->
            val entities = messageDao.listBySession(entity.id)
            val messages = entities.mapNotNull { MessageCodec.decode(it.payload) }
            val mapped = ArchiveMapper.toArchiveMessages(messages) { file ->
                // 只有图片、且本地还有原件时才写本体，其余附件只留元数据
                if (!file.isImage) return@toArchiveMessages null
                val relative = file.localPath ?: return@toArchiveMessages null
                val bytes = readAttachment(relative) ?: return@toArchiveMessages null
                val path = ArchiveFormat.imagePath(entity.id, file.id, file.name)
                images[path] = bytes
                path
            }
            // 当前停留的位置 = 当前路径末端（根消息沿 selectedChildId 走到底）
            val byId = entities.associateBy { it.id }
            var tail = entity.rootMessageId
            while (tail != null) {
                val next = byId[tail]?.selectedChildId ?: break
                tail = next
            }
            val currentId = tail?.let { mapped.idMap[it] } ?: 0
            sessions += ArchiveSession(
                id = entity.id,
                title = entity.title.ifBlank { null },
                pinned = entity.pinned,
                current_message_id = currentId,
                inserted_at = entity.createdAt.toIso8601(),
                updated_at = entity.updatedAt.toIso8601(),
                messages = mapped.messages,
            )
            index += ArchiveIndexEntry(
                id = entity.id,
                title = entity.title.ifBlank { null },
                pinned = entity.pinned,
                message_count = mapped.messages.size,
                inserted_at = entity.createdAt.toIso8601(),
                updated_at = entity.updatedAt.toIso8601(),
            )
        }

        ArchiveIo.write(output, sessions, index, images = images)
        sessions.size
    }

    /** 读附件原件；不存在则返回 null */
    private fun readAttachment(relativePath: String): ByteArray? {
        val file = File(filesDir, relativePath)
        if (!file.isFile) return null
        return runCatching { file.readBytes() }.getOrNull()
    }

    /**
     * 导入归档。
     *
     * 会话 id 冲突时改用新 id；消息 id 一律重新生成，
     * 父子关系按 `parent_id` 重建，当前停留位置由 `current_message_id` 推导。
     *
     * @return 导入的会话数
     */
    suspend fun import(input: InputStream): Int {
        val archive = ArchiveIo.read(input)
        if (archive.sessions.isEmpty()) return 0

        // 图片原件先落盘，再把 export_path → 本地相对路径的映射交给映射层
        val localPaths = restoreImages(archive.images)

        var imported = 0
        db.withTransaction {
            archive.sessions.forEach { session ->
                val sessionId = session.id
                // 同 id 已存在时覆盖而不是新建，重复导入同一份归档才幂等
                if (sessionDao.findById(sessionId) != null) {
                    messageDao.deleteBySession(sessionId)
                    sessionDao.delete(sessionId)
                }
                val idMap = HashMap<Int, String>()
                val converted = ArchiveMapper.fromArchiveMessages(
                    archived = session.messages,
                    idMap = idMap,
                    newId = { UUID.randomUUID().toString() },
                    localPaths = localPaths,
                )

                // 归档 id → 内部 id 的完整映射在这里补齐（转换时父节点已先建立）
                converted.forEach { (archived, message) ->
                    idMap[archived.id] = message.id
                }

                val entities = converted.map { (archived, message) ->
                    MessageEntity(
                        id = message.id,
                        sessionId = sessionId,
                        parentId = message.parentId,
                        selectedChildId = null,
                        role = if (message is UserMessage) "user" else "assistant",
                        createdAt = message.createdAt,
                        sortIndex = archived.id,
                        payload = MessageCodec.encode(message),
                    )
                }
                messageDao.upsertAll(entities)

                // 由 current_message_id 反推每个祖先的 selectedChildId
                val currentInternalId = idMap[session.current_message_id]
                if (currentInternalId != null) {
                    val byId = entities.associateBy { it.id }
                    var cursor = byId[currentInternalId]
                    while (cursor != null) {
                        val parentId = cursor.parentId ?: break
                        val parent = byId[parentId] ?: break
                        messageDao.setSelectedChild(parent.id, cursor.id)
                        cursor = parent
                    }
                }

                // 没有被 current_message_id 覆盖到的父节点，选第一个子节点作为默认，
                // 否则导入后消息树只有根节点，看不到后续回复
                val byId = entities.associateBy { it.id }
                entities.groupBy { it.parentId }.forEach { (parentId, children) ->
                    if (parentId == null) return@forEach
                    val parent = byId[parentId] ?: return@forEach
                    if (parent.selectedChildId != null) return@forEach
                    val child = children.minByOrNull { it.sortIndex } ?: return@forEach
                    messageDao.setSelectedChild(parentId, child.id)
                }

                sessionDao.upsert(
                    SessionEntity(
                        id = sessionId,
                        title = session.title.orEmpty(),
                        createdAt = session.inserted_at.toEpochMillis(),
                        updatedAt = session.updated_at.toEpochMillis(),
                        rootMessageId = entities.firstOrNull { it.parentId == null }?.id,
                        pinned = session.pinned,
                    ),
                )
                imported++
            }
        }
        return imported
    }

    /**
     * 把归档里的图片原件写回应用私有目录。
     *
     * @return ZIP 条目名 → 本地相对路径
     */
    private fun restoreImages(images: Map<String, ByteArray>): Map<String, String> {
        if (images.isEmpty()) return emptyMap()
        attachmentDir.mkdirs()
        val out = HashMap<String, String>()
        images.forEach { (path, bytes) ->
            val parsed = ArchiveFormat.parseImagePath(path) ?: return@forEach
            val (sessionId, fileName) = parsed
            // 文件名形如 {附件 id}_{原始名}，取原始名作为落盘名
            val originalName = fileName.substringAfter('_', fileName)
            val safeName = originalName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(attachmentDir, "${sessionId.take(8)}-$safeName")
            val written = runCatching {
                target.writeBytes(bytes)
                true
            }.getOrDefault(false)
            if (written) {
                out[path] = "attachments${File.separator}${target.name}"
            }
        }
        return out
    }

    /** 消息树的当前路径（导入后用于校验） */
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

    /** 取归档里某个会话的 assistant 模型名（导出时保留，导入后无法还原则为空） */
    fun modelOf(message: Message): String? = (message as? AssistantMessage)?.model
}

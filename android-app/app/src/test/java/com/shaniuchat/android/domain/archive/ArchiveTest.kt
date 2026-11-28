package com.shaniuchat.android.domain.archive

import com.shaniuchat.android.data.archive.ArchiveError
import com.shaniuchat.android.data.archive.ArchiveException
import com.shaniuchat.android.data.archive.ArchiveIo
import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.FileAttachmentRef
import com.shaniuchat.android.domain.model.ReplyBlock
import com.shaniuchat.android.domain.model.ReplyStatus
import com.shaniuchat.android.domain.model.Usage
import com.shaniuchat.android.domain.model.UserMessage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 归档格式的导出/导入往返。
 *
 * 格式与官方 `export_format_version = 3` 对齐，因此这里同时验证了
 * 「我们写出的 zip 能被官方读」所需的关键字段。
 */
class ArchiveTest {

    private companion object {
        const val IMAGE_PATH = "chat_sessions/session-1_files/f1_photo.png"
        val IMAGE_BYTES = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
    }

    private fun sampleMessages(): List<com.shaniuchat.android.domain.model.Message> = listOf(
        UserMessage(
            id = "u1",
            parentId = null,
            createdAt = 1_700_000_000_000,
            content = "今天天气怎么样？",
            files = listOf(
                FileAttachmentRef(id = "f1", name = "photo.png", isImage = true),
            ),
        ),
        AssistantMessage(
            id = "a1",
            parentId = "u1",
            createdAt = 1_700_000_001_000,
            model = "deepseek-chat",
            thinking = true,
            search = true,
            status = ReplyStatus.DONE,
            blocks = listOf(
                ReplyBlock.Thinking(
                    thinking = "用户想知道天气",
                    startedAt = 1_700_000_001_000,
                    endedAt = 1_700_000_003_000,
                ),
                ReplyBlock.Text("今天晴，25℃。"),
                ReplyBlock.Text("[模板] 内容由 AI 生成", isTemplate = true),
            ),
            usage = Usage(inputTokens = 10, outputTokens = 20),
        ),
        // 分支：同一条提问下的另一个回答
        AssistantMessage(
            id = "a2",
            parentId = "u1",
            createdAt = 1_700_000_005_000,
            model = "deepseek-chat",
            status = ReplyStatus.STOPPED,
            blocks = listOf(ReplyBlock.Text("今天多云。")),
        ),
    )

    @Test
    fun manifestDeclaresVersionThree() {
        val bytes = exportZip(sampleMessages())
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        assertTrue(archive.sessions.isNotEmpty())
    }

    @Test
    fun zipStartsWithManifest() {
        val bytes = exportZip(sampleMessages())
        val zip = java.util.zip.ZipInputStream(ByteArrayInputStream(bytes))
        val first = zip.nextEntry
        assertEquals(ArchiveFormat.MANIFEST_PATH, first?.name)
    }

    @Test
    fun exportKeepsParentRelation() {
        val bytes = exportZip(sampleMessages())
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        val session = archive.sessions.first()
        assertEquals(3, session.messages.size)
        // 第一条是根，parent_id 为 null 且显式存在
        val root = session.messages.first { it.id == 1 }
        assertNull(root.parent_id)
        assertEquals(ArchiveMapper.ROLE_USER, root.role)
        assertEquals("今天天气怎么样？", (root.fragments[1] as ArchiveFragment.Request).content)
    }

    @Test
    fun exportKeepsBranchSiblings() {
        val bytes = exportZip(sampleMessages())
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        val session = archive.sessions.first()
        val assistants = session.messages.filter { it.role == ArchiveMapper.ROLE_ASSISTANT }
        assertEquals(2, assistants.size)
        // 两个回答挂在同一条提问下
        assertTrue(assistants.all { it.parent_id == 1 })
    }

    @Test
    fun exportMapsBlocksToFragments() {
        val bytes = exportZip(sampleMessages())
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        val reply = archive.sessions.first().messages.first { it.role == ArchiveMapper.ROLE_ASSISTANT }
        val types = reply.fragments.map { it::class.simpleName }
        assertTrue(types.contains("Think"))
        assertTrue(types.contains("Response"))
        assertTrue(types.contains("TemplateResponse"))
        val think = reply.fragments.filterIsInstance<ArchiveFragment.Think>().first()
        assertEquals(2, think.elapsed_secs)
    }

    @Test
    fun exportWritesIndexEntry() {
        val bytes = exportZip(sampleMessages())
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        assertEquals(1, archive.index.size)
        assertEquals(3, archive.index.first().message_count)
    }

    @Test
    fun importRebuildsMessages() {
        val bytes = exportZip(sampleMessages())
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        val session = archive.sessions.first()

        val idMap = HashMap<Int, String>()
        val converted = ArchiveMapper.fromArchiveMessages(
            archived = session.messages,
            idMap = idMap,
            newId = { "new-${idMap.size}" },
        )
        assertEquals(3, converted.size)

        val user = converted.first().second as UserMessage
        assertEquals("今天天气怎么样？", user.content)
        assertEquals(1, user.files.size)
        assertTrue(user.files.first().isImage)

        val reply = converted[1].second as AssistantMessage
        assertTrue(reply.thinking)
        assertTrue(reply.search)
        assertEquals(ReplyStatus.DONE, reply.status)
        // 父节点在转换后要指向新的内部 id
        assertNotNull(reply.parentId)
        assertEquals(user.id, reply.parentId)
    }

    @Test
    fun importPreservesBranchParent() {
        val bytes = exportZip(sampleMessages())
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        val session = archive.sessions.first()
        val converted = ArchiveMapper.fromArchiveMessages(
            archived = session.messages,
            idMap = HashMap(),
            newId = { "id-${System.nanoTime()}" },
        )
        val branches = converted.filter { it.second is AssistantMessage }
        assertEquals(2, branches.size)
        // 两个分支的父节点相同
        assertEquals(branches[0].second.parentId, branches[1].second.parentId)
    }

    @Test
    fun importRejectsWrongVersion() {
        val broken = exportZip(sampleMessages(), manifest = ArchiveManifest(2))
        val error = runCatching { ArchiveIo.read(ByteArrayInputStream(broken)) }.exceptionOrNull()
        assertTrue(error is ArchiveException)
        assertEquals(ArchiveError.INVALID_VERSION, (error as ArchiveException).error)
    }

    @Test
    fun importRejectsNonArchive() {
        val error = runCatching {
            ArchiveIo.read(ByteArrayInputStream("not a zip".toByteArray()))
        }.exceptionOrNull()
        assertTrue(error is ArchiveException)
    }

    @Test
    fun iso8601RoundTrips() {
        val millis = 1_700_000_000_123
        val text = millis.toIso8601()
        assertTrue(text.endsWith("Z"))
        assertEquals(24, text.length)
        assertEquals(millis / 1000, text.toEpochMillis() / 1000)
    }

    // ------------------------------------------------------------------ 图片本体

    @Test
    fun exportWritesImageBody() {
        val bytes = exportZip(sampleMessages(), images = mapOf(IMAGE_PATH to IMAGE_BYTES))
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        assertEquals(1, archive.images.size)
        assertArrayEquals(IMAGE_BYTES, archive.images[IMAGE_PATH])
    }

    @Test
    fun exportSetsExportPathOnImageEntry() {
        val bytes = exportZip(sampleMessages(), images = mapOf(IMAGE_PATH to IMAGE_BYTES))
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        val user = archive.sessions.first().messages.first { it.role == ArchiveMapper.ROLE_USER }
        val file = user.fragments.filterIsInstance<ArchiveFragment.File>().first().files.first()
        assertEquals(IMAGE_PATH, file.export_path)
        assertTrue(file.is_image)
    }

    @Test
    fun imagePathFollowsOfficialLayout() {
        val path = ArchiveFormat.imagePath("sess-1", "file-1", "photo.png")
        assertEquals("chat_sessions/sess-1_files/file-1_photo.png", path)
    }

    @Test
    fun imagePathSanitizesSeparators() {
        val path = ArchiveFormat.imagePath("sess-1", "f1", "a/b\\c.png")
        assertEquals("chat_sessions/sess-1_files/f1_a_b_c.png", path)
    }

    @Test
    fun imagePathIsParsed() {
        val parsed = ArchiveFormat.parseImagePath("chat_sessions/sess-1_files/f1_photo.png")
        assertEquals("sess-1", parsed?.first)
        assertEquals("f1_photo.png", parsed?.second)
        assertNull(ArchiveFormat.parseImagePath("chat_sessions/sess-1.json"))
    }

    @Test
    fun importRestoresLocalPathFromExportPath() {
        val bytes = exportZip(sampleMessages(), images = mapOf(IMAGE_PATH to IMAGE_BYTES))
        val archive = ArchiveIo.read(ByteArrayInputStream(bytes))
        val session = archive.sessions.first()
        val converted = ArchiveMapper.fromArchiveMessages(
            archived = session.messages,
            idMap = HashMap(),
            newId = { "id-${System.nanoTime()}" },
            localPaths = mapOf(IMAGE_PATH to "attachments/restored.png"),
        )
        val user = converted.first().second as UserMessage
        assertEquals("attachments/restored.png", user.files.first().localPath)
    }

    @Test
    fun imagesAreWrittenAfterIndex() {
        val bytes = exportZip(sampleMessages(), images = mapOf(IMAGE_PATH to IMAGE_BYTES))
        val names = mutableListOf<String>()
        java.util.zip.ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                names += entry.name
                entry = zip.nextEntry
            }
        }
        assertEquals(ArchiveFormat.MANIFEST_PATH, names.first())
        assertEquals(ArchiveFormat.INDEX_PATH, names[names.size - 2])
        // 图片必须排在最后（官方与 chat-demo 的读取顺序依赖这一点）
        assertEquals(IMAGE_PATH, names.last())
    }

    @Test
    fun sessionPathIsParsed() {
        assertEquals("abc", ArchiveFormat.parseSessionPath("chat_sessions/abc.json"))
        assertNull(ArchiveFormat.parseSessionPath("chat_sessions/abc_files/x.png"))
        assertNull(ArchiveFormat.parseSessionPath("manifest.json"))
    }

    // ------------------------------------------------------------------ 辅助

    private fun exportZip(
        messages: List<com.shaniuchat.android.domain.model.Message>,
        manifest: ArchiveManifest = ArchiveManifest(),
        images: Map<String, ByteArray> = emptyMap(),
    ): ByteArray {
        // 模拟导出侧：图片附件能解析出 ZIP 条目名
        val mapped = ArchiveMapper.toArchiveMessages(messages) { file ->
            if (file.id == "f1") IMAGE_PATH else null
        }
        val session = ArchiveSession(
            id = "session-1",
            title = "测试会话",
            pinned = true,
            current_message_id = 2,
            inserted_at = 1_700_000_000_000L.toIso8601(),
            updated_at = 1_700_000_005_000L.toIso8601(),
            messages = mapped.messages,
        )
        val index = listOf(
            ArchiveIndexEntry(
                id = session.id,
                title = session.title,
                pinned = session.pinned,
                message_count = session.messages.size,
                inserted_at = session.inserted_at,
                updated_at = session.updated_at,
            ),
        )
        val out = ByteArrayOutputStream()
        ArchiveIo.write(out, listOf(session), index, manifest, images)
        return out.toByteArray()
    }
}

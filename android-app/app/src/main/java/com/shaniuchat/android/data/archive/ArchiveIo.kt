package com.shaniuchat.android.data.archive

import com.shaniuchat.android.domain.archive.ArchiveFormat
import com.shaniuchat.android.domain.archive.ArchiveIndexEntry
import com.shaniuchat.android.domain.archive.ArchiveManifest
import com.shaniuchat.android.domain.archive.ArchiveSession
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json

/**
 * 归档 ZIP 的读写。
 *
 * 写入顺序与官方一致：manifest → 全部会话 JSON → index → 图片。
 */
object ArchiveIo {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        // 官方 schema 里可空字段是显式 null，不能省略（parent_id / title 等）
        explicitNulls = true
    }

    /** 写出一个归档 ZIP */
    fun write(
        output: OutputStream,
        sessions: List<ArchiveSession>,
        index: List<ArchiveIndexEntry>,
        manifest: ArchiveManifest = ArchiveManifest(),
        /**
         * 图片原件。
         *
         * 键是 ZIP 条目名（`chat_sessions/{id}_files/…`），值是字节内容。
         * 官方与 chat-demo 都要求图片位于全部会话 JSON 与 index 之后。
         */
        images: Map<String, ByteArray> = emptyMap(),
    ) {
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(ArchiveFormat.MANIFEST_PATH))
            zip.write(json.encodeToString(ArchiveManifest.serializer(), manifest).toByteArray())
            zip.closeEntry()

            sessions.forEach { session ->
                zip.putNextEntry(ZipEntry(ArchiveFormat.sessionPath(session.id)))
                zip.write(json.encodeToString(ArchiveSession.serializer(), session).toByteArray())
                zip.closeEntry()
            }

            zip.putNextEntry(ZipEntry(ArchiveFormat.INDEX_PATH))
            zip.write(json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ArchiveIndexEntry.serializer()), index).toByteArray())
            zip.closeEntry()

            images.forEach { (path, bytes) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    /** 读取并校验归档内容 */
    fun read(input: InputStream): Archive {
        var manifestChecked = false
        val sessions = mutableListOf<ArchiveSession>()
        var index: List<ArchiveIndexEntry> = emptyList()
        // 图片条目名 → 字节内容
        val images = LinkedHashMap<String, ByteArray>()

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val path = entry.name
                if (!manifestChecked) {
                    // 首个条目必须是 manifest
                    if (path != ArchiveFormat.MANIFEST_PATH) {
                        throw ArchiveException(ArchiveError.UNRECOGNIZED)
                    }
                    val manifest = runCatching {
                        json.decodeFromString(ArchiveManifest.serializer(), readEntryText(zip))
                    }.getOrElse { throw ArchiveException(ArchiveError.INVALID_JSON) }
                    if (manifest.export_format_version != ArchiveFormat.EXPORT_FORMAT_VERSION) {
                        throw ArchiveException(ArchiveError.INVALID_VERSION)
                    }
                    manifestChecked = true
                } else if (path == ArchiveFormat.INDEX_PATH) {
                    index = runCatching {
                        json.decodeFromString(
                            kotlinx.serialization.builtins.ListSerializer(ArchiveIndexEntry.serializer()),
                            readEntryText(zip),
                        )
                    }.getOrElse { throw ArchiveException(ArchiveError.INVALID_JSON) }
                } else if (ArchiveFormat.parseImagePath(path) != null) {
                    // 图片原件：原样保留，导入时写回应用私有目录
                    images[path] = readEntryBytes(zip)
                } else {
                    ArchiveFormat.parseSessionPath(path)?.let { sessionId ->
                        val session = runCatching {
                            json.decodeFromString(ArchiveSession.serializer(), readEntryText(zip))
                        }.getOrElse { throw ArchiveException(ArchiveError.INVALID_JSON) }
                        sessions += if (session.id.isBlank()) session.copy(id = sessionId) else session
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (!manifestChecked) throw ArchiveException(ArchiveError.UNRECOGNIZED)
        return Archive(sessions, index, images)
    }

    /** 读出当前条目��文本 */
    private fun readEntryText(zip: ZipInputStream): String {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        while (true) {
            val read = zip.read(chunk)
            if (read <= 0) break
            buffer.write(chunk, 0, read)
        }
        return buffer.toString(Charsets.UTF_8.name())
    }

    /** 读出当前条目的字节 */
    private fun readEntryBytes(zip: ZipInputStream): ByteArray {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        while (true) {
            val read = zip.read(chunk)
            if (read <= 0) break
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    /** 读出整个 ZIP 的字节 */
    fun readBytes(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        BufferedInputStream(input).use { it.copyTo(out) }
        return out.toByteArray()
    }
}

/** 归档内容 */
data class Archive(
    val sessions: List<ArchiveSession>,
    val index: List<ArchiveIndexEntry>,
    /** 图片条目名 → 字节内容 */
    val images: Map<String, ByteArray> = emptyMap(),
)

enum class ArchiveError {
    /** 不是归档文件 / 首个条目不是 manifest */
    UNRECOGNIZED,

    /** JSON 解析失败 */
    INVALID_JSON,

    /** 格式版本不匹配 */
    INVALID_VERSION,

    /** 没有可导入的会话 */
    EMPTY,
}

class ArchiveException(val error: ArchiveError) : Exception(error.name)

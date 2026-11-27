package com.shaniuchat.android.feature.chat

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.data.remote.ApiFailure
import com.shaniuchat.android.data.remote.StreamEvent
import com.shaniuchat.android.data.remote.TtsApi
import com.shaniuchat.android.domain.model.AssistantMessage
import com.shaniuchat.android.domain.model.FileAttachmentRef
import com.shaniuchat.android.domain.model.Message
import com.shaniuchat.android.domain.model.ReplyError
import com.shaniuchat.android.domain.model.ReplyStatus
import com.shaniuchat.android.domain.model.UserMessage
import com.shaniuchat.android.domain.request.RequestBuilder
import com.shaniuchat.android.domain.stream.ReplyAccumulator
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 对话编排。
 *
 * 流程对照 chat-demo 的 streamReply：
 * 追加提问与空的助手回复 → 边收边合并 → 结束/停止/出错时统一 settle 并落库。
 * 流式过程中的 UI 刷新做 80ms 节流，避免每个 token 都触发整棵树重组。
 */
class ChatViewModel : ViewModel() {

    private val chatRepo = AppGraph.chatRepository
    private val msgRepo = AppGraph.messageRepository
    private val api = AppGraph.anthropicApi
    private val settings = AppGraph.settingsStore

    var sessionId by mutableStateOf<String?>(null)
        private set

    var messages by mutableStateOf<List<Message>>(emptyList())
        private set

    var streaming by mutableStateOf(false)
        private set

    /** 当前会话标题，用于判断是否需要自动命名 */
    var sessionTitle by mutableStateOf("")
        private set

    var thinkingEnabled by mutableStateOf(false)
    var searchEnabled by mutableStateOf(false)

    var input by mutableStateOf("")

    var failure by mutableStateOf<ApiFailure?>(null)
        private set

    /** 正在朗读的回复 id，非空表示朗读中 */
    var speakingMessageId by mutableStateOf<String?>(null)
        private set

    /** 输入区待发送的附件 */
    var draftFiles by mutableStateOf<List<DraftFile>>(emptyList())
        private set

    /** 分支版本：父节点 id → 其全部子节点 id（按创建时间） */
    var branchMap by mutableStateOf<Map<String, List<String>>>(emptyMap())
        private set

    /** 编辑中的提问；非空表示输入框处于编辑态 */
    var editTarget by mutableStateOf<EditTarget?>(null)
        private set

    /** 点赞/点踩：消息 id → 1 赞、-1 踩，未出现的表示未评价 */
    var reactions by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    private var job: Job? = null
    private var ttsJob: Job? = null
    private var audioTrack: AudioTrack? = null

    fun open(id: String) {
        if (sessionId == id) return
        sessionId = id
        failure = null
        reload()
    }

    fun reload() {
        val id = sessionId ?: return
        viewModelScope.launch {
            val visible = msgRepo.visiblePath(id)
            messages = visible
            sessionTitle = chatRepo.findSession(id)?.title.orEmpty()
            // 分支版本需要查库：未激活的兄弟节点不在可见路径里
            // 根层（parentId 为 null）的兄弟用空串作 key
            branchMap = visible.map { message ->
                val parent = message.parentId
                (parent ?: "") to msgRepo.siblings(id, parent)
            }.toMap()
        }
    }

    fun clearFailure() {
        failure = null
    }

    fun stop() {
        job?.cancel()
    }

    /**
     * 朗读回复。再次点击同一条则停止。
     *
     * 服务端返回裸 PCM（24kHz / 单声道 / 16bit），边收边播，避免整段下载完才开始出声。
     */
    fun speak(message: AssistantMessage) {
        if (speakingMessageId == message.id) {
            stopSpeaking()
            return
        }
        stopSpeaking()

        val text = ReplyAccumulator.textOf(message)
        if (text.isBlank()) return

        ttsJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val apiKey = settings.readApiKey()
                if (apiKey.isNullOrBlank()) return@launch
                speakingMessageId = message.id

                val source = AppGraph.ttsApi.openStream(apiKey, text)
                source.use { input ->
                    val minBuffer = AudioTrack.getMinBufferSize(
                        TtsApi.SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                    )
                    val bufferSize = maxOf(minBuffer, 8192)
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(TtsApi.SAMPLE_RATE)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(bufferSize)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    audioTrack = track
                    track.play()

                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (track.write(buffer, 0, read) < 0) break
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ChatVM", "TTS failed", e)
            } finally {
                audioTrack?.stop()
                audioTrack?.release()
                audioTrack = null
                speakingMessageId = null
            }
        }
    }

    fun stopSpeaking() {
        ttsJob?.cancel()
        ttsJob = null
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
        speakingMessageId = null
    }

    /**
     * 追加附件：立即复制到私有目录并开始上传。
     *
     * 上传成功后拿到 file_id，随下一条消息一起发出；
     * 未完成的附件不会阻塞发送，但也不会被带进请求体。
     */
    fun attachFile(context: Context, uri: Uri) {
        if (draftFiles.size >= MAX_FILES) return
        val resolver = context.contentResolver
        val meta = queryFileMeta(resolver, uri) ?: return
        if (meta.size > MAX_FILE_SIZE) {
            draftFiles = draftFiles + DraftFile(
                id = UUID.randomUUID().toString(),
                name = meta.name,
                size = meta.size,
                isImage = meta.isImage,
                mimeType = meta.mime,
                localPath = "",
                error = "too_large",
            )
            return
        }

        val id = UUID.randomUUID().toString()
        draftFiles = draftFiles + DraftFile(
            id = id,
            name = meta.name,
            size = meta.size,
            isImage = meta.isImage,
            mimeType = meta.mime,
            localPath = "",
            uploading = true,
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val apiKey = settings.readApiKey().orEmpty()
                if (apiKey.isBlank()) throw IllegalStateException("no_api_key")

                val dir = File(context.filesDir, "attachments").apply { mkdirs() }
                val dest = File(dir, "$id-${meta.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}")
                resolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "cannot open $uri" }
                    dest.outputStream().use { output -> input.copyTo(output) }
                }

                val serverId = AppGraph.filesApi.upload(apiKey, dest, meta.mime, meta.isImage)
                withContext(Dispatchers.Main) {
                    draftFiles = draftFiles.map {
                        if (it.id == id) it.copy(localPath = dest.absolutePath, serverId = serverId, uploading = false)
                        else it
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ChatVM", "upload failed", e)
                withContext(Dispatchers.Main) {
                    draftFiles = draftFiles.map {
                        if (it.id == id) it.copy(uploading = false, error = e.message ?: "upload_failed")
                        else it
                    }
                }
            }
        }
    }

    fun removeDraftFile(id: String) {
        draftFiles = draftFiles.filterNot { it.id == id }
    }

    /** 切换分支：把父节点的激活子节点指向目标回复；根层切换的是会话根消息 */
    fun selectBranch(parentId: String?, childId: String) {
        val sid = sessionId ?: return
        viewModelScope.launch {
            msgRepo.selectChild(sid, parentId, childId)
            reload()
        }
    }

    /** 点赞/点踩，重复点击同向则取消评价 */
    fun react(messageId: String, delta: Int) {
        val current = reactions[messageId] ?: 0
        reactions = reactions + (messageId to if (current == delta) 0 else delta)
    }

    fun send() {
        // 编辑态下发送的是「改写后的提问」，走编辑流程而不是新开一轮
        if (editTarget != null) {
            submitEdit()
            return
        }
        val sid = sessionId ?: return
        val text = input.trim()
        if (text.isEmpty() || streaming) return

        input = ""
        failure = null

        val historyBefore = messages
        val now = System.currentTimeMillis()
        val files = draftFiles
            .filter { it.serverId != null }
            .map { FileAttachmentRef(id = it.id, name = it.name, serverId = it.serverId, isImage = it.isImage) }
        draftFiles = emptyList()

        val user = UserMessage(
            id = UUID.randomUUID().toString(),
            parentId = historyBefore.lastOrNull()?.id,
            createdAt = now,
            content = text,
            files = files,
        )
        val reply = AssistantMessage(
            id = UUID.randomUUID().toString(),
            parentId = user.id,
            createdAt = now,
            model = RequestBuilder.MODEL,
            thinking = thinkingEnabled,
            search = searchEnabled,
            status = ReplyStatus.STREAMING,
        )

        job = viewModelScope.launch {
            msgRepo.append(sid, user)
            msgRepo.append(sid, reply)
            messages = historyBefore + user + reply
            runStream(sid, historyBefore, user, reply)
        }
    }

    /** 重新生成：在同一提问下新建兄弟回复，并把它切为激活子节点 */
    fun regenerate(assistantMessageId: String) {
        val sid = sessionId ?: return
        if (streaming) return

        val current = messages
        val target = current.firstOrNull { it.id == assistantMessageId } as? AssistantMessage ?: return
        val question = current.firstOrNull { it.id == target.parentId } as? UserMessage ?: return
        val historyBefore = current.takeWhile { it.id != question.id }

        failure = null
        val reply = AssistantMessage(
            id = UUID.randomUUID().toString(),
            parentId = question.id,
            createdAt = System.currentTimeMillis(),
            model = target.model,
            thinking = target.thinking,
            search = target.search,
            status = ReplyStatus.STREAMING,
        )

        job = viewModelScope.launch {
            msgRepo.append(sid, reply)
            // 库里旧的兄弟节点仍在，但激活路径已指向新节点
            messages = historyBefore + question + reply
            // 新增了一个分支版本，需要刷新分支列表
            branchMap = branchMap + (question.id to msgRepo.siblings(sid, question.id))
            runStream(sid, historyBefore, question, reply)
        }
    }

    /**
     * 进入编辑态：把提问正文载入输入框，等待用户改写。
     *
     * 官方 App 的「修改」不是在消息旁就地编辑，而是把正文搬到输入框里改
     * （输入框上方会浮出一条「修改」提示）。
     */
    fun startEdit(message: UserMessage, mode: EditMode) {
        if (streaming) return
        editTarget = EditTarget(message.id, mode, message.content)
        input = message.content
    }

    /** 放弃编辑，输入框恢复为空 */
    fun cancelEdit() {
        if (editTarget == null) return
        editTarget = null
        input = ""
    }

    /**
     * 提交编辑：以新正文重新发一轮。
     *
     * - REPLACE：原提问就地改写，其后的回答与后续对话全部丢弃
     * - BRANCH：原提问保留，新提问作为同一父节点下的兄弟分支，原对话仍可切回
     */
    fun submitEdit() {
        val sid = sessionId ?: return
        val target = editTarget ?: return
        if (streaming) return
        val text = input.trim()
        if (text.isEmpty()) return

        val current = messages
        val index = current.indexOfFirst { it.id == target.messageId }
        val original = current.getOrNull(index) as? UserMessage
        if (original == null) {
            editTarget = null
            input = ""
            return
        }

        input = ""
        editTarget = null
        failure = null

        job = viewModelScope.launch {
            when (target.mode) {
                EditMode.REPLACE -> {
                    msgRepo.replaceUserContent(sid, original.id, text)
                    val question = original.copy(content = text)
                    val reply = newReply(question.id)
                    msgRepo.append(sid, reply)
                    val historyBefore = current.take(index)
                    val visible = historyBefore + question + reply
                    messages = visible
                    branchMap = awaitBranchMap(sid, visible)
                    runStream(sid, historyBefore, question, reply)
                }

                EditMode.BRANCH -> {
                    val question = UserMessage(
                        id = UUID.randomUUID().toString(),
                        parentId = original.parentId,
                        createdAt = System.currentTimeMillis(),
                        content = text,
                        files = original.files,
                    )
                    val reply = newReply(question.id)
                    msgRepo.append(sid, question)
                    msgRepo.append(sid, reply)
                    // 历史里保留原提问：它缺少配对的回答，不会进入请求上下文
                    val historyBefore = current.take(index + 1)
                    val visible = historyBefore + question + reply
                    messages = visible
                    branchMap = awaitBranchMap(sid, visible)
                    runStream(sid, historyBefore, question, reply)
                }
            }
        }
    }

    /**
     * 续写：复用同一条回复，以其正文作为前缀再发一轮。
     *
     * 新内容追加到原正文之后，因此回复 id 不变；请求体末尾多出一条 assistant 消息，
     * 服务端据此继续生成。
     */
    fun continueReply(messageId: String) {
        val sid = sessionId ?: return
        if (streaming) return
        val current = messages
        val target = current.lastOrNull() as? AssistantMessage ?: return
        if (target.id != messageId) return
        if (!ReplyAccumulator.canContinue(target)) return
        val question = current.getOrNull(current.size - 2) as? UserMessage ?: return

        failure = null
        val reply = target.copy(status = ReplyStatus.STREAMING, stopReason = null, error = null)
        job = viewModelScope.launch {
            msgRepo.update(sid, reply)
            messages = current.dropLast(1) + reply
            runStream(sid, current.dropLast(2), question, reply, prefix = target)
        }
    }

    /** 新建一条空的助手回复 */
    private fun newReply(parentId: String): AssistantMessage = AssistantMessage(
        id = UUID.randomUUID().toString(),
        parentId = parentId,
        createdAt = System.currentTimeMillis(),
        model = RequestBuilder.MODEL,
        thinking = thinkingEnabled,
        search = searchEnabled,
        status = ReplyStatus.STREAMING,
    )

    /** 按当前可见路径重建分支版本表 */
    private suspend fun awaitBranchMap(sessionId: String, visible: List<Message>): Map<String, List<String>> =
        visible.map { message ->
            val parent = message.parentId
            (parent ?: "") to msgRepo.siblings(sessionId, parent)
        }.toMap()

    private suspend fun runStream(
        sid: String,
        historyBefore: List<Message>,
        question: UserMessage,
        initialReply: AssistantMessage,
        prefix: AssistantMessage? = null,
    ) {
        streaming = true
        var reply = initialReply
        val blockIndexes = mutableMapOf<Int, Int>()
        var lastFlush = 0L
        val needsTitle = sessionTitle.isBlank()

        fun publish(force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (force || now - lastFlush >= 80) {
                lastFlush = now
                messages = messages.map { if (it.id == reply.id) reply else it }
            }
        }

        try {
            val apiKey = settings.readApiKey()
                if (apiKey.isNullOrBlank()) {
                    reply = ReplyAccumulator.settle(
                        reply,
                        ReplyStatus.ERROR,
                        System.currentTimeMillis(),
                        ReplyError(kind = "auth", message = "no_api_key"),
                    )
                    publish(force = true)
                    return
                }

                val body = RequestBuilder.buildBody(
                    history = historyBefore,
                    question = question,
                    prefix = prefix,
                    thinking = initialReply.thinking,
                    search = initialReply.search,
                    latestReminder = RequestBuilder.latestReminder(),
                    requestTitle = needsTitle,
                )

                // 带附件的请求必须声明 files beta 头
                api.streamMessages(apiKey, body, hasFile = question.files.isNotEmpty()).collect { event ->
                    // 服务端在 message_delta 里下发标题，仅在会话尚未命名时采纳
                    if (event is StreamEvent.MessageDelta &&
                        needsTitle &&
                        !event.title.isNullOrBlank()
                    ) {
                        val title = event.title.trim()
                        chatRepo.rename(sid, title)
                        sessionTitle = title
                    }
                    reply = ReplyAccumulator.apply(
                        reply,
                        event,
                        System.currentTimeMillis(),
                        blockIndexes,
                    )
                    publish()
                }

                reply = ReplyAccumulator.settle(reply, ReplyStatus.DONE, System.currentTimeMillis())
            } catch (e: CancellationException) {
                reply = ReplyAccumulator.settle(reply, ReplyStatus.STOPPED, System.currentTimeMillis())
                throw e
            } catch (e: ApiFailure) {
                android.util.Log.e("ChatVM", "ApiFailure: ${e.message}", e)
                // 已收到结束原因但缺 message_stop 时按正常结束处理
                val hasStopReason = reply.stopReason != null && e is ApiFailure.Interrupted
                reply = if (hasStopReason) {
                    ReplyAccumulator.settle(reply, ReplyStatus.DONE, System.currentTimeMillis())
                } else {
                    failure = e
                    ReplyAccumulator.settle(
                        reply,
                        ReplyStatus.ERROR,
                        System.currentTimeMillis(),
                        ReplyError(kind = e.message ?: "unknown", message = e.message.orEmpty()),
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("ChatVM", "unexpected stream error", e)
                failure = ApiFailure.Network(e)
                reply = ReplyAccumulator.settle(
                    reply,
                    ReplyStatus.ERROR,
                    System.currentTimeMillis(),
                    ReplyError(kind = "protocol", message = e.message.orEmpty()),
                )
        } finally {
            // 停止生成会取消协程，此处的挂起调用会立即抛 CancellationException，
            // 落库必须放进 NonCancellable，否则已收到的正文会随取消一起丢掉
            withContext(NonCancellable) {
                msgRepo.update(sid, reply)
            }
            messages = messages.map { if (it.id == reply.id) reply else it }
            streaming = false
        }
    }
}

/**
 * 编辑提问的两种模式。
 *
 * 对应官方 App 长按用户消息后的两个菜单项：
 * - REPLACE「修改」：原提问就地改写，后续对话丢弃
 * - BRANCH「修改并创建分支」：原提问保留，新提问作为兄弟分支
 */
enum class EditMode { REPLACE, BRANCH }

/** 编辑中的提问 */
data class EditTarget(
    val messageId: String,
    val mode: EditMode,
    /** 编辑前的正文，用于提示与回退 */
    val originalText: String,
)

/** 输入区待发送的附件 */
data class DraftFile(
    val id: String,
    val name: String,
    val size: Long,
    val isImage: Boolean,
    val mimeType: String,
    /** 私有目录里的原件路径 */
    val localPath: String,
    /** Files API 返回的 file_id，上传完成后才有 */
    val serverId: String? = null,
    val uploading: Boolean = false,
    val error: String? = null,
)

private data class FileMeta(
    val name: String,
    val size: Long,
    val mime: String,
    val isImage: Boolean,
)

private fun queryFileMeta(resolver: android.content.ContentResolver, uri: Uri): FileMeta? {
    var name = uri.lastPathSegment ?: "file"
    var size = 0L
    resolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (cursor.moveToFirst()) {
            if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
        }
    }
    val mime = resolver.getType(uri) ?: guessMime(name)
    return FileMeta(
        name = name,
        size = size,
        mime = mime,
        isImage = mime.startsWith("image/"),
    )
}

private fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "application/pdf"
    "doc" -> "application/msword"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "ppt" -> "application/vnd.ms-powerpoint"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "txt" -> "text/plain"
    "md" -> "text/markdown"
    "csv" -> "text/csv"
    "json" -> "application/json"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "webp" -> "image/webp"
    else -> "application/octet-stream"
}

/** 单次最多 50 个附件，单文件不超过 64 MiB（与 chat-demo 一致） */
private const val MAX_FILES = 50
private const val MAX_FILE_SIZE = 64L * 1024 * 1024

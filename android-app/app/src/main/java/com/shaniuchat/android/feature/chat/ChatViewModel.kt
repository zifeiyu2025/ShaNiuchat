package com.shaniuchat.android.feature.chat

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.audio.AudioRecorder
import com.shaniuchat.android.core.audio.VoiceGesture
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
class ChatViewModel(application: Application) : AndroidViewModel(application) {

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

    /** 是否处于语音输入模式（输入区多出「按住说话」入口） */
    var voiceMode by mutableStateOf(false)
        private set

    /** 语音输入的当前状态 */
    var voiceStatus by mutableStateOf(VoiceStatus.IDLE)
        private set

    /** 录音中手指是否已上滑到取消区 */
    var voiceSwipeToCancel by mutableStateOf(false)
        private set

    /** 本次录音已录秒数 */
    var voiceSeconds by mutableStateOf(0)
        private set

    /** 录音波形采样点（0..1），最近的排在最后 */
    var voiceLevels by mutableStateOf<List<Float>>(emptyList())
        private set

    /** 语音输入的一次性提示（识别失败 / 无内容），由界面消费后清空 */
    var voiceNotice by mutableStateOf<VoiceNotice?>(null)
        private set

    private var job: Job? = null
    private var ttsJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private val recorder = AudioRecorder()
    private var voiceJob: Job? = null

    /**
     * 识别成功后的直接发送回调，由主页注入：负责把文本并入草稿，
     * 并在欢迎态先建会话再发送。未注入时退化为「填入草稿 + 有会话则发送」。
     */
    private var voiceSendHandler: ((String) -> Unit)? = null

    fun setVoiceSendHandler(handler: (String) -> Unit) {
        voiceSendHandler = handler
    }

    fun open(id: String) {
        if (sessionId == id) return
        sessionId = id
        failure = null
        reload()
    }

    /**
     * 回到无会话的主页欢迎态：清空绑定与内容。
     * 输入草稿保留——官方主页切换新对话时不清空已输入的文字。
     */
    fun close() {
        sessionId = null
        messages = emptyList()
        sessionTitle = ""
        branchMap = emptyMap()
        failure = null
        editTarget = null
    }

    /**
     * 主页欢迎态的首条消息：绑定刚创建的会话并直接发送。
     * 新会话没有历史，跳过 reload 直接进入发送流程，避免与空结果的加载竞态。
     */
    fun bindAndSend(newSessionId: String) {
        sessionId = newSessionId
        sessionTitle = ""
        failure = null
        send()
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

                val voiceId = settings.readVoiceId()
                val source = AppGraph.ttsApi.openStream(apiKey, text, voiceId)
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

                    // 多留 1 字节：网络读取可能返回奇数长度，半个 16bit 样本要留到下次拼，
                    // 否则后面所有样本整体错位一个字节，播放出来就是满幅噪音
                    val buffer = ByteArray(8193)
                    var carry = 0
                    var written = 0L
                    while (true) {
                        val read = input.read(buffer, carry, buffer.size - carry)
                        if (read <= 0) break
                        val len = carry + read
                        carry = len and 1
                        val whole = len - carry
                        if (track.write(buffer, 0, whole) < 0) break
                        written += whole
                        if (carry == 1) buffer[0] = buffer[whole]
                    }
                    // 等缓冲里的音频播完再停，否则结尾会被切掉
                    val samples = written / 2
                    val waitUntil = System.currentTimeMillis() + 3000
                    while (track.playbackHeadPosition < samples && System.currentTimeMillis() < waitUntil) {
                        kotlinx.coroutines.delay(10)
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

    // ---------------------------------------------------------------- 语音输入

    /** 在文字输入与语音输入之间切换 */
    fun toggleVoiceMode() {
        if (voiceStatus != VoiceStatus.IDLE) return
        voiceMode = !voiceMode
        if (!voiceMode) {
            recorder.cancel()
            voiceSwipeToCancel = false
            voiceSeconds = 0
            voiceLevels = emptyList()
        }
    }

    /**
     * 开始录音。麦克风不可用时返回 false，界面据此提示。
     */
    fun startVoiceRecording(): Boolean {
        if (voiceStatus != VoiceStatus.IDLE) return false
        if (!recorder.start()) return false
        voiceStatus = VoiceStatus.RECORDING
        voiceSwipeToCancel = false
        voiceSeconds = 0
        voiceLevels = emptyList()
        // 采样频率：够画波形即可，同时负责读秒与到点自动结束
        voiceJob = viewModelScope.launch {
            while (voiceStatus == VoiceStatus.RECORDING) {
                voiceSeconds = recorder.elapsedSeconds
                voiceLevels = recorder.levelSnapshot()
                if (recorder.elapsedSeconds >= AudioRecorder.MAX_SECONDS) {
                    finishVoiceRecording(cancel = false)
                    break
                }
                kotlinx.coroutines.delay(200)
            }
        }
        return true
    }

    /**
     * 手指在录音浮层上的纵向位移。[offsetDp] 为负表示上滑。
     */
    fun updateVoiceSwipe(offsetDp: Float) {
        if (voiceStatus != VoiceStatus.RECORDING) return
        voiceSwipeToCancel = VoiceGesture.shouldCancel(offsetDp)
    }

    /**
     * 结束录音。[cancel] 为 true 时放弃本次录音，否则送去识别。
     */
    fun finishVoiceRecording(cancel: Boolean) {
        if (voiceStatus != VoiceStatus.RECORDING) return
        voiceJob?.cancel()
        voiceJob = null
        voiceStatus = VoiceStatus.IDLE
        voiceSwipeToCancel = false

        val wav = if (cancel) null else recorder.stop()
        if (cancel || wav == null) {
            voiceSeconds = 0
            voiceLevels = emptyList()
            if (!cancel) {
                // 没采到任何声音：服务端拿不到可识别的音频
                voiceNotice = VoiceNotice.EMPTY
            }
            return
        }

        voiceStatus = VoiceStatus.RECOGNIZING
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val apiKey = settings.readApiKey().orEmpty()
                if (apiKey.isBlank()) throw IllegalStateException("no_api_key")
                val text = AppGraph.asrApi.transcribe(apiKey, wav).trim()
                withContext(Dispatchers.Main) {
                    voiceStatus = VoiceStatus.IDLE
                    voiceSeconds = 0
                    voiceLevels = emptyList()
                    if (text.isNotEmpty()) {
                        // 官方行为：松手识别成功后直接发送，不再等用户点发送
                        val handler = voiceSendHandler
                        if (handler != null) {
                            handler(text)
                        } else {
                            input = if (input.isBlank()) text else "$input $text"
                            if (sessionId != null) send()
                        }
                    } else {
                        voiceNotice = VoiceNotice.EMPTY
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("ChatVM", "asr failed", e)
                withContext(Dispatchers.Main) {
                    voiceStatus = VoiceStatus.IDLE
                    voiceSeconds = 0
                    voiceLevels = emptyList()
                    voiceNotice = if (e is java.io.IOException) {
                        VoiceNotice.NETWORK
                    } else {
                        VoiceNotice.FAILED
                    }
                }
            }
        }
    }

    /** 消费语音提示 */
    fun consumeVoiceNotice() {
        voiceNotice = null
    }

    /** 放弃语音输入（切回文字模式或离开页面时调用） */
    fun cancelVoice() {
        voiceJob?.cancel()
        voiceJob = null
        recorder.cancel()
        voiceStatus = VoiceStatus.IDLE
        voiceSwipeToCancel = false
        voiceSeconds = 0
        voiceLevels = emptyList()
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
            .map {
                FileAttachmentRef(
                    id = it.id,
                    name = it.name,
                    serverId = it.serverId,
                    isImage = it.isImage,
                    // 原件相对 filesDir 的路径，归档导出时据此读出图片本体
                    localPath = it.localPath.toFilesDirRelative(),
                    size = it.size,
                )
            }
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
            // 导入的附件没有服务端 id，本地有原件的先补传再进请求
            val ready = withContext(Dispatchers.IO) { reuploadAttachments(historyBefore) }
            messages = ready + user + reply
            runStream(sid, ready, user, reply)
        }
    }

    /**
     * 给历史里缺 serverId 的附件补传。
     *
     * 归档导入的附件只有本地原件（serverId 是服务端概念，换端点就失效），
     * 重新上传拿到 file_id 才能继续作为上下文发给模型。
     * 本地没有原件的附件保持原样——只展示，不进请求。
     */
    private suspend fun reuploadAttachments(history: List<Message>): List<Message> {
        val apiKey = settings.readApiKey().orEmpty()
        if (apiKey.isBlank()) return history
        var changed = false
        val out = history.map { message ->
            if (message !is UserMessage) return@map message
            if (message.files.none { it.serverId == null }) return@map message
            val files = message.files.map { file ->
                if (file.serverId != null) return@map file
                val relative = file.localPath ?: return@map file
                val local = File(filesDir(), relative)
                if (!local.isFile) return@map file
                val serverId = runCatching {
                    AppGraph.filesApi.upload(apiKey, local, guessMime(file.name), file.isImage)
                }.getOrNull() ?: return@map file
                changed = true
                file.copy(serverId = serverId)
            }
            message.copy(files = files)
        }
        if (changed) {
            // 把补传后的 serverId 写回数据库，避免下次重复上传
            val sid = sessionId
            out.forEach { message ->
                if (message is UserMessage && sid != null) {
                    runCatching { msgRepo.update(sid, message) }
                }
            }
        }
        return out
    }

    /** 应用私有目录 */
    private fun filesDir(): File = getApplication<Application>().filesDir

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
        // 已经在编辑同一条：不重复进入（否则会把当前正文当成"进入前草稿"）
        if (editTarget?.messageId == message.id) return
        // 官方实测：取消编辑会恢复「进入编辑前」的输入框内容（草稿保留），
        // 因此把当时的 input 一并存进 editTarget
        editTarget = EditTarget(message.id, mode, message.content, previousInput = input)
        input = message.content
    }

    /**
     * 放弃编辑。
     * 官方实测：取消后输入框恢复为进入编辑前的草稿（此前误实现为清空）。
     */
    fun cancelEdit() {
        val target = editTarget ?: return
        editTarget = null
        input = target.previousInput
    }

    /**
     * 提交编辑：以新正文重新发一轮，并保留旧版本供切换。
     *
     * - REPLACE：旧提问与旧回答保留为版本，旧回答之后的后续对话丢弃
     * - BRANCH：旧分支完整保留，切回旧版本可看到全部后续对话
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
            // 两种模式都生成一条新的提问版本（与旧提问同父），这样气泡下会出现
            // 「‹ 1 / 2 ›」修改次数切换器，旧版本随时可以切回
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
            if (target.mode == EditMode.REPLACE) {
                // 「修改」：旧提问与旧回答保留为版本，但旧回答之后的后续对话丢弃
                msgRepo.dropFollowingTurns(sid, original.id)
            }
            // 历史取到原提问之前：新版本与旧版本是兄弟，旧提问正文不再进入请求上下文
            val historyBefore = current.take(index)
            val visible = historyBefore + question + reply
            messages = visible
            branchMap = awaitBranchMap(sid, visible)
            runStream(sid, historyBefore, question, reply)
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
 * 语音输入的三个阶段。
 *
 * 官方 App 的形态是「按住说话」：按住录音，上滑取消，松手发送，
 * 松手后先识别再把文字填进输入框。
 */
enum class VoiceStatus { IDLE, RECORDING, RECOGNIZING }

/** 语音输入的提示类型 */
enum class VoiceNotice { EMPTY, FAILED, INTERRUPTED, NETWORK }

/** 上滑多少 dp 之后松手即取消本次录音 */
internal const val SWIPE_CANCEL_THRESHOLD_DP = VoiceGesture.CANCEL_THRESHOLD_DP

/**
 * 编辑提问的两种模式。
 *
 * 对应官方 App 长按用户消息后的两个菜单项，两者都会生成新的提问版本
 * （气泡下出现修改次数切换器），区别只在旧版本的后续对话是否保留：
 * - REPLACE「修改」：旧提问与旧回答保留为可切回的版本，旧回答之后的对话丢弃
 * - BRANCH「修改并创建分支」：旧分支原样保留，切回旧版本能看到完整后续对话
 */
enum class EditMode { REPLACE, BRANCH }

/** 编辑中的提问 */
data class EditTarget(
    val messageId: String,
    val mode: EditMode,
    /** 编辑前的正文，用于提示与回退 */
    val originalText: String,
    /** 进入编辑前输入框里的内容（取消编辑时恢复） */
    val previousInput: String = "",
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

/**
 * 绝对路径 → 相对 `filesDir` 的路径。
 *
 * 附件原件统一放在 `filesDir/attachments/` 下，归档只记录相对路径，
 * 这样应用私有目录整体搬迁（如换机恢复）后路径依然有效。
 */
private fun String.toFilesDirRelative(): String? {
    if (isBlank()) return null
    val marker = "${File.separator}attachments${File.separator}"
    val index = indexOf(marker)
    if (index < 0) return null
    return "attachments" + File.separator + substring(index + marker.length)
}

package com.shaniuchat.android.core

import android.content.Context
import com.shaniuchat.android.core.prefs.SettingsStore
import com.shaniuchat.android.data.local.ChatDatabase
import com.shaniuchat.android.data.remote.AnthropicApi
import com.shaniuchat.android.data.remote.AsrApi
import com.shaniuchat.android.data.remote.FilesApi
import com.shaniuchat.android.data.remote.ModelsApi
import com.shaniuchat.android.data.remote.TtsApi
import com.shaniuchat.android.data.repo.ArchiveRepository
import com.shaniuchat.android.data.repo.ChatRepository
import com.shaniuchat.android.data.repo.MessageRepository

/**
 * 进程级依赖容器。
 *
 * 依赖数量仍在可控范围（设置、数据库、网络），手写容器比引入 DI 框架更轻；
 * 若后续依赖图显著变复杂，再评估迁移到 Hilt。
 */
object AppGraph {

    private var initialized = false

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var modelsApi: ModelsApi
        private set

    lateinit var chatRepository: ChatRepository
        private set

    lateinit var messageRepository: MessageRepository
        private set

    lateinit var archiveRepository: ArchiveRepository
        private set

    lateinit var anthropicApi: AnthropicApi
        private set

    lateinit var ttsApi: TtsApi
        private set

    lateinit var filesApi: FilesApi
        private set

    lateinit var asrApi: AsrApi
        private set

    fun init(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        settingsStore = SettingsStore(app)
        modelsApi = ModelsApi()
        val db = ChatDatabase.build(app)
        chatRepository = ChatRepository(db)
        messageRepository = MessageRepository(db)
        archiveRepository = ArchiveRepository(db, app.filesDir)
        anthropicApi = AnthropicApi()
        ttsApi = TtsApi()
        filesApi = FilesApi()
        asrApi = AsrApi()
        initialized = true
    }
}

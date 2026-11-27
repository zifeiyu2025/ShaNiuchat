package com.shaniuchat.android.core

import android.content.Context
import com.shaniuchat.android.core.prefs.SettingsStore
import com.shaniuchat.android.data.local.ChatDatabase
import com.shaniuchat.android.data.remote.ModelsApi
import com.shaniuchat.android.data.repo.ChatRepository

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

    fun init(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        settingsStore = SettingsStore(app)
        modelsApi = ModelsApi()
        chatRepository = ChatRepository(ChatDatabase.build(app))
        initialized = true
    }
}

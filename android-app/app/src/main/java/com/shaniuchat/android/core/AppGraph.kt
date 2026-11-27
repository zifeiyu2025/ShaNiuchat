package com.shaniuchat.android.core

import android.content.Context
import com.shaniuchat.android.core.prefs.SettingsStore
import com.shaniuchat.android.data.remote.ModelsApi

/**
 * 进程级依赖容器。
 *
 * P1 阶段依赖数量少（设置存储 + 一个 API），手写容器比引入 DI 框架更轻；
 * P2 起若依赖图变复杂，再评估迁移到 Hilt。
 */
object AppGraph {

    private var initialized = false

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var modelsApi: ModelsApi
        private set

    fun init(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        settingsStore = SettingsStore(app)
        modelsApi = ModelsApi()
        initialized = true
    }
}

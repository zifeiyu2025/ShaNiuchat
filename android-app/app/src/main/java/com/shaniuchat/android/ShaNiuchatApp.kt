package com.shaniuchat.android

import android.app.Application
import com.shaniuchat.android.core.AppGraph

/**
 * 应用入口。
 *
 * 只做依赖容器初始化；不在此处读取 Key 或发起网络请求，避免拖慢冷启动。
 */
class ShaNiuchatApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }
}

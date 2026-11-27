package com.shaniuchat.android.domain.markdown

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/** 送进 JS 的渲染参数 */
@Serializable
private data class RenderPayload(
    val id: Long,
    val code: String,
    val dark: Boolean,
    val scale: Double,
)

/**
 * Mermaid 渲染器：离屏 WebView 渲染 → PNG → 回传原生。
 *
 * 机制与官方 App 一致（官方对应 `MermaidGeneratorWebView` +
 * assets/generator.html + assets/generator.js）：
 * Mermaid 在 WebView 里渲染出 SVG，再由页面内的 canvas 导出 PNG dataURL，
 * 通过 JS 桥回传，原生侧解码为 Bitmap 展示。
 *
 * 为什么不直接把 WebView 塞进对话流：
 * 官方在对话流里展示的也是位图（内联预览由 PNG 承载，全屏预览才用可见的
 * MermaidViewerWebView）。一屏里挂多个 WebView 会显著拖慢滚动，且 WebView
 * 无法参与 Compose 的惰性列表回收。
 *
 * 并发：Mermaid 的 initialize/render 是全局单例语义，必须串行执行。
 */
class MermaidRenderer(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val requestIds = AtomicLong(0)

    /** 等待中的请求：请求 id → 回调 */
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<MermaidResult>>()

    private var webView: WebView? = null
    private var ready = false

    /** 页面就绪信号：WebView 是懒创建的，首次渲染必然早于页面加载完成 */
    private val readySignal = CompletableDeferred<Unit>()

    /** PNG 解码线程：base64 解码 + PNG 解析在主线程做会掉帧 */
    private val decodeExecutor = Executors.newSingleThreadExecutor()

    /** 渲染结果 */
    sealed interface MermaidResult {
        /** 成功，附带位图与其在 SVG 坐标系中的宽高 */
        data class Success(val bitmap: Bitmap, val width: Int, val height: Int) : MermaidResult

        /** 失败，[message] 为 JS 侧回传的描述 */
        data class Failure(val message: String) : MermaidResult
    }

    /**
     * 渲染一段 Mermaid。
     *
     * @param code  Mermaid 源码
     * @param dark  是否使用深色主题
     * @param scale 光栅化倍率（一般是设备密度）
     */
    suspend fun render(code: String, dark: Boolean, scale: Float): MermaidResult {
        if (code.isBlank()) return MermaidResult.Failure("EMPTY_CODE")
        return withContext(Dispatchers.Main) {
            ensureWebView()
            // WebView 是懒创建的，首次调用时页面通常还没加载完，必须等就绪信号
            readySignal.await()
            val view = webView ?: return@withContext MermaidResult.Failure("WEBVIEW_GONE")

            val id = requestIds.incrementAndGet()
            val deferred = CompletableDeferred<MermaidResult>()
            pending[id] = deferred

            val payload = RenderPayload(id, code, dark, scale.toDouble())
            val literal = Json.encodeToString(RenderPayload.serializer(), payload)
            view.evaluateJavascript("window.renderMermaid($literal);", null)

            try {
                deferred.await()
            } finally {
                pending.remove(id)
            }
        }
    }

    /** 释放 WebView（页面销毁时调用） */
    fun release() {
        val view = webView
        webView = null
        ready = false
        if (!readySignal.isCompleted) readySignal.complete(Unit)
        failAll("RELEASED")
        decodeExecutor.shutdownNow()
        if (view != null) {
            mainHandler.post {
                view.destroy()
            }
        }
    }

    /** 让所有等待中的请求立即失败，避免永久挂起 */
    private fun failAll(message: String) {
        val snapshot = pending.keys.toList()
        snapshot.forEach { id ->
            pending.remove(id)?.complete(MermaidResult.Failure(message))
        }
    }

    // ── WebView ──

    private fun ensureWebView(): WebView {
        webView?.let { return it }
        val view = WebView(appContext)
        view.settings.javaScriptEnabled = true
        // 只读本地资源，不需要任何网络能力
        view.settings.domStorageEnabled = false
        view.settings.allowFileAccess = true
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        view.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String) {
                ready = true
                if (!readySignal.isCompleted) readySignal.complete(Unit)
            }

            override fun onReceivedError(
                v: WebView,
                request: android.webkit.WebResourceRequest,
                error: android.webkit.WebResourceError,
            ) {
                // 本地资源加载失败属于致命错误：让等待中的请求立刻失败而不是永久挂起
                failAll("LOAD_ERROR:${error.description}")
            }
        }
        view.addJavascriptInterface(Bridge(), "AndroidBridge")
        view.loadUrl("file:///android_asset/mermaid/renderer.html")
        webView = view
        return view
    }

    /** JS 桥：页面把 PNG dataURL 或错误回传给原生 */
    private inner class Bridge {

        @JavascriptInterface
        fun onImageRendered(id: Long, dataUrl: String, width: Int, height: Int) {
            val deferred = pending.remove(id) ?: return
            // PNG 体积可能较大，解码放到后台线程，避免拖慢滚动
            decodeExecutor.execute {
                val result = try {
                    val bitmap = decodePng(dataUrl)
                    if (bitmap == null) {
                        MermaidResult.Failure("DECODE_FAILED")
                    } else {
                        MermaidResult.Success(bitmap, width, height)
                    }
                } catch (t: Throwable) {
                    MermaidResult.Failure("DECODE_FAILED")
                }
                deferred.complete(result)
            }
        }

        @JavascriptInterface
        fun onImageRenderFailed(id: Long, message: String) {
            val deferred = pending.remove(id) ?: return
            mainHandler.post {
                deferred.complete(MermaidResult.Failure(message.ifBlank { "RENDER_FAILED" }))
            }
        }
    }

    private fun decodePng(dataUrl: String): Bitmap? {
        val comma = dataUrl.indexOf(',')
        if (comma < 0) return null
        val payload = dataUrl.substring(comma + 1)
        val bytes = try {
            Base64.decode(payload, Base64.DEFAULT)
        } catch (t: Throwable) {
            return null
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }
}

package com.shaniuchat.android.domain.markdown

import android.graphics.Bitmap
import android.graphics.Canvas
import ru.noties.jlatexmath.JLatexMathDrawable

/**
 * LaTeX 公式光栅化。
 *
 * 官方 APK 同样内置 jlatexmath（dex 中存在 org/scilab/forge/jlatexmath，
 * 且注册了 JLatexMathInitProvider），公式以位图呈现而非 WebView，
 * 因此渲染开销小、无 JS 引擎依赖。
 *
 * 代价：公式不可选中、不可缩放，只能整块点开展示——与官方一致。
 */
object LatexRenderer {

    /**
     * 渲染公式为位图。失败时返回 null（调用方回退为原文显示）。
     *
     * [fontSizePx] 为公式基准字号（像素），[argb] 为文字色。
     */
    fun render(latex: String, fontSizePx: Float, argb: Int): Bitmap? {
        if (latex.isBlank()) return null
        return try {
            val drawable = JLatexMathDrawable.builder(latex)
                .textSize(fontSizePx)
                .color(argb)
                .align(JLatexMathDrawable.ALIGN_CENTER)
                .build()

            val width = drawable.intrinsicWidth
            val height = drawable.intrinsicHeight
            if (width <= 0 || height <= 0) return null

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(Canvas(bitmap))
            bitmap
        } catch (t: Throwable) {
            // 公式未闭合或语法非法时库会抛异常；流式场景下这很常见
            null
        }
    }
}

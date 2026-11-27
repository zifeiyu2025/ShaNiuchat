package com.shaniuchat.android.core.audio

/**
 * 「按住说话」的手势判定。
 *
 * 官方形态：按住录音，上滑越过一段距离后松手即取消，否则松手发送。
 * 抽成纯函数是为了能直接做单元测试。
 */
object VoiceGesture {

    /** 上滑多少 dp 之后松手即取消本次录音 */
    const val CANCEL_THRESHOLD_DP = 72f

    /**
     * @param offsetDp 手指相对按下位置的纵向位移（向上为负）
     */
    fun shouldCancel(offsetDp: Float): Boolean = offsetDp <= -CANCEL_THRESHOLD_DP
}

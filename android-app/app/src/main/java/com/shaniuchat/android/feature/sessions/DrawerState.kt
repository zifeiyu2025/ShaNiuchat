package com.shaniuchat.android.feature.sessions

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 抽屉宽度占屏宽的比例。
 *
 * 官方实测（1156px 宽屏，480dpi）：面板右边缘在 926px，
 * 926 / 1156 ≈ 0.80，即抽屉宽度是屏宽的 80%（约 308dp），随屏幕自适应。
 */
const val DRAWER_WIDTH_FRACTION = 0.8f

/**
 * 侧边栏抽屉的开合状态。
 *
 * 官方形态（模拟器实测 + docs/official-ui-baselines.md）：
 * 屏幕**任意位置**横向滑动都能开合抽屉；抽屉跟手移动，
 * 同时主内容整体向右平移同样的距离（push 效果，无缩放、无遮罩变暗）；
 * 松手按位置与甩动速度吸附到开/关。
 *
 * - [fraction] 是展开比例 0（收起）～ 1（展开），在布局/绘制阶段读取，不触发重组；
 * - 拖拽过程中由 [dragTo] 直接改写比例，松手时由 [settle] 吸附；
 * - [visible] 只表示「抽屉是否需要绘制」，关闭动画结束后置 false。
 */
@Stable
class DrawerState(private val scope: CoroutineScope) {

    /** 抽屉面板展开比例：0 = 完全收起，1 = 完全展开 */
    var fraction by mutableFloatStateOf(0f)
        private set

    /** 是否需要绘制抽屉层（拖拽中、已打开、关闭动画期间为 true） */
    var visible by mutableStateOf(false)
        private set

    private var settleJob: Job? = null

    /** 跟手拖动：直接写入比例 */
    fun dragTo(value: Float) {
        settleJob?.cancel()
        val next = value.coerceIn(0f, 1f)
        // 收起状态下向左拖：比例恒为 0，此时不要把抽屉层挂上来，
        // 否则会短暂闪出侧边栏的轮廓（官方手势在收起态对左滑无响应）
        if (next == 0f && fraction == 0f) {
            visible = false
            return
        }
        visible = true
        fraction = next
    }

    /**
     * 松手吸附：按当前位置与甩动速度决定开或关。
     * [velocityDpPerSec] 为横向甩动速度（dp/s，正值向右）。
     */
    fun settle(velocityDpPerSec: Float) {
        val target = when {
            velocityDpPerSec > FLING_VELOCITY.value -> 1f
            velocityDpPerSec < -FLING_VELOCITY.value -> 0f
            else -> if (fraction >= POSITIONAL_THRESHOLD) 1f else 0f
        }
        animateTo(target)
    }

    /** 动画打开（菜单按钮） */
    fun open() {
        animateTo(1f)
    }

    /** 动画关闭（点主内容、选中会话、返回键） */
    fun close() {
        animateTo(0f)
    }

    private fun animateTo(target: Float) {
        settleJob?.cancel()
        // 目标与当前都是收起态：不挂载抽屉层，避免闪一下轮廓
        if (target == 0f && fraction == 0f) {
            visible = false
            return
        }
        visible = true
        settleJob = scope.launch {
            animate(
                initialValue = fraction,
                targetValue = target,
                animationSpec = DrawerAnimationSpec,
            ) { value, _ -> fraction = value }
            if (target == 0f) visible = false
        }
    }

    companion object {
        /**
         * 位置阈值：展开比例超过一半即吸附到展开。
         * 与 Material3 `ModalNavigationDrawer` 的 `DrawerPositionalThreshold = 0.5f` 对齐。
         */
        const val POSITIONAL_THRESHOLD = 0.5f

        /**
         * 甩动速度阈值（dp/s）：超过即直接吸附到目标态。
         * 与 Material3 的 `DrawerVelocityThreshold = 400.dp` 对齐。
         */
        val FLING_VELOCITY = 400.dp

        /**
         * 吸附动画：Material3 抽屉的 `TweenSpec(durationMillis = 256, FastOutSlowInEasing)`。
         * 原先用的低刚度弹簧收尾偏慢、带一点“拖泥带水”，实测官方是干脆的 256ms 缓出。
         */
        val DrawerAnimationSpec = tween<Float>(
            durationMillis = 256,
            easing = FastOutSlowInEasing,
        )
    }
}

/** 记住一个抽屉状态 */
@Composable
fun rememberDrawerState(): DrawerState {
    val scope = rememberCoroutineScope()
    return remember { DrawerState(scope) }
}

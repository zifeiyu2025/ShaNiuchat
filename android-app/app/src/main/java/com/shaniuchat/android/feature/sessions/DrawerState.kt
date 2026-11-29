package com.shaniuchat.android.feature.sessions

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 抽屉宽度占屏宽的比例。
 *
 * 官方实测（1156px 宽屏，480dpi）：面板右边缘在 926px，
 * 926 / 1156 ≈ 0.80，即抽屉宽度是屏宽的 80%（约 308dp），随屏幕自适应。
 */
const val DRAWER_WIDTH_FRACTION = 0.8f

/**
 * 抽屉展开时主内容的卡片形态（官方 1156x2510 @480dpi 逐帧像素实测）。
 *
 * 官方滑动过程中主内容不是硬邦邦地整块右移，而是像一张卡片：
 * 全开时缩到 95%，缩放原点是**左缘中点**（左缘贴住侧栏，上下各露出一条抽屉底色）；
 * 卡片圆角实测 100px（@3x ≈ 34dp）；底色随展开比例从页面底浮到 bgBase
 * （展开 31% 时 #141414，全开 #1D1D1D，页面底 #0F0F0F）。
 */
const val DRAWER_CONTENT_SHRINK = 0.05f

/** 主内容卡片的圆角（官方实测 100px @3x） */
val DRAWER_CONTENT_CORNER = 34.dp

/** 抽屉的两个停靠位置 */
enum class DrawerValue { Closed, Open }

/**
 * 侧边栏抽屉的开合状态。
 *
 * 官方形态（模拟器实测 + docs/official-ui-baselines.md）：
 * 屏幕**任意位置**横向滑动都能开合抽屉；抽屉跟手移动，
 * 同时主内容整体向右平移同样的距离（push 效果）并轻微缩小成卡片
 * （左缘贴住面板、95% 缩放、34dp 圆角，无遮罩变暗）；
 * 松手按位置与甩动速度吸附到开/关。
 *
 * 实现直接用 Compose 官方的 [AnchoredDraggableState]（Material3 `ModalNavigationDrawer`
 * 用的就是这一套）：只有「收起 = 0px」「展开 = 抽屉宽」两个停靠点，
 * 拖着不会越过两个端点，松手后由它自己按位置/速度决定停在哪边并播放动画。
 * 因此收起状态下向左拖，位移恒为 0，抽屉层不会被挂出来（不会闪出侧栏轮廓）。
 *
 * - [fraction] 是展开比例 0（收起）～ 1（展开），由停靠位移换算，只读；
 * - [visible] 只表示「抽屉是否需要绘制」。
 */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class DrawerState(
    private val scope: CoroutineScope,
    /** 甩动速度阈值（px/s），由 [rememberDrawerState] 按屏幕密度换算 */
    private val velocityThresholdPx: Float,
) {

    /** 官方停靠式拖拽状态：位移只在两个锚点之间移动 */
    val anchored = AnchoredDraggableState(
        initialValue = DrawerValue.Closed,
        positionalThreshold = { distance -> distance * POSITIONAL_THRESHOLD },
        velocityThreshold = { velocityThresholdPx },
        snapAnimationSpec = DrawerAnimationSpec,
        decayAnimationSpec = exponentialDecay(),
    )

    /** 抽屉宽度（px），由布局侧通过 [updateWidth] 同步；0 表示还没量到宽度 */
    private var widthPx by mutableFloatStateOf(0f)

    /** 抽屉面板展开比例：0 = 完全收起，1 = 完全展开 */
    val fraction: Float
        get() = if (widthPx > 0f) anchored.offset / widthPx else 0f

    /** 是否需要绘制抽屉层（拖拽中、已打开、关闭动画期间为 true） */
    val visible: Boolean
        get() = visibleState.value

    // 用派生状态读位移，避免拖动/动画的每一帧都触发重组，只在「需不需要画」翻转时才变
    private val visibleState = derivedStateOf {
        anchored.targetValue == DrawerValue.Open || fraction > 0f
    }

    /**
     * 同步抽屉宽度（px）。屏幕旋转等导致宽度变化时重建停靠点；
     * 原本展开着的话重新对齐到新的展开位置，避免旧位移超出新宽度。
     */
    fun updateWidth(px: Float) {
        if (px <= 0f || px == widthPx) return
        val wasOpen = anchored.targetValue == DrawerValue.Open
        widthPx = px
        anchored.updateAnchors(
            DraggableAnchors {
                DrawerValue.Closed at 0f
                DrawerValue.Open at px
            },
        )
        if (wasOpen) scope.launch { anchored.snapTo(DrawerValue.Open) }
    }

    /** 动画打开（菜单按钮） */
    fun open() {
        animateTo(DrawerValue.Open)
    }

    /** 动画关闭（点主内容、选中会话、返回键） */
    fun close() {
        animateTo(DrawerValue.Closed)
    }

    private fun animateTo(target: DrawerValue) {
        // 还没量到宽度时锚点未初始化，不能做吸附动画
        if (widthPx <= 0f) return
        scope.launch { anchored.animateTo(target) }
    }

    companion object {
        /**
         * 位置阈值：拖过一半就吸附到对面。
         * 与 Material3 `ModalNavigationDrawer` 的 `DrawerPositionalThreshold = 0.5f` 对齐。
         */
        const val POSITIONAL_THRESHOLD = 0.5f

        /**
         * 甩动速度阈值：超过即直接吸附到目标态。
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
    val density = LocalDensity.current
    return remember(scope, density) {
        DrawerState(
            scope = scope,
            velocityThresholdPx = with(density) { DrawerState.FLING_VELOCITY.toPx() },
        )
    }
}

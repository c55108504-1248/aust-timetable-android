@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable.expressive

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import cn.aust.mytimetable.AppPalette
import cn.aust.mytimetable.UI_STYLE_M3
import cn.aust.mytimetable.resolveAppPalette

/**
 * 第三种界面风格：**Material 3 Expressive（Google AI 时代融合版）**。
 *
 * 采用「三层硬件自适应渲染架构」：
 * 1. **Tier 1（Android 13+ 原生设备且开启实时磨砂）**：`Haze` 实时背景模糊 +
 *    AGSL `RuntimeShader` 渲染的 Gemini 多色边缘弥散流光与菲涅尔玻璃高光；
 * 2. **Tier 2（Android 12 原生设备且开启实时磨砂）**：`Haze` 实时背景模糊 + Compose 多色渐变光晕；
 * 3. **Tier 3（Android 8–11 / 鸿蒙卓易通虚拟容器 / 用户关闭开关）**：100% 实心 M3 Expressive 容器，
 *    零离屏 RenderEffect / RuntimeShader 风险，确保跨机型稳定运行；
 * 4. 动效统一取 `MaterialTheme.motionScheme`（spatial / effects 弹簧曲线），配色全部来自
 *    `ColorScheme` 与程序化色调阶梯。
 */
internal const val UI_STYLE_EXPRESSIVE = "expressive"

/**
 * 新测试版本的**默认界面风格**：Material 3 Expressive。
 *
 * 只在首选项里 `"ui_style"` 键不存在时生效（首次安装 / 从未手动选择过）。
 * 用户手动选过「Material 3 现代」或「经典原版」后，读取到的就是已存值，不会被覆盖。
 */
internal const val DEFAULT_UI_STYLE = UI_STYLE_EXPRESSIVE

/** 实验版专属日志 Tag（不覆盖、不复用任何既有 Tag）。 */
internal const val EXPRESSIVE_LOG_TAG = "ExpressiveUI"

/**
 * Material You 动态取色开关的独立首选项 key。
 *
 * 刻意不加入备份白名单：这是纯本机渲染偏好，跟着设备壁纸走，
 * 跨设备恢复时按新设备壁纸重新取色才合理。
 */
internal const val PREF_EXPRESSIVE_DYNAMIC_COLOR = "expressive_dynamic_color"

/** 动态取色默认开启（与 Pixel 原生行为一致）。 */
internal const val DEFAULT_EXPRESSIVE_DYNAMIC_COLOR = true

/**
 * 「新测试版本默认切到 Expressive」的一次性迁移标记。
 *
 * 老安装里 `ui_style` 早就被写过 `m3`，单纯改默认值对它们不起作用；
 * 因此首次运行本版本时做一次迁移：仅当存的还是旧默认值 `m3` 时改成 `expressive`，
 * 并把本 key 置 true。之后用户在设置页选什么就永远是什么，不再被干预。
 */
internal const val PREF_EXPRESSIVE_DEFAULT_APPLIED = "expressive_default_applied"

/**
 * Expressive 版式与几何 token（数值取自 M3 Expressive 规范，不涉及任何颜色）。
 */
internal object ExpressiveSize {

    /** 浮动工具栏胶囊高度（官方 `FloatingToolbarDefaults.ContainerSize` 同为 64dp）。 */
    val NavHeight = 64.dp

    /** 胶囊距屏幕底部外边距。 */
    val NavBottomMargin = 10.dp

    /** 胶囊左右安全外边距。 */
    val NavHorizontalMargin = 16.dp

    /** 胶囊最大宽度上限（平板/横屏不无限拉伸）。 */
    val NavMaxWidth = 460.dp

    /** 与胶囊同基线并列的高对比 FAB 尺寸。 */
    val FabSize = 56.dp

    /** 胶囊与 FAB 之间的水平间隙。 */
    val FabGap = 8.dp

    /** FAB 大圆角半径（`16.dp`–`18.dp`，与全圆胶囊形成 Google 招牌形状反差）。 */
    val FabCorner = 18.dp

    /** 导航项按压时的圆角方形常驻半径（形变目标）。 */
    val NavTabPressRadius = 14.dp

    /** 平板左侧 Rail 内嵌 FAB 尺寸。 */
    val RailFabSize = 52.dp

    /** 小屏紧凑断点：低于此宽度启用“未选中项仅图标”。 */
    val CompactWidthBreakpoint = 400.dp

    /** 二课页收起态实色圆钮尺寸（与既有视觉对齐，纯实色，无模糊）。 */
    val CollapsedDotSize = 48.dp

    /** 课表网格拉到底时，晚课与胶囊之间额外留的呼吸量。 */
    val GridBreath = 8.dp

    /** 分段卡片之间的缝隙（Pixel 设置页同款 `2dp`）。 */
    val SegmentedGap = 2.dp

    /** 分段卡片“贴外侧”的大圆角。 */
    val SegmentedEdgeCorner = 24.dp

    /** 分段卡片“贴内侧”的小圆角。 */
    val SegmentedRestCorner = 4.dp

    /** 分段卡片按压/选中时弹性鼓起的圆角。 */
    val SegmentedPressCorner = 16.dp

    /** 成绩页分数徽章（Cookie9 异形）尺寸。 */
    val GradeBadgeSize = 44.dp

    /** 课表“今天”异形徽章尺寸。 */
    val TodayBadgeSize = 26.dp
}

/** 全胶囊形状：任意宽高均呈半圆端，等价于 M3 Expressive Toolbar 的容器形状。 */
internal val ExpressiveCapsuleShape: Shape = RoundedCornerShape(percent = 50)

/** 高对比 FAB 形状：大圆角方形（非正圆），与左侧全圆胶囊形成形状反差。 */
internal val ExpressiveFabShape: Shape = RoundedCornerShape(ExpressiveSize.FabCorner)

/** 课表课程块形状：Expressive 下更饱满的 `14dp` 圆角。 */
internal val ExpressiveCourseShape: Shape = RoundedCornerShape(14.dp)

/** 导航项按压瞬间的圆角方形。 */
internal val ExpressiveNavPressShape: Shape = RoundedCornerShape(ExpressiveSize.NavTabPressRadius)

/**
 * Expressive 动效取值入口：**全部转发到官方 `MaterialTheme.motionScheme`**。
 *
 * 这样调用处不需要每处都写 `MaterialTheme.motionScheme.xxxSpec<T>()`，
 * 同时保证 100% 使用官方弹簧曲线（不存在线性 tween）。
 */
internal object ExpressiveMotion {

    /** 常规位移动效（弹簧）。 */
    @Composable
    fun <T> spatialMedium(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultSpatialSpec()

    /** 轻过冲位移动效（更快、更有弹性）。 */
    @Composable
    fun <T> spatialBouncy(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.fastSpatialSpec()

    /** 效果类（颜色、透明度）快速跟随。 */
    @Composable
    fun <T> effectFast(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultEffectsSpec()
}

/**
 * 非动态取色时的 Expressive 配色：由既有 M3 调色板派生（保持品牌主色，微调表面层次）。
 */
internal fun expressivePalette(isDark: Boolean): AppPalette {
    val base = resolveAppPalette(isDark = isDark, uiStyle = UI_STYLE_M3)
    val tint = if (isDark) 0.12f else 0.06f
    return base.copy(
        background = lerp(base.background, base.primary, tint * 0.30f),
        surface = lerp(base.surface, base.primary, tint * 0.45f),
        surfaceContainerLow = lerp(base.surfaceContainerLow, base.primary, tint * 0.80f),
        surfaceContainer = lerp(base.surfaceContainer, base.primary, tint * 0.90f),
        surfaceContainerHigh = lerp(base.surfaceContainerHigh, base.primary, tint),
        gridLine = lerp(base.gridLine, base.primary, tint * 0.55f),
        isClassic = false,
    )
}

/**
 * 把任意 [ColorScheme]（官方 dynamic / expressive / 自建）映射成页面用的 [AppPalette]。
 *
 * 这一步是「动态取色」真正生效的关键：只换 `MaterialTheme.colorScheme` 而不同步 `LocalAppPalette`，
 * 会让课表背景、网格线、文字层次停留在旧色板，出现“控件变了、页面没变”的割裂感。
 * 每个槽位都直接取自 ColorScheme，无任何硬编码色值。
 */
internal fun expressivePaletteFromScheme(scheme: ColorScheme, isDark: Boolean): AppPalette = AppPalette(
    isDark = isDark,
    isClassic = false,
    background = scheme.background,
    surface = scheme.surface,
    surfaceContainerLow = scheme.surfaceContainerLow,
    surfaceContainer = scheme.surfaceContainer,
    surfaceContainerHigh = scheme.surfaceContainerHigh,
    primary = scheme.primary,
    onPrimary = scheme.onPrimary,
    primaryContainer = scheme.primaryContainer,
    onPrimaryContainer = scheme.onPrimaryContainer,
    secondaryContainer = scheme.secondaryContainer,
    onSecondaryContainer = scheme.onSecondaryContainer,
    textPrimary = scheme.onSurface,
    textSecondary = scheme.onSurfaceVariant,
    textMuted = scheme.onSurfaceVariant.copy(alpha = 0.72f),
    outlineVariant = scheme.outlineVariant,
    gridLine = scheme.outlineVariant.copy(alpha = 0.55f),
    nowPointer = scheme.error,
    freeBg = scheme.tertiaryContainer,
    freeText = scheme.onTertiaryContainer,
    urgentBg = scheme.errorContainer,
    urgentText = scheme.onErrorContainer,
    danger = scheme.error,
)

/**
 * Emphasized 排版：M3 Expressive 的加粗强调字阶（1.5.0 稳定 API）。
 *
 * 抽成函数的唯一原因是让调用处读起来是“语义”（我要强调大标题），而不是一串 typography 名字。
 */
internal object ExpressiveType {

    /** 页面级大标题，如课表页「第 14 周」。 */
    val headline: TextStyle
        @Composable get() = MaterialTheme.typography.headlineMediumEmphasized

    /** 分组标题 / 卡片主标题。 */
    val title: TextStyle
        @Composable get() = MaterialTheme.typography.titleLargeEmphasized

    /** 次级标题 / 列表项标题。 */
    val titleMedium: TextStyle
        @Composable get() = MaterialTheme.typography.titleMediumEmphasized

    /** 按钮 / 标签文字。 */
    val label: TextStyle
        @Composable get() = MaterialTheme.typography.labelLargeEmphasized

    /** 成绩页 GPA 总览强调大字。 */
    val display: TextStyle
        @Composable get() = MaterialTheme.typography.displaySmallEmphasized
}

/**
 * Expressive 主题根。
 *
 * 仅在 `uiStyle == UI_STYLE_EXPRESSIVE` 时由 `TimetableTheme` 调用；
 * `colorScheme` 可能来自官方动态取色、`expressiveLightColorScheme()` 或既有品牌色板，
 * 本函数只负责挂上 `MotionScheme.expressive()`，不再改写任何颜色。
 */
@Composable
internal fun ExpressiveThemeRoot(
    colorScheme: ColorScheme,
    content: @Composable () -> Unit,
) {
    val motionScheme = remember { MotionScheme.expressive() }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motionScheme,
        content = content,
    )
}

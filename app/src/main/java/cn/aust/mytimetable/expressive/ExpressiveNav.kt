@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable.expressive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.AppIcons
import cn.aust.mytimetable.LocalAppPalette
import cn.aust.mytimetable.NAV_STYLE_CLASSIC
import cn.aust.mytimetable.NAV_STYLE_FLOATING
import cn.aust.mytimetable.supportsLiveBlur
import cn.aust.mytimetable.tabCenterFraction
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * 一级导航项。
 */
internal data class ExpressiveNavItem(
    val id: String,
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
)

/**
 * Expressive 版导航形态决策（与「导航栏布局」三选项严格一致）：
 * - `floating`：手机与平板统一用底部居中胶囊；
 * - `classic`：手机贴边底栏 / 平板左侧 Rail（无浮动胶囊）；
 * - `auto`：手机底部胶囊 + 同基线 FAB，平板左侧 Rail + 栏内 FAB。
 */
internal fun shouldUseExpressiveFloatingNav(navStyle: String, isTabletLayout: Boolean): Boolean =
    when (navStyle) {
        NAV_STYLE_FLOATING -> true
        NAV_STYLE_CLASSIC -> false
        else -> !isTabletLayout
    }

/**
 * 悬浮胶囊模式下需要为内容预留的底部避让高度。
 */
internal fun expressiveNavBottomClearance(visible: Boolean, navBarInsetBottom: Dp): Dp {
    if (!visible) return 0.dp
    return ExpressiveSize.NavHeight + ExpressiveSize.NavBottomMargin + 10.dp + navBarInsetBottom
}

/**
 * 课表页专用的额外避让（FAB 与胶囊同基线并排，仅留呼吸余量）。
 */
internal fun expressiveTimetableClearance(baseClearance: Dp, hasInlineFab: Boolean): Dp =
    if (hasInlineFab) baseClearance + 10.dp else baseClearance

/** 是否处于小屏紧凑宽度（用于收紧选中项权重与字号）。 */
internal fun expressiveCompactForWidth(availableWidth: Dp): Boolean =
    availableWidth < ExpressiveSize.CompactWidthBreakpoint

/**
 * 底部悬浮底栏 = **M3 Expressive 磨砂流光胶囊 + 同基线高对比 FAB**。
 *
 * - 支持实时模糊的原生 Android 12+/13+ 设备：启用 `Haze` 实时毛玻璃 + Gemini 多色 AGSL 边缘流光；
 * - 卓易通容器 / 低版本系统 / 用户关闭磨砂开关：平滑降级为 100% 实心官方 `HorizontalFloatingToolbar`；
 * - 单一弹簧标量 `fabProgress` 同步驱动 FAB 槽位宽与胶囊预算，360dp 手机零越界。
 */
@Composable
internal fun ExpressiveNavDock(
    tabs: List<ExpressiveNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onAddCourse: () -> Unit,
    showAddFab: Boolean,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    liveBlurEnabled: Boolean = false,
    syncing: Boolean = false,
    onReselect: ((Int) -> Unit)? = null,
) {
    val baseDensity = LocalDensity.current
    val navDensity = remember(baseDensity) {
        Density(baseDensity.density, fontScale = baseDensity.fontScale.coerceAtMost(1.15f))
    }
    val scheme = MaterialTheme.motionScheme
    val useFrostedGlass = liveBlurEnabled && hazeState != null && supportsLiveBlur()

    val fabProgress by animateFloatAsState(
        targetValue = if (showAddFab) 1f else 0f,
        animationSpec = scheme.defaultSpatialSpec<Float>(),
        label = "expressiveFabProgress",
    )
    val t = fabProgress.coerceIn(0f, 1f)

    CompositionLocalProvider(LocalDensity provides navDensity) {
        BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val compact = expressiveCompactForWidth(maxWidth)
            val fabSlotWidth = (ExpressiveSize.FabSize + ExpressiveSize.FabGap) * t
            val barBudget = (maxWidth - ExpressiveSize.NavHorizontalMargin * 2 - fabSlotWidth)
                .coerceAtLeast(120.dp)
            val barWidth = minOf(barBudget, ExpressiveSize.NavMaxWidth)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(modifier = Modifier.width(barWidth)) {
                    ExpressiveNavBar(
                        tabs = tabs,
                        selectedIndex = selectedIndex,
                        onSelect = onSelect,
                        compact = compact,
                        hazeState = hazeState,
                        liveBlurEnabled = useFrostedGlass,
                        syncing = syncing,
                        onReselect = onReselect,
                    )
                }

                if (t > 0.01f) {
                    Box(
                        modifier = Modifier
                            .width(fabSlotWidth)
                            .height(ExpressiveSize.FabSize),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .wrapContentSize(align = Alignment.CenterEnd, unbounded = true),
                        ) {
                            ExpressiveAddFab(
                                onClick = onAddCourse,
                                enabled = showAddFab,
                                liveGlowEnabled = useFrostedGlass,
                                syncing = syncing,
                                modifier = Modifier.graphicsLayer {
                                    transformOrigin = TransformOrigin(1f, 0.5f)
                                    scaleX = t
                                    scaleY = t
                                    alpha = ((t - 0.10f) / 0.90f).coerceIn(0f, 1f)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 胶囊本体：
 * - 开启实时磨砂时：`Haze` 实时背景模糊 + Tonal 半透明底 + Gemini 多色 AGSL 边缘流光 + 菲涅尔高光边；
 * - 关闭或安全降级时：100% 实心官方 `HorizontalFloatingToolbar`（Vibrant 色板）。
 */
@Composable
internal fun ExpressiveNavBar(
    tabs: List<ExpressiveNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    liveBlurEnabled: Boolean = false,
    syncing: Boolean = false,
    onReselect: ((Int) -> Unit)? = null,
) {
    if (tabs.isEmpty()) return

    val palette = LocalAppPalette.current
    val scheme = MaterialTheme.motionScheme
    val useFrostedGlass = liveBlurEnabled && hazeState != null && supportsLiveBlur()

    val targetFraction = tabCenterFraction(selectedIndex, tabs.size)
    val animatedCenterFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = scheme.defaultSpatialSpec(),
        label = "expressiveActiveFraction",
    )
    var lastTapOffset by remember { mutableStateOf(Offset.Zero) }
    var tapPulse by remember { mutableFloatStateOf(0f) }
    val animatedTapStrength by animateFloatAsState(
        targetValue = tapPulse,
        animationSpec = if (tapPulse > 0.5f) scheme.fastEffectsSpec() else scheme.defaultEffectsSpec(),
        label = "expressiveTapPulse",
    )

    val content: @Composable RowScope.() -> Unit = {
        tabs.forEachIndexed { index, item ->
            ExpressiveNavTab(
                item = item,
                selected = index == selectedIndex,
                compact = compact,
                frosted = useFrostedGlass,
                onClick = {
                    if (index == selectedIndex) onReselect?.invoke(index) else onSelect(index)
                },
            )
        }
    }

    val activeHaze = if (useFrostedGlass) hazeState else null
    if (activeHaze != null) {
        val blurTint = if (palette.isDark) {
            palette.surfaceContainerLow.copy(alpha = 0.62f)
        } else {
            palette.surface.copy(alpha = 0.64f)
        }
        val glassBorder = remember(palette.isDark, palette.primary) {
            Brush.linearGradient(
                colors = if (palette.isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.30f),
                        palette.primary.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.10f),
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.92f),
                        palette.primaryContainer.copy(alpha = 0.68f),
                        Color.White.copy(alpha = 0.48f),
                    )
                },
            )
        }
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(ExpressiveSize.NavHeight)
                .shadow(
                    elevation = if (palette.isDark) 16.dp else 14.dp,
                    shape = ExpressiveCapsuleShape,
                    clip = false,
                    ambientColor = if (palette.isDark) Color(0x66000000) else palette.primary.copy(alpha = 0.14f),
                    spotColor = if (palette.isDark) Color(0x55000000) else palette.primary.copy(alpha = 0.20f),
                )
                .clip(ExpressiveCapsuleShape)
                .hazeEffect(state = activeHaze) {
                    blurEnabled = true
                    blurRadius = 24.dp
                    noiseFactor = 0f
                    tints = listOf(HazeTint(blurTint))
                    fallbackTint = HazeTint(palette.primaryContainer)
                }
                .geminiCapsuleGlow(
                    enabled = true,
                    activeCenterFraction = animatedCenterFraction,
                    touchOffset = lastTapOffset,
                    touchStrength = animatedTapStrength,
                    boosted = syncing || animatedTapStrength > 0.15f,
                    frostedRim = true,
                )
                .border(BorderStroke(0.9.dp, glassBorder), ExpressiveCapsuleShape)
                .pointerInput(tabs.size) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = down.changes.firstOrNull { it.pressed }
                            if (pressed != null) {
                                lastTapOffset = pressed.position
                                tapPulse = 1f
                                do {
                                    val next = awaitPointerEvent(PointerEventPass.Initial)
                                } while (next.changes.any { it.pressed })
                                tapPulse = 0f
                            }
                        }
                    }
                }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    } else {
        ExpressiveOfficialToolbar(
            expanded = true,
            modifier = modifier
                .fillMaxWidth()
                .height(ExpressiveSize.NavHeight),
            content = content,
        )
    }
}

/**
 * 官方 `HorizontalFloatingToolbar` 的唯一封装点（Vibrant 实色，作为安全态与关闭磨砂态外观）。
 */
@Composable
private fun ExpressiveOfficialToolbar(
    expanded: Boolean,
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    HorizontalFloatingToolbar(
        expanded = expanded,
        modifier = modifier,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        shape = ExpressiveCapsuleShape,
        content = content,
    )
}

/**
 * 单个导航项：选中项“图标 + 文字”并弹性加宽；**按压时圆角从全圆胶囊 Q 弹收成 `14dp` 方形**。
 */
@Composable
private fun RowScope.ExpressiveNavTab(
    item: ExpressiveNavItem,
    selected: Boolean,
    compact: Boolean,
    frosted: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val scheme = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val targetWeight = when {
        !selected -> 1f
        compact -> 1.24f
        else -> 1.40f
    }
    val weight by animateFloatAsState(
        targetValue = targetWeight,
        animationSpec = scheme.defaultSpatialSpec<Float>(),
        label = "expressiveTabWeight_${item.id}",
    )
    // 胶囊高度 56dp → 全圆半径 28dp；按压瞬间收成 14dp 方形，形成 Shape Morphing。
    val corner by animateDpAsState(
        targetValue = if (pressed) ExpressiveSize.NavTabPressRadius else 28.dp,
        animationSpec = scheme.fastSpatialSpec(),
        label = "expressiveTabCorner_${item.id}",
    )
    val tint by animateColorAsState(
        targetValue = when {
            selected && frosted -> palette.onPrimaryContainer
            selected -> palette.onPrimary
            else -> palette.textSecondary
        },
        animationSpec = scheme.fastEffectsSpec(),
        label = "expressiveTabTint_${item.id}",
    )
    val pill by animateColorAsState(
        targetValue = when {
            selected && frosted -> palette.primaryContainer.copy(alpha = if (palette.isDark) 0.72f else 0.88f)
            selected -> palette.primary
            else -> Color.Transparent
        },
        animationSpec = scheme.fastEffectsSpec(),
        label = "expressiveTabPill_${item.id}",
    )

    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(corner))
            .background(pill)
            // 按下那一下，边缘叠一圈色相偏移的加色高光（BlendMode.Plus），松开弹簧回落。
            .aiEnergyRimGlow(pressed, RoundedCornerShape(corner))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = item.filledIcon,
                    contentDescription = item.label,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = item.label,
                    fontSize = if (compact) 9.sp else 9.5.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                )
            }
        } else {
            Icon(
                imageVector = item.outlinedIcon,
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * 与胶囊同基线的高对比 FAB：官方 `FloatingToolbarDefaults.VibrantFloatingActionButton`，
 * 开启流光时外沿同步流过与胶囊同源的 Gemini 多色 AGSL 边缘光晕。
 */
@Composable
internal fun ExpressiveAddFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    liveGlowEnabled: Boolean = false,
    syncing: Boolean = false,
) {
    val scheme = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) ExpressiveSize.FabCorner / 2 else ExpressiveSize.FabCorner,
        animationSpec = scheme.fastSpatialSpec(),
        label = "expressiveFabCorner",
    )
    val cornerPx = with(density) { corner.toPx() }
    if (enabled) {
        FloatingToolbarDefaults.VibrantFloatingActionButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            modifier = modifier
                .size(ExpressiveSize.FabSize)
                .geminiCapsuleGlow(
                    enabled = liveGlowEnabled,
                    cornerRadiusPx = cornerPx,
                    boosted = pressed || syncing,
                    frostedRim = false,
                    overlay = true,
                )
                .aiEnergyRimGlow(pressed && !liveGlowEnabled, RoundedCornerShape(corner)),
            shape = RoundedCornerShape(corner),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            interactionSource = interaction,
        ) {
            Icon(
                imageVector = AppIcons.Add,
                contentDescription = "添加课程",
                modifier = Modifier.size(24.dp),
            )
        }
    } else {
        // 禁用态：用同尺寸实心容器占位，避免“先消失再出现”的跳动。
        Box(
            modifier = modifier
                .size(ExpressiveSize.FabSize)
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Add,
                contentDescription = "添加课程",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * 平板左侧 Rail 的栏内 FAB（52dp，实色高对比，零模糊）。
 */
@Composable
internal fun ExpressiveRailFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(ExpressiveSize.RailFabSize)
            .shadow(elevation = 2.dp, shape = ExpressiveFabShape, clip = false)
            .clip(ExpressiveFabShape)
            .background(palette.primary)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = AppIcons.Add,
            contentDescription = "添加课程",
            tint = palette.onPrimary,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * 二课页收起态的右下实色圆钮（纯实色，零模糊、零着色器、零 RenderEffect，保证 WebView 零闪烁）。
 */
@Composable
internal fun ExpressiveCollapsedNavDot(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(ExpressiveSize.CollapsedDotSize)
            .shadow(
                elevation = if (palette.isDark) 10.dp else 8.dp,
                shape = CircleShape,
                clip = false,
            )
            .clip(CircleShape)
            .background(palette.primaryContainer)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = AppIcons.GridView,
            contentDescription = "展开导航栏",
            tint = palette.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * 平板左侧 Expressive Rail（Vibrant 选中药丸 + 栏内撞色 FAB，零模糊）。
 */
@Composable
internal fun ExpressiveNavigationRail(
    tabs: List<ExpressiveNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    showAddFab: Boolean,
    onAddCourse: () -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    val palette = LocalAppPalette.current
    val scheme = MaterialTheme.motionScheme
    Row(modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = palette.surfaceContainerLow,
            modifier = Modifier.fillMaxHeight(),
            windowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Start,
            ),
            header = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                ) {
                    header()
                    AnimatedVisibility(
                        visible = showAddFab,
                        enter = scaleIn(scheme.defaultSpatialSpec(), initialScale = 0.7f) +
                            fadeIn(scheme.defaultEffectsSpec()),
                        exit = scaleOut(scheme.defaultSpatialSpec(), targetScale = 0.7f) +
                            fadeOut(scheme.defaultEffectsSpec()),
                    ) {
                        ExpressiveRailFab(
                            onClick = onAddCourse,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            },
        ) {
            tabs.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelect(index) },
                    icon = {
                        Icon(
                            imageVector = if (selected) item.filledIcon else item.outlinedIcon,
                            contentDescription = item.label,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    label = {
                        Text(item.label, fontSize = 11.sp, maxLines = 1)
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = palette.onPrimary,
                        selectedTextColor = palette.primary,
                        indicatorColor = palette.primary,
                        unselectedIconColor = palette.textSecondary,
                        unselectedTextColor = palette.textSecondary,
                    ),
                )
            }
        }
        VerticalDivider(
            thickness = 0.6.dp,
            color = palette.outlineVariant.copy(alpha = 0.55f),
        )
    }
}

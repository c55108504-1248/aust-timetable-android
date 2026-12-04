package cn.aust.mytimetable

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import org.intellij.lang.annotations.Language
import java.io.File
import kotlin.math.roundToInt

internal const val NAV_STYLE_AUTO = "auto"
internal const val NAV_STYLE_FLOATING = "floating"
internal const val NAV_STYLE_CLASSIC = "classic"

internal fun shouldUseFloatingNav(
    navStyle: String,
    isTabletLayout: Boolean,
    uiStyle: String = UI_STYLE_M3,
): Boolean = when (navStyle) {
    NAV_STYLE_FLOATING -> true
    NAV_STYLE_CLASSIC -> false
    else -> uiStyle != UI_STYLE_CLASSIC && !isTabletLayout
}

/**
 * Detects HarmonyOS NEXT Android compatibility containers (such as Huawei 卓易通 / DroiTong,
 * which run Android inside iSulad / anco containers with a virtualized OpenGL/Skia bridge where
 * offscreen RenderEffect/RuntimeShader pipelines can flicker or crash).
 */
internal fun detectVirtualizedContainer(
    cgroupText: String?,
    fingerprint: String,
    hardware: String,
    board: String,
    product: String,
    brand: String,
): Boolean {
    val cgroup = cgroupText.orEmpty().lowercase()
    if (cgroup.contains("isulad") || cgroup.contains("anco") || cgroup.contains("droitong")) {
        return true
    }
    val props = listOf(fingerprint, hardware, board, product, brand).joinToString(" ").lowercase()
    return props.contains("droitong") || props.contains("anco") || props.contains("ohos")
}

internal val isVirtualizedAndroidContainer: Boolean by lazy {
    val cgroup = runCatching { File("/proc/self/cgroup").readText() }.getOrNull()
    detectVirtualizedContainer(
        cgroupText = cgroup,
        fingerprint = Build.FINGERPRINT.orEmpty(),
        hardware = Build.HARDWARE.orEmpty(),
        board = Build.BOARD.orEmpty(),
        product = Build.PRODUCT.orEmpty(),
        brand = Build.BRAND.orEmpty(),
    )
}

/**
 * Checks whether the current Android runtime can safely enable hardware Haze blur & AGSL shaders.
 */
internal fun supportsLiveBlur(
    sdkInt: Int = Build.VERSION.SDK_INT,
    isVirtualized: Boolean = isVirtualizedAndroidContainer,
): Boolean = sdkInt >= Build.VERSION_CODES.S && !isVirtualized

/**
 * Out-of-the-box default enables live Haze blur & AGSL shaders on supported native Android 12+/13+
 * devices, while automatically disabling them on Android < 12 or virtualized containers (DroiTong).
 */
internal fun defaultLiveBlurEnabled(
    sdkInt: Int = Build.VERSION.SDK_INT,
    isVirtualized: Boolean = isVirtualizedAndroidContainer,
): Boolean = supportsLiveBlur(sdkInt = sdkInt, isVirtualized = isVirtualized)

internal enum class LiquidGlassRenderTier {
    /** Android 13+ (API 33+): Haze hardware blur + AGSL RuntimeShader capsule refraction/glow. */
    AGSL_BLUR,

    /** Android 12 (API 31-32): Haze hardware blur + Compose radial/linear gradient speculars. */
    BLUR_GRADIENT,

    /** Solid M3 Expressive capsule / safe frosted surface (default, API 26-30, DroiTong, or user opt-out). */
    FROSTED_FALLBACK,
}

internal fun resolveLiquidGlassTier(
    sdkInt: Int = Build.VERSION.SDK_INT,
    liveBlurEnabled: Boolean = true,
): LiquidGlassRenderTier {
    if (!liveBlurEnabled) return LiquidGlassRenderTier.FROSTED_FALLBACK
    return when {
        sdkInt >= Build.VERSION_CODES.TIRAMISU -> LiquidGlassRenderTier.AGSL_BLUR
        sdkInt >= Build.VERSION_CODES.S -> LiquidGlassRenderTier.BLUR_GRADIENT
        else -> LiquidGlassRenderTier.FROSTED_FALLBACK
    }
}

internal fun tabCenterFraction(index: Int, count: Int): Float {
    if (count <= 1) return 0.5f
    val clamped = index.coerceIn(0, count - 1)
    return (clamped + 0.5f) / count.toFloat()
}

internal val FLOATING_NAV_BAR_HEIGHT = 64.dp
internal val FLOATING_NAV_BOTTOM_MARGIN = 10.dp
internal val FLOATING_NAV_HORIZONTAL_MARGIN = 16.dp
internal val FLOATING_NAV_MAX_WIDTH = 460.dp
internal val FLOATING_TIMETABLE_FAB_SIZE = 56.dp
internal val FLOATING_TIMETABLE_FAB_GAP = 12.dp
internal val COLLAPSED_NAV_DOT_SIZE = 48.dp
internal val COLLAPSED_NAV_DOT_BOTTOM_MARGIN = 68.dp
internal val COLLAPSED_NAV_DOT_END_MARGIN = 16.dp

/**
 * Total vertical clearance reserved beneath scrollable / bottom-pinned content so the
 * floating capsule never hides evening courses, last cards, or WebView bars.
 */
internal fun floatingNavBottomClearance(visible: Boolean, navBarInsetBottom: Dp): Dp {
    if (!visible) return 0.dp
    return FLOATING_NAV_BAR_HEIGHT + FLOATING_NAV_BOTTOM_MARGIN + 10.dp + navBarInsetBottom
}

/**
 * Additional bottom clearance for the Timetable grid when the `+` M3 FAB floats above the
 * right side of the bottom bar so 22:00 Sunday classes remain completely unobstructed.
 */
internal fun timetableBottomClearance(baseClearance: Dp, hasBottomOverlayFab: Boolean): Dp =
    if (hasBottomOverlayFab) {
        baseClearance + FLOATING_TIMETABLE_FAB_SIZE + FLOATING_TIMETABLE_FAB_GAP
    } else {
        baseClearance
    }

internal fun shouldShowExpandedFloatingNav(
    inSettings: Boolean,
    isSecondClassTab: Boolean,
    secondClassBarCollapsed: Boolean,
): Boolean = !inSettings && !(isSecondClassTab && secondClassBarCollapsed)

internal fun shouldShowCollapsedNavDot(
    inSettings: Boolean,
    isSecondClassTab: Boolean,
    secondClassBarCollapsed: Boolean,
): Boolean = !inSettings && isSecondClassTab && secondClassBarCollapsed

internal fun secondClassBottomClearance(
    expandedNavVisible: Boolean,
    navBarInsetBottom: Dp,
): Dp = if (expandedNavVisible) {
    floatingNavBottomClearance(visible = true, navBarInsetBottom = navBarInsetBottom)
} else {
    navBarInsetBottom
}

internal data class TimelineGridMetrics(
    val needsScroll: Boolean,
    val canvasHeight: Dp,
    val bottomSpacer: Dp,
)

/**
 * 课表网格「一屏看完全天 08:00—21:00」的判定。
 *
 * 关键点：只要扣掉底栏避让后仍有 [minComfortHeight] 的可视高度，就不滚动——
 * 画布直接等于可视高度，晚课（19:20—21:00）落在避让区上方，不会再被悬浮胶囊压住。
 * 只有屏幕实在太矮（横屏、分屏、小屏机）才退回滚动，并保留避让 Spacer。
 */
internal fun computeTimelineGridMetrics(
    availableHeight: Dp,
    bottomClearance: Dp,
    minComfortHeight: Dp = 380.dp,
    scrollComfortHeight: Dp = 540.dp,
): TimelineGridMetrics {
    val effectiveHeight = (availableHeight - bottomClearance).coerceAtLeast(120.dp)
    val needsScroll = effectiveHeight < minComfortHeight
    return if (needsScroll) {
        TimelineGridMetrics(
            needsScroll = true,
            canvasHeight = maxOf(scrollComfortHeight, minComfortHeight),
            bottomSpacer = bottomClearance,
        )
    } else {
        TimelineGridMetrics(
            needsScroll = false,
            canvasHeight = effectiveHeight,
            bottomSpacer = 0.dp,
        )
    }
}

@Language("AGSL")
private const val LIQUID_GLASS_CAPSULE_SHADER = """
uniform float2 resolution;
uniform float2 activeCenter;
uniform float2 touchCenter;
uniform float tabWidth;
uniform float touchStrength;
uniform half4 glowColor;
uniform half4 rimColor;
uniform float isDark;

half4 main(float2 fragCoord) {
    float2 safeRes = max(resolution, float2(1.0, 1.0));
    float2 halfSize = safeRes * 0.5;
    float r = min(halfSize.x, halfSize.y);
    float2 p = fragCoord - halfSize;
    float2 q = abs(p) - float2(max(halfSize.x - r, 0.0), 0.0);
    float sdf = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    float edgeDist = max(-sdf, 0.0);

    float2 uv = fragCoord / safeRes;

    // Fresnel glass bevel band around the capsule perimeter
    float rimBand = exp(-edgeDist / 6.0);
    float topBias = clamp(1.0 - uv.y * 1.35, 0.0, 1.0);
    float diagonalSpec = clamp(0.85 - uv.y * 0.85 - (uv.x - 0.5) * 0.20, 0.0, 1.0);
    float innerSheen = exp(-edgeDist / 13.0) * (0.32 + 0.68 * topBias);

    // Smooth mercury glow gliding behind the selected tab
    float safeTabW = max(tabWidth, 40.0);
    float dx = (fragCoord.x - activeCenter.x) / (safeTabW * 0.72);
    float dy = (fragCoord.y - halfSize.y) / max(halfSize.y * 0.80, 1.0);
    float activeSpot = exp(-(dx * dx + dy * dy) * 2.0);
    float activeRim = rimBand * exp(-abs(fragCoord.x - activeCenter.x) / (safeTabW * 0.65));

    // Tap ripple boost
    float tDist = distance(fragCoord, touchCenter) / max(safeRes.y * 0.85, 1.0);
    float tapGlow = exp(-(tDist * tDist) * 2.5) * touchStrength;

    float rimGain = mix(0.54, 0.24, isDark);
    float sheenGain = mix(0.30, 0.11, isDark);
    float spotGain = mix(0.22, 0.34, isDark);

    half3 whiteLight = rimColor.rgb * (
        rimBand * (0.38 + 0.62 * diagonalSpec) * rimGain +
        innerSheen * sheenGain +
        activeRim * 0.14
    );
    half3 accentLight = glowColor.rgb * (activeSpot * spotGain + tapGlow * 0.28);

    float totalAlpha = clamp(
        rimBand * rimGain * (0.38 + 0.62 * diagonalSpec) +
        innerSheen * sheenGain +
        activeSpot * spotGain * 0.72 +
        activeRim * 0.12 +
        tapGlow * 0.24,
        0.0,
        1.0
    );

    // Premultiplied alpha output required by Compose ShaderBrush
    half3 premulRgb = clamp(whiteLight + accentLight, half3(0.0), half3(1.0));
    return half4(premulRgb, half(totalAlpha));
}
"""

internal data class FloatingNavTabItem(
    val id: String,
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
)

private fun liquidGlassBlurTint(isDark: Boolean): Color =
    if (isDark) Color(0x99171C26) else Color(0x94F1F4FB)

private fun liquidGlassBorderBrush(isDark: Boolean): Brush = if (isDark) {
    Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.28f),
            Color(0xFFA8C7FA).copy(alpha = 0.18f),
            Color.White.copy(alpha = 0.08f),
        ),
    )
} else {
    Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.96f),
            Color(0xFFD3E3FD).copy(alpha = 0.72f),
            Color(0xFFA8C7FA).copy(alpha = 0.45f),
        ),
    )
}

@Composable
internal fun FloatingLiquidGlassNavBar(
    tabs: List<FloatingNavTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState?,
    liveBlurEnabled: Boolean,
    modifier: Modifier = Modifier,
    onReselect: ((Int) -> Unit)? = null,
) {
    if (tabs.isEmpty()) return

    val palette = LocalAppPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tier = remember(liveBlurEnabled) { resolveLiquidGlassTier(liveBlurEnabled = liveBlurEnabled) }
    val useHazeBlur = liveBlurEnabled && hazeState != null && tier != LiquidGlassRenderTier.FROSTED_FALLBACK

    val targetFraction = tabCenterFraction(selectedIndex, tabs.size)
    val animatedCenterFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "floatingNavPill",
    )

    var lastTapOffset by remember { mutableStateOf(Offset.Zero) }
    var tapPulse by remember { mutableFloatStateOf(0f) }
    val animatedTapStrength by animateFloatAsState(
        targetValue = tapPulse,
        animationSpec = tween(durationMillis = if (tapPulse > 0.5f) 110 else 360),
        label = "floatingNavTapPulse",
    )

    val blurTintColor = liquidGlassBlurTint(palette.isDark)
    val solidContainerColor = palette.surfaceContainerLow
    val glassBorderBrush = remember(palette.isDark) { liquidGlassBorderBrush(palette.isDark) }

    // Solid M3 Expressive capsule uses crisp primaryContainer active pill; live blur uses translucent highlight.
    val pillColor = if (useHazeBlur) {
        palette.primaryContainer.copy(alpha = if (palette.isDark) 0.55f else 0.78f)
    } else {
        palette.primaryContainer
    }
    val glowColor = palette.primary
    val rimColor = Color.White

    // Only attach HazeEffectNode when live GPU blur is active; otherwise use solid M3 SurfaceContainerLow
    // with zero RenderEffect / RenderScript / OnPreDrawListener overhead (critical for WebView & DroiTong).
    val surfaceBackdropModifier = if (useHazeBlur) {
        Modifier.hazeEffect(state = hazeState) {
            blurEnabled = true
            blurRadius = 24.dp
            noiseFactor = 0f
            tints = listOf(HazeTint(blurTintColor))
            fallbackTint = HazeTint(solidContainerColor)
        }
    } else {
        Modifier.background(solidContainerColor)
    }

    val overlayModifier = if (useHazeBlur) {
        Modifier.liquidGlassOverlay(
            tier = tier,
            centerFraction = animatedCenterFraction,
            tabCount = tabs.size,
            touchOffset = lastTapOffset,
            touchStrength = animatedTapStrength,
            glowColor = glowColor,
            rimColor = rimColor,
            isDark = palette.isDark,
        )
    } else {
        Modifier
    }

    val borderModifier = if (useHazeBlur) {
        Modifier.border(BorderStroke(0.9.dp, glassBorderBrush), CircleShape)
    } else {
        Modifier.border(
            BorderStroke(0.8.dp, palette.outlineVariant.copy(alpha = if (palette.isDark) 0.45f else 0.55f)),
            CircleShape,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = FLOATING_NAV_HORIZONTAL_MARGIN)
            .widthIn(max = FLOATING_NAV_MAX_WIDTH)
            .fillMaxWidth()
            .height(FLOATING_NAV_BAR_HEIGHT)
            .shadow(
                elevation = if (useHazeBlur) {
                    if (palette.isDark) 18.dp else 16.dp
                } else {
                    if (palette.isDark) 10.dp else 8.dp
                },
                shape = CircleShape,
                clip = false,
                ambientColor = if (palette.isDark) Color(0x66000000) else Color(0x1F0F172A),
                spotColor = if (palette.isDark) Color(0x55000000) else Color(0x240B57D0),
            )
            .clip(CircleShape)
            .then(surfaceBackdropModifier)
            .then(overlayModifier)
            .then(borderModifier)
            .pointerInput(useHazeBlur, tabs.size) {
                if (!useHazeBlur) return@pointerInput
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
            },
    ) {
        val horizontalInset = 6.dp
        val innerWidth = (maxWidth - horizontalInset * 2).coerceAtLeast(1.dp)
        val tabWidth = innerWidth / tabs.size
        val pillWidth = (tabWidth - 4.dp).coerceAtLeast(36.dp)
        val pillOffsetX = horizontalInset +
            (innerWidth * animatedCenterFraction) -
            (pillWidth / 2)

        // Gliding M3 PrimaryContainer indicator pill behind the selected tab
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    IntOffset(
                        x = with(density) { pillOffsetX.toPx() }.roundToInt(),
                        y = 0,
                    )
                }
                .width(pillWidth)
                .height(FLOATING_NAV_BAR_HEIGHT - 12.dp)
                .clip(CircleShape)
                .background(pillColor),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val itemScale by animateFloatAsState(
                    targetValue = if (selected) 1.05f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "tabScale_${tab.id}",
                )
                val itemTint by animateColorAsState(
                    targetValue = if (selected) {
                        palette.onPrimaryContainer
                    } else {
                        palette.textSecondary
                    },
                    animationSpec = tween(180),
                    label = "tabTint_${tab.id}",
                )

                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (selected) {
                                    onReselect?.invoke(index)
                                } else {
                                    onSelect(index)
                                }
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (selected) tab.filledIcon else tab.outlinedIcon,
                        contentDescription = tab.label,
                        tint = itemTint,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            },
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = itemTint,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        style = TextStyle(
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Pure-Compose M3 circular FloatingActionButton toggle shown over Second Class WebView.
 * Deliberately avoids Haze/RenderEffect/RuntimeShader so WebView rendering stays flicker-free
 * across all Android devices and virtualized containers (e.g., Huawei 卓易通).
 */
@Composable
internal fun CollapsedLiquidGlassNavDot(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(COLLAPSED_NAV_DOT_SIZE)
            .shadow(
                elevation = if (palette.isDark) 10.dp else 8.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = if (palette.isDark) Color(0x66000000) else Color(0x1F0F172A),
                spotColor = if (palette.isDark) Color(0x55000000) else Color(0x240B57D0),
            )
            .clip(CircleShape)
            .background(palette.primaryContainer)
            .border(
                BorderStroke(0.8.dp, palette.outlineVariant.copy(alpha = if (palette.isDark) 0.35f else 0.45f)),
                CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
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

private fun Modifier.liquidGlassOverlay(
    tier: LiquidGlassRenderTier,
    centerFraction: Float,
    tabCount: Int,
    touchOffset: Offset,
    touchStrength: Float,
    glowColor: Color,
    rimColor: Color,
    isDark: Boolean,
): Modifier = drawWithCache {
    val shaderBundle = if (tier == LiquidGlassRenderTier.AGSL_BLUR && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            val shader = RuntimeShader(LIQUID_GLASS_CAPSULE_SHADER)
            shader to ShaderBrush(shader)
        }.getOrNull()
    } else {
        null
    }

    onDrawBehind {
        var renderedAgsl = false
        if (shaderBundle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val (shader, brush) = shaderBundle
            renderedAgsl = runCatching {
                val safeCount = tabCount.coerceAtLeast(1)
                val tabWidthPx = size.width / safeCount
                val activeX = size.width * centerFraction
                val activeY = size.height * 0.5f
                val tapCenter = if (touchOffset == Offset.Zero) Offset(activeX, activeY) else touchOffset

                shader.setFloatUniform("resolution", size.width, size.height)
                shader.setFloatUniform("activeCenter", activeX, activeY)
                shader.setFloatUniform("touchCenter", tapCenter.x, tapCenter.y)
                shader.setFloatUniform("tabWidth", tabWidthPx)
                shader.setFloatUniform("touchStrength", touchStrength)
                shader.setFloatUniform("glowColor", glowColor.red, glowColor.green, glowColor.blue, 1f)
                shader.setFloatUniform("rimColor", rimColor.red, rimColor.green, rimColor.blue, 1f)
                shader.setFloatUniform("isDark", if (isDark) 1f else 0f)

                drawRoundRect(
                    brush = brush,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
            }.isSuccess
        }

        if (!renderedAgsl) {
            val activeX = size.width * centerFraction
            val activeCenter = Offset(activeX, size.height * 0.5f)
            val radius = (size.width / tabCount.coerceAtLeast(1)) * 0.95f
            val topSpecular = Brush.verticalGradient(
                colors = listOf(
                    rimColor.copy(alpha = if (isDark) 0.12f else 0.36f),
                    Color.Transparent,
                ),
                startY = 0f,
                endY = size.height * 0.52f,
            )
            val spotBrush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = if (isDark) 0.22f else 0.14f),
                    Color.Transparent,
                ),
                center = activeCenter,
                radius = radius.coerceAtLeast(24f),
            )
            val radiusCorner = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(brush = topSpecular, size = Size(size.width, size.height), cornerRadius = radiusCorner)
            drawRoundRect(brush = spotBrush, size = Size(size.width, size.height), cornerRadius = radiusCorner)
        }
    }
}

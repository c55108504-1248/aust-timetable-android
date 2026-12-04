@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable.expressive

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.aust.mytimetable.colorHue
import cn.aust.mytimetable.isVirtualizedAndroidContainer
import cn.aust.mytimetable.tonal

/**
 * 《Google in the AI Era》视觉语言核心层。
 *
 * 三条核心原则：
 * 1. **零空转节能**：所有连续流动相位通过 [rememberEnergyPhase] 按需挂载，
 *    当不可见、收起或退到后台逻辑态时彻底退出 Composition，静止页面零帧唤醒；
 * 2. **色相偏移（Hue-shifting）**：主色 → 电光青（-38°）→ 亮紫（+62°）→ 珊瑚玫红（+112°）
 *    四色光谱配合逐段明度抬升，叠加时不发灰；
 * 3. **1+1=3 加色叠加 + 硬件熔断**：Android 13+ 原生设备走零内存分配的 AGSL `RuntimeShader` +
 *    `ShaderBrush`；鸿蒙卓易通虚拟容器与 Android 12 自动熔断到纯 Compose 渐变或实体态。
 */

private const val AURA_HUE_TO_CYAN = -38f
private const val AURA_HUE_TO_VIOLET = 62f
private const val AURA_HUE_TO_CORAL = 112f

/**
 * 光晕三段色带（纯函数，供顶栏弥散与单元测试使用）：明度逐段抬升 + 色相逐段偏移。
 */
internal fun aiEnergyStops(baseHue: Float, isDark: Boolean): List<Color> {
    val lift = if (isDark) 0.58f else 0.66f
    return listOf(
        tonal(baseHue, 0.78f, lift),
        tonal(baseHue + AURA_HUE_TO_CYAN, 0.88f, (lift + 0.09f).coerceAtMost(0.90f)),
        tonal(baseHue + AURA_HUE_TO_VIOLET, 0.70f, (lift + 0.16f).coerceAtMost(0.94f)),
    )
}

/**
 * Gemini 边缘四色光谱：用于悬浮胶囊与 FAB 的环形流动弥散光晕。
 */
internal fun aiEnergyGeminiStops(baseHue: Float, isDark: Boolean): List<Color> {
    val lift = if (isDark) 0.60f else 0.68f
    return listOf(
        tonal(baseHue, 0.84f, lift),
        tonal(baseHue + AURA_HUE_TO_CYAN, 0.90f, (lift + 0.08f).coerceAtMost(0.90f)),
        tonal(baseHue + AURA_HUE_TO_VIOLET, 0.76f, (lift + 0.14f).coerceAtMost(0.92f)),
        tonal(baseHue + AURA_HUE_TO_CORAL, 0.78f, (lift + 0.10f).coerceAtMost(0.90f)),
    )
}

/** 边缘高光色带：比光晕更亮更饱和，只画 1.6dp 描边，靠 Plus 混合出按压点亮感。 */
internal fun aiEnergyRimStops(baseHue: Float): List<Color> = listOf(
    tonal(baseHue - 24f, 0.90f, 0.78f),
    tonal(baseHue + 18f, 0.96f, 0.88f),
    tonal(baseHue + 74f, 0.86f, 0.84f),
)

/**
 * 同步态顶栏 AGSL 弥散极光着色器（premultiplied alpha 输出）。
 */
private const val AI_AURA_AGSL = """
uniform float2 uSize;
uniform float uPhase;
uniform float uAlpha;
uniform half4 uColorA;
uniform half4 uColorB;
uniform half4 uColorC;

half4 main(float2 p) {
    float2 uv = p / max(uSize, float2(1.0, 1.0));
    float w1 = sin((uv.x * 2.2 + uv.y * 1.4) * 3.14159265 + uPhase) * 0.5 + 0.5;
    float w2 = sin((uv.x * -1.6 + uv.y * 2.8) * 3.14159265 - uPhase * 0.8 + 1.2) * 0.5 + 0.5;
    half3 col = mix(uColorA.rgb, uColorB.rgb, half(w1));
    col = mix(col, uColorC.rgb, half(w2 * 0.6));
    float edge = smoothstep(0.0, 0.14, uv.y) * smoothstep(1.0, 0.86, uv.y);
    float a = clamp(uAlpha * (0.40 + 0.60 * edge), 0.0, 1.0);
    return half4(col * half(a), half(a));
}
"""

/**
 * Gemini 悬浮胶囊与圆角 FAB 边缘弥散流光 + 菲涅尔玻璃高光着色器（premultiplied alpha 输出）。
 */
private const val GEMINI_CAPSULE_GLOW_AGSL = """
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uPhase;
uniform float2 uActiveCenter;
uniform float2 uTouchCenter;
uniform float uTouchStrength;
uniform float uGlowAlpha;
uniform float uRimAlpha;
uniform float uIsDark;
uniform half4 uColorA;
uniform half4 uColorB;
uniform half4 uColorC;
uniform half4 uColorD;

half4 main(float2 fragCoord) {
    float2 safeRes = max(uSize, float2(1.0, 1.0));
    float2 halfSize = safeRes * 0.5;
    float r = clamp(uCornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;
    float2 q = abs(p) - max(halfSize - float2(r), float2(0.0));
    float sdf = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    float edgeDist = max(-sdf, 0.0);

    float aspect = halfSize.x / max(halfSize.y, 1.0);
    float angle = atan(p.y * aspect, p.x);
    float wave = angle + uPhase;
    float w1 = sin(wave) * 0.5 + 0.5;
    float w2 = sin(wave * 1.5 + 2.0943951) * 0.5 + 0.5;
    float w3 = sin(wave * 2.0 - 1.5707963) * 0.5 + 0.5;

    half3 gem = mix(uColorA.rgb, uColorB.rgb, half(w1));
    gem = mix(gem, uColorC.rgb, half(w2 * 0.72));
    gem = mix(gem, uColorD.rgb, half(w3 * 0.48));

    float edgeHalo = exp(-edgeDist / 12.0);
    float rimLine = exp(-edgeDist / 2.3);
    float activeDist = distance(fragCoord, uActiveCenter) / max(safeRes.y * 1.45, 1.0);
    float activeSpot = exp(-(activeDist * activeDist) * 1.8) * edgeHalo;
    float tapDist = distance(fragCoord, uTouchCenter) / max(safeRes.y * 0.95, 1.0);
    float tapSpot = exp(-(tapDist * tapDist) * 2.4) * uTouchStrength;

    float2 uv = fragCoord / safeRes;
    float topFresnel = exp(-edgeDist / 4.0) * clamp(1.0 - uv.y * 1.45, 0.0, 1.0);

    float auraMask = clamp(edgeHalo * 0.44 + rimLine * 0.56 + activeSpot * 0.55 + tapSpot * 0.65, 0.0, 1.0);
    float auraAlpha = auraMask * uGlowAlpha;
    float fresnelAlpha = topFresnel * uRimAlpha * mix(0.56, 0.26, uIsDark);

    half3 rgb = gem * half(auraAlpha) + half3(1.0) * half(fresnelAlpha);
    float totalAlpha = clamp(auraAlpha + fresnelAlpha, 0.0, 1.0);
    return half4(clamp(rgb, half3(0.0), half3(1.0)), half(totalAlpha));
}
"""

/**
 * 着色器能力探测与硬件熔断门禁。
 *
 * 必须同时满足：Android 13+、非鸿蒙卓易通虚拟容器、且 `RuntimeShader` 实例化成功。
 */
internal object AiEnergyShader {

    /** 纯函数判定当前运行环境是否允许使用 AGSL（可在 JVM 单测直接验证）。 */
    fun isSupported(
        sdkInt: Int = Build.VERSION.SDK_INT,
        isVirtualized: Boolean = isVirtualizedAndroidContainer,
    ): Boolean = sdkInt >= Build.VERSION_CODES.TIRAMISU && !isVirtualized

    /** 是否走顶栏 AGSL 分支。 */
    val enabled: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !isVirtualizedAndroidContainer &&
            ShaderFactory.auraAvailable

    /** 是否走胶囊/FAB Gemini AGSL 分支。 */
    val capsuleEnabled: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !isVirtualizedAndroidContainer &&
            ShaderFactory.capsuleAvailable

    /** 创建并绑定一份顶栏着色器画刷；不可用或受虚拟容器熔断时返回 null。 */
    fun createAuraBundle(): Pair<RuntimeShader, ShaderBrush>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isVirtualizedAndroidContainer) {
            ShaderFactory.createAuraBundle()
        } else {
            null
        }

    /** 创建并绑定一份胶囊流光着色器画刷；不可用或受虚拟容器熔断时返回 null。 */
    fun createCapsuleBundle(): Pair<RuntimeShader, ShaderBrush>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isVirtualizedAndroidContainer) {
            ShaderFactory.createCapsuleBundle()
        } else {
            null
        }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object ShaderFactory {
        val auraAvailable: Boolean by lazy { runCatching { RuntimeShader(AI_AURA_AGSL) }.isSuccess }
        val capsuleAvailable: Boolean by lazy { runCatching { RuntimeShader(GEMINI_CAPSULE_GLOW_AGSL) }.isSuccess }

        fun createAuraBundle(): Pair<RuntimeShader, ShaderBrush>? =
            runCatching { RuntimeShader(AI_AURA_AGSL).let { it to ShaderBrush(it) } }.getOrNull()

        fun createCapsuleBundle(): Pair<RuntimeShader, ShaderBrush>? =
            runCatching { RuntimeShader(GEMINI_CAPSULE_GLOW_AGSL).let { it to ShaderBrush(it) } }.getOrNull()
    }
}

/**
 * 按需运行的能量相位时钟：仅在 [running] 为 true 时挂载 `InfiniteTransition`；
 * 退场完成后彻底离开组合树，静止状态下零 Choreographer 帧唤醒。
 */
@Composable
private fun rememberEnergyPhase(
    running: Boolean,
    durationMillis: Int = 7200,
): Float {
    if (!running) return 0f
    val transition = rememberInfiniteTransition(label = "aiEnergyPhase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                this.durationMillis = durationMillis
                0f at 0
                1f at durationMillis
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "aiEnergyPhaseValue",
    )
    return phase
}

/**
 * 同步态弥散光晕：`visible = true` 时弹簧淡入并开始流动，`false` 时弹簧淡出后停止动画时钟。
 *
 * 用在课表顶栏：教务同步期间亮起，同步结束立刻消散且不耗电。
 */
internal fun Modifier.aiEnergySyncAura(visible: Boolean): Modifier = composed {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val baseHue = colorHue(scheme.primary)
    val stops = remember(baseHue, isDark) { aiEnergyStops(baseHue, isDark) }
    val shaderBundle = remember {
        if (AiEnergyShader.enabled) AiEnergyShader.createAuraBundle() else null
    }

    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "aiEnergySyncAura",
    )
    val phase = rememberEnergyPhase(running = visible || progress > 0.01f, durationMillis = 6800)

    drawWithContent {
        drawContent()
        if (progress <= 0.01f) return@drawWithContent
        val alpha = progress * if (isDark) 0.25f else 0.17f
        val shaderDrawn = shaderBundle != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runCatching {
                val (shader, brush) = shaderBundle
                drawAuraWithShader(shader, brush, stops, phase, alpha)
            }.isSuccess
        if (!shaderDrawn) {
            drawAuraWithGradient(stops, phase, alpha)
        }
    }
}

/**
 * Gemini 悬浮胶囊与 FAB 边缘流光层：
 * - 支持 AGSL 的 Android 13+ 原生机：4 色光谱沿胶囊 SDF 外缘流动 + 选中聚焦 + 菲涅尔顶缘高光；
 * - Android 12：纯 Compose 多色渐变边缘高光；
 * - 关闭或退场时零帧时钟、零额外绘制。
 */
internal fun Modifier.geminiCapsuleGlow(
    enabled: Boolean,
    cornerRadiusPx: Float? = null,
    activeCenterFraction: Float = 0.5f,
    touchOffset: Offset = Offset.Zero,
    touchStrength: Float = 0f,
    boosted: Boolean = false,
    frostedRim: Boolean = true,
    overlay: Boolean = false,
): Modifier = composed {
    if (!enabled) return@composed Modifier

    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val baseHue = colorHue(scheme.primary)
    val stops = remember(baseHue, isDark) { aiEnergyGeminiStops(baseHue, isDark) }
    val boost by animateFloatAsState(
        targetValue = if (boosted) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "geminiGlowBoost",
    )
    val phase = rememberEnergyPhase(running = enabled, durationMillis = 7600)

    drawWithCache {
        val shaderBundle = if (
            AiEnergyShader.capsuleEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            AiEnergyShader.createCapsuleBundle()
        } else {
            null
        }

        fun DrawScope.drawGlowLayer() {
            val corner = (cornerRadiusPx ?: (size.height * 0.5f)).coerceIn(1f, minOf(size.width, size.height) * 0.5f)
            val activeCenter = Offset(size.width * activeCenterFraction.coerceIn(0f, 1f), size.height * 0.5f)
            val safeTouch = if (touchOffset == Offset.Zero) activeCenter else touchOffset
            val glowAlpha = (if (isDark) 0.28f else 0.22f) + boost * 0.16f
            val rimAlpha = if (frostedRim) 0.34f else 0.08f

            val shaderDrawn = shaderBundle != null &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                runCatching {
                    val (shader, brush) = shaderBundle
                    shader.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                    shader.setFloatUniform("uCornerRadius", corner)
                    shader.setFloatUniform("uPhase", phase * 6.2831855f)
                    shader.setFloatUniform("uActiveCenter", activeCenter.x, activeCenter.y)
                    shader.setFloatUniform("uTouchCenter", safeTouch.x, safeTouch.y)
                    shader.setFloatUniform("uTouchStrength", touchStrength.coerceIn(0f, 1f))
                    shader.setFloatUniform("uGlowAlpha", glowAlpha)
                    shader.setFloatUniform("uRimAlpha", rimAlpha)
                    shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
                    shader.setFloatUniform("uColorA", stops[0].red, stops[0].green, stops[0].blue, 1f)
                    shader.setFloatUniform("uColorB", stops[1].red, stops[1].green, stops[1].blue, 1f)
                    shader.setFloatUniform("uColorC", stops[2].red, stops[2].green, stops[2].blue, 1f)
                    shader.setFloatUniform("uColorD", stops[3].red, stops[3].green, stops[3].blue, 1f)
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = CornerRadius(corner, corner),
                        blendMode = BlendMode.Plus,
                    )
                }.isSuccess

            if (!shaderDrawn) {
                drawCapsuleGlowFallback(
                    stops = stops,
                    phase = phase,
                    corner = corner,
                    glowAlpha = glowAlpha,
                    frostedRim = frostedRim,
                    isDark = isDark,
                )
            }
        }

        if (overlay) {
            onDrawWithContent {
                drawContent()
                drawGlowLayer()
            }
        } else {
            onDrawBehind {
                drawGlowLayer()
            }
        }
    }
}

/**
 * 边缘能量描边（“1+1=3”加色高光），用于按压瞬间点亮组件轮廓。
 */
internal fun Modifier.aiEnergyRimGlow(active: Boolean, shape: Shape): Modifier = composed {
    val baseHue = colorHue(MaterialTheme.colorScheme.primary)
    val stops = remember(baseHue) { aiEnergyRimStops(baseHue) }
    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "aiEnergyRimGlow",
    )

    drawWithContent {
        drawContent()
        if (progress <= 0.01f) return@drawWithContent
        val stroke = 1.6.dp.toPx()
        val brush = Brush.linearGradient(
            colors = listOf(
                stops[0].copy(alpha = 0.80f * progress),
                stops[1].copy(alpha = 0.95f * progress),
                stops[2].copy(alpha = 0.78f * progress),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
        when (val outline = shape.createOutline(size, layoutDirection, this)) {
            is Outline.Rectangle -> drawRect(
                brush = brush,
                topLeft = Offset.Zero,
                size = size,
                style = Stroke(width = stroke),
                blendMode = BlendMode.Plus,
            )

            is Outline.Rounded -> {
                val rr = outline.roundRect
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(rr.left, rr.top),
                    size = Size(rr.width, rr.height),
                    cornerRadius = CornerRadius(rr.topLeftCornerRadius.x, rr.topLeftCornerRadius.y),
                    style = Stroke(width = stroke),
                    blendMode = BlendMode.Plus,
                )
            }

            is Outline.Generic -> drawPath(
                path = outline.path,
                brush = brush,
                style = Stroke(width = stroke),
                blendMode = BlendMode.Plus,
            )
        }
    }
}

/** API 26~32 / 着色器不可用时的顶栏平滑渐变实现。 */
private fun DrawScope.drawAuraWithGradient(stops: List<Color>, phase: Float, alpha: Float) {
    val drift = phase * 0.30f
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                stops[0].copy(alpha = alpha * 0.78f),
                stops[1].copy(alpha = alpha),
                stops[2].copy(alpha = alpha * 0.72f),
            ),
            start = Offset(size.width * (drift - 0.15f), 0f),
            end = Offset(size.width * (1.15f - drift * 0.6f), size.height),
        ),
        blendMode = BlendMode.Plus,
    )
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                stops[1].copy(alpha = alpha * 0.55f),
                Color.Transparent,
            ),
            start = Offset(0f, size.height * (0.25f + drift * 0.5f)),
            end = Offset(size.width, size.height * (0.75f + drift * 0.25f)),
        ),
        blendMode = BlendMode.Plus,
    )
}

/** API 31~32 胶囊流光回退：多色渐变描边 + 顶部菲涅尔高光。 */
private fun DrawScope.drawCapsuleGlowFallback(
    stops: List<Color>,
    phase: Float,
    corner: Float,
    glowAlpha: Float,
    frostedRim: Boolean,
    isDark: Boolean,
) {
    val shift = phase * size.width * 0.35f
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            stops[0].copy(alpha = glowAlpha),
            stops[1].copy(alpha = glowAlpha * 1.15f),
            stops[2].copy(alpha = glowAlpha),
            stops[3].copy(alpha = glowAlpha * 0.9f),
        ),
        start = Offset(-shift, 0f),
        end = Offset(size.width - shift, size.height),
    )
    val cr = CornerRadius(corner, corner)
    drawRoundRect(
        brush = borderBrush,
        size = size,
        cornerRadius = cr,
        style = Stroke(width = 2.2.dp.toPx()),
        blendMode = BlendMode.Plus,
    )
    if (frostedRim) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.12f else 0.32f),
                    Color.Transparent,
                ),
                startY = 0f,
                endY = size.height * 0.52f,
            ),
            size = size,
            cornerRadius = cr,
        )
    }
}

/** AGSL 顶栏绘制：复用已缓存的 ShaderBrush，零逐帧对象分配。 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawAuraWithShader(
    shader: RuntimeShader,
    brush: ShaderBrush,
    stops: List<Color>,
    phase: Float,
    alpha: Float,
) {
    shader.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
    shader.setFloatUniform("uPhase", phase * 6.2831855f)
    shader.setFloatUniform("uAlpha", alpha)
    shader.setFloatUniform("uColorA", stops[0].red, stops[0].green, stops[0].blue, 1f)
    shader.setFloatUniform("uColorB", stops[1].red, stops[1].green, stops[1].blue, 1f)
    shader.setFloatUniform("uColorC", stops[2].red, stops[2].green, stops[2].blue, 1f)
    drawRect(brush = brush, blendMode = BlendMode.Plus)
}

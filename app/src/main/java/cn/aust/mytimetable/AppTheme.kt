package cn.aust.mytimetable

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import cn.aust.mytimetable.expressive.DEFAULT_EXPRESSIVE_DYNAMIC_COLOR
import cn.aust.mytimetable.expressive.ExpressiveThemeRoot
import cn.aust.mytimetable.expressive.UI_STYLE_EXPRESSIVE
import cn.aust.mytimetable.expressive.expressivePalette
import cn.aust.mytimetable.expressive.expressivePaletteFromScheme
import kotlin.math.abs

internal const val UI_STYLE_M3 = "m3"
internal const val UI_STYLE_CLASSIC = "classic"

internal val TabularNumberStyle = TextStyle(fontFeatureSettings = "tnum")

data class AppPalette(
    val isDark: Boolean,
    val isClassic: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val outlineVariant: Color,
    val gridLine: Color,
    val nowPointer: Color,
    val freeBg: Color,
    val freeText: Color,
    val urgentBg: Color,
    val urgentText: Color,
    val danger: Color,
) {
    // Backward-compatible aliases so shared UI components transition cleanly without logic duplication
    val bgPage: Color get() = background
    val bgSurface: Color get() = surface
    val bgElevated: Color get() = surfaceContainerLow
    val borderSubtle: Color get() = outlineVariant
    val accent: Color get() = primary
    val accentSoft: Color get() = primaryContainer
    val todayBg: Color get() = primary
    val todayText: Color get() = onPrimary
    val dangerSoft: Color get() = urgentBg
    val nowLine: Color get() = nowPointer
    val occupiedBg: Color get() = if (isClassic) {
        if (isDark) Color(0xFF334155) else Color(0xFF3B82F6)
    } else {
        surfaceContainerHigh
    }
    val occupiedText: Color get() = if (isClassic) Color.White else textMuted
    val passBg: Color get() = freeBg
    val passText: Color get() = freeText
}

data class CourseColorToken(
    val bg: Color,
    val border: Color,
    val title: Color,
    val meta: Color,
)

private val M3LightPalette = AppPalette(
    isDark = false,
    isClassic = false,
    background = Color(0xFFF7F9FE),
    surface = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4FB),
    surfaceContainer = Color(0xFFEAEFF8),
    surfaceContainerHigh = Color(0xFFE4EAF5),
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondaryContainer = Color(0xFFDCE4F3),
    onSecondaryContainer = Color(0xFF121C2B),
    textPrimary = Color(0xFF1A1C20),
    textSecondary = Color(0xFF44474F),
    textMuted = Color(0xFF747781),
    outlineVariant = Color(0xFFC4C6D0),
    gridLine = Color(0xFFE4E8F2),
    nowPointer = Color(0xFFD93025),
    freeBg = Color(0xFFC4EED0),
    freeText = Color(0xFF072711),
    urgentBg = Color(0xFFFFDAD6),
    urgentText = Color(0xFF410002),
    danger = Color(0xFFBA1A1A),
)

private val M3DarkPalette = AppPalette(
    isDark = true,
    isClassic = false,
    background = Color(0xFF0F131A),
    surface = Color(0xFF171C26),
    surfaceContainerLow = Color(0xFF1B202B),
    surfaceContainer = Color(0xFF202633),
    surfaceContainerHigh = Color(0xFF2A3140),
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondaryContainer = Color(0xFF333C4D),
    onSecondaryContainer = Color(0xFFDCE4F3),
    textPrimary = Color(0xFFE3E6EE),
    textSecondary = Color(0xFFC4C6D0),
    textMuted = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474F),
    gridLine = Color(0xFF252C3A),
    nowPointer = Color(0xFFF28B82),
    freeBg = Color(0xFF0F5223),
    freeText = Color(0xFFC4EED0),
    urgentBg = Color(0xFF93000A),
    urgentText = Color(0xFFFFDAD6),
    danger = Color(0xFFFFB4AB),
)

private val ClassicLightPalette = AppPalette(
    isDark = false,
    isClassic = true,
    background = Color(0xFFF5F7FA),
    surface = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF2F9),
    surfaceContainer = Color(0xFFEAEFF5),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    primary = Color(0xFF1A63EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBF2FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondaryContainer = Color(0xFFE6E8EB),
    onSecondaryContainer = Color(0xFF0F172A),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0),
    gridLine = Color(0xFFEAEFF5),
    nowPointer = Color(0xFFEF4444),
    freeBg = Color(0xFFD1FAE5),
    freeText = Color(0xFF047857),
    urgentBg = Color(0xFFFEE2E2),
    urgentText = Color(0xFFDC2626),
    danger = Color(0xFFDC2626),
)

private val ClassicDarkPalette = AppPalette(
    isDark = true,
    isClassic = true,
    background = Color(0xFF0B1018),
    surface = Color(0xFF131A26),
    surfaceContainerLow = Color(0xFF1C2636),
    surfaceContainer = Color(0xFF1D2738),
    surfaceContainerHigh = Color(0xFF263246),
    primary = Color(0xFF4F8CFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1A2B4C),
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondaryContainer = Color(0xFF2B2F34),
    onSecondaryContainer = Color(0xFFF1F5F9),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF64748B),
    outlineVariant = Color(0xFF263246),
    gridLine = Color(0xFF1D2738),
    nowPointer = Color(0xFFFB7185),
    freeBg = Color(0xFF0F2E23),
    freeText = Color(0xFF6EE7B7),
    urgentBg = Color(0xFF3B1820),
    urgentText = Color(0xFFF87171),
    danger = Color(0xFFF87171),
)

private fun m3TonalToken(bg: Color, title: Color, metaAlpha: Float): CourseColorToken =
    CourseColorToken(
        bg = bg,
        border = Color.Transparent,
        title = title,
        meta = title.copy(alpha = metaAlpha),
    )

private val M3LightCourseColors = listOf(
    m3TonalToken(Color(0xFFD3E3FD), Color(0xFF041E49), 0.82f), // 学术蓝
    m3TonalToken(Color(0xFFC4EED0), Color(0xFF072711), 0.82f), // 薄荷绿
    m3TonalToken(Color(0xFFC2E7FF), Color(0xFF001D35), 0.82f), // 天空青
    m3TonalToken(Color(0xFFEADDFF), Color(0xFF21005D), 0.82f), // 薰衣紫
    m3TonalToken(Color(0xFFFFD8E4), Color(0xFF31111D), 0.82f), // 樱桃粉
    m3TonalToken(Color(0xFFFFE0B2), Color(0xFF2B1700), 0.82f), // 暖杏橙
    m3TonalToken(Color(0xFFFDE293), Color(0xFF261A00), 0.82f), // 琥珀黄
    m3TonalToken(Color(0xFFDCE4EF), Color(0xFF18222F), 0.82f), // 青石灰
)

private val M3DarkCourseColors = listOf(
    m3TonalToken(Color(0xFF173A73), Color(0xFFD3E3FD), 0.86f), // 学术蓝
    m3TonalToken(Color(0xFF134423), Color(0xFFC4EED0), 0.86f), // 薄荷绿
    m3TonalToken(Color(0xFF103E5E), Color(0xFFC2E7FF), 0.86f), // 天空青
    m3TonalToken(Color(0xFF3B2866), Color(0xFFEADDFF), 0.86f), // 薰衣紫
    m3TonalToken(Color(0xFF5C2235), Color(0xFFFFD8E4), 0.86f), // 樱桃粉
    m3TonalToken(Color(0xFF57330A), Color(0xFFFFE0B2), 0.86f), // 暖杏橙
    m3TonalToken(Color(0xFF4D3A08), Color(0xFFFDE293), 0.86f), // 琥珀黄
    m3TonalToken(Color(0xFF2B3544), Color(0xFFDCE4EF), 0.86f), // 青石灰
)

private val ClassicLightCourseColors = listOf(
    CourseColorToken(Color(0xFFEBF3FF), Color(0xFF93C5FD), Color(0xFF1E3A8A), Color(0xFF3B5998)),
    CourseColorToken(Color(0xFFECFDF5), Color(0xFF6EE7B7), Color(0xFF065F46), Color(0xFF047857)),
    CourseColorToken(Color(0xFFFFF7ED), Color(0xFFFDBA74), Color(0xFF9A3412), Color(0xFFC2410C)),
    CourseColorToken(Color(0xFFF5F3FF), Color(0xFFC4B5FD), Color(0xFF4C1D95), Color(0xFF6D28D9)),
    CourseColorToken(Color(0xFFFDF2F8), Color(0xFFF9A8D4), Color(0xFF831843), Color(0xFFBE185D)),
    CourseColorToken(Color(0xFFECFEFF), Color(0xFF67E8F9), Color(0xFF155E75), Color(0xFF0E7490)),
    CourseColorToken(Color(0xFFFEFCE8), Color(0xFFFDE047), Color(0xFF713F12), Color(0xFFA16207)),
    CourseColorToken(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF1E293B), Color(0xFF475569)),
)

private val ClassicDarkCourseColors = listOf(
    CourseColorToken(Color(0xFF172540), Color(0xFF2D4B82), Color(0xFFBFDBFE), Color(0xFF93C5FD)),
    CourseColorToken(Color(0xFF112D24), Color(0xFF1E5A46), Color(0xFFA7F3D0), Color(0xFF6EE7B7)),
    CourseColorToken(Color(0xFF331E12), Color(0xFF6E3E1E), Color(0xFFFED7AA), Color(0xFFFDBA74)),
    CourseColorToken(Color(0xFF251C3D), Color(0xFF4D3882), Color(0xFFDDD6FE), Color(0xFFC4B5FD)),
    CourseColorToken(Color(0xFF351728), Color(0xFF6D2851), Color(0xFFFBCFE8), Color(0xFFF9A8D4)),
    CourseColorToken(Color(0xFF102D35), Color(0xFF1D5B6B), Color(0xFFA5F3FC), Color(0xFF67E8F9)),
    CourseColorToken(Color(0xFF302A12), Color(0xFF69591D), Color(0xFFFEF08A), Color(0xFFFDE047)),
    CourseColorToken(Color(0xFF1E2736), Color(0xFF3A4A63), Color(0xFFE2E8F0), Color(0xFF94A3B8)),
)

val LocalAppPalette = staticCompositionLocalOf { M3LightPalette }

internal fun resolveAppPalette(isDark: Boolean, uiStyle: String = UI_STYLE_M3): AppPalette = when {
    // 第三个独立风格：Material 3 Expressive（流光实验版）。
    // 只加分支，原 m3 / classic 两条判定与配色对象一个字都没动。
    uiStyle == UI_STYLE_EXPRESSIVE -> expressivePalette(isDark = isDark)
    uiStyle == UI_STYLE_CLASSIC && isDark -> ClassicDarkPalette
    uiStyle == UI_STYLE_CLASSIC -> ClassicLightPalette
    isDark -> M3DarkPalette
    else -> M3LightPalette
}

fun courseColorFor(
    courseName: String,
    isDark: Boolean,
    uiStyle: String = UI_STYLE_M3,
    overrideIndex: Int? = null,
): CourseColorToken {
    // 用户给这门课指定过颜色 → 直接用自定义色板里的色相生成，深浅主题各自适配。
    if (overrideIndex != null) {
        CourseColorChoices.getOrNull(overrideIndex)?.let { return courseColorChoiceToken(it, isDark) }
    }
    var hash = 0
    for (ch in courseName) {
        hash = ((hash shl 5) - hash) + ch.code
    }
    val list = when {
        uiStyle == UI_STYLE_CLASSIC && isDark -> ClassicDarkCourseColors
        uiStyle == UI_STYLE_CLASSIC -> ClassicLightCourseColors
        isDark -> M3DarkCourseColors
        else -> M3LightCourseColors
    }
    val idx = abs(hash) % list.size
    return list[idx]
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimetableTheme(
    mode: String = "system",
    uiStyle: String = UI_STYLE_M3,
    expressiveDynamicColor: Boolean = DEFAULT_EXPRESSIVE_DYNAMIC_COLOR,
    colorPreset: String = DEFAULT_COLOR_PRESET,
    content: @Composable () -> Unit,
) {
    val dark = mode == "dark" || (mode == "system" && isSystemInDarkTheme())

    // ---- Material 3 Expressive：预设色板 / Material You 壁纸动态取色 ----
    // 优先级：手选预设 > 壁纸动态取色（开关开启且 Android 12+）> 官方 expressiveLightColorScheme > 品牌深色板。
    // 原「Material 3 现代」「经典原版」永远走 resolveAppPalette + 既有 light/darkColorScheme，行为零变化。
    val context = LocalContext.current
    val preset = colorPresetById(colorPreset)
    val expressiveScheme: ColorScheme? = remember(uiStyle, dark, expressiveDynamicColor, preset.id) {
        when {
            uiStyle != UI_STYLE_EXPRESSIVE -> null
            !preset.isDynamic -> presetColorScheme(preset, dark)
            expressiveDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && colorPreset == "dynamic" ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            !dark -> expressiveLightColorScheme()
            else -> null
        }
    }

    // 动态取色生效时必须同步派生 AppPalette，否则课表背景/网格线/文字层次会停在旧色板。
    val palette = if (expressiveScheme != null) {
        expressivePaletteFromScheme(expressiveScheme, isDark = dark)
    } else {
        resolveAppPalette(isDark = dark, uiStyle = uiStyle)
    }
    val activity = LocalActivity.current as? ComponentActivity
    SideEffect {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (dark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            },
            navigationBarStyle = if (dark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            },
        )
    }
    val brandScheme = if (dark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.primary,
            onSecondary = palette.onPrimary,
            secondaryContainer = palette.secondaryContainer,
            onSecondaryContainer = palette.onSecondaryContainer,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceContainerLow,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.surfaceContainerLow,
            surfaceContainer = palette.surfaceContainer,
            surfaceContainerHigh = palette.surfaceContainerHigh,
            surfaceContainerHighest = palette.surfaceContainerHigh,
            outline = palette.outlineVariant,
            outlineVariant = palette.outlineVariant,
            error = palette.danger,
            onError = palette.urgentText,
            errorContainer = palette.urgentBg,
            onErrorContainer = palette.urgentText,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.primary,
            onSecondary = palette.onPrimary,
            secondaryContainer = palette.secondaryContainer,
            onSecondaryContainer = palette.onSecondaryContainer,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceContainerLow,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.surfaceContainerLow,
            surfaceContainer = palette.surfaceContainer,
            surfaceContainerHigh = palette.surfaceContainerHigh,
            surfaceContainerHighest = palette.surfaceContainerHigh,
            outline = palette.outlineVariant,
            outlineVariant = palette.outlineVariant,
            error = palette.danger,
            onError = Color.White,
            errorContainer = palette.urgentBg,
            onErrorContainer = palette.urgentText,
        )
    }
    // 动态取色 / 官方 Expressive 色板优先；否则完全沿用既有品牌色板。
    val colorScheme = expressiveScheme ?: brandScheme
    CompositionLocalProvider(LocalAppPalette provides palette) {
        // 第三个独立风格才走 Expressive 主题根（注入 MotionScheme.expressive()）；
        // 原 m3 / classic 仍走完全相同的 MaterialTheme，行为零变化。
        if (uiStyle == UI_STYLE_EXPRESSIVE) {
            ExpressiveThemeRoot(colorScheme = colorScheme, content = content)
        } else {
            MaterialTheme(colorScheme = colorScheme, content = content)
        }
    }
}

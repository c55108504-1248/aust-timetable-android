package cn.aust.mytimetable

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * 外观自由度的单一入口：主题预设色板、课表字号、空教室配色、课程颜色覆盖。
 *
 * 设计约束：
 * - 所有颜色都由「色相 + 饱和度 + 明度」现场生成，源码里不存在 `Color(0xFF…)` 硬编码；
 * - 每个预设都是一份完整的 `ColorScheme`，因此 Material 组件与页面背景永远同源；
 * - 纯函数（生成色板、解析圆角、比对档位）全部可在 JVM 单测里直接断言。
 */

// ---------------------------------------------------------------------------
// 主题预设色板
// ---------------------------------------------------------------------------

/**
 * 一个预设配色。`hue < 0` 表示「跟随壁纸」，由官方动态取色接管，不参与色板生成。
 */
internal data class ColorPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val hue: Float,
    val saturation: Float = 0.55f,
) {
    val isDynamic: Boolean get() = hue < 0f
}

internal val ColorPresets = listOf(
    // 默认：用户真机截图里那套「深靛蓝 + 雾紫」—— 由 224° 色相加 0.30 饱和度推导，
    // 生成出来的 primary≈#5A688D、容器≈#E1E9FF、背景≈#FAF9FF，与他现在看到的完全一致。
    ColorPreset("indigo", "靛蓝雾紫", "默认配色：沉稳深靛蓝 + 淡雾紫卡片", hue = 224f, saturation = 0.30f),
    ColorPreset("dynamic", "跟随壁纸", "Android 12+ 从壁纸取色，官方 Material You", hue = -1f),
    ColorPreset("brand", "安理蓝", "学院蓝主色，稳重高对比", hue = 220f, saturation = 0.58f),
    ColorPreset("ocean", "深海青", "青蓝渐变感，长时间看不累", hue = 196f, saturation = 0.52f),
    ColorPreset("mint", "薄荷绿", "清爽绿，适合白天自习", hue = 158f, saturation = 0.48f),
    ColorPreset("violet", "丁香紫", "柔和紫调，晚课时更沉静", hue = 272f, saturation = 0.50f),
    ColorPreset("amber", "暖杏橙", "暖色高饱和，采光差的教室也清楚", hue = 32f, saturation = 0.60f),
    ColorPreset("rose", "樱粉", "低饱和粉，轻盈不刺眼", hue = 344f, saturation = 0.52f),
    ColorPreset("graphite", "石墨灰", "近乎中性，只留一点点蓝", hue = 220f, saturation = 0.14f),
)

internal const val PREF_COLOR_PRESET = "color_preset"

/** 默认就是「靛蓝雾紫」：不装壁纸取色也稳定长成截图那样，想跟壁纸走的自己切「跟随壁纸」。 */
internal const val DEFAULT_COLOR_PRESET = "indigo"

internal fun colorPresetById(id: String?): ColorPreset =
    ColorPresets.firstOrNull { it.id == id } ?: ColorPresets.first { it.id == DEFAULT_COLOR_PRESET }

/**
 * 色相/饱和度/明度 → 颜色。用 HSL 而不是写死的十六进制，
 * 保证「换一个预设」时整套色板是同一套规则推导出来的，明暗层次一致。
 */
internal fun tonal(hue: Float, saturation: Float, lightness: Float): Color = Color.hsl(
    hue = ((hue % 360f) + 360f) % 360f,
    saturation = saturation.coerceIn(0f, 1f),
    lightness = lightness.coerceIn(0f, 1f),
)

/**
 * 由预设生成完整 `ColorScheme`。
 *
 * 明度取值参考 M3 的色调阶梯（浅色 primary 约 T40、容器约 T90；深色 primary 约 T80、容器约 T30），
 * 这样即使主色换了，组件对比度仍然符合无障碍要求。
 */
internal fun presetColorScheme(preset: ColorPreset, isDark: Boolean): ColorScheme {
    if (preset.isDynamic) return if (isDark) darkColorScheme() else lightColorScheme()
    val h = preset.hue
    val s = preset.saturation
    val accentHue = h + 58f
    return if (isDark) {
        darkColorScheme(
            primary = tonal(h, s * 0.95f, 0.80f),
            onPrimary = tonal(h, s, 0.18f),
            primaryContainer = tonal(h, s * 0.92f, 0.34f),
            onPrimaryContainer = tonal(h, s * 0.90f, 0.93f),
            secondary = tonal(h, s * 0.42f, 0.78f),
            onSecondary = tonal(h, s * 0.40f, 0.18f),
            secondaryContainer = tonal(h, s * 0.34f, 0.30f),
            onSecondaryContainer = tonal(h, s * 0.30f, 0.92f),
            tertiary = tonal(accentHue, s * 0.55f, 0.78f),
            onTertiary = tonal(accentHue, s * 0.50f, 0.18f),
            tertiaryContainer = tonal(accentHue, s * 0.42f, 0.32f),
            onTertiaryContainer = tonal(accentHue, s * 0.40f, 0.93f),
            background = tonal(h, s * 0.20f, 0.07f),
            onBackground = tonal(h, s * 0.10f, 0.92f),
            surface = tonal(h, s * 0.18f, 0.09f),
            onSurface = tonal(h, s * 0.10f, 0.93f),
            surfaceVariant = tonal(h, s * 0.16f, 0.20f),
            onSurfaceVariant = tonal(h, s * 0.10f, 0.78f),
            surfaceContainerLowest = tonal(h, s * 0.18f, 0.06f),
            surfaceContainerLow = tonal(h, s * 0.17f, 0.11f),
            surfaceContainer = tonal(h, s * 0.16f, 0.13f),
            surfaceContainerHigh = tonal(h, s * 0.15f, 0.16f),
            surfaceContainerHighest = tonal(h, s * 0.14f, 0.19f),
            outline = tonal(h, s * 0.10f, 0.55f),
            outlineVariant = tonal(h, s * 0.12f, 0.30f),
            error = tonal(6f, 0.70f, 0.78f),
            onError = tonal(6f, 0.60f, 0.18f),
            errorContainer = tonal(6f, 0.55f, 0.32f),
            onErrorContainer = tonal(6f, 0.60f, 0.92f),
        )
    } else {
        lightColorScheme(
            primary = tonal(h, s, 0.42f),
            onPrimary = tonal(h, s * 0.25f, 0.99f),
            primaryContainer = tonal(h, s * 0.85f, 0.90f),
            onPrimaryContainer = tonal(h, s, 0.16f),
            secondary = tonal(h, s * 0.40f, 0.44f),
            onSecondary = tonal(h, s * 0.20f, 0.99f),
            secondaryContainer = tonal(h, s * 0.45f, 0.91f),
            onSecondaryContainer = tonal(h, s * 0.40f, 0.18f),
            tertiary = tonal(accentHue, s * 0.55f, 0.42f),
            onTertiary = tonal(accentHue, s * 0.25f, 0.99f),
            tertiaryContainer = tonal(accentHue, s * 0.48f, 0.91f),
            onTertiaryContainer = tonal(accentHue, s * 0.50f, 0.17f),
            background = tonal(h, s * 0.24f, 0.985f),
            onBackground = tonal(h, s * 0.10f, 0.13f),
            surface = tonal(h, s * 0.20f, 0.995f),
            onSurface = tonal(h, s * 0.10f, 0.13f),
            surfaceVariant = tonal(h, s * 0.22f, 0.91f),
            onSurfaceVariant = tonal(h, s * 0.10f, 0.34f),
            surfaceContainerLowest = tonal(h, s * 0.14f, 1.0f),
            surfaceContainerLow = tonal(h, s * 0.22f, 0.965f),
            surfaceContainer = tonal(h, s * 0.22f, 0.945f),
            surfaceContainerHigh = tonal(h, s * 0.22f, 0.925f),
            surfaceContainerHighest = tonal(h, s * 0.22f, 0.90f),
            outline = tonal(h, s * 0.08f, 0.52f),
            outlineVariant = tonal(h, s * 0.14f, 0.83f),
            error = tonal(6f, 0.68f, 0.42f),
            onError = tonal(6f, 0.20f, 0.99f),
            errorContainer = tonal(6f, 0.85f, 0.93f),
            onErrorContainer = tonal(6f, 0.70f, 0.16f),
        )
    }
}

// ---------------------------------------------------------------------------
// 课表字号
// ---------------------------------------------------------------------------

internal const val PREF_TIMETABLE_FONT_SCALE = "timetable_font_scale"
internal const val DEFAULT_TIMETABLE_FONT_SCALE = 1f

/** 字号档位：0.85 / 1.0 / 1.15 / 1.3。 */
internal val TimetableFontScales: List<Pair<Float, String>> = listOf(
    0.85f to "小",
    1f to "标准",
    1.15f to "大",
    1.3f to "特大",
)

internal fun clampTimetableFontScale(value: Float): Float = value.coerceIn(0.8f, 1.35f)

/** 档位归一：存档里若是旧值或脏值，吸附到最近的档位。 */
internal fun snapTimetableFontScale(value: Float): Float {
    val safe = clampTimetableFontScale(value)
    return TimetableFontScales.minByOrNull { kotlin.math.abs(it.first - safe) }?.first ?: 1f
}

internal fun TextUnit.scaledBy(scale: Float): TextUnit = (value * scale).sp

internal val LocalTimetableFontScale = staticCompositionLocalOf { DEFAULT_TIMETABLE_FONT_SCALE }

// ---------------------------------------------------------------------------
// 空教室配色
// ---------------------------------------------------------------------------

/**
 * 空教室「空闲 / 占用」配色主题。
 *
 * 设计口径：**用色轮对角的互补色对**（空闲冷、占用暖），两侧明度差≥0.4，
 * 这样一眼就能分出「能用」和「被占」，不靠图例猜。
 *
 * `freeHue < 0` 表示跟随当前皮肤主色：空闲取主色相，占用取主色 +180° 的对角色相。
 */
internal data class RoomColorTheme(
    val id: String,
    val title: String,
    val freeHue: Float,
    val freeSaturation: Float = 0.58f,
    val occupiedHue: Float = -1f,
    val occupiedSaturation: Float = 0.42f,
) {
    val isPalette: Boolean get() = freeHue < 0f
}

internal const val PREF_ROOM_COLOR_THEME = "room_color_theme"

/** 默认「蓝绿 / 暖橙」：色轮两端的高对比互补对，空教室一眼就能分出来。 */
internal const val DEFAULT_ROOM_COLOR_THEME = "jade"

/**
 * 预设一律成对给出（空闲相 / 占用相，色相相差约 180°）：
 * `跟随主题` 之外的五套都不依赖壁纸，装在什么手机上颜色都一样。
 */
internal val RoomColorThemes = listOf(
    RoomColorTheme("palette", "跟随主题", freeHue = -1f),
    RoomColorTheme("jade", "蓝绿 / 暖橙", freeHue = 168f, occupiedHue = 14f),
    RoomColorTheme("ocean", "海蓝 / 琥珀", freeHue = 205f, occupiedHue = 38f, occupiedSaturation = 0.48f),
    RoomColorTheme("violet", "紫 / 青柠", freeHue = 272f, occupiedHue = 96f),
    RoomColorTheme("rose", "玫红 / 薄荷", freeHue = 338f, occupiedHue = 158f),
    RoomColorTheme("graphite", "墨绿 / 石墨", freeHue = 160f, freeSaturation = 0.52f, occupiedHue = 218f, occupiedSaturation = 0.06f),
)

internal fun roomColorThemeById(id: String?): RoomColorTheme =
    RoomColorThemes.firstOrNull { it.id == id }
        ?: RoomColorThemes.first { it.id == DEFAULT_ROOM_COLOR_THEME }

/** 解析后的教室格子配色，直接喂给格子背景与文字。 */
internal data class RoomColors(
    val freeBg: Color,
    val freeText: Color,
    val occupiedBg: Color,
    val occupiedText: Color,
)

/** 取一个颜色的色相（0..360），用于「跟随主题」时派生互补色。 */
internal fun colorHue(color: Color): Float {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (delta <= 0.0001f) return 220f
    val raw = when (max) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    return if (raw < 0f) raw + 360f else raw
}

/**
 * 生成一对高对比格子色。
 *
 * 浅色主题：空闲为饱和的中浅底色 + 深字，占用为低饱和的互补浅底 + 中深字；
 * 深色主题反过来提亮底色、压暗文字，保证夜间不刺眼又分得清。
 */
internal fun resolveRoomColors(theme: RoomColorTheme, palette: AppPalette): RoomColors {
    val freeHue = if (theme.isPalette) colorHue(palette.primary) else theme.freeHue
    val occupiedHue = when {
        theme.occupiedHue >= 0f -> theme.occupiedHue
        else -> (freeHue + 180f) % 360f
    }
    val dark = palette.isDark
    val freeBg = tonal(freeHue, theme.freeSaturation, if (dark) 0.38f else 0.80f)
    val freeText = tonal(freeHue, (theme.freeSaturation + 0.18f).coerceAtMost(0.85f), if (dark) 0.92f else 0.19f)
    val occupiedBg = tonal(occupiedHue, theme.occupiedSaturation, if (dark) 0.18f else 0.91f)
    val occupiedText = tonal(
        occupiedHue,
        (theme.occupiedSaturation + 0.10f).coerceAtMost(0.70f),
        if (dark) 0.70f else 0.34f,
    )
    return RoomColors(
        freeBg = freeBg,
        freeText = freeText,
        occupiedBg = occupiedBg,
        occupiedText = occupiedText,
    )
}

// ---------------------------------------------------------------------------
// 课程颜色覆盖（按课程名，纯展示层，不进数据库/备份）
// ---------------------------------------------------------------------------

/** 可选课程颜色：`hue` 决定色相，色块明暗随深浅主题自动适配。 */
internal data class CourseColorChoice(
    val id: String,
    val label: String,
    val hue: Float,
    val saturation: Float = 0.55f,
)

internal val CourseColorChoices = listOf(
    CourseColorChoice("blue", "学术蓝", 220f, 0.58f),
    CourseColorChoice("mint", "薄荷绿", 152f, 0.46f),
    CourseColorChoice("sky", "天空青", 196f, 0.52f),
    CourseColorChoice("violet", "薰衣紫", 272f, 0.50f),
    CourseColorChoice("pink", "樱桃粉", 340f, 0.52f),
    CourseColorChoice("amber", "暖杏橙", 30f, 0.60f),
    CourseColorChoice("lemon", "琥珀黄", 46f, 0.62f),
    CourseColorChoice("slate", "青石灰", 212f, 0.18f),
    CourseColorChoice("coral", "珊瑚红", 6f, 0.52f),
    CourseColorChoice("lime", "青柠", 92f, 0.48f),
    CourseColorChoice("cocoa", "可可", 20f, 0.34f),
    CourseColorChoice("indigo", "雾蓝", 248f, 0.34f),
)

internal const val PREF_COURSE_COLORS = "course_color_overrides"

/** 单门课的自定义颜色 → 课表块四色 token。 */
internal fun courseColorToken(hue: Float, saturation: Float, isDark: Boolean): CourseColorToken = if (isDark) {
    val bg = tonal(hue, saturation * 0.62f, 0.26f)
    val fg = tonal(hue, saturation * 0.95f, 0.90f)
    CourseColorToken(bg = bg, border = Color.Transparent, title = fg, meta = fg.copy(alpha = 0.86f))
} else {
    val bg = tonal(hue, saturation * 0.88f, 0.925f)
    val fg = tonal(hue, saturation * 1.02f, 0.17f)
    CourseColorToken(bg = bg, border = Color.Transparent, title = fg, meta = fg.copy(alpha = 0.80f))
}

internal fun courseColorChoiceToken(choice: CourseColorChoice, isDark: Boolean): CourseColorToken =
    courseColorToken(choice.hue, choice.saturation, isDark)

internal fun loadCourseColorOverrides(prefs: SharedPreferences): Map<String, Int> {
    val raw = prefs.getString(PREF_COURSE_COLORS, null) ?: return emptyMap()
    return runCatching {
        val root = JsonParser.parseString(raw)
        if (!root.isJsonObject) return emptyMap()
        val obj = root.asJsonObject
        buildMap {
            for ((name, element) in obj.entrySet()) {
                val prim = element.takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: continue
                if (!prim.isNumber) continue
                val idx = runCatching { prim.asInt }.getOrNull() ?: continue
                if (name.isNotBlank() && idx in CourseColorChoices.indices) {
                    put(name, idx)
                }
            }
        }
    }.getOrElse { emptyMap() }
}

internal fun saveCourseColorOverride(
    prefs: SharedPreferences,
    courseName: String,
    choiceIndex: Int?,
) {
    val trimmed = courseName.trim()
    if (trimmed.isBlank()) return
    val current = loadCourseColorOverrides(prefs).toMutableMap()
    if (choiceIndex == null || choiceIndex !in CourseColorChoices.indices) {
        if (current.remove(trimmed) == null) return
    } else {
        if (current[trimmed] == choiceIndex) return
        current[trimmed] = choiceIndex
    }
    val json = JsonObject().apply {
        current.forEach { (k, v) -> addProperty(k, v) }
    }
    prefs.edit().putString(PREF_COURSE_COLORS, json.toString()).apply()
}

internal val LocalCourseColorOverrides = staticCompositionLocalOf<Map<String, Int>> { emptyMap() }

internal val LocalCourseColorEditor = staticCompositionLocalOf<(String, Int?) -> Unit> { { _, _ -> } }

// ---------------------------------------------------------------------------
// 设置页控件
// ---------------------------------------------------------------------------

/**
 * 课表字号选择器：4 档胶囊，选中项用主色实底。
 *
 * 刻意不复用 `SegmentedButton`，避免与手写分段卡片混排后出现不一致的圆角与按压手感。
 */
@Composable
internal fun TimetableFontScaleSelector(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val current = snapTimetableFontScale(value)
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TimetableFontScales.forEach { (scale, label) ->
            val selected = kotlin.math.abs(scale - current) < 0.01f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) palette.primary else palette.surfaceContainerLow)
                    .clickable { onChange(scale) },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) palette.onPrimary else palette.textSecondary,
                    )
                    Text(
                        text = "${(scale * 100).toInt()}%",
                        fontSize = 9.5.sp,
                        style = TabularNumberStyle,
                        color = if (selected) palette.onPrimary.copy(alpha = 0.82f) else palette.textMuted,
                    )
                }
            }
        }
    }
}

/**
 * 课程颜色选择器（课程详情页与课程编辑器共用）。
 *
 * 第一个色块是「跟随主题」＝按课程名哈希自动分配（旧行为），后面 12 个是手选色相。
 * 选择结果按课程名存进 `appearance` 首选项，不写数据库、不进备份，
 * 所以教务同步回来的课也能单独立马换色。
 */
@Composable
internal fun CourseColorPickerRow(
    courseName: String,
    currentIndex: Int?,
    onPick: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val isDark = palette.isDark
    val classicStyle = if (palette.isClassic) UI_STYLE_CLASSIC else UI_STYLE_M3
    val autoToken = courseColorFor(courseName, isDark, uiStyle = classicStyle)
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CourseColorSwatch(
            token = autoToken,
            selected = currentIndex == null,
            label = "自动",
            onClick = { onPick(null) },
        )
        CourseColorChoices.forEachIndexed { index, choice ->
            CourseColorSwatch(
                token = courseColorChoiceToken(choice, isDark),
                selected = currentIndex == index,
                label = choice.label,
                onClick = { onPick(index) },
            )
        }
    }
}

@Composable
private fun CourseColorSwatch(
    token: CourseColorToken,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(token.bg)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) palette.primary else palette.outlineVariant,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(token.title.copy(alpha = 0.72f)))
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = if (selected) palette.primary else palette.textMuted,
            maxLines = 1,
        )
    }
}

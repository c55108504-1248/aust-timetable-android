package cn.aust.mytimetable

import android.content.SharedPreferences
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.expressive.UI_STYLE_EXPRESSIVE
import cn.aust.mytimetable.expressive.expressiveTimelineGridMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceKitTest {

    // ---- 主题预设 ----

    @Test
    fun colorPresetsCoverDynamicPlusEightFixedBoards() {
        assertEquals(9, ColorPresets.size)
        assertEquals(1, ColorPresets.count { it.isDynamic })
        assertEquals(8, ColorPresets.count { !it.isDynamic })
        // 默认就是「靛蓝雾紫」，即用户真机截图那套配色
        assertEquals("indigo", ColorPresets.first().id)
        assertEquals("indigo", DEFAULT_COLOR_PRESET)
        // 除「跟随壁纸」外，每个预设都有真实色相
        ColorPresets.filter { !it.isDynamic }.forEach { assertTrue(it.hue in 0f..360f) }
        // 未知 id 回落到默认预设，不崩
        assertEquals(DEFAULT_COLOR_PRESET, colorPresetById("nope").id)
        assertEquals(DEFAULT_COLOR_PRESET, colorPresetById(null).id)
    }

    @Test
    fun defaultIndigoPresetReproducesScreenshotColors() {
        val scheme = presetColorScheme(colorPresetById("indigo"), isDark = false)
        // 截图取样：GPA 卡 #5A688D、淡雾紫容器 #E1E9FF、页面底 #FAF9FF
        assertEquals(224f, colorHue(scheme.primary), 6f)
        assertEquals(colorHue(scheme.primary), colorHue(scheme.primaryContainer), 12f)
        assertTrue(scheme.primary.luminance() in 0.10f..0.22f)
        assertTrue(scheme.primaryContainer.luminance() > 0.72f)
        assertTrue(scheme.background.luminance() > 0.92f)
    }

    @Test
    fun presetColorSchemeIsDistinctPerPresetAndKeepsM3Contrast() {
        val fixed = ColorPresets.filter { !it.isDynamic }
        val lightPrimaries = fixed.map { presetColorScheme(it, isDark = false).primary }
        // 每个固定预设的主色互不相同
        assertEquals(fixed.size, lightPrimaries.distinct().size)

        fixed.forEach { preset ->
            val light = presetColorScheme(preset, isDark = false)
            val dark = presetColorScheme(preset, isDark = true)
            // 浅色：主色比背景暗；深色：主色比背景亮
            assertTrue("light ${preset.id}", light.primary.luminance() < light.background.luminance())
            assertTrue("dark ${preset.id}", dark.primary.luminance() > dark.background.luminance())
            // 容器色与其前景色必须拉开对比，否则文字糊在块里
            assertTrue(
                "container ${preset.id}",
                kotlin.math.abs(
                    light.primaryContainer.luminance() - light.onPrimaryContainer.luminance(),
                ) > 0.25f,
            )
            // 表面层级从低到高单调变暗（浅色）
            assertTrue(
                "surface ${preset.id}",
                light.surfaceContainerLow.luminance() > light.surfaceContainerHigh.luminance(),
            )
        }
    }

    @Test
    fun dynamicPresetFallsBackToStockSchemeWithoutCrashing() {
        val dynamic = colorPresetById("dynamic")
        assertTrue(dynamic.isDynamic)
        assertNotNull(presetColorScheme(dynamic, isDark = false))
        assertNotNull(presetColorScheme(dynamic, isDark = true))
    }

    @Test
    fun tonalClampsAndWrapsHue() {
        assertEquals(tonal(10f, 0.5f, 0.5f), tonal(370f, 0.5f, 0.5f))
        assertEquals(tonal(350f, 0.5f, 0.5f), tonal(-10f, 0.5f, 0.5f))
        // 饱和度/明度越界被夹住
        assertEquals(tonal(120f, 1f, 1f), tonal(120f, 3f, 4f))
        assertEquals(tonal(120f, 0f, 0f), tonal(120f, -1f, -2f))
    }

    // ---- 字号 ----

    @Test
    fun fontScaleSnapsToFourStepsAndClamps() {
        assertEquals(4, TimetableFontScales.size)
        assertEquals(1f, DEFAULT_TIMETABLE_FONT_SCALE)
        assertEquals(0.85f, snapTimetableFontScale(0.86f))
        assertEquals(1f, snapTimetableFontScale(0.99f))
        assertEquals(1.15f, snapTimetableFontScale(1.12f))
        assertEquals(1.3f, snapTimetableFontScale(9f))
        assertEquals(0.85f, snapTimetableFontScale(0f))
        assertEquals(1.35f, clampTimetableFontScale(9f))
        assertEquals(0.8f, clampTimetableFontScale(-4f))
        // 缩放单位换算
        assertEquals(11.5f, 10.sp.scaledBy(1.15f).value, 0.0001f)
    }

    // ---- 空教室配色 ----

    @Test
    fun roomColorThemesIncludePaletteAndFiveFixedPairs() {
        assertEquals(6, RoomColorThemes.size)
        // 默认是「蓝绿 / 暖橙」互补对，不再跟着主题发灰
        assertEquals("jade", DEFAULT_ROOM_COLOR_THEME)
        assertEquals(DEFAULT_ROOM_COLOR_THEME, roomColorThemeById("unknown").id)
        // 除「跟随主题」外，每套预设都自带明确的占用侧色相
        RoomColorThemes.filter { !it.isPalette }.forEach { assertTrue(it.id, it.occupiedHue >= 0f) }
        // 预设两侧色相大约相差半圈（「墨绿 / 石墨」刻意走低饱和中性对，只要求拉得开）
        RoomColorThemes.filter { !it.isPalette }.forEach { theme ->
            val raw = kotlin.math.abs(theme.freeHue - theme.occupiedHue) % 360f
            val gap = kotlin.math.min(raw, 360f - raw)
            if (theme.id == "graphite") {
                assertTrue("${theme.id} gap=$gap", gap > 40f)
            } else {
                assertTrue("${theme.id} gap=$gap", kotlin.math.abs(gap - 180f) < 40f)
            }
        }
    }

    @Test
    fun paletteRoomThemeUsesPrimaryHueAndItsOpposite() {
        val palette = resolveAppPalette(isDark = false, uiStyle = UI_STYLE_EXPRESSIVE)
        val colors = resolveRoomColors(roomColorThemeById("palette"), palette)
        // 空闲侧跟着主色走，占用侧是色轮对角（互补）色
        assertEquals(colorHue(palette.primary), colorHue(colors.freeBg), 6f)
        val freeHue = colorHue(colors.freeBg)
        val occupiedHue = colorHue(colors.occupiedBg)
        val rawGap = kotlin.math.abs(freeHue - occupiedHue) % 360f
        val gap = kotlin.math.min(rawGap, 360f - rawGap)
        assertTrue("互补色偏差 $gap", kotlin.math.abs(gap - 180f) < 8f)
        assertNotEquals(colors.freeBg, colors.occupiedBg)
    }

    @Test
    fun everyRoomThemeStaysReadableInBothLightAndDark() {
        listOf(false, true).forEach { dark ->
            val palette = resolveAppPalette(isDark = dark, uiStyle = UI_STYLE_EXPRESSIVE)
            RoomColorThemes.forEach { theme ->
                val colors = resolveRoomColors(theme, palette)
                val tag = "${theme.id} dark=$dark"
                // 空闲 / 占用两侧必须一眼可分（底色差异 + 文字可辨）
                assertNotEquals(tag, colors.freeBg, colors.occupiedBg)
                assertTrue(tag, kotlin.math.abs(colors.freeBg.luminance() - colors.freeText.luminance()) > 0.30f)
                assertTrue(tag, kotlin.math.abs(colors.occupiedBg.luminance() - colors.occupiedText.luminance()) > 0.15f)
                // 两侧要么明度拉开，要么色相拉开（互补色在深色主题下主要靠色相区分）
                val lumGap = kotlin.math.abs(colors.freeBg.luminance() - colors.occupiedBg.luminance())
                val hueGap = run {
                    val raw = kotlin.math.abs(colorHue(colors.freeBg) - colorHue(colors.occupiedBg)) % 360f
                    kotlin.math.min(raw, 360f - raw)
                }
                assertTrue("$tag lum=$lumGap hue=$hueGap", lumGap > 0.02f || hueGap > 25f)
            }
        }
    }

    // ---- 课程颜色 ----

    @Test
    fun courseColorOverridesTwelveChoicesAndFallsBackToHash() {
        assertEquals(12, CourseColorChoices.size)
        assertEquals(CourseColorChoices.size, CourseColorChoices.map { it.id }.distinct().size)

        val auto = courseColorFor("概率论与数理统计", isDark = false)
        val autoAgain = courseColorFor("概率论与数理统计", isDark = false)
        assertEquals(auto.bg, autoAgain.bg) // 同一门课颜色稳定

        val chosen = courseColorFor("概率论与数理统计", isDark = false, overrideIndex = 1)
        assertEquals(courseColorChoiceToken(CourseColorChoices[1], isDark = false).bg, chosen.bg)
        assertNotEquals(auto.bg, chosen.bg)

        // 越界索引不当崩，退回哈希色
        val outOfRange = courseColorFor("概率论与数理统计", isDark = false, overrideIndex = 99)
        assertEquals(auto.bg, outOfRange.bg)

        // 深色背景下色块本身要变深
        val darkToken = courseColorFor("概率论与数理统计", isDark = true, overrideIndex = 1)
        assertTrue(darkToken.bg.luminance() < chosen.bg.luminance())
    }

    // ---- 全天课表 ----

    @Test
    fun timelineCoversEightToTwentyOneAndFractionsStayInUnitRange() {
        assertEquals(13, TIMELINE_HOUR_MARKS)
        assertEquals(0f, timelineFraction(8 * 60), 0.0001f)
        assertEquals(1f, timelineFraction(21 * 60), 0.0001f)
        // 晚课 19:20—21:00 必须落在 0..1 内，才不会被裁掉
        assertTrue(timelineFraction(19 * 60 + 20) in 0.80f..0.98f)
        assertEquals(1f, timelineFraction(21 * 60), 0.0001f)
        // 刻度与课程块共用绝对分钟坐标：9:00 严格落在自己的线上（不会飘到半格）
        val hourStep = timelineFraction(9 * 60) - timelineFraction(8 * 60)
        assertEquals(hourStep, timelineFraction(10 * 60) - timelineFraction(9 * 60), 0.0001f)
        assertEquals(0f, timelineFraction(0), 0.0001f)
        // 午间仍被压缩：13:00 处进度明显小于线性比例
        assertTrue(timelineFraction(13 * 60) < (13 * 60 - 8 * 60) / 780f)
    }

    @Test
    fun gridMetricsFitWholeDayWhenThereIsEnoughRoom() {
        // 常见手机：可视 760dp，扣掉胶囊避让 104dp 后仍有 656dp → 不滚动、无 Spacer
        val phone = computeTimelineGridMetrics(availableHeight = 760.dp, bottomClearance = 104.dp)
        assertFalse(phone.needsScroll)
        assertEquals(656.dp, phone.canvasHeight)
        assertEquals(0.dp, phone.bottomSpacer)

        // 横屏/分屏：只剩 300dp 可视 → 退回滚动并保留避让
        val short = computeTimelineGridMetrics(availableHeight = 404.dp, bottomClearance = 104.dp)
        assertTrue(short.needsScroll)
        assertEquals(540.dp, short.canvasHeight)
        assertEquals(104.dp, short.bottomSpacer)
    }

    @Test
    fun expressiveGridMetricsShareTheSameFullDayRule() {
        val phone = expressiveTimelineGridMetrics(availableHeight = 760.dp, bottomClearance = 100.dp)
        assertFalse(phone.needsScroll)
        assertEquals(660.dp, phone.canvasHeight)
        assertEquals(0.dp, phone.bottomSpacer)

        val short = expressiveTimelineGridMetrics(availableHeight = 380.dp, bottomClearance = 100.dp)
        assertTrue(short.needsScroll)
        assertTrue(short.bottomSpacer > 100.dp)
    }

    @Test
    fun courseColorOverridesRoundTripWithoutReflectionAndHandleDirtyJson() {
        val prefs = InMemoryPrefs()
        assertTrue(loadCourseColorOverrides(prefs).isEmpty())

        saveCourseColorOverride(prefs, "高等数学", 2)
        saveCourseColorOverride(prefs, " 大学物理 ", 5)
        val loaded = loadCourseColorOverrides(prefs)
        assertEquals(mapOf("高等数学" to 2, "大学物理" to 5), loaded)

        // 清除单门课覆盖
        saveCourseColorOverride(prefs, "高等数学", null)
        assertEquals(mapOf("大学物理" to 5), loadCourseColorOverrides(prefs))

        // 损坏 JSON 或越界值不抛异常
        prefs.edit().putString(PREF_COURSE_COLORS, "{bad json").apply()
        assertTrue(loadCourseColorOverrides(prefs).isEmpty())

        prefs.edit().putString(PREF_COURSE_COLORS, """{"大学物理":5,"越界":99,"文本":"x"}""").apply()
        assertEquals(mapOf("大学物理" to 5), loadCourseColorOverrides(prefs))
    }

    private class InMemoryPrefs : SharedPreferences {
        private val map = linkedMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (map[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearAll = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true; pending.clear() }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clearAll) map.clear()
                pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
            }
        }
    }
}

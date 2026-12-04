package cn.aust.mytimetable.expressive

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.unit.dp
import cn.aust.mytimetable.NAV_STYLE_AUTO
import cn.aust.mytimetable.NAV_STYLE_CLASSIC
import cn.aust.mytimetable.NAV_STYLE_FLOATING
import cn.aust.mytimetable.UI_STYLE_CLASSIC
import cn.aust.mytimetable.UI_STYLE_M3
import cn.aust.mytimetable.resolveAppPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressiveUiTest {

    @Test
    fun expressiveIsTheNewTestBuildDefaultButOldStylesStaySelectable() {
        // 新测试版本默认走官方 Expressive 皮肤
        assertEquals("expressive", DEFAULT_UI_STYLE)
        assertEquals(DEFAULT_UI_STYLE, UI_STYLE_EXPRESSIVE)
        // 原两套皮肤取值不变，仍可手动选择
        assertEquals("m3", UI_STYLE_M3)
        assertEquals("classic", UI_STYLE_CLASSIC)
        assertNotEquals(DEFAULT_UI_STYLE, UI_STYLE_M3)
        assertNotEquals(DEFAULT_UI_STYLE, UI_STYLE_CLASSIC)
        // 动态取色开关的独立首选项 key 与默认值
        assertEquals("expressive_dynamic_color", PREF_EXPRESSIVE_DYNAMIC_COLOR)
        assertTrue(DEFAULT_EXPRESSIVE_DYNAMIC_COLOR)
    }

    @Test
    fun parseExpressiveSyncProgressParsesWeekFractionsAndIgnoresNonProgressStatus() {
        assertEquals(0.15f, parseExpressiveSyncProgress("正在同步第 3 / 20 周…")!!, 0.0001f)
        assertEquals(1.0f, parseExpressiveSyncProgress("正在同步第 20/20 周")!!, 0.0001f)
        assertEquals(1.0f, parseExpressiveSyncProgress("25 / 20")!!, 0.0001f)
        assertNull(parseExpressiveSyncProgress("登录中…"))
        assertNull(parseExpressiveSyncProgress("正在读取学期信息…"))
        assertNull(parseExpressiveSyncProgress("1 / 0"))
        assertNull(parseExpressiveSyncProgress(""))
    }

    @Test
    fun shouldUseExpressiveFloatingNavRespectsAllThreeNavStylesAndTabletLayout() {
        assertTrue(shouldUseExpressiveFloatingNav(NAV_STYLE_AUTO, isTabletLayout = false))
        assertFalse(shouldUseExpressiveFloatingNav(NAV_STYLE_AUTO, isTabletLayout = true))

        assertTrue(shouldUseExpressiveFloatingNav(NAV_STYLE_FLOATING, isTabletLayout = false))
        assertTrue(shouldUseExpressiveFloatingNav(NAV_STYLE_FLOATING, isTabletLayout = true))

        assertFalse(shouldUseExpressiveFloatingNav(NAV_STYLE_CLASSIC, isTabletLayout = false))
        assertFalse(shouldUseExpressiveFloatingNav(NAV_STYLE_CLASSIC, isTabletLayout = true))
    }

    @Test
    fun expressiveClearanceAndGridMetricsCoordinateWithInlineFab() {
        assertEquals(0.dp, expressiveNavBottomClearance(visible = false, navBarInsetBottom = 20.dp))
        val base = expressiveNavBottomClearance(visible = true, navBarInsetBottom = 20.dp)
        assertEquals(ExpressiveSize.NavHeight + ExpressiveSize.NavBottomMargin + 10.dp + 20.dp, base)
        assertEquals(base, expressiveTimetableClearance(base, hasInlineFab = false))
        assertEquals(base + 10.dp, expressiveTimetableClearance(base, hasInlineFab = true))

        // 够高就全天铺满、不滚动（08:00—21:00 一屏看完）
        val tall = expressiveTimelineGridMetrics(availableHeight = 760.dp, bottomClearance = 104.dp)
        assertFalse(tall.needsScroll)
        assertEquals(656.dp, tall.canvasHeight)
        assertEquals(0.dp, tall.bottomSpacer)

        // 太矮才退回滚动，并保留避让 Spacer
        val compact = expressiveTimelineGridMetrics(availableHeight = 420.dp, bottomClearance = 104.dp)
        assertTrue(compact.needsScroll)
        assertEquals(540.dp, compact.canvasHeight)
        assertEquals(104.dp + ExpressiveSize.GridBreath, compact.bottomSpacer)
    }

    @Test
    fun expressiveCompactForWidthTriggersBelowBreakpoint() {
        assertTrue(expressiveCompactForWidth(360.dp))
        assertTrue(expressiveCompactForWidth(399.dp))
        assertFalse(expressiveCompactForWidth(400.dp))
        assertFalse(expressiveCompactForWidth(600.dp))
    }

    @Test
    fun segmentedCornersFollowPixelRulesForSingleFirstMiddleLast() {
        val edge = ExpressiveSize.SegmentedEdgeCorner
        val inner = ExpressiveSize.SegmentedRestCorner
        assertEquals(24.dp, edge)
        assertEquals(4.dp, inner)

        // 只有 1 项：四角都是大圆角
        val single = expressiveSegmentedCorners(index = 0, count = 1)
        assertEquals(ExpressiveSegmentedCorners(edge), single)

        // 首项：上大下小
        val first = expressiveSegmentedCorners(index = 0, count = 3)
        assertEquals(edge, first.topStart)
        assertEquals(edge, first.topEnd)
        assertEquals(inner, first.bottomStart)
        assertEquals(inner, first.bottomEnd)

        // 中间项：四角全小
        val middle = expressiveSegmentedCorners(index = 1, count = 4)
        assertEquals(ExpressiveSegmentedCorners(inner), middle)

        // 末项：上小下大
        val last = expressiveSegmentedCorners(index = 3, count = 4)
        assertEquals(inner, last.topStart)
        assertEquals(inner, last.topEnd)
        assertEquals(edge, last.bottomStart)
        assertEquals(edge, last.bottomEnd)

        // 越界也不崩（防御性）
        assertNotNull(expressiveSegmentedCorners(index = 9, count = 3))
    }

    @Test
    fun segmentedGapAndPressCornerMatchSpec() {
        assertEquals(2.dp, ExpressiveSize.SegmentedGap)
        assertEquals(16.dp, ExpressiveSize.SegmentedPressCorner)
    }

    @Test
    fun expressivePaletteStillDerivesFromBrandPrimaryWithoutHardcoding() {
        val m3Light = resolveAppPalette(isDark = false, uiStyle = UI_STYLE_M3)
        val expLight = resolveAppPalette(isDark = false, uiStyle = UI_STYLE_EXPRESSIVE)
        val expDark = resolveAppPalette(isDark = true, uiStyle = UI_STYLE_EXPRESSIVE)

        assertFalse(expLight.isClassic)
        assertFalse(expLight.isDark)
        assertFalse(expDark.isClassic)
        assertTrue(expDark.isDark)
        // 非动态取色时仍以品牌主色为锚点，只微调表面层次
        assertEquals(m3Light.primary, expLight.primary)
        assertNotEquals(m3Light.surfaceContainer, expLight.surfaceContainer)
    }

    @Test
    fun paletteFromSchemeMirrorsOfficialColorSchemeSlots() {
        val scheme = lightColorScheme()
        val palette = expressivePaletteFromScheme(scheme, isDark = false)

        assertEquals(scheme.primary, palette.primary)
        assertEquals(scheme.onPrimary, palette.onPrimary)
        assertEquals(scheme.primaryContainer, palette.primaryContainer)
        assertEquals(scheme.onPrimaryContainer, palette.onPrimaryContainer)
        assertEquals(scheme.secondaryContainer, palette.secondaryContainer)
        assertEquals(scheme.background, palette.background)
        assertEquals(scheme.surface, palette.surface)
        assertEquals(scheme.surfaceContainerLow, palette.surfaceContainerLow)
        assertEquals(scheme.surfaceContainer, palette.surfaceContainer)
        assertEquals(scheme.surfaceContainerHigh, palette.surfaceContainerHigh)
        assertEquals(scheme.onSurface, palette.textPrimary)
        assertEquals(scheme.onSurfaceVariant, palette.textSecondary)
        assertEquals(scheme.outlineVariant, palette.outlineVariant)
        assertEquals(scheme.error, palette.danger)
        assertEquals(scheme.errorContainer, palette.urgentBg)
        assertEquals(scheme.tertiaryContainer, palette.freeBg)
        // 不是经典皮肤，否则会误触发旧配色分支
        assertFalse(palette.isClassic)
        assertFalse(palette.isDark)
    }

    @Test
    fun gradeBadgeShapeTiersAndDynamicColorCapability() {
        assertTrue(expressiveGradeShapeIsPremium(96f))
        assertTrue(expressiveGradeShapeIsPremium(90f))
        assertFalse(expressiveGradeShapeIsPremium(89.9f))
        assertFalse(expressiveGradeShapeIsPremium(0f))

        // 本机单元测试跑在 android.jar 桩上，SDK_INT == 0 → 不支持壁纸动态取色
        assertFalse(supportsDynamicColor())
        assertTrue(expressiveDynamicColorSubtitle().isNotBlank())
    }
}

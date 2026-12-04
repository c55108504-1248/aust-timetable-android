package cn.aust.mytimetable

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassNavTest {
    @Test
    fun resolveLiquidGlassTierMatchesSdkBoundaries() {
        assertEquals(LiquidGlassRenderTier.FROSTED_FALLBACK, resolveLiquidGlassTier(26, liveBlurEnabled = true))
        assertEquals(LiquidGlassRenderTier.FROSTED_FALLBACK, resolveLiquidGlassTier(30, liveBlurEnabled = true))
        assertEquals(LiquidGlassRenderTier.BLUR_GRADIENT, resolveLiquidGlassTier(31, liveBlurEnabled = true))
        assertEquals(LiquidGlassRenderTier.BLUR_GRADIENT, resolveLiquidGlassTier(32, liveBlurEnabled = true))
        assertEquals(LiquidGlassRenderTier.AGSL_BLUR, resolveLiquidGlassTier(33, liveBlurEnabled = true))
        assertEquals(LiquidGlassRenderTier.AGSL_BLUR, resolveLiquidGlassTier(37, liveBlurEnabled = true))
        // Disabling live blur must force safe M3 solid / frosted fallback on every API level
        assertEquals(LiquidGlassRenderTier.FROSTED_FALLBACK, resolveLiquidGlassTier(33, liveBlurEnabled = false))
        assertEquals(LiquidGlassRenderTier.FROSTED_FALLBACK, resolveLiquidGlassTier(37, liveBlurEnabled = false))
    }

    @Test
    fun shouldUseFloatingNavRespectsLayoutModeFormFactorAndUiStyle() {
        // M3 default auto: phone uses floating capsule, tablet keeps left NavigationRail
        assertTrue(shouldUseFloatingNav(NAV_STYLE_AUTO, isTabletLayout = false, uiStyle = UI_STYLE_M3))
        assertFalse(shouldUseFloatingNav(NAV_STYLE_AUTO, isTabletLayout = true, uiStyle = UI_STYLE_M3))

        // Classic UI style auto: both phone and tablet default to classic docked navigation
        assertFalse(shouldUseFloatingNav(NAV_STYLE_AUTO, isTabletLayout = false, uiStyle = UI_STYLE_CLASSIC))
        assertFalse(shouldUseFloatingNav(NAV_STYLE_AUTO, isTabletLayout = true, uiStyle = UI_STYLE_CLASSIC))

        // Explicit floating: both phone and tablet use floating capsule
        assertTrue(shouldUseFloatingNav(NAV_STYLE_FLOATING, isTabletLayout = false, uiStyle = UI_STYLE_M3))
        assertTrue(shouldUseFloatingNav(NAV_STYLE_FLOATING, isTabletLayout = true, uiStyle = UI_STYLE_CLASSIC))

        // Explicit classic: both phone and tablet use classic non-Haze navigation
        assertFalse(shouldUseFloatingNav(NAV_STYLE_CLASSIC, isTabletLayout = false, uiStyle = UI_STYLE_M3))
        assertFalse(shouldUseFloatingNav(NAV_STYLE_CLASSIC, isTabletLayout = true, uiStyle = UI_STYLE_M3))
    }

    @Test
    fun detectVirtualizedContainerIdentifiesDroiTongAndSupportsLiveBlurContracts() {
        assertTrue(
            detectVirtualizedContainer(
                cgroupText = "0::/isulad/anco_container_0",
                fingerprint = "HUAWEI/ALN-AL00/HWALN:12/HUAWEIALN-AL00/104.0.0.1:user/release-keys",
                hardware = "kirin9000s",
                board = "ALN",
                product = "ALN-AL00",
                brand = "HUAWEI",
            ),
        )
        assertTrue(
            detectVirtualizedContainer(
                cgroupText = null,
                fingerprint = "droitong/ohos/generic:12/SP1A/1:user/release-keys",
                hardware = "virt",
                board = "generic",
                product = "anco",
                brand = "HUAWEI",
            ),
        )
        assertFalse(
            detectVirtualizedContainer(
                cgroupText = "0::/uid_10256/pid_4512",
                fingerprint = "Xiaomi/turner/turner:17/BP4A/OS3.0:user/release-keys",
                hardware = "qcom",
                board = "turner",
                product = "turner",
                brand = "Xiaomi",
            ),
        )
        // Hardware capability check strictly disables blur on virtualized containers and pre-Android 12
        assertFalse(supportsLiveBlur(sdkInt = 34, isVirtualized = true))
        assertFalse(supportsLiveBlur(sdkInt = 30, isVirtualized = false))
        assertTrue(supportsLiveBlur(sdkInt = 31, isVirtualized = false))
        assertTrue(supportsLiveBlur(sdkInt = 37, isVirtualized = false))

        // Out-of-the-box default enables live blur & AGSL glow on safe native Android 12+/13+ devices,
        // while staying disabled on virtualized containers (DroiTong) and pre-Android 12.
        assertFalse(defaultLiveBlurEnabled(sdkInt = 34, isVirtualized = true))
        assertFalse(defaultLiveBlurEnabled(sdkInt = 30, isVirtualized = false))
        assertTrue(defaultLiveBlurEnabled(sdkInt = 31, isVirtualized = false))
        assertTrue(defaultLiveBlurEnabled(sdkInt = 37, isVirtualized = false))
    }

    @Test
    fun tabCenterFractionHandlesBoundsAndCenter() {
        assertEquals(0.1f, tabCenterFraction(0, 5), 0.0001f)
        assertEquals(0.5f, tabCenterFraction(2, 5), 0.0001f)
        assertEquals(0.9f, tabCenterFraction(4, 5), 0.0001f)
        assertEquals(0.1f, tabCenterFraction(-3, 5), 0.0001f)
        assertEquals(0.9f, tabCenterFraction(99, 5), 0.0001f)
        assertEquals(0.5f, tabCenterFraction(0, 1), 0.0001f)
    }

    @Test
    fun floatingNavBottomClearanceAndTimetableFabClearanceCoordinateCleanly() {
        assertEquals(0.dp, floatingNavBottomClearance(visible = false, navBarInsetBottom = 24.dp))
        val base = floatingNavBottomClearance(visible = true, navBarInsetBottom = 24.dp)
        assertEquals(
            FLOATING_NAV_BAR_HEIGHT + FLOATING_NAV_BOTTOM_MARGIN + 10.dp + 24.dp,
            base,
        )
        assertEquals(base, timetableBottomClearance(base, hasBottomOverlayFab = false))
        assertEquals(
            base + FLOATING_TIMETABLE_FAB_SIZE + FLOATING_TIMETABLE_FAB_GAP,
            timetableBottomClearance(base, hasBottomOverlayFab = true),
        )
    }

    @Test
    fun timelineGridMetricsShrinksNonScrollCanvasAndPadsScrollCanvas() {
        val tall = computeTimelineGridMetrics(
            availableHeight = 720.dp,
            bottomClearance = 100.dp,
            minComfortHeight = 500.dp,
            scrollComfortHeight = 540.dp,
        )
        assertFalse(tall.needsScroll)
        assertEquals(620.dp, tall.canvasHeight)
        assertEquals(0.dp, tall.bottomSpacer)

        val compact = computeTimelineGridMetrics(
            availableHeight = 520.dp,
            bottomClearance = 100.dp,
            minComfortHeight = 500.dp,
            scrollComfortHeight = 540.dp,
        )
        assertTrue(compact.needsScroll)
        assertEquals(540.dp, compact.canvasHeight)
        assertEquals(100.dp, compact.bottomSpacer)
    }

    @Test
    fun secondClassCollapseTogglesExpandedBarAndDotAndClearance() {
        // On normal tabs, expanded bar is shown and collapsed dot is hidden
        assertTrue(shouldShowExpandedFloatingNav(inSettings = false, isSecondClassTab = false, secondClassBarCollapsed = false))
        assertFalse(shouldShowCollapsedNavDot(inSettings = false, isSecondClassTab = false, secondClassBarCollapsed = false))

        // On Second Class when collapsed, 5-tab bar hides, dot shows, and only navBarInsetBottom remains
        assertFalse(shouldShowExpandedFloatingNav(inSettings = false, isSecondClassTab = true, secondClassBarCollapsed = true))
        assertTrue(shouldShowCollapsedNavDot(inSettings = false, isSecondClassTab = true, secondClassBarCollapsed = true))
        assertEquals(16.dp, secondClassBottomClearance(expandedNavVisible = false, navBarInsetBottom = 16.dp))

        // When user taps dot to expand on Second Class, 5-tab bar shows and full clearance is reserved
        assertTrue(shouldShowExpandedFloatingNav(inSettings = false, isSecondClassTab = true, secondClassBarCollapsed = false))
        assertFalse(shouldShowCollapsedNavDot(inSettings = false, isSecondClassTab = true, secondClassBarCollapsed = false))
        assertEquals(
            floatingNavBottomClearance(visible = true, navBarInsetBottom = 16.dp),
            secondClassBottomClearance(expandedNavVisible = true, navBarInsetBottom = 16.dp),
        )

        // In settings, both expanded bar and dot are hidden
        assertFalse(shouldShowExpandedFloatingNav(inSettings = true, isSecondClassTab = true, secondClassBarCollapsed = false))
        assertFalse(shouldShowCollapsedNavDot(inSettings = true, isSecondClassTab = true, secondClassBarCollapsed = true))
    }
}

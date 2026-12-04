package cn.aust.mytimetable.expressive

import androidx.compose.ui.graphics.Color
import cn.aust.mytimetable.colorHue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AI 能量视觉层的纯函数约定：
 * 色相偏移（蓝 → 电光青 → 亮紫）、HSL 明度递增、深浅色模式各压一档。
 *
 * 注意断言用 HSL 明度而不是相对亮度：色相一换，等明度的黄/青天然比紫亮，
 * 用相对亮度判断"是否逐段提亮"会误判。
 */
class AiEnergyTest {

    private fun hueGap(a: Float, b: Float): Float {
        val raw = kotlin.math.abs(a - b) % 360f
        return kotlin.math.min(raw, 360f - raw)
    }

    private fun hslLightness(color: Color): Float =
        (maxOf(color.red, color.green, color.blue) + minOf(color.red, color.green, color.blue)) / 2f

    @Test
    fun auraStopsShiftHueAcrossTheWheelAndRiseInLightness() {
        val base = 224f
        val stops = aiEnergyStops(base, isDark = false)
        assertEquals(3, stops.size)

        // 第一段贴合主色；第二段向青侧（负向 38°），第三段向紫侧（正向 62°）
        assertEquals(base, colorHue(stops[0]), 4f)
        assertEquals(38f, hueGap(colorHue(stops[0]), colorHue(stops[1])), 6f)
        assertEquals(62f, hueGap(colorHue(stops[0]), colorHue(stops[2])), 6f)

        // 色相偏移同时抬明度：叠加处才不会发灰
        assertTrue(hslLightness(stops[0]) < hslLightness(stops[1]))
        assertTrue(hslLightness(stops[1]) < hslLightness(stops[2]))
    }

    @Test
    fun darkAuraIsDimmerThanLightAura() {
        val light = aiEnergyStops(224f, isDark = false)
        val dark = aiEnergyStops(224f, isDark = true)
        light.indices.forEach { idx ->
            assertTrue("stop $idx", hslLightness(dark[idx]) < hslLightness(light[idx]))
        }
    }

    @Test
    fun rimStopsAreBrighterThanAuraStopsForAdditiveBlending() {
        val base = 224f
        val aura = aiEnergyStops(base, isDark = false)
        val rim = aiEnergyRimStops(base)
        assertEquals(3, rim.size)
        // 描边要“通电”，必须比弥散光更亮，Plus 混合后才不糊
        rim.indices.forEach { idx ->
            assertTrue("rim $idx", hslLightness(rim[idx]) > hslLightness(aura[idx]))
        }
        // 三段仍保持色相偏移，而不是单色加深
        assertTrue(hueGap(colorHue(rim[0]), colorHue(rim[1])) > 20f)
        assertTrue(hueGap(colorHue(rim[0]), colorHue(rim[2])) > 40f)
    }

    @Test
    fun geminiStopsProvideFourDistinctHuesAndShaderGatesVirtualizedContainers() {
        val light = aiEnergyGeminiStops(224f, isDark = false)
        val dark = aiEnergyGeminiStops(224f, isDark = true)
        assertEquals(4, light.size)
        assertEquals(4, dark.size)
        light.indices.forEach { idx ->
            assertTrue("gemini stop $idx", hslLightness(dark[idx]) < hslLightness(light[idx]))
        }
        assertTrue(hueGap(colorHue(light[0]), colorHue(light[1])) > 25f)
        assertTrue(hueGap(colorHue(light[0]), colorHue(light[2])) > 45f)
        assertTrue(hueGap(colorHue(light[2]), colorHue(light[3])) > 30f)

        // 鸿蒙卓易通虚拟容器即使在 Android 13+/37 上也必须熔断 AGSL，防止闪屏/崩溃
        assertFalse(AiEnergyShader.isSupported(sdkInt = 33, isVirtualized = true))
        assertFalse(AiEnergyShader.isSupported(sdkInt = 37, isVirtualized = true))
        assertFalse(AiEnergyShader.isSupported(sdkInt = 32, isVirtualized = false))
        assertTrue(AiEnergyShader.isSupported(sdkInt = 33, isVirtualized = false))
        assertTrue(AiEnergyShader.isSupported(sdkInt = 37, isVirtualized = false))
    }
}

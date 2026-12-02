package cn.aust.mytimetable

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeAndIconsTest {
    @Test
    fun allAppIconsParseAndBuildCleanly() {
        val icons = listOf(
            AppIcons.CalendarMonth,
            AppIcons.CalendarMonthFilled,
            AppIcons.GradesOutlined,
            AppIcons.GradesFilled,
            AppIcons.RoomOutlined,
            AppIcons.RoomFilled,
            AppIcons.ExamOutlined,
            AppIcons.ExamFilled,
            AppIcons.SecondClassOutlined,
            AppIcons.SecondClassFilled,
            AppIcons.GridView,
            AppIcons.School,
            AppIcons.MeetingRoom,
            AppIcons.EventNote,
            AppIcons.QrCodeScanner,
            AppIcons.ArrowBack,
            AppIcons.FlashOn,
            AppIcons.FlashOff,
            AppIcons.PhotoLibrary,
            AppIcons.Add,
            AppIcons.Sync,
            AppIcons.Refresh,
            AppIcons.Settings,
            AppIcons.Check,
            AppIcons.Search,
            AppIcons.Close,
            AppIcons.ArrowDropDown,
            AppIcons.ChevronLeft,
            AppIcons.ChevronRight,
            AppIcons.LocationOn,
            AppIcons.Schedule,
            AppIcons.Person,
            AppIcons.Notes,
            AppIcons.Info,
            AppIcons.Edit,
            AppIcons.Delete,
        )
        assertEquals(36, icons.size)
        icons.forEach { icon ->
            assertNotNull(icon)
            assertTrue(icon.name.isNotBlank())
        }
    }

    @Test
    fun paletteAndCourseTokensRespectUiStyleAndDarkMode() {
        val m3Light = resolveAppPalette(isDark = false, uiStyle = UI_STYLE_M3)
        val m3Dark = resolveAppPalette(isDark = true, uiStyle = UI_STYLE_M3)
        val classicLight = resolveAppPalette(isDark = false, uiStyle = UI_STYLE_CLASSIC)
        val classicDark = resolveAppPalette(isDark = true, uiStyle = UI_STYLE_CLASSIC)

        assertFalse(m3Light.isClassic)
        assertFalse(m3Dark.isClassic)
        assertTrue(classicLight.isClassic)
        assertTrue(classicDark.isClassic)

        assertEquals(Color(0xFFF7F9FE), m3Light.background)
        assertEquals(Color(0xFF0B57D0), m3Light.primary)
        assertEquals(Color(0xFF062E6F), m3Dark.onPrimary)
        assertEquals(Color(0xFF0842A0), m3Dark.primaryContainer)
        assertEquals(Color(0xFFF5F7FA), classicLight.background)
        assertEquals(Color(0xFF1A63EB), classicLight.primary)

        val m3Course = courseColorFor("高等数学", isDark = false, uiStyle = UI_STYLE_M3)
        val classicCourse = courseColorFor("高等数学", isDark = false, uiStyle = UI_STYLE_CLASSIC)
        assertEquals(Color.Transparent, m3Course.border)
        assertTrue(classicCourse.border != Color.Transparent)
    }
}

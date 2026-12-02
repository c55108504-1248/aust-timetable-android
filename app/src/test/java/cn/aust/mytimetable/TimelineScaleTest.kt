package cn.aust.mytimetable

import androidx.compose.ui.unit.dp
import cn.aust.mytimetable.school.SchoolCourse
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class TimelineScaleTest {
    @Test fun endpointsAndLunchCompression() {
        assertEquals(0f, timelineFraction(0), 0.00001f)
        assertEquals(1f, timelineFraction(840), 0.00001f)
        val hour = timelineFraction(60)
        assertEquals(hour * 1.3f, timelineFraction(360) - timelineFraction(240), 0.00001f)
        assertEquals(hour, timelineFraction(420) - timelineFraction(360), 0.00001f)
    }
    @Test fun everyMinuteRemainsVisibleAndOrderedIncludingLunchCrossingCourses() {
        for (minute in 0 until 840) assertTrue(timelineFraction(minute + 1) > timelineFraction(minute))
        assertEquals((timelineFraction(240) + timelineFraction(360)) / 2, timelineFraction(300), 0.00001f)
    }
    @Test fun nonOverlappingCoursesStayFullWidthAndOverlappingCoursesSplitSideBySide() {
        val date = LocalDate.parse("2026-10-15")
        val morning = SchoolCourse("c1", "高等数学", date, LocalTime.of(8, 0), LocalTime.of(9, 40), listOf("张"), emptyList())
        val pe = SchoolCourse("c2", "体育保健（3）", date, LocalTime.of(19, 20), LocalTime.of(21, 55), listOf("李"), emptyList())
        val analog = SchoolCourse("c3", "模拟电子技术", date, LocalTime.of(19, 20), LocalTime.of(21, 0), listOf("王"), emptyList())

        val placed = layoutDayCourses(listOf(morning, pe, analog)).associateBy { it.course.lessonId }
        assertEquals(0, placed.getValue("c1").column)
        assertEquals(1, placed.getValue("c1").columnCount)
        assertEquals(2, placed.getValue("c2").columnCount)
        assertEquals(2, placed.getValue("c3").columnCount)
        assertNotEquals(placed.getValue("c2").column, placed.getValue("c3").column)
    }

    @Test fun courseCellLineQuotaPrioritizesLocationOnPhoneAndExpandsTallBlocks() {
        // Standard 2-period phone block (~65dp): 2 title lines, 2 room lines
        val standardPhone = courseCellLineQuota(blockHeight = 65.dp, isWideCols = false, isSplit = false)
        assertEquals(2, standardPhone.titleMaxLines)
        assertEquals(2, standardPhone.roomMaxLines)

        // Tall 3-period phone block (>= 80dp): title expands to 3 lines while keeping 2 room lines
        val tallPhone = courseCellLineQuota(blockHeight = 84.dp, isWideCols = false, isSplit = false)
        assertEquals(3, tallPhone.titleMaxLines)
        assertEquals(2, tallPhone.roomMaxLines)

        // Ultra-short phone block (< 38dp): 1 room line so title is not crushed
        val shortPhone = courseCellLineQuota(blockHeight = 32.dp, isWideCols = false, isSplit = false)
        assertEquals(2, shortPhone.titleMaxLines)
        assertEquals(1, shortPhone.roomMaxLines)

        // Tablet wide columns retain 3 title lines and 2 room lines
        val tablet = courseCellLineQuota(blockHeight = 65.dp, isWideCols = true, isSplit = false)
        assertEquals(3, tablet.titleMaxLines)
        assertEquals(2, tablet.roomMaxLines)
    }
}

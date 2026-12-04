package cn.aust.mytimetable

import androidx.compose.ui.unit.dp
import cn.aust.mytimetable.school.SchoolCourse
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class TimelineScaleTest {
    @Test fun endpointsAndLunchCompression() {
        // 入参是「当天第几分钟」：08:00 = 480 为顶线，21:00 = 1260 为底线
        assertEquals(0f, timelineFraction(480), 0.00001f)
        assertEquals(1f, timelineFraction(1260), 0.00001f)
        // 超出 21:00 的极端课程时间被夹在底线，不越界
        assertEquals(1f, timelineFraction(1320), 0.00001f)
        val hour = timelineFraction(540) - timelineFraction(480)
        // 12:00—14:00 午休压缩为 0.35 小时高
        assertEquals(hour * 0.35f * 2f, timelineFraction(840) - timelineFraction(720), 0.00001f)
        assertEquals(hour, timelineFraction(900) - timelineFraction(840), 0.00001f)
        // 上午四个整点等距：9:00 / 10:00 / 11:00 / 12:00 都落在自己的线上
        assertEquals(hour * 3f, timelineFraction(720) - timelineFraction(540), 0.00001f)
    }
    @Test fun everyMinuteRemainsVisibleAndOrderedIncludingLunchCrossingCourses() {
        for (minute in 480 until 1260) assertTrue(timelineFraction(minute + 1) > timelineFraction(minute))
        assertEquals((timelineFraction(720) + timelineFraction(840)) / 2, timelineFraction(780), 0.00001f)
        // 晚课 19:20—21:00 完整落在画布内
        assertTrue(timelineFraction(19 * 60 + 20) < 1f)
        assertEquals(1f, timelineFraction(21 * 60), 0.00001f)
        // 刻度表覆盖 08:00—21:00 且不含落在压缩午休带里的 13:00
        assertEquals(13, TIMELINE_HOUR_LABELS.size)
        assertEquals(8, TIMELINE_HOUR_LABELS.first())
        assertEquals(21, TIMELINE_HOUR_LABELS.last())
        assertFalse(TIMELINE_HOUR_LABELS.contains(13))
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

    @Test fun timelineExtendsToTwentyTwoWhenLateEveningCourseOrLateHourPresent() {
        val date = LocalDate.parse("2026-10-15")
        val normal = SchoolCourse("c1", "模拟电子技术", date, LocalTime.of(19, 20), LocalTime.of(21, 0), listOf("王"), emptyList())
        val latePe = SchoolCourse("c2", "体育保健（3）", date, LocalTime.of(19, 20), LocalTime.of(21, 55), listOf("李"), emptyList())

        // 常规课程止于 21:00 → 保持 08:00—21:00 紧凑画布
        assertEquals(TIMELINE_END_MINUTES, resolveTimelineEndMinutes(listOf(normal), nowMinutes = 14 * 60))
        assertEquals(13, timelineHourLabels(TIMELINE_END_MINUTES).size)

        // 存在 19:20—21:55 课程 → 自动延展至 22:00，21:00 之后不被裁掉
        val extendedEnd = resolveTimelineEndMinutes(listOf(normal, latePe), nowMinutes = 14 * 60)
        assertEquals(TIMELINE_EXTENDED_END_MINUTES, extendedEnd)
        val labels = timelineHourLabels(extendedEnd)
        assertEquals(14, labels.size)
        assertEquals(22, labels.last())
        assertTrue(timelineFraction(21 * 60 + 55, extendedEnd) in 0.95f..0.999f)
        assertEquals(1f, timelineFraction(22 * 60, extendedEnd), 0.00001f)

        // 当前时刻位于 21:00—22:00 之间 → 同样延展以显示实时红线
        assertEquals(TIMELINE_EXTENDED_END_MINUTES, resolveTimelineEndMinutes(listOf(normal), nowMinutes = 21 * 60 + 25))
    }
}

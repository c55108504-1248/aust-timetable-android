package cn.aust.mytimetable

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.aust.mytimetable.school.SchoolCourse
import java.time.LocalTime

/** 一天显示区间的起点：08:00（当天的第 480 分钟）。 */
internal const val TIMELINE_START_MINUTES = 8 * 60

/** 默认一天的显示终点：21:00（覆盖常规 19:20—21:00 晚课）。 */
internal const val TIMELINE_END_MINUTES = 21 * 60

/** 扩展显示终点：22:00（当本周存在 19:20—21:55 体育保健或 21:00—22:00 晚课时自动展开）。 */
internal const val TIMELINE_EXTENDED_END_MINUTES = 22 * 60

private const val LUNCH_START_MINUTES = 12 * 60
private const val LUNCH_END_MINUTES = 14 * 60

/** 午休 12:00—14:00 只保留 35% 的高度，没有课的时段不该占掉一整屏。 */
private const val LUNCH_KEEP_RATIO = 0.35f

/**
 * 默认时间轴刻度：08:00—21:00 的整点，**13:00 落在压缩后的午休带里不画**。
 * 保证每一条网格线都与刻度文字严格重合，不会出现「9 点飘在半格」的错位。
 */
internal val TIMELINE_HOUR_LABELS: List<Int> = (8..21).filter { it != 13 }

/** 按动态终点生成整点刻度表（21:00 或 22:00），同样跳过压缩午休带里的 13:00。 */
internal fun timelineHourLabels(endMinutes: Int = TIMELINE_END_MINUTES): List<Int> {
    val endHour = (endMinutes.coerceIn(TIMELINE_END_MINUTES, TIMELINE_EXTENDED_END_MINUTES) / 60)
    return (8..endHour).filter { it != 13 }
}

/**
 * 当本周存在结束晚于 21:00 的课程（如 19:20—21:55、21:00—22:00），
 * 或当前时间处于 21:00—22:00 之间时，自动把本周时间轴平滑扩展到 22:00，避免晚课被裁掉。
 */
internal fun resolveTimelineEndMinutes(
    courses: List<SchoolCourse>,
    nowMinutes: Int? = null,
): Int {
    val hasLateCourse = courses.any { (it.end.toSecondOfDay() / 60) > TIMELINE_END_MINUTES }
    val inLateHour = nowMinutes != null && nowMinutes in (TIMELINE_END_MINUTES + 1)..TIMELINE_EXTENDED_END_MINUTES
    return if (hasLateCourse || inLateHour) TIMELINE_EXTENDED_END_MINUTES else TIMELINE_END_MINUTES
}

/**
 * 把「当天的第几分钟」映射到 0..1 的画布比例。
 *
 * 入参一律用**当天绝对分钟**（08:00 = 480、21:00 = 1260、22:00 = 1320），
 * 刻度文字与课程块共用同一套坐标，因此任何整点都落在它自己的网格线上；返回值夹在 0..1。
 */
internal fun timelineFraction(
    minutesOfDay: Int,
    endMinutes: Int = TIMELINE_END_MINUTES,
): Float {
    val clampedEnd = endMinutes.coerceAtLeast(TIMELINE_END_MINUTES)
    val span = (clampedEnd - TIMELINE_START_MINUTES).toFloat()
    val lunchSpan = (LUNCH_END_MINUTES - LUNCH_START_MINUTES).toFloat()
    val skipped = (
        (minutesOfDay.coerceAtMost(LUNCH_END_MINUTES) - LUNCH_START_MINUTES)
            .coerceIn(0, LUNCH_END_MINUTES - LUNCH_START_MINUTES)
        ).toFloat() * (1f - LUNCH_KEEP_RATIO)
    return ((minutesOfDay - TIMELINE_START_MINUTES - skipped) / (span - lunchSpan * (1f - LUNCH_KEEP_RATIO)))
        .coerceIn(0f, 1f)
}

internal data class PlacedCourse(
    val course: SchoolCourse,
    val column: Int,
    val columnCount: Int,
)

/**
 * Assigns side-by-side columns for overlapping courses on the same day.
 * Non-overlapping courses always receive `column = 0, columnCount = 1` (full column width).
 */
internal fun layoutDayCourses(dayCourses: List<SchoolCourse>): List<PlacedCourse> {
    if (dayCourses.isEmpty()) return emptyList()
    if (dayCourses.size == 1) return listOf(PlacedCourse(dayCourses[0], 0, 1))

    val sorted = dayCourses.sortedWith(
        compareBy<SchoolCourse> { it.start }
            .thenByDescending { it.end }
            .thenBy { it.lessonId }
            .thenBy { it.name },
    )

    val result = ArrayList<PlacedCourse>(sorted.size)
    val cluster = mutableListOf<SchoolCourse>()
    var clusterEnd: LocalTime? = null

    fun flushCluster() {
        if (cluster.isEmpty()) return
        if (cluster.size == 1) {
            result.add(PlacedCourse(cluster[0], 0, 1))
        } else {
            val laneEnds = mutableListOf<LocalTime>()
            val assigned = ArrayList<Pair<SchoolCourse, Int>>(cluster.size)
            for (item in cluster) {
                val lane = laneEnds.indexOfFirst { !it.isAfter(item.start) }
                if (lane >= 0) {
                    laneEnds[lane] = item.end
                    assigned.add(item to lane)
                } else {
                    assigned.add(item to laneEnds.size)
                    laneEnds.add(item.end)
                }
            }
            val totalCols = laneEnds.size
            for ((item, col) in assigned) {
                result.add(PlacedCourse(item, col, totalCols))
            }
        }
        cluster.clear()
        clusterEnd = null
    }

    for (course in sorted) {
        val currentEnd = clusterEnd
        if (currentEnd != null && !course.start.isBefore(currentEnd)) {
            flushCluster()
        }
        cluster.add(course)
        if (clusterEnd == null || course.end.isAfter(clusterEnd)) {
            clusterEnd = course.end
        }
    }
    flushCluster()
    return result
}

internal data class CourseCellLineQuota(
    val titleMaxLines: Int,
    val roomMaxLines: Int,
)

/**
 * Computes location-first line quotas for a timetable course block so classroom names remain
 * legible on narrow phone columns before expanding title lines on taller blocks.
 */
internal fun courseCellLineQuota(
    blockHeight: Dp,
    isWideCols: Boolean,
    isSplit: Boolean,
): CourseCellLineQuota {
    if (isWideCols) {
        return CourseCellLineQuota(
            titleMaxLines = if (isSplit && blockHeight < 64.dp) 2 else 3,
            roomMaxLines = 2,
        )
    }
    val roomMaxLines = if (blockHeight < 38.dp || (isSplit && blockHeight < 56.dp)) 1 else 2
    val titleMaxLines = if (blockHeight >= 80.dp) 3 else 2
    return CourseCellLineQuota(
        titleMaxLines = titleMaxLines,
        roomMaxLines = roomMaxLines,
    )
}

package cn.aust.mytimetable

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.aust.mytimetable.school.SchoolCourse
import java.time.LocalTime

// Minutes since 08:00. Lunch keeps 65% of its usual height; all positions use the same mapping.
internal fun timelineFraction(minutes: Int): Float {
    val compressed = (minutes - 240).coerceIn(0, 120) * 0.35f
    return (minutes - compressed) / (840f - 120f * 0.35f)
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

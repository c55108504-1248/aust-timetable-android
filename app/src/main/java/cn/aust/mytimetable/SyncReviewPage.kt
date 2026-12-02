package cn.aust.mytimetable

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.data.SyncReview
import cn.aust.mytimetable.school.SchoolCourse

@Composable
internal fun SyncReviewPage(review: SyncReview, busy: Boolean, cancel: () -> Unit, confirm: (Set<String>) -> Unit) {
    val palette = LocalAppPalette.current
    var useSchool by remember(review) { mutableStateOf(emptySet<String>()) }
    BackHandler { if (!busy) cancel() }

    val cardShape = RoundedCornerShape(if (palette.isClassic) 14.dp else 20.dp)
    val cardBorder = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null

    Surface(Modifier.fillMaxSize(), color = palette.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // M3 Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .background(palette.surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                M3TonalPillButton(
                    label = "取消",
                    enabled = !busy,
                    onClick = cancel,
                )
                Text(
                    "核对调课",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
                M3PrimaryPillButton(
                    label = if (busy) "稍候…" else "确认",
                    leadingIcon = if (busy) null else AppIcons.Check,
                    enabled = !busy,
                    onClick = { confirm(useSchool) },
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
            )

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Summary Status Banner
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = AppIcons.Info,
                                contentDescription = null,
                                tint = palette.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "共 ${review.conflicts.size} 组调课差异（已选 ${useSchool.size} 组采用学校新安排），按组选择后点右上角确认。",
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                style = TabularNumberStyle,
                                color = palette.onPrimaryContainer,
                            )
                        }
                    }

                    review.conflicts.forEach { conflict ->
                        val chooseSchool = conflict.id in useSchool
                        val hasLocalDeleted = conflict.local.any { it.deleted }
                        val hasSchoolRemoved = conflict.school.isEmpty()
                        val badgeLabel = when {
                            hasSchoolRemoved -> "学校移除"
                            hasLocalDeleted -> "本地已删"
                            else -> "调课变更"
                        }
                        val badgeBg = if (hasSchoolRemoved || hasLocalDeleted) palette.urgentBg else palette.primaryContainer
                        val badgeFg = if (hasSchoolRemoved || hasLocalDeleted) palette.urgentText else palette.onPrimaryContainer

                        Surface(
                            shape = cardShape,
                            color = palette.surface,
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        conflict.local.first().course.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Surface(shape = CircleShape, color = badgeBg) {
                                        Text(
                                            badgeLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                // Option 1: Keep local
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.surfaceContainerLow,
                                    border = if (!chooseSchool) BorderStroke(1.2.dp, palette.primary) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !busy) { useSchool = useSchool - conflict.id },
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(
                                                selected = !chooseSchool,
                                                onClick = null,
                                                enabled = !busy,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "保留我的安排",
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                            )
                                        }
                                        conflict.local.forEach { local ->
                                            CourseComparison(local.course, if (local.deleted) "已删除，不再上课" else null)
                                        }
                                    }
                                }

                                // Option 2: Adopt school
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.surfaceContainerLow,
                                    border = if (chooseSchool) BorderStroke(1.2.dp, palette.primary) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !busy) { useSchool = useSchool + conflict.id },
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(
                                                selected = chooseSchool,
                                                onClick = null,
                                                enabled = !busy,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "采用学校新安排",
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.textPrimary,
                                            )
                                        }
                                        if (conflict.school.isEmpty()) {
                                            Text(
                                                "学校无对应安排，选择后将移除上方本地安排。",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.urgentText,
                                                modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
                                            )
                                        }
                                        conflict.school.forEach { CourseComparison(it) }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CourseComparison(course: SchoolCourse, extra: String? = null) {
    val palette = LocalAppPalette.current
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            "${course.date}  周${"一二三四五六日"[course.date.dayOfWeek.value - 1]}  ${course.start}—${course.end}",
            style = TabularNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary),
        )
        Text(
            course.rooms.joinToString("、").ifBlank { "地点未填写" },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Text(
            course.teachers.joinToString("、").ifBlank { "教师未填写" },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        if (course.notes.isNotBlank()) {
            Text(course.notes, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        extra?.let {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = palette.urgentBg,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Text(
                    it,
                    color = palette.urgentText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

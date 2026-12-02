package cn.aust.mytimetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.school.ExamTaskItem
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
internal fun ExamsTab(
    tasks: List<ExamTaskItem>,
    loaded: Boolean,
    loading: Boolean,
    error: String?,
    semesterLabel: String,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp,
) {
    val palette = LocalAppPalette.current
    val today = remember { LocalDate.now(ZoneId.of("Asia/Shanghai")) }

    Column(modifier.fillMaxSize().background(palette.background)) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("考试安排", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(
                    semesterLabel.ifBlank { "当前学期考场与时间安排" },
                    fontSize = 11.5.sp,
                    style = TabularNumberStyle,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            M3TonalPillButton(
                label = if (loading) "刷新中…" else "刷新",
                leadingIcon = AppIcons.Refresh,
                enabled = !loading,
                onClick = onRefresh,
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
        )

        if (!error.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.urgentBg)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(error, color = palette.urgentText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(
                    "重试",
                    color = palette.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !loading) { onRefresh() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        when {
            loading && !loaded -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(34.dp), color = palette.primary, strokeWidth = 3.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("正在查询考试安排…", fontSize = 13.sp, color = palette.textSecondary)
                    }
                }
            }
            tasks.isEmpty() -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text(
                            if (loaded) "本学期暂未公布考试安排" else "尚未加载考试安排",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("学校公布考场信息后点击刷新即可查看", fontSize = 12.sp, color = palette.textMuted)
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onRefresh,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                        ) {
                            Text("刷新考试安排", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            else -> {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val useTwoColumns = maxWidth >= 720.dp
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 920.dp).fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 12.dp,
                                end = 16.dp,
                                bottom = 12.dp + bottomClearance,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (useTwoColumns) {
                                val pairs = tasks.chunked(2)
                                items(pairs.size, key = { idx -> "exam_row_$idx" }) { idx ->
                                    val pair = pairs[idx]
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pair.forEach { task ->
                                            ExamCard(task, today, Modifier.weight(1f))
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(tasks.size, key = { idx -> "${tasks[idx].courseName}_${tasks[idx].date}_$idx" }) { idx ->
                                    ExamCard(tasks[idx], today, Modifier.fillMaxWidth())
                                }
                            }
                            item(key = "bottom") { Spacer(Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamCard(task: ExamTaskItem, today: LocalDate, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    val parsedDate = remember(task.date) {
        if (task.date.length == 10) runCatching { LocalDate.parse(task.date) }.getOrNull() else null
    }
    val diffDays = parsedDate?.let { ChronoUnit.DAYS.between(today, it) }
    val ended = task.finished || (diffDays != null && diffDays < 0)
    val isToday = !ended && diffDays == 0L
    val isImminent = !ended && diffDays != null && diffDays in 1L..2L

    val badgeText = when {
        task.finished -> "已结束"
        diffDays == null -> "待考"
        diffDays < 0 -> "已结束"
        diffDays == 0L -> "今天考试"
        else -> "还有 $diffDays 天"
    }

    val cardColor = when {
        palette.isClassic -> palette.surface
        isToday -> palette.urgentBg
        isImminent -> palette.primaryContainer
        ended -> palette.surfaceContainerLow
        else -> palette.surface
    }
    val primaryTextColor = when {
        palette.isClassic -> palette.textPrimary
        isToday -> palette.urgentText
        isImminent -> palette.onPrimaryContainer
        else -> palette.textPrimary
    }
    val secondaryTextColor = when {
        palette.isClassic -> palette.textSecondary
        isToday -> palette.urgentText.copy(alpha = 0.85f)
        isImminent -> palette.onPrimaryContainer.copy(alpha = 0.85f)
        else -> palette.textSecondary
    }
    val badgeBg = when {
        ended -> palette.surfaceContainerHigh
        isToday -> palette.danger
        isImminent -> palette.primary
        else -> palette.secondaryContainer
    }
    val badgeFg = when {
        ended -> palette.textMuted
        isToday -> if (palette.isDark) palette.surface else androidx.compose.ui.graphics.Color.White
        isImminent -> palette.onPrimary
        else -> palette.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(if (palette.isClassic) 14.dp else 20.dp),
        color = cardColor,
        border = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null,
        modifier = modifier.alpha(if (ended) 0.6f else 1f),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    task.courseName,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                )
                Surface(
                    shape = CircleShape,
                    color = badgeBg,
                ) {
                    Text(
                        badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TabularNumberStyle,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            val timeRange = buildString {
                append(task.date.ifBlank { "待定" })
                if (task.timeStart.isNotBlank()) {
                    append(" ${task.timeStart}")
                    if (task.timeEnd.isNotBlank()) append("—${task.timeEnd}")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Schedule,
                    contentDescription = "时间",
                    tint = secondaryTextColor,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = timeRange,
                    fontSize = 13.sp,
                    style = TabularNumberStyle,
                    color = secondaryTextColor,
                )
            }
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.LocationOn,
                    contentDescription = "考场",
                    tint = primaryTextColor,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    task.placeName.ifBlank { "待定" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = primaryTextColor,
                    modifier = Modifier.weight(1f),
                )
                if (task.examTypeName.isNotBlank()) {
                    Text(task.examTypeName, fontSize = 11.sp, color = secondaryTextColor)
                }
            }
        }
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.expressive.ExpressiveSegmentedItem
import cn.aust.mytimetable.expressive.ExpressiveType
import cn.aust.mytimetable.expressive.UI_STYLE_EXPRESSIVE
import cn.aust.mytimetable.expressive.expressiveGradeShapeIsPremium
import cn.aust.mytimetable.school.CourseGradeItem
import cn.aust.mytimetable.school.GradeReport
import cn.aust.mytimetable.school.SemesterGradeGroup

@Composable
internal fun GradesTab(
    report: GradeReport?,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp,
    uiStyle: String = UI_STYLE_M3,
) {
    val palette = LocalAppPalette.current
    val expressive = uiStyle == UI_STYLE_EXPRESSIVE
    var selectedSemesterId by remember { mutableStateOf("ALL") }
    var expandedKey by remember { mutableStateOf("") }

    val displayedGroups = remember(report, selectedSemesterId) {
        if (report == null) emptyList()
        else if (selectedSemesterId == "ALL") report.semesters
        else report.semesters.filter { it.semesterId == selectedSemesterId }
    }

    val heroGp = if (report == null) "--"
    else if (selectedSemesterId == "ALL") report.totalGp
    else displayedGroups.firstOrNull()?.semesterGp ?: "--"

    val heroCredits = if (report == null) "--"
    else if (selectedSemesterId == "ALL") report.totalCredits
    else displayedGroups.firstOrNull()?.semesterCredits ?: "--"

    val courseCount = displayedGroups.sumOf { it.lessons.size }

    // Dark mode uses primaryContainer / onPrimaryContainer to avoid overly bright full-bleed surface.
    val heroBg = if (palette.isDark) palette.primaryContainer else palette.primary
    val heroFg = if (palette.isDark) palette.onPrimaryContainer else palette.onPrimary

    Column(modifier.fillMaxSize().background(palette.background)) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "成绩查询",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
                Text(
                    "直连安理教务系统 · 点击课程展开平时/期末分项",
                    fontSize = 11.5.sp,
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
            loading && report == null -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(34.dp), color = palette.primary, strokeWidth = 3.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("正在从教务系统拉取成绩单…", fontSize = 13.sp, color = palette.textSecondary)
                    }
                }
            }
            report == null -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text("尚未加载成绩数据", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("点击下方按钮向教务系统请求成绩记录", fontSize = 12.sp, color = palette.textMuted)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onRefresh,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                        ) {
                            Text("立即查询成绩", fontWeight = FontWeight.SemiBold)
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
                                top = 14.dp,
                                end = 16.dp,
                                bottom = 14.dp + bottomClearance,
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (expressive) 2.dp else 10.dp),
                        ) {
                            item(key = "hero") {
                                Surface(
                                    shape = RoundedCornerShape(if (palette.isClassic) 16.dp else 28.dp),
                                    color = heroBg,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = if (expressive) 8.dp else 0.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                if (selectedSemesterId == "ALL") "总平均绩点 (GPA)" else "本学期绩点 (GPA)",
                                                fontSize = 12.sp,
                                                color = heroFg.copy(alpha = 0.82f),
                                            )
                                            Text(
                                                heroGp,
                                                fontSize = if (expressive) 44.sp else 38.sp,
                                                lineHeight = if (expressive) 48.sp else 42.sp,
                                                fontWeight = FontWeight.Bold,
                                                style = if (expressive) {
                                                    ExpressiveType.display.merge(TabularNumberStyle)
                                                } else {
                                                    TabularNumberStyle
                                                },
                                                color = heroFg,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            HeroStatPill(
                                                label = "已修学分",
                                                value = heroCredits,
                                                containerColor = heroFg.copy(alpha = 0.14f),
                                                contentColor = heroFg,
                                            )
                                            HeroStatPill(
                                                label = "课程门数",
                                                value = "$courseCount",
                                                containerColor = heroFg.copy(alpha = 0.14f),
                                                contentColor = heroFg,
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "pills") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = if (expressive) 6.dp else 0.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GradeFilterChip("全部学期", selectedSemesterId == "ALL") {
                                        selectedSemesterId = "ALL"
                                    }
                                    report.semesters.forEach { group ->
                                        GradeFilterChip(group.semesterLabel, selectedSemesterId == group.semesterId) {
                                            selectedSemesterId = group.semesterId
                                        }
                                    }
                                }
                            }

                            if (courseCount == 0) {
                                item(key = "empty") {
                                    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                                        Text("该学期暂无已发布成绩", fontSize = 14.sp, color = palette.textMuted)
                                    }
                                }
                            } else {
                                displayedGroups.forEach { group ->
                                    item(key = "hdr_${group.semesterId}") {
                                        SemesterSectionHeader(
                                            group = group,
                                            modifier = if (expressive) Modifier.padding(top = 10.dp, bottom = 4.dp) else Modifier,
                                        )
                                    }
                                    if (useTwoColumns) {
                                        val pairs = group.lessons.chunked(2)
                                        items(pairs.size, key = { idx -> "row_${group.semesterId}_$idx" }) { idx ->
                                            val rowItems = pairs[idx]
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = if (expressive) 6.dp else 0.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                rowItems.forEach { item ->
                                                    val cardKey = "${group.semesterId}_${item.lessonId}"
                                                    CourseGradeCard(
                                                        item = item,
                                                        expanded = expandedKey == cardKey,
                                                        onToggle = { expandedKey = if (expandedKey == cardKey) "" else cardKey },
                                                        modifier = Modifier.weight(1f),
                                                        index = 0,
                                                        count = 1,
                                                        uiStyle = uiStyle,
                                                    )
                                                }
                                                if (rowItems.size == 1) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    } else {
                                        items(
                                            count = group.lessons.size,
                                            key = { idx -> "${group.semesterId}_${group.lessons[idx].lessonId}_$idx" },
                                        ) { idx ->
                                            val item = group.lessons[idx]
                                            val cardKey = "${group.semesterId}_${item.lessonId}"
                                            CourseGradeCard(
                                                item = item,
                                                expanded = expandedKey == cardKey,
                                                onToggle = { expandedKey = if (expandedKey == cardKey) "" else cardKey },
                                                modifier = Modifier.fillMaxWidth(),
                                                index = idx,
                                                count = group.lessons.size,
                                                uiStyle = uiStyle,
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(label, fontSize = 10.5.sp, color = contentColor.copy(alpha = 0.82f))
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                style = TabularNumberStyle,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun GradeFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalAppPalette.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                style = TabularNumberStyle,
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.secondaryContainer,
            selectedLabelColor = palette.onSecondaryContainer,
            selectedLeadingIconColor = palette.onSecondaryContainer,
            containerColor = palette.surface,
            labelColor = palette.textSecondary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = palette.outlineVariant,
            selectedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
    )
}

@Composable
private fun SemesterSectionHeader(group: SemesterGradeGroup, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            group.semesterLabel,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            style = TabularNumberStyle,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            "绩点 ${group.semesterGp} · ${group.semesterCredits} 学分",
            fontSize = 11.5.sp,
            style = TabularNumberStyle,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun CourseGradeCard(
    item: CourseGradeItem,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    uiStyle: String = UI_STYLE_M3,
) {
    val palette = LocalAppPalette.current
    if (uiStyle == UI_STYLE_EXPRESSIVE) {
        // Pixel 分段卡片：同组课程上下相接，外侧 24dp、内侧 4dp，按压圆角弹性鼓起。
        ExpressiveSegmentedItem(
            index = index,
            count = count,
            onClick = onToggle,
            selectedContainerColor = palette.surfaceContainerLow,
            containerColor = palette.surfaceContainerLow,
            modifier = modifier,
            content = { GradeCardBody(item = item, expanded = expanded, expressive = true) },
        )
        return
    }
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(if (palette.isClassic) 12.dp else 20.dp),
        color = palette.surface,
        border = if (palette.isClassic) BorderStroke(0.6.dp, palette.outlineVariant) else null,
        modifier = modifier,
    ) {
        GradeCardBody(item = item, expanded = expanded, expressive = false)
    }
}

/** 成绩卡片正文（Expressive 与原版共用，保证两套皮肤数据与结构完全一致）。 */
@Composable
private fun GradeCardBody(
    item: CourseGradeItem,
    expanded: Boolean,
    expressive: Boolean,
) {
    val palette = LocalAppPalette.current
    Column(Modifier.fillMaxWidth().padding(if (expressive) 2.dp else 15.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    item.courseName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "学分 ${item.courseCredit}  ·  绩点 ${item.courseGp}" +
                        if (item.subGrades.isNotEmpty()) "  ·  点击展开分项" else "",
                    fontSize = 11.5.sp,
                    style = TabularNumberStyle,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (expressive) {
                ExpressiveGradeBadge(item = item)
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (item.passed) palette.freeBg else palette.urgentBg,
                    modifier = Modifier.widthIn(min = 52.dp).defaultMinSize(minHeight = 36.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            item.scoreText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            style = TabularNumberStyle,
                            color = if (item.passed) palette.freeText else palette.urgentText,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = expanded && item.subGrades.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item.subGrades.chunked(3).forEach { rowSubs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowSubs.forEach { sub ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceContainerLow,
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        sub.type,
                                        fontSize = 10.5.sp,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        sub.scoreText,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = TabularNumberStyle,
                                        color = if (sub.passed) palette.textPrimary else palette.danger,
                                    )
                                }
                            }
                        }
                        repeat(3 - rowSubs.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * Expressive 分数徽章：官方 `MaterialShapes` 异形（优秀 `Cookie9Sided`，其余 `Cookie7Sided`）。
 *
 * 颜色全部取 `colorScheme`：优秀用 `primaryContainer`，普通用 `secondaryContainer`。
 */
@Composable
private fun ExpressiveGradeBadge(item: CourseGradeItem) {
    val palette = LocalAppPalette.current
    val score = remember(item.scoreText) {
        item.scoreText.filter { it.isDigit() || it == '.' }.toFloatOrNull()
    }
    val premium = score != null && expressiveGradeShapeIsPremium(score)
    val polygon = if (premium) MaterialShapes.Cookie9Sided else MaterialShapes.Cookie7Sided
    val shape = polygon.toShape()
    val container = when {
        !item.passed -> MaterialTheme.colorScheme.errorContainer
        premium -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val content = when {
        !item.passed -> MaterialTheme.colorScheme.onErrorContainer
        premium -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> palette.onSecondaryContainer
    }
    Box(
        modifier = Modifier
            .size(if (premium) 52.dp else 46.dp)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            item.scoreText,
            fontSize = if (item.scoreText.length > 4) 12.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            style = TabularNumberStyle,
            color = content,
            maxLines = 1,
        )
    }
}

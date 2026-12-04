@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable.expressive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import cn.aust.mytimetable.AppIcons
import cn.aust.mytimetable.LocalAppPalette
import cn.aust.mytimetable.TabularNumberStyle
import cn.aust.mytimetable.TimelineGridMetrics
import cn.aust.mytimetable.school.SchoolViewModel
import cn.aust.mytimetable.school.WeekPreview
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("M.d")

/**
 * 课表网格的滚动策略（与 m3 / classic 同一套「够高就全天铺满」规则）。
 *
 * 扣掉胶囊避让后仍有 [fullDayHeight] 时：画布 = 可视高度，不滚动、不留 Spacer，
 * 08:00—21:00 一屏看完，19:20—21:00 晚课完整露在胶囊上方；
 * 只有屏幕过矮才退回滚动，并补上避让 Spacer。
 */
internal fun expressiveTimelineGridMetrics(
    availableHeight: Dp,
    bottomClearance: Dp,
    fullDayHeight: Dp = 380.dp,
    scrollComfortHeight: Dp = 540.dp,
): TimelineGridMetrics {
    val effective = (availableHeight - bottomClearance).coerceAtLeast(120.dp)
    return if (effective >= fullDayHeight) {
        TimelineGridMetrics(
            needsScroll = false,
            canvasHeight = effective,
            bottomSpacer = 0.dp,
        )
    } else {
        TimelineGridMetrics(
            needsScroll = true,
            canvasHeight = maxOf(scrollComfortHeight, fullDayHeight),
            bottomSpacer = bottomClearance + ExpressiveSize.GridBreath,
        )
    }
}

/**
 * 实验版课表顶栏：Emphasized 大标题 + 连体弹簧挤压按钮组。
 *
 * 按钮组使用官方 `ButtonGroup`：
 * - `ButtonGroupDefaults.ConnectedSpaceBetween` 让三个按钮物理相连；
 * - `ButtonGroupScope.animateWidth(interactionSource)` 在被按下的按钮上加宽、把邻居挤开；
 * - `ButtonDefaults.shapes()` 提供“胶囊 → 圆角方形”的按压形变。
 * 同步进行中时，同步按钮内部换成官方 `ContainedLoadingIndicator`。
 */
@Composable
internal fun ExpressiveTimetableHeader(
    title: String,
    subtitle: String?,
    semesterLabel: String?,
    viewingCurrent: Boolean,
    hasAvailableUpdate: Boolean,
    canChooseWeek: Boolean,
    canGoThisWeek: Boolean,
    canSync: Boolean,
    pulse: ExpressiveSyncPulse,
    onChooseWeek: () -> Unit,
    onGoThisWeek: () -> Unit,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    // AI 时代视觉语言的唯一落点：教务同步 / 周进度解析期间顶栏泛起一层色相偏移弥散光，
    // 同步结束弹簧淡出；平时 alpha 归零、不订阅动画帧，完全不干扰看课表。
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
            .aiEnergySyncAura(pulse.active),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 395.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Surface(
                        onClick = onChooseWeek,
                        enabled = canChooseWeek,
                        shape = RoundedCornerShape(12.dp),
                        color = androidx.compose.ui.graphics.Color.Transparent,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = ExpressiveType.headline,
                                color = palette.textPrimary,
                                maxLines = 1,
                            )
                            if (canChooseWeek) {
                                Icon(
                                    imageVector = AppIcons.ArrowDropDown,
                                    contentDescription = "切换周次",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        if (subtitle != null) {
                            Surface(
                                shape = ExpressiveCapsuleShape,
                                color = palette.secondaryContainer,
                            ) {
                                Text(
                                    text = subtitle,
                                    style = TabularNumberStyle,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (!viewingCurrent && semesterLabel != null) {
                            Text(
                                text = semesterLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                ExpressiveHeaderButtonGroup(
                    compact = compact,
                    showThisWeek = viewingCurrent,
                    canGoThisWeek = canGoThisWeek,
                    canSync = canSync,
                    hasAvailableUpdate = hasAvailableUpdate,
                    syncing = pulse.active,
                    syncProgress = pulse.progress,
                    onGoThisWeek = onGoThisWeek,
                    onSync = onSync,
                    onOpenSettings = onOpenSettings,
                )
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = palette.outlineVariant.copy(alpha = 0.45f),
        )

        ExpressiveSyncWavyBar(pulse = pulse)
    }
}

/**
 * 顶栏右侧连体按钮组。
 */
@Composable
private fun ExpressiveHeaderButtonGroup(
    compact: Boolean,
    showThisWeek: Boolean,
    canGoThisWeek: Boolean,
    canSync: Boolean,
    hasAvailableUpdate: Boolean,
    syncing: Boolean,
    syncProgress: Float?,
    onGoThisWeek: () -> Unit,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = LocalAppPalette.current
    // 交互源必须在外层 @Composable 作用域创建：ButtonGroup 的 content 不是 @Composable 作用域。
    val thisWeekInteraction = remember { MutableInteractionSource() }
    val syncInteraction = remember { MutableInteractionSource() }
    val settingsInteraction = remember { MutableInteractionSource() }
    val compactPadding = if (compact) {
        PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    } else {
        ButtonDefaults.TextButtonWithIconContentPadding
    }
    ButtonGroup(
        overflowIndicator = { menuState ->
            FilledTonalIconButton(
                onClick = {
                    if (menuState.isShowing) menuState.dismiss() else menuState.show()
                },
            ) {
                Icon(
                    imageVector = AppIcons.GridView,
                    contentDescription = "更多操作",
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        // ButtonGroup 的 content 不是 @Composable 作用域，官方入口是 customItem / clickableItem：
        // 这里用 customItem 包一颗 FilledTonalButton，并借 this（ButtonGroupScope）挂 animateWidth，
        // 由官方父布局数据负责“按下挤开邻居”的弹簧位移。
        val scope = this
        if (showThisWeek) {
            customItem(
                buttonGroupContent = {
                    FilledTonalButton(
                        onClick = onGoThisWeek,
                        enabled = canGoThisWeek,
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = compactPadding,
                        modifier = with(scope) { Modifier.animateWidth(thisWeekInteraction) },
                        interactionSource = thisWeekInteraction,
                    ) {
                        Text("本周", style = ExpressiveType.label, maxLines = 1)
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        text = { Text("回到本周") },
                        enabled = canGoThisWeek,
                        onClick = {
                            menuState.dismiss()
                            onGoThisWeek()
                        },
                    )
                },
            )
        }

        if (showThisWeek) {
            customItem(
                buttonGroupContent = {
                    FilledTonalButton(
                        onClick = onSync,
                        enabled = canSync && !syncing,
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = compactPadding,
                        modifier = with(scope) { Modifier.animateWidth(syncInteraction) },
                        interactionSource = syncInteraction,
                    ) {
                        if (syncing) {
                            ExpressiveContainedLoading(
                                progress = syncProgress,
                                containerColor = palette.primary,
                                indicatorColor = palette.onPrimary,
                                size = 22.dp,
                            )
                        } else {
                            Icon(
                                imageVector = AppIcons.Sync,
                                contentDescription = "同步课表",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (!compact && !syncing) {
                            Text("同步", style = ExpressiveType.label, maxLines = 1)
                        }
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        text = { Text("同步课表") },
                        enabled = canSync && !syncing,
                        onClick = {
                            menuState.dismiss()
                            onSync()
                        },
                    )
                },
            )
        }

        customItem(
            buttonGroupContent = {
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = compactPadding,
                    modifier = with(scope) { Modifier.animateWidth(settingsInteraction) },
                    interactionSource = settingsInteraction,
                ) {
                    Icon(
                        imageVector = AppIcons.Settings,
                        contentDescription = "设置",
                        modifier = Modifier.size(20.dp),
                    )
                    if (!compact) {
                        Text("设置", style = ExpressiveType.label, maxLines = 1)
                    }
                    if (hasAvailableUpdate) {
                        Box(
                            Modifier
                                .padding(start = 2.dp)
                                .size(7.dp)
                                .background(palette.danger, ExpressiveCapsuleShape),
                        )
                    }
                }
            },
            menuContent = { menuState ->
                DropdownMenuItem(
                    text = { Text(if (hasAvailableUpdate) "设置（有新版）" else "设置") },
                    onClick = {
                        menuState.dismiss()
                        onOpenSettings()
                    },
                )
            },
        )
    }
}

/**
 * 实验版课表页。
 */
@Composable
internal fun ExpressiveTimetablePage(
    model: SchoolViewModel,
    pager: PagerState,
    now: ZonedDateTime,
    hasAvailableUpdate: Boolean,
    bottomClearance: Dp,
    onChooseWeek: () -> Unit,
    onGoToWeek: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    gridSlot: @Composable (WeekPreview, Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val state = model.state
    val semester = state.stored?.download?.semester
    val settledWeek = (pager.settledPage + 1).coerceAtMost(semester?.weekCount ?: 1)
    val preview = state.stored?.week(settledWeek)
    val pulse = rememberExpressiveSyncPulse(state.busy, state.status)
    val hasBusinessSwitcher = state.signedIn && state.viewingCurrent && state.businesses.size > 1
    val currentWeek = semester?.weekAt(now.toLocalDate())

    Column(modifier = modifier.background(palette.background)) {
        ExpressiveTimetableHeader(
            title = preview?.let { "第 ${it.week} 周" } ?: "安理课表",
            subtitle = preview?.let { week ->
                val range = week.semester.range(week.week)
                "${range.start.format(MONTH_DAY)}—${range.end.format(MONTH_DAY)}"
            },
            semesterLabel = semester?.label?.takeIf { !state.viewingCurrent },
            viewingCurrent = state.viewingCurrent,
            hasAvailableUpdate = hasAvailableUpdate,
            canChooseWeek = preview != null,
            canGoThisWeek = currentWeek != null,
            canSync = !state.busy && !state.storageProblem,
            pulse = pulse,
            onChooseWeek = onChooseWeek,
            onGoThisWeek = { currentWeek?.let(onGoToWeek) },
            onSync = { model.readCurrent() },
            onOpenSettings = onOpenSettings,
        )

        if (preview == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(
                        start = 24.dp,
                        top = 24.dp,
                        end = 24.dp,
                        bottom = 24.dp + bottomClearance,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.busy) {
                        ExpressiveContainedLoading(progress = pulse.progress, size = 44.dp)
                    }
                    Text(state.status, color = palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    if (state.signedIn && !state.busy) {
                        FilledTonalButton(
                            onClick = { model.readCurrent() },
                            shapes = ButtonDefaults.shapes(),
                        ) { Text("同步整学期课表", style = ExpressiveType.label) }
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
            ) { page ->
                state.stored?.week(page + 1)?.let { weekPreview ->
                    gridSlot(
                        weekPreview,
                        if (hasBusinessSwitcher) 0.dp else bottomClearance,
                    )
                }
            }
        }

        if (hasBusinessSwitcher) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp,
                        top = 4.dp,
                        end = 12.dp,
                        bottom = 4.dp + bottomClearance,
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.businesses.forEach { business ->
                    FilledTonalButton(
                        onClick = { model.readCurrent(business) },
                        enabled = !state.busy,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(business.name, style = ExpressiveType.label) }
                }
            }
        }
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable.expressive

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable

/**
 * 分段卡片四角圆角。
 *
 * 之所以单独抽成纯数据 + 纯函数，是因为这段几何规则（Pixel 设置页的同款“外侧大圆角、内侧小圆角”）
 * 最容易写错却最适合单测覆盖：不依赖任何 Compose 运行时即可断言。
 */
internal data class ExpressiveSegmentedCorners(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomStart: Dp,
    val bottomEnd: Dp,
) {
    /** 四角相同的便捷构造（按压/选中态与单行分组都用它）。 */
    constructor(all: Dp) : this(all, all, all, all)

    fun toShape(): RoundedCornerShape = RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
    )
}

/**
 * 计算第 [index] 项（共 [count] 项）的静止态圆角。
 *
 * - 只有 1 项：四角 `24dp`（整块独立卡片）；
 * - 首项：上 `24dp`、下 `4dp`；
 * - 中间项：四角 `4dp`；
 * - 末项：上 `4dp`、下 `24dp`。
 */
internal fun expressiveSegmentedCorners(index: Int, count: Int): ExpressiveSegmentedCorners {
    val edge = ExpressiveSize.SegmentedEdgeCorner
    val inner = ExpressiveSize.SegmentedRestCorner
    if (count <= 1) return ExpressiveSegmentedCorners(edge)
    return when (index) {
        0 -> ExpressiveSegmentedCorners(topStart = edge, topEnd = edge, bottomStart = inner, bottomEnd = inner)
        count - 1 -> ExpressiveSegmentedCorners(topStart = inner, topEnd = inner, bottomStart = edge, bottomEnd = edge)
        else -> ExpressiveSegmentedCorners(inner)
    }
}

/**
 * 分段分组容器：组内每项间隔 `2dp`（Pixel 设置页同款），自身不画背景。
 */
@Composable
internal fun ExpressiveSegmentedGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ExpressiveSize.SegmentedGap),
        content = content,
    )
}

/**
 * 分段卡片的单项。
 *
 * 关键手感：按压或选中时，四个小圆角用 `motionScheme.fastSpatialSpec()` 弹性鼓到 `16dp`，
 * 松手弹回原来的 `24dp / 4dp` 组合 —— 这就是 Android 16 Pixel 设置页点按时的“软糖”形变。
 *
 * 刻意**不使用** material3 的 `SegmentedListItem`：它在当前 Compose UI `1.12.0` 下存在
 * `InteractiveListItemMeasurePolicy` 的 `LayoutNode` 运行时崩溃风险，这里手写的实现零该依赖。
 */
@Composable
internal fun ExpressiveSegmentedItem(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    selectedContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    minHeight: Dp = 56.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.motionScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val rest = remember(index, count) { expressiveSegmentedCorners(index, count) }
    val lift = pressed || selected
    val topStart by animateDpAsState(
        targetValue = if (lift) ExpressiveSize.SegmentedPressCorner else rest.topStart,
        animationSpec = scheme.fastSpatialSpec(),
        label = "segTopStart",
    )
    val topEnd by animateDpAsState(
        targetValue = if (lift) ExpressiveSize.SegmentedPressCorner else rest.topEnd,
        animationSpec = scheme.fastSpatialSpec(),
        label = "segTopEnd",
    )
    val bottomStart by animateDpAsState(
        targetValue = if (lift) ExpressiveSize.SegmentedPressCorner else rest.bottomStart,
        animationSpec = scheme.fastSpatialSpec(),
        label = "segBottomStart",
    )
    val bottomEnd by animateDpAsState(
        targetValue = if (lift) ExpressiveSize.SegmentedPressCorner else rest.bottomEnd,
        animationSpec = scheme.fastSpatialSpec(),
        label = "segBottomEnd",
    )
    val shape = RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
    )

    Surface(
        shape = shape,
        color = if (selected) selectedContainerColor else containerColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interaction,
                    role = Role.Button,
                    onClick = onClick,
                )
                .heightIn(min = minHeight)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * 纯展示型分段项（不可点，用于“仅状态展示”的行）。
 */
@Composable
internal fun ExpressiveSegmentedStaticItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable RowScope.() -> Unit,
) {
    val rest = remember(index, count) { expressiveSegmentedCorners(index, count) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rest.toShape())
            .background(containerColor)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

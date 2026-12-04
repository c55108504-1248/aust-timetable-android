@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable.expressive

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.LocalAppPalette

/**
 * 同步状态的三档归一化视图模型（`busy` + 可解析进度 + 原始文案）。
 *
 * 只做“读”，不伪造：`SchoolUiState` 没有数值进度字段，进度只能从 `status` 文案里解析，
 * 解析不到就让 [progress] 为 null，由 UI 退化到官方不定量波浪，绝不假装百分比。
 */
internal data class ExpressiveSyncPulse(
    val active: Boolean,
    val progress: Float?,
    val label: String,
)

/** 匹配 `"正在同步第 3 / 20 周…"` 这类状态文案里的周进度。 */
private val SYNC_WEEK_PROGRESS = Regex("(\\d+)\\s*/\\s*(\\d+)")

/**
 * 从 `SchoolUiState.status` 解析真实同步进度，返回 0f—1f；解析失败返回 null。
 */
internal fun parseExpressiveSyncProgress(status: String): Float? {
    val match = SYNC_WEEK_PROGRESS.find(status) ?: return null
    val done = match.groupValues.getOrNull(1)?.toFloatOrNull() ?: return null
    val total = match.groupValues.getOrNull(2)?.toFloatOrNull() ?: return null
    if (total <= 0f) return null
    return (done / total).coerceIn(0f, 1f)
}

/** 由 ViewModel 的 `busy` + `status` 派生脉冲状态；两者不变时不重算。 */
@Composable
internal fun rememberExpressiveSyncPulse(busy: Boolean, status: String): ExpressiveSyncPulse =
    remember(busy, status) {
        ExpressiveSyncPulse(
            active = busy,
            progress = if (busy) parseExpressiveSyncProgress(status) else null,
            label = status,
        )
    }

/**
 * 官方变形加载指示器（`ContainedLoadingIndicator`）。
 *
 * 多边形在花瓣 / 菱形 / 星形之间由官方内部弹簧驱动形变；
 * 传入 [progress] 即为定量形态（`0f`—`1f`），传 null 走不定量形态。
 */
@Composable
internal fun ExpressiveContainedLoading(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    indicatorColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    containerShape: Shape = RoundedCornerShape(12.dp),
    size: Dp = 32.dp,
) {
    val sized = modifier.size(size)
    if (progress == null) {
        ContainedLoadingIndicator(
            modifier = sized,
            containerColor = containerColor,
            indicatorColor = indicatorColor,
            containerShape = containerShape,
        )
    } else {
        val clamped = progress.coerceIn(0f, 1f)
        ContainedLoadingIndicator(
            progress = { clamped },
            modifier = sized,
            containerColor = containerColor,
            indicatorColor = indicatorColor,
            containerShape = containerShape,
        )
    }
}

/**
 * 官方波浪进度条（`LinearWavyProgressIndicator`）+ 状态文案。
 *
 * 定量时用 `motionScheme.defaultSpatialSpec()` 让波峰弹簧追上真实进度，
 * 不定量时交给官方自身的波形滚动。
 */
@Composable
internal fun ExpressiveSyncWavyBar(
    pulse: ExpressiveSyncPulse,
    modifier: Modifier = Modifier,
) {
    if (!pulse.active) return

    val palette = LocalAppPalette.current
    val scheme = MaterialTheme.motionScheme
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
        val target = pulse.progress
        if (target == null) {
            LinearWavyProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = palette.primary,
                trackColor = palette.surfaceContainerHigh,
            )
        } else {
            val animatedProgress by animateFloatAsState(
                targetValue = target,
                animationSpec = scheme.defaultSpatialSpec<Float>(),
                label = "expressiveWavyProgress",
            )
            LinearWavyProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth(),
                color = palette.primary,
                trackColor = palette.surfaceContainerHigh,
            )
        }
        if (pulse.label.isNotBlank()) {
            Text(
                text = pulse.label,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp, start = 2.dp),
            )
        }
    }
}

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package cn.aust.mytimetable.expressive

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.aust.mytimetable.ColorPreset
import cn.aust.mytimetable.LocalAppPalette
import cn.aust.mytimetable.presetColorScheme

/**
 * Expressive 版设置卡片容器（大圆角实体卡，无描边、无模糊）。
 */
@Composable
internal fun ExpressiveSettingsSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = ExpressiveType.titleMedium,
            color = palette.textPrimary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        content()
    }
}

/**
 * 分段卡片里的「配色预设」项：左侧三色圆点预览 + 标题 + 说明，右侧单选圈。
 *
 * 预设色块由 `presetColorScheme()` 现场推导（同一套 M3 色调阶梯），
 * 「跟随壁纸」项直接取当前生效的动态色板，所见即所得。
 */
@Composable
internal fun ExpressivePresetItem(
    index: Int,
    count: Int,
    selected: Boolean,
    preset: ColorPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalAppPalette.current
    ExpressiveSegmentedItem(
        index = index,
        count = count,
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        selectedContainerColor = palette.primaryContainer,
        containerColor = palette.surfaceContainerLow,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ColorPresetSwatch(preset = preset, isDark = palette.isDark)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = preset.title,
                    style = ExpressiveType.titleMedium,
                    color = if (enabled) palette.textPrimary else palette.textMuted,
                )
                Text(
                    text = if (!enabled) "当前系统不支持壁纸取色（需 Android 12+），可手选下方任意色板" else preset.subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                )
            }
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

@Composable
private fun ColorPresetSwatch(preset: ColorPreset, isDark: Boolean) {
    val palette = LocalAppPalette.current
    val dots = if (preset.isDynamic) {
        listOf(palette.primary, palette.primaryContainer, palette.secondaryContainer)
    } else {
        val scheme = remember(preset.id, isDark) { presetColorScheme(preset, isDark) }
        listOf(scheme.primary, scheme.primaryContainer, scheme.tertiaryContainer)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        dots.forEach { color ->
            Box(
                Modifier
                    .size(13.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
        }
    }
}

/**
 * 分段卡片里的「单选」项：文字在左、单选圈在右（Android 16 Pixel 设置页同款）。
 */
@Composable
internal fun ExpressiveChoiceItem(
    index: Int,
    count: Int,
    selected: Boolean,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalAppPalette.current
    ExpressiveSegmentedItem(
        index = index,
        count = count,
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        selectedContainerColor = palette.primaryContainer,
        containerColor = palette.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = ExpressiveType.titleMedium,
                color = if (enabled) palette.textPrimary else palette.textMuted,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                )
            }
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

/**
 * 分段卡片里的「开关」项（如壁纸动态取色）。
 */
@Composable
internal fun ExpressiveSwitchItem(
    index: Int,
    count: Int,
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    ExpressiveSegmentedItem(
        index = index,
        count = count,
        enabled = enabled,
        onClick = { if (enabled) onCheckedChange(!checked) },
        selectedContainerColor = palette.surfaceContainerLow,
        containerColor = palette.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = ExpressiveType.titleMedium,
                color = if (enabled) palette.textPrimary else palette.textMuted,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                )
            }
        }
        Switch(checked = checked && enabled, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

/**
 * 分段卡片里的「动作」项（导出备份、恢复备份、打开教务等）。
 */
@Composable
internal fun ExpressiveActionItem(
    index: Int,
    count: Int,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalAppPalette.current
    ExpressiveSegmentedItem(
        index = index,
        count = count,
        enabled = enabled,
        onClick = onClick,
        selectedContainerColor = palette.surfaceContainerLow,
        containerColor = palette.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = ExpressiveType.titleMedium,
                color = if (enabled) palette.textPrimary else palette.textMuted,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = palette.textSecondary,
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * 动态取色能力的可读说明（设置页辅助说明）。
 */
internal fun expressiveDynamicColorSubtitle(): String = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
        "跟随系统壁纸生成 Material You 高饱和色板（Android 12+）"
    else ->
        "当前系统低于 Android 12，无法壁纸取色；将使用内建 Expressive 高饱和色板"
}

/** 当前设备是否支持壁纸动态取色。 */
internal fun supportsDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * 成绩分数徽章用的异形：优秀（≥90 或满分）用 Cookie9，其余用 Cookie7。
 */
internal fun expressiveGradeShapeIsPremium(score: Float): Boolean = score >= 90f

/** 成绩徽章容器的明确定义（供 GradesTab 复用，保证一处改动全局一致）。 */
internal val ExpressiveGradeBadgeShapeRadius = RoundedCornerShape(ExpressiveSize.SegmentedPressCorner)

/** 让设置页文字与预览卡保持同一字重基线的小工具。 */
internal val ExpressiveSectionTitleWeight = FontWeight.SemiBold

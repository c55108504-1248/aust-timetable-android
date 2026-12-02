package cn.aust.mytimetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun M3TonalPillButton(
    label: String,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val shape = if (palette.isClassic) RoundedCornerShape(9.dp) else CircleShape
    val bg = containerColor ?: palette.secondaryContainer
    val fg = contentColor ?: palette.onSecondaryContainer
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = bg.copy(alpha = if (enabled) 1f else 0.5f),
        contentColor = fg.copy(alpha = if (enabled) 1f else 0.38f),
        modifier = Modifier.height(34.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (leadingIcon != null) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun M3PrimaryPillButton(
    label: String,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val shape = if (palette.isClassic) RoundedCornerShape(9.dp) else CircleShape
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = palette.primary.copy(alpha = if (enabled) 1f else 0.45f),
        contentColor = palette.onPrimary.copy(alpha = if (enabled) 1f else 0.65f),
        modifier = Modifier.height(34.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (leadingIcon != null) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun M3HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    showBadge: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val resolvedTint = tint ?: palette.textPrimary
    Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = resolvedTint,
                disabledContentColor = resolvedTint.copy(alpha = 0.38f),
            ),
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(21.dp),
            )
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(palette.danger)
                    .border(1.5.dp, palette.surface, CircleShape),
            )
        }
    }
}

@Composable
internal fun HeaderButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = LocalAppPalette.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .width(44.dp)
            .height(32.dp),
        shape = RoundedCornerShape(9.dp),
        color = palette.secondaryContainer,
        contentColor = palette.onSecondaryContainer.copy(alpha = if (enabled) 1f else 0.38f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = if (label == "＋") 20.sp else 11.sp, maxLines = 1)
        }
    }
}

@Composable
internal fun WeekNumberButton(
    week: Int,
    selected: Boolean,
    isCurrentWeek: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val bgColor = when {
        selected -> palette.primary
        isCurrentWeek -> palette.secondaryContainer
        else -> palette.surface
    }
    val fgColor = when {
        selected -> palette.onPrimary
        isCurrentWeek -> palette.primary
        else -> palette.textPrimary
    }
    val border = if (!selected && isCurrentWeek) {
        BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f))
    } else if (!selected && !palette.isClassic) {
        BorderStroke(0.6.dp, palette.outlineVariant.copy(alpha = 0.4f))
    } else {
        null
    }
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color = bgColor,
        contentColor = fgColor,
        border = border,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "$week",
                fontSize = 14.sp,
                fontWeight = if (selected || isCurrentWeek) FontWeight.Bold else FontWeight.Medium,
                style = TabularNumberStyle,
            )
        }
    }
}
